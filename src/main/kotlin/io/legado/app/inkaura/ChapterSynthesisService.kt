// SPDX-License-Identifier: GPL-3.0-only
package io.legado.app.inkaura

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import android.util.AtomicFile
import android.util.Log
import io.legado.app.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class ChapterSynthesisService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val wake = Channel<Unit>(Channel.CONFLATED)
    private var job: Job? = null
    @Volatile private var taskId: String? = null
    @Volatile private var worker: SynthesisWorker? = null
    private lateinit var wakeLock: PowerManager.WakeLock

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        live = this
        val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) manager.createNotificationChannel(
            NotificationChannel(channel, "后台 AI 任务", NotificationManager.IMPORTANCE_LOW),
        )
        wakeLock = (getSystemService(POWER_SERVICE) as PowerManager)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "$packageName:chapter-synthesis")
            .apply { setReferenceCounted(false) }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val resume = PendingIntent.getActivity(this, 0, Intent(this, InkAuraActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        startForeground(14502, NotificationCompat.Builder(this, channel)
            .setSmallIcon(R.drawable.ic_book_has).setContentTitle(getString(R.string.app_name))
            .setContentText("AI 任务正在后台运行").setContentIntent(resume)
            .setVisibility(Notification.VISIBILITY_PRIVATE).setCategory(NotificationCompat.CATEGORY_PROGRESS)
            .setOngoing(true).build())
        if (job?.isActive != true) job = scope.launch { runQueue() }
        return START_NOT_STICKY
    }

    private suspend fun runQueue() {
        val queue = store(this)
        val audio = ChapterAudioFiles(this)
        var failed = false
        try {
            while (true) {
                val task = queue.next() ?: return
                val wait = queue.waitMillis()
                if (wait > 0) {
                    if (wait <= 120_000) acquireWakeLock() else releaseWakeLock()
                    withTimeoutOrNull(wait) { wake.receive() }
                    continue
                }
                acquireWakeLock()
                val id = task.getString("id")
                taskId = id
                val runtime = SynthesisWorker(applicationContext, audio)
                worker = runtime
                queue.event(id, "start", JSONObject())
                try {
                    if (queue.next()?.optString("id") != id) runtime.yield()
                    runtime.run(task) { kind, value ->
                        val finished = queue.event(id, kind, value)
                        if (kind == "partial" || kind == "result") {
                            val mediaId = "audio:${task.getString("bookId")}:${task.getJSONObject("chapter").getInt("index")}"
                            ChapterPlaybackService.offerSynthesisAudio(mediaId, kind, value)
                        }
                        finished
                    }
                } catch (cancelled: CancellationException) {
                    queue.event(id, "yield", JSONObject())
                    throw cancelled
                } catch (error: Exception) {
                    queue.event(id, "failure", JSONObject().put("message", error.message ?: "章节合成中断"))
                } finally {
                    worker = null
                    taskId = null
                }
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            failed = true
            queue.interrupted()
            Log.e("ChapterSynthesis", "Unable to persist synthesis progress", error)
        } finally {
            releaseWakeLock()
            withContext(kotlinx.coroutines.NonCancellable + Dispatchers.Main.immediate) {
                job = null
                if (!failed && !stopping && queue.next() != null) job = scope.launch { runQueue() }
                else stopSelf()
            }
        }
    }

    @Synchronized private fun acquireWakeLock() {
        if (!wakeLock.isHeld) wakeLock.acquire(6 * 60 * 60 * 1000L)
    }

    @Synchronized private fun releaseWakeLock() { if (wakeLock.isHeld) wakeLock.release() }

    private fun update(next: String?) {
        val active = taskId
        if (active != null && next != active) worker?.let { scope.launch { it.yield() } }
        wake.trySend(Unit)
    }

    @Volatile private var stopping = false

    override fun onTimeout(startId: Int, fgsType: Int) {
        stopping = true
        job?.cancel()
        stopSelf(startId)
    }

    override fun onDestroy() {
        stopping = true
        if (live === this) live = null
        scope.cancel()
        releaseWakeLock()
        super.onDestroy()
    }

    internal companion object {
        private const val channel = "inkaura_model_work"
        private var saved: ChapterSynthesisQueue? = null
        @Volatile private var live: ChapterSynthesisService? = null

        @Synchronized private fun store(context: Context): ChapterSynthesisQueue =
            saved ?: ChapterSynthesisQueue(File(context.filesDir, "inkaura-synthesis.json")).also { saved = it }

        suspend fun request(context: Context, route: String, body: JSONObject): Any? {
            if (route == "synthesis/clear") {
                val service = live
                service?.stopping = true
                service?.job?.cancelAndJoin()
                withContext(Dispatchers.IO) { store(context).clear() }
                service?.stopSelf()
                return null
            }
            val queue = store(context)
            val snapshot = withContext(Dispatchers.IO) {
                when (route) {
                    "synthesis/configure" -> queue.configure(body)
                    "synthesis/resume" -> queue.resume()
                    "synthesis/status" -> Unit
                    else -> error("未知合成操作")
                }
                queue.status(body.optLong("since"))
            }
            if (route != "synthesis/status") {
                val next = queue.next()?.optString("id")
                val service = live
                if (service != null) service.update(next)
                else if (next != null) ContextCompat.startForegroundService(context, Intent(context, ChapterSynthesisService::class.java))
            }
            return snapshot
        }
    }
}

internal class ChapterSynthesisQueue(file: File) {
    private val configFile = AtomicFile(file)
    private val progressFile = AtomicFile(File(file.parentFile, "inkaura-synthesis-progress.json"))
    private var configuration = read(configFile)
    private val initialProgress = read(progressFile)
    private var revision = initialProgress.optLong("revision")
    private var records = initialProgress.optJSONObject("records") ?: JSONObject()
    private var rate = initialProgress.optJSONObject("rate") ?: JSONObject()
    private val inputs get() = configuration.optJSONArray("tasks") ?: JSONArray()
    private var active: String? = null
    private var interrupted = false

    @Synchronized fun interrupted() {
        active?.let { records.optJSONObject(it)?.put("status", "queued") }
        active = null
        interrupted = true
    }

    @Synchronized fun configure(body: JSONObject) {
        interrupted = false
        configuration = JSONObject().put("tasks", body.getJSONArray("tasks"))
            .put("paused", body.getBoolean("paused")).put("books", body.getJSONObject("books"))
            .put("library", body.getJSONObject("library"))
        if (rate.length() == 0) rate = body.optJSONObject("rate") ?: JSONObject()
        val ids = (0 until inputs.length()).map { inputs.getJSONObject(it).getString("id") }.toSet()
        records.keys().asSequence().toList().filterNot(ids::contains).forEach(records::remove)
        write(configFile, configuration)
        save()
    }

    @Synchronized fun resume() {
        if (!rate.optBoolean("paused")) return
        rate.put("paused", false).put("missedRounds", 0)
        save()
    }

    @Synchronized fun clear() {
        configuration = JSONObject().put("paused", true)
        records = JSONObject()
        active = null
        write(configFile, configuration)
        save()
    }

    @Synchronized fun next(): JSONObject? {
        if (configuration.optBoolean("paused") || rate.optBoolean("paused")) return null
        for (index in 0 until inputs.length()) {
            val original = inputs.getJSONObject(index)
            if (original.optBoolean("blocked")) continue
            val record = records.optJSONObject(original.getString("id"))
            if (record?.optString("status") in setOf("ready", "failed")) continue
            val task = JSONObject(original.toString())
            val chapter = task.getJSONObject("chapter")
            record?.optJSONObject("partialAudio")?.let { audio ->
                val previous = chapter.optJSONObject("partialAudio")?.optJSONArray("segments")?.length() ?: 0
                if ((audio.optJSONArray("segments")?.length() ?: 0) >= previous) chapter.put("partialAudio", audio)
            }
            val bookId = original.getString("bookId")
            val cast = JSONArray()
            records.keys().forEach { id ->
                val previous = records.getJSONObject(id)
                if (previous.optString("bookId") == bookId) {
                    val changes = previous.optJSONArray("changes") ?: return@forEach
                    for (i in 0 until changes.length()) cast.put(changes.get(i))
                }
            }
            return task.put("book", configuration.getJSONObject("books").getJSONObject(bookId))
                .put("library", configuration.getJSONObject("library"))
                .put("rate", JSONObject(rate.toString())).put("changes", cast)
        }
        return null
    }

    @Synchronized fun waitMillis(): Long = (rate.optLong("until") - System.currentTimeMillis()).coerceAtLeast(0)

    @Synchronized fun event(id: String, kind: String, value: JSONObject): Boolean {
        val end = kind in setOf("failure", "result", "yield")
        if (kind == "rate") {
            rate = value
            save()
            return false
        }
        val task = (0 until inputs.length()).asSequence().map(inputs::getJSONObject).firstOrNull { it.optString("id") == id }
        if (task == null) {
            if (active == id && end) active = null
            return end
        }
        val record = records.optJSONObject(id) ?: JSONObject().put("id", id)
            .put("bookId", task.getString("bookId"))
            .put("chapterIndex", task.getJSONObject("chapter").getInt("index"))
        when (kind) {
            "start" -> {
                active = id
                record.put("status", "generating").remove("message")
            }
            "progress" -> record.put("percent", maxOf(record.optInt("percent"), value.getInt("percent")))
            "partial" -> {
                val previous = record.optJSONObject("partialAudio")?.optJSONArray("segments")?.length() ?: 0
                if (value.getJSONArray("segments").length() >= previous) record.put("partialAudio", value)
            }
            "cast" -> {
                val changes = record.optJSONArray("changes") ?: JSONArray()
                val batch = value.getJSONArray("changes")
                for (index in 0 until batch.length()) changes.put(batch.get(index))
                record.put("changes", changes)
            }
            "result" -> record.put("status", "ready").put("result", value).put("percent", 100)
            "failure" -> record.put("status", "failed").put("message", value.optString("message"))
            "yield" -> record.put("status", "queued")
        }
        if (end) active = null
        record.put("revision", revision + 1)
        records.put(id, record)
        save()
        return end
    }

    @Synchronized fun status(since: Long): JSONObject {
        val updates = JSONArray()
        var cursor = revision
        val changes = records.keys().asSequence().map(records::getJSONObject)
            .filter { it.optLong("revision") > since }.sortedBy { it.optLong("revision") }.toList()
        changes.take(8).forEach(updates::put)
        if (changes.size > 8) cursor = changes[7].getLong("revision")
        return JSONObject().put("revision", cursor).put("rate", JSONObject(rate.toString()))
            .put("active", active ?: JSONObject.NULL).put("updates", JSONArray(updates.toString()))
            .put("interrupted", interrupted)
    }

    private fun save() {
        write(progressFile, JSONObject().put("records", records).put("rate", rate).put("revision", ++revision))
    }

    private fun read(file: AtomicFile): JSONObject = try {
        JSONObject(file.readFully().toString(Charsets.UTF_8))
    } catch (_: java.io.FileNotFoundException) { JSONObject() }

    private fun write(file: AtomicFile, value: JSONObject) {
        val output = file.startWrite()
        try {
            output.write(value.toString().toByteArray(Charsets.UTF_8))
            file.finishWrite(output)
        } catch (failure: Throwable) {
            file.failWrite(output)
            throw failure
        }
    }
}
