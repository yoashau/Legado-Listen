// SPDX-License-Identifier: GPL-3.0-only
package io.legado.app.inkaura

import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

@androidx.annotation.OptIn(UnstableApi::class)
class ChapterPlaybackService : MediaSessionService() {
    private var session: MediaSession? = null
    private val handler = Handler(Looper.getMainLooper())
    private var timer = "关闭"
    private var expired = 0
    private val timerAction = Runnable { expireTimer() }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var nextAudio: SynthesisAudio? = null
    private var extending: Job? = null
    private data class SynthesisAudio(val id: String, val key: String?, val pcm: List<String>, val endMs: Long)

    override fun onCreate() {
        super.onCreate()
        active = this
        val player = ExoPlayer.Builder(this).build().apply {
            setAudioAttributes(AudioAttributes.Builder().setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_SPEECH).build(), true)
            setHandleAudioBecomingNoisy(true)
            setWakeMode(C.WAKE_MODE_LOCAL)
            addListener(object : Player.Listener {
                override fun onMediaItemTransition(mediaItem: androidx.media3.common.MediaItem?, reason: Int) {
                    updateChapterTimer()
                    DesktopSubtitleManager.onServicePlaybackChanged(this@ChapterPlaybackService)
                }
                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    DesktopSubtitleManager.onServicePlaybackChanged(this@ChapterPlaybackService)
                }
                override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                    if (timer == "播完本章" && reason == Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM &&
                        currentMediaItem?.mediaMetadata?.extras?.getBoolean("inkauraPartial") != true) expireTimer()
                    DesktopSubtitleManager.onServicePlaybackChanged(this@ChapterPlaybackService)
                }
                override fun onPlaybackStateChanged(playbackState: Int) {
                    DesktopSubtitleManager.onServicePlaybackChanged(this@ChapterPlaybackService)
                    if (playbackState != Player.STATE_ENDED) return
                    if (nextAudio?.id == currentMediaItem?.mediaId && (nextAudio?.endMs ?: 0) > currentPosition) {
                        extendChapter()
                    } else if (timer == "播完本章" && currentMediaItem?.mediaMetadata?.extras?.getBoolean("inkauraPartial") != true) {
                        expireTimer()
                    }
                }
            })
        }
        DesktopSubtitleManager.attachServiceBridge(
            context = this,
            bridge = object : ServicePlayerBridge {
                override fun mediaId(): String? = player.currentMediaItem?.mediaId
                override fun positionMs(): Long = player.currentPosition
                override fun durationMs(): Long = player.duration.coerceAtLeast(0L)
                override fun isPlaying(): Boolean = player.isPlaying
                override fun playWhenReady(): Boolean = player.playWhenReady
                override fun togglePlayPause() {
                    if (player.isPlaying || player.playWhenReady) player.pause() else player.play()
                }
                override fun skipByMs(deltaMs: Long) {
                    val maxDur = player.duration.takeIf { it > 0L } ?: Long.MAX_VALUE
                    player.seekTo((player.currentPosition + deltaMs).coerceIn(0L, maxDur))
                }
            },
        )
        val open = PendingIntent.getActivity(this, 0, Intent(this, InkAuraActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        session = MediaSession.Builder(this, player).setSessionActivity(open).setCallback(object : MediaSession.Callback {
            override fun onConnect(session: MediaSession, controller: MediaSession.ControllerInfo): MediaSession.ConnectionResult {
                if (controller.packageName == packageName || session.isMediaNotificationController(controller)) {
                    return super.onConnect(session, controller)
                }
                val commands = MediaSession.ConnectionResult.DEFAULT_PLAYER_COMMANDS.buildUpon()
                    .remove(Player.COMMAND_CHANGE_MEDIA_ITEMS).remove(Player.COMMAND_SET_MEDIA_ITEM).build()
                return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                    .setAvailablePlayerCommands(commands).build()
            }
        }).build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    private fun configureTimer(value: String) {
        if (timer == value) return
        timer = value
        handler.removeCallbacks(timerAction)
        updateChapterTimer()
        val minutes = when (value) { "15 分钟" -> 15; "30 分钟" -> 30; else -> return }
        handler.postDelayed(timerAction, minutes * 60_000L)
    }

    private fun updateChapterTimer() {
        val player = session?.player as? ExoPlayer ?: return
        val partial = player.currentMediaItem?.mediaMetadata?.extras?.getBoolean("inkauraPartial") == true
        player.pauseAtEndOfMediaItems = timer == "播完本章" && !partial
    }

    private fun expireTimer() {
        configureTimer("关闭")
        expired++
        session?.player?.pause()
    }

    private fun extendChapter() {
        val player = session?.player ?: return
        val current = player.currentMediaItem ?: return
        val audio = nextAudio ?: return
        if (audio.id != current.mediaId || audio.endMs <= player.currentPosition + 1 || !player.playWhenReady ||
            player.playbackState != Player.STATE_ENDED || extending?.isActive == true) return
        extending = scope.launch {
            val source = withContext(Dispatchers.IO) {
                runCatching { ChapterAudioFiles(this@ChapterPlaybackService).playbackFile(audio.key, audio.pcm) }.getOrNull()
            } ?: return@launch
            val item = player.currentMediaItem ?: return@launch
            if (!player.playWhenReady || player.playbackState != Player.STATE_ENDED || item.mediaId != audio.id ||
                item.mediaMetadata.extras?.getString("inkauraAudio") == source.name) return@launch
            val position = player.currentPosition
            val index = player.currentMediaItemIndex
            val metadata = item.mediaMetadata.buildUpon().setExtras(Bundle().apply {
                putString("inkauraAudio", source.name)
                putBoolean("inkauraPartial", audio.key == null)
            }).build()
            player.replaceMediaItem(index, item.buildUpon().setUri(Uri.fromFile(source)).setMediaMetadata(metadata).build())
            player.seekTo(index, position)
            player.prepare()
        }
    }

    override fun onDestroy() {
        DesktopSubtitleManager.attachServiceBridge(this, null)
        DesktopSubtitleManager.hideOnServiceDestroy(this)
        handler.removeCallbacks(timerAction)
        scope.cancel()
        if (active === this) active = null
        session?.run {
            player.release()
            release()
        }
        session = null
        super.onDestroy()
    }

    internal companion object {
        private var active: ChapterPlaybackService? = null
        private val main = Handler(Looper.getMainLooper())
        fun hasMedia() = active?.session?.player?.currentMediaItem != null
        fun setSleepTimer(timer: String) { active?.configureTimer(timer) }
        fun timerEnded() = active?.expired ?: 0
        fun offerSynthesisAudio(id: String, kind: String, value: JSONObject) {
            val partial = if (kind == "result") value.optJSONObject("partialAudio") else value
            val segments = partial?.optJSONArray("segments") ?: return
            if (segments.length() == 0) return
            val audio = SynthesisAudio(id, value.optString("audioKey").ifEmpty { null },
                (0 until segments.length()).map { segments.getJSONObject(it).getString("pcmKey") },
                (segments.getJSONObject(segments.length() - 1).getDouble("endSec") * 1000).toLong())
            main.post {
                active?.let { service ->
                    if (service.session?.player?.currentMediaItem?.mediaId == id) {
                        service.nextAudio = audio
                        service.extendChapter()
                        val player = service.session?.player
                        if (kind == "result" && service.timer == "播完本章" && player?.playbackState == Player.STATE_ENDED &&
                            audio.endMs <= player.currentPosition + 1) service.expireTimer()
                    }
                }
            }
        }
    }
}
