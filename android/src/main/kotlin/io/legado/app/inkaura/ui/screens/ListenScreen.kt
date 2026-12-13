// SPDX-License-Identifier: GPL-3.0-only
package io.legado.app.inkaura.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ListAlt
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.legado.app.inkaura.model.BookItem
import io.legado.app.inkaura.model.NavRoute
import io.legado.app.inkaura.state.LegadoAppState
import io.legado.app.inkaura.ui.components.BookDiscCover
import io.legado.app.inkaura.ui.components.BookPosterCover
import io.legado.app.inkaura.ui.components.GalleryEmpty
import io.legado.app.inkaura.ui.components.PrimaryList
import io.legado.app.inkaura.ui.components.glassRows
import io.legado.app.inkaura.ui.glass.GallerySurfaceCard
import io.legado.app.inkaura.ui.glass.GlassActionPill
import io.legado.app.inkaura.ui.glass.GlassProgress
import io.legado.app.inkaura.ui.glass.LiquidGlassOrbButton
import io.legado.app.inkaura.ui.theme.LocalLegadoColors
import io.legado.app.inkaura.ui.theme.LocalPageMetrics
import java.util.Locale
import kotlin.math.abs

@Composable
internal fun ListenScreen(
    appState: LegadoAppState,
    bottomInsetPadding: Dp,
) {
    val (audioBooks, pendingBooks) = appState.listeningLibrary
    PrimaryList("听书", bottomInsetPadding, actions = {
        LiquidGlassOrbButton(
            Icons.AutoMirrored.Rounded.ListAlt, "合成队列",
            badgeDot = appState.activeSynthesisCount > 0,
            onClick = { appState.navigateTo(NavRoute.SynthesisTasks) },
        )
        LiquidGlassOrbButton(
            Icons.Rounded.RecordVoiceOver, "音色管理",
            onClick = { appState.navigateTo(NavRoute.VoiceLibrary) },
        )
    }) {
        item { Spacer(Modifier.height(16.dp)) }
        if (audioBooks.isEmpty()) {
            item { GalleryEmpty(Icons.Rounded.Headphones, "暂无有声书") }
        }
        items(audioBooks, key = { "audio-${it.id}" }) { book ->
            val inSession = appState.playback.bookId == book.id &&
                book.chapters.any { it.index == appState.playback.chapterIndex && it.hasAudio }
            AudioBookCard(
                book = book,
                isPlayingThisBook = inSession && appState.playback.isPlaying,
                onPlay = {
                    if (inSession) {
                        if (!appState.playback.isPlaying) appState.togglePlayPause()
                        appState.navigateTo(NavRoute.Player(book.id))
                    } else appState.playBookChapter(book.id, openPlayer = true)
                },
                onOpenCast = { appState.navigateTo(NavRoute.CastStudio(book.id)) },
            )
            if (book.id != audioBooks.last().id) Spacer(Modifier.height(14.dp))
        }

        if (pendingBooks.isNotEmpty()) {
            glassRows(pendingBooks, title = "待配音", key = { "pending-${it.id}" }, indent = 58.dp) { book ->
                PendingCastRow(book) { appState.navigateTo(NavRoute.CastStudio(book.id)) }
            }
        }
    }
}

