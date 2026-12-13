// SPDX-License-Identifier: GPL-3.0-only
package io.legado.app.inkaura

import android.content.Context
import androidx.javascriptengine.JavaScriptConsoleCallback
import androidx.javascriptengine.JavaScriptIsolate
import androidx.javascriptengine.JavaScriptSandbox
import androidx.javascriptengine.JavaScriptSandbox.JS_FEATURE_CONSOLE_MESSAGING
import androidx.javascriptengine.JavaScriptSandbox.JS_FEATURE_PROVIDE_CONSUME_ARRAY_BUFFER
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.util.concurrent.Executor

internal class SynthesisWorker(private val context: Context, private val files: ChapterAudioFiles) {
    private val script by lazy { context.assets.open("inkaura-synthesis.js").bufferedReader().use { it.readText() } }
    private val services = InkAuraServices(context) { error("请打开应用登录书源") }
    private val commands = Channel<Unit>(Channel.CONFLATED)
    @Volatile private var isolate: JavaScriptIsolate? = null
    @Volatile private var yielding = false

    suspend fun yield() {
        yielding = true
        isolate?.let { runCatching { it.evaluateJavaScriptAsync("LegadoSynthesis.yield(); ''").await() } }
    }

    suspend fun run(input: JSONObject, event: (String, JSONObject) -> Boolean) = coroutineScope {
        val sandbox = withTimeout(20_000) { JavaScriptSandbox.createConnectedInstanceAsync(context).await() }
        try {
            check(sandbox.isFeatureSupported(JS_FEATURE_CONSOLE_MESSAGING) &&
                sandbox.isFeatureSupported(JS_FEATURE_PROVIDE_CONSUME_ARRAY_BUFFER)) { "请更新 Android 系统 WebView 后继续合成" }
            sandbox.createIsolate().use { runtime ->
                runtime.addOnTerminatedCallback(Executor { it.run() }) { termination ->
                    commands.close(IllegalStateException("合成运行环境已停止（${termination.status}）"))
                }
                runtime.setConsoleCallback(Executor { it.run() }, JavaScriptConsoleCallback { message ->
                    if (message.message == "legado-synthesis") commands.trySend(Unit)
                })
                runtime.evaluateJavaScriptAsync(script).await()
                isolate = runtime
                if (yielding) yield()
                val encoded = input.toString()
                runtime.evaluateJavaScriptAsync("globalThis.jobInput = ''; ''").await()
                for (chunk in encoded.chunked(24_000)) {
                    runtime.evaluateJavaScriptAsync("jobInput += ${JSONObject.quote(chunk)}; ''").await()
                }
                runtime.evaluateJavaScriptAsync("LegadoSynthesis.run(JSON.parse(jobInput)); jobInput = ''; ''").await()
                var finished = false
                while (!finished) {
                    commands.receive()
                    while (!finished) {
                        val message = runtime.evaluateJavaScriptAsync("LegadoSynthesis.takeCommands()").await()
                        if (message == "null") break
                        val request = JSONObject(message)
                        val body = request.optJSONObject("body") ?: JSONObject()
                        val route = request.optString("route")
                        val id = request.optInt("id")
                        when {
                            route.startsWith("job/") -> {
                                finished = event(route.substringAfter('/'), body)
                                if (!finished) reply(runtime, id, null)
                            }
                            route == "timer" -> launch {
                                delay(body.getLong("delay").coerceIn(0, 60_000))
                                runtime.evaluateJavaScriptAsync("LegadoSynthesis.fireTimer(${body.getInt("id")}); ''").await()
                            }
                            else -> request(runtime, id, route, body)
                        }
                    }
                }
                coroutineContext.cancelChildren()
            }
        } finally {
            isolate = null
            sandbox.close()
            commands.close()
        }
    }

    private fun CoroutineScope.request(runtime: JavaScriptIsolate, id: Int, route: String, body: JSONObject) = launch {
        val result = try {
            when (route) {
                "cache/hash" -> ChapterAudioFiles.digest(body.getString("text"))
                "cache/read" -> {
                    val key = body.getString("key")
                    files.read(key)?.let { bytes ->
                        if (key.startsWith("casting-script-v1:")) {
                            org.json.JSONTokener(bytes.toString(Charsets.UTF_8)).nextValue()
                        } else bytes
                    }
                }
                "cache/write" -> files.write(body.getString("key"), body.get("value").toString().toByteArray(Charsets.UTF_8))
                "cache/pcm" -> files.upload(body)
                "cache/wave" -> {
                    val values = body.getJSONArray("pcmKeys")
                    files.wave(body.getString("key"), (0 until values.length()).map(values::getString))
                    null
                }
                "settings/GET", "chat/POST", "speech/POST", "sources/chapter" -> services.request(route, body)
                else -> error("未知合成操作")
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            val response = JSONObject().put("id", id).put("message", error.message ?: "合成请求失败")
            if (error is ReaderServiceException) response.put("code", error.code).put("retryAfter", error.retryAfter)
                .put("rateLimitReset", error.rateLimitReset).put("limitSource", error.limitSource)
            runtime.evaluateJavaScriptAsync("LegadoSynthesis.reply($response); ''").await()
            return@launch
        }
        reply(runtime, id, result.takeUnless { it is Unit })
    }

    private suspend fun reply(runtime: JavaScriptIsolate, id: Int, result: Any?) {
        if (result is ByteArray) {
            val name = "request-$id"
            runtime.provideNamedData(name, result)
            runtime.evaluateJavaScriptAsync("android.consumeNamedDataAsArrayBuffer('$name')" +
                ".then(bytes => LegadoSynthesis.replyBytes($id, bytes), " +
                "() => LegadoSynthesis.reply({id:$id,message:'读取音频失败'})); ''").await()
        } else {
            val response = JSONObject().put("id", id).put("data", result ?: JSONObject.NULL)
            runtime.evaluateJavaScriptAsync("LegadoSynthesis.reply($response); ''").await()
        }
    }
}
