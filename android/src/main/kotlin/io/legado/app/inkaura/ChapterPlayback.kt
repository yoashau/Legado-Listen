// SPDX-License-Identifier: GPL-3.0-only
package io.legado.app.inkaura

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject

internal class ChapterPlayback(private val context: Context, private val files: ChapterAudioFiles) {
    private val mutex = Mutex()
    private var connection: ListenableFuture<MediaController>? = null
    private var requestId = 0
    @Volatile
    private var configuredSelection: String? = null
    @Volatile
    private var configuredPlaying = false
    @Volatile
    private var pendingItems: List<MediaItem>? = null

    suspend fun request(route: String, body: JSONObject): JSONObject? = mutex.withLock {
        when (route) {
            "playback/status" -> if (connection != null || ChapterPlaybackService.hasMedia()) status(player()) else null
            "playback/clear" -> {
                connection?.await()?.clearMediaItems()
                configuredSelection = null
                configuredPlaying = false
                pendingItems = null
                null
            }
            "playback/seek" -> {
                val player = connection?.await() ?: return@withLock null
                if (player.currentMediaItem?.mediaId == body.getString("id")) {
                    val wasEnded = player.playbackState == Player.STATE_ENDED
                    player.seekTo(body.getLong("position").coerceAtLeast(0))
                    if (configuredPlaying && wasEnded) {
                        player.prepare()
                        player.play()
                    }
                }
                status(player)
            }
            "playback/configure" -> configure(body)
            else -> error("未知播放操作")
        }
    }

    private suspend fun configure(body: JSONObject): JSONObject? {
        val id = body.getString("id")
        val items = withContext(Dispatchers.IO) {
            val entries = body.getJSONArray("items")
            (0 until entries.length()).mapNotNull { index ->
                val entry = entries.getJSONObject(index)
                val pcm = entry.optJSONArray("pcm")
                val pcmKeys = pcm?.let { (0 until it.length()).map(it::getString) }.orEmpty()
                val source = files.playbackFile(entry.optString("key").ifEmpty { null }, pcmKeys) ?: return@mapNotNull null
                MediaItem.Builder().setMediaId(entry.getString("id")).setUri(Uri.fromFile(source)).setMimeType("audio/wav")
                    .setMediaMetadata(MediaMetadata.Builder().setTitle(entry.getString("title"))
                        .setArtist(entry.getString("author")).setAlbumTitle(entry.getString("book"))
                        .setExtras(Bundle().apply {
                            putString("inkauraAudio", source.name)
                            putBoolean("inkauraPartial", source.name.startsWith("playback:"))
                        })
                        .setMediaType(MediaMetadata.MEDIA_TYPE_AUDIO_BOOK).build()).build()
            }
        }
        val selectedIndex = items.indexOfFirst { it.mediaId == id }
        val playing = body.getBoolean("playing")
        if (connection == null && (!playing || selectedIndex < 0)) return null
        val player = player()
        requestId = body.getInt("requestId")
        val current = player.currentMediaItem
        val explicitSelection = configuredSelection != id
        val wasEnded = player.playbackState == Player.STATE_ENDED
        val actuallyPlaying = player.isPlaying || player.playWhenReady
        val explicitTransport = explicitSelection || configuredPlaying != playing || actuallyPlaying != playing || current == null || (playing && wasEnded)
        configuredSelection = id
        configuredPlaying = playing
        if (selectedIndex < 0) {
            pendingItems = null
            player.clearMediaItems()
        } else if (explicitSelection || current == null) {
            pendingItems = null
            player.setMediaItems(items, selectedIndex, body.getLong("position").coerceAtLeast(0))
            player.prepare()
        } else {
            replace(
                player = player,
                items = items,
                selectedIndex = selectedIndex,
                deferCurrent = playing && !wasEnded,
                resumeIfPlaying = playing,
            )
        }
        player.setPlaybackSpeed(body.getDouble("speed").toFloat())
        if (selectedIndex < 0 || (explicitTransport && !playing)) player.pause()
        else if (explicitTransport) player.play()
        ChapterPlaybackService.setSleepTimer(body.optString("sleepTimer"))
        val keep = (pendingItems.orEmpty() + items + (0 until player.mediaItemCount).map(player::getMediaItemAt))
            .mapNotNull { it.mediaMetadata.extras?.getString("inkauraAudio") }.toSet()
        withContext(Dispatchers.IO) { files.prunePlaybackFiles(keep) }
        return status(player)
    }

    private suspend fun player(): MediaController {
        connection?.let { return it.await() }
        val future = MediaController.Builder(context, SessionToken(context,
            ComponentName(context, ChapterPlaybackService::class.java))).buildAsync()
        connection = future
        val controller = try { future.await() } catch (error: Exception) {
            connection = null
            throw error
        }
        controller.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) {
                    pendingItems?.let { queued ->
                        val fallbackIdx = queued.indexOfFirst { it.mediaId == controller.currentMediaItem?.mediaId }.coerceAtLeast(0)
                        replace(
                            player = controller,
                            items = queued,
                            selectedIndex = fallbackIdx,
                            deferCurrent = false,
                            resumeIfPlaying = configuredPlaying,
                        )
                    }
                }
            }
        })
        return controller
    }

    private fun replace(
        player: MediaController,
        items: List<MediaItem>,
        selectedIndex: Int,
        deferCurrent: Boolean,
        resumeIfPlaying: Boolean,
    ) {
        val current = player.currentMediaItem
        val chosen = items.indexOfFirst { it.mediaId == current?.mediaId }
        val wasEnded = player.playbackState == Player.STATE_ENDED
        fun sameItem(item: MediaItem?, candidate: MediaItem) = item?.mediaId == candidate.mediaId &&
            item.mediaMetadata.extras?.getString("inkauraAudio") == candidate.mediaMetadata.extras?.getString("inkauraAudio")
        val same = player.mediaItemCount == items.size && items.indices.all { sameItem(player.getMediaItemAt(it), items[it]) }
        if (same) {
            pendingItems = null
            return
        }
        if (chosen >= 0 && sameItem(current, items[chosen])) {
            pendingItems = null
            val at = player.currentMediaItemIndex
            player.replaceMediaItems(at + 1, player.mediaItemCount, items.subList(chosen + 1, items.size))
            player.replaceMediaItems(0, at, items.subList(0, chosen))
            if (wasEnded && resumeIfPlaying && chosen + 1 < items.size) {
                player.seekTo(chosen + 1, 0L)
                player.prepare()
                player.play()
            }
            return
        }
        if (chosen >= 0 && deferCurrent && !wasEnded && player.playWhenReady) {
            pendingItems = items
            return
        }
        pendingItems = null
        val targetIndex = chosen.takeIf { it >= 0 } ?: selectedIndex
        val resumePos = if (chosen >= 0) player.currentPosition.coerceAtLeast(0L) else 0L
        player.setMediaItems(items, targetIndex, resumePos)
        player.prepare()
        if (resumeIfPlaying) player.play()
    }

    private fun status(player: MediaController): JSONObject = JSONObject()
        .put("requestId", requestId)
        .put("id", player.currentMediaItem?.mediaId ?: JSONObject.NULL)
        .put("position", player.currentPosition)
        .put("audible", player.isPlaying)
        .put("requested", player.playWhenReady)
        .put("ended", player.playbackState == Player.STATE_ENDED)
        .put("timerEnded", ChapterPlaybackService.timerEnded())
        .put("error", player.playerError?.localizedMessage ?: JSONObject.NULL)

    fun close() {
        connection?.let(MediaController::releaseFuture)
        connection = null
    }
}