@Composable
internal fun AudioBookCard(
    book: BookItem,
    isPlayingThisBook: Boolean,
    onPlay: () -> Unit,
    onOpenCast: () -> Unit,
) {
    val colors = LocalLegadoColors.current
    val metrics = LocalPageMetrics.current
    val readyCount = remember(book.chapters) { book.chapters.count { it.hasAudio } }
    val activeTask = book.chapters.firstOrNull { it.status == "generating" }
    val totalSec = remember(book.chapters) { book.chapters.sumOf { it.playableSeconds } }
    val coverWidth = if (metrics.compact) 62.dp else 72.dp
    val progress = readyCount.toFloat() / book.totalChapters.coerceAtLeast(1)

    GallerySurfaceCard(Modifier.fillMaxWidth(), onClick = onPlay) {
        Column(Modifier.fillMaxWidth().padding(metrics.inset), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(coverWidth * 1.43f)) {
                    val discAngle = if (isPlayingThisBook) {
                        rememberInfiniteTransition(label = "disc").animateFloat(
                            initialValue = 0f, targetValue = 360f,
                            animationSpec = infiniteRepeatable(tween(12_000, easing = LinearEasing)),
                            label = "rotation",
                        )
                    } else null
                    BookDiscCover(
                        book.coverTheme, coverWidth * 1.12f,
                        modifier = Modifier.align(Alignment.CenterEnd).graphicsLayer { rotationZ = discAngle?.value ?: 0f },
                        coverUrl = book.coverUrl, sourceOrigin = book.nativeSourceKey,
                    )
                    BookPosterCover(
                        book, modifier = Modifier.width(coverWidth), cornerRadius = 11.dp,
                        compact = true, showAudioBadge = false,
                    )
                }
                Spacer(Modifier.width(metrics.inset))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            book.title, style = MaterialTheme.typography.titleMedium,
                            color = colors.inkPrimary, maxLines = 2, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (isPlayingThisBook) AcousticWaveform()
                    }
                    if (book.author.isNotBlank()) {
                        Text(
                            book.author, style = MaterialTheme.typography.bodySmall,
                            color = colors.inkSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 3.dp),
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            if (activeTask != null) "第 ${activeTask.index} 章 · ${activeTask.genPercent ?: 0}%"
                            else "$readyCount/${book.totalChapters} 章",
                            color = if (activeTask == null) colors.inkSecondary else colors.accent,
                            style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        if (totalSec > 0.0 && activeTask == null) {
                            Text(formatAudioDuration(totalSec), style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary)
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    GlassProgress(progress)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GlassActionPill("配音", onOpenCast, Modifier.weight(1f), icon = Icons.Rounded.GraphicEq)
                GlassActionPill(
                    if (isPlayingThisBook) "播放中" else "播放", onPlay,
                    Modifier.weight(1f), icon = Icons.Rounded.PlayArrow, primary = true,
                )
            }
        }
    }
}

@Composable
private fun AcousticWaveform() {
    val accent = LocalLegadoColors.current.accent
    val wave by rememberInfiniteTransition(label = "wave").animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1150, easing = LinearEasing)), label = "level",
    )
    Canvas(Modifier.size(24.dp, 18.dp)) {
        repeat(5) { i ->
            val ratio = 1f - abs((wave + i * 0.31f) % 1f - 0.5f) * 1.45f
            val x = (i + 0.5f) * size.width / 5
            val dy = size.height * ratio * 0.42f
            drawLine(accent, Offset(x, center.y - dy), Offset(x, center.y + dy), 2.5.dp.toPx(), androidx.compose.ui.graphics.StrokeCap.Round)
        }
    }
}

private fun formatAudioDuration(totalSec: Double): String {
    val sec = totalSec.toLong().coerceAtLeast(0L)
    val h = sec / 3600L
    val m = (sec % 3600L) / 60L
    val s = sec % 60L
    return if (h > 0) String.format(Locale.getDefault(), "%d:%02d:%02d", h, m, s) else String.format(Locale.getDefault(), "%02d:%02d", m, s)
}

@Composable
private fun PendingCastRow(
    book: BookItem,
    onOpenCast: () -> Unit,
) {
    val colors = LocalLegadoColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenCast)
            .padding(horizontal = LocalPageMetrics.current.inset, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BookPosterCover(
            book = book,
            modifier = Modifier.width(44.dp),
            cornerRadius = 9.dp,
            compact = true,
            showAudioBadge = false,
        )
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = book.title,
                style = MaterialTheme.typography.titleSmall,
                color = colors.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = listOf(book.author, "${book.totalChapters} 章").filter { it.isNotBlank() }.joinToString(" · "),
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodySmall,
                color = colors.inkSecondary,
            )
        }
        Icon(Icons.Rounded.ChevronRight, "配音", tint = colors.inkTertiary, modifier = Modifier.size(18.dp))
    }
}
