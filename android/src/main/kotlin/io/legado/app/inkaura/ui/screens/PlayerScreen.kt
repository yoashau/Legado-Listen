// SPDX-License-Identifier: GPL-3.0-only
package io.legado.app.inkaura.ui.screens

import android.os.SystemClock
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import io.legado.app.inkaura.model.DialogueCue
import io.legado.app.inkaura.model.NavRoute
import io.legado.app.inkaura.state.LegadoAppState
import io.legado.app.inkaura.ui.components.ChapterPicker
import io.legado.app.inkaura.ui.components.ChoiceDialog
import io.legado.app.inkaura.ui.components.ConfirmDialog
import io.legado.app.inkaura.ui.components.DialogTitle
import io.legado.app.inkaura.ui.components.RowDivider
import io.legado.app.inkaura.ui.components.StageAction
import io.legado.app.inkaura.ui.components.StageBar
import io.legado.app.inkaura.ui.components.StageHeader
import io.legado.app.inkaura.ui.glass.GlassActionPill
import io.legado.app.inkaura.ui.glass.GlassDialog
import io.legado.app.inkaura.ui.glass.GlassIconButton
import io.legado.app.inkaura.ui.glass.GlassSlider
import io.legado.app.inkaura.ui.glass.LiquidGlassOrbButton
import io.legado.app.inkaura.ui.glass.liquidGlassChrome
import io.legado.app.inkaura.ui.glass.liquidGlassContainer
import io.legado.app.inkaura.ui.glass.liquidGlassInset
import io.legado.app.inkaura.ui.glass.verticalFadingEdge
import io.legado.app.inkaura.ui.theme.AmbientGalleryCanvas
import io.legado.app.inkaura.ui.theme.LocalCanvasBackdrop
import io.legado.app.inkaura.ui.theme.LocalLegadoColors
import io.legado.app.inkaura.ui.theme.LocalPageMetrics
import java.util.Locale
import kotlin.math.roundToInt

private enum class PlayerPicker { NONE, QUEUE, CAST, SPEED, TIMER }

private data class PlayerStoryLine(
    val index: Int,
    val text: String,
    val speakerName: String?,
    val startSec: Double,
    val endSec: Double,
)

@Composable
internal fun PlayerScreen(
    appState: LegadoAppState,
    bookId: String,
) {
    val colors = LocalLegadoColors.current
    val metrics = LocalPageMetrics.current
    val smallHeight = LocalConfiguration.current.screenHeightDp < 550
    val book = appState.books.firstOrNull { it.id == bookId }
    val playback = appState.playback
    val preferred = playback.chapterIndex.takeIf { playback.bookId == bookId }
    val currentChapter = remember(book, preferred) { book?.playableChapter(preferred) }
    if (book == null || currentChapter == null) {
        LaunchedEffect(bookId) {
            if (appState.currentRoute == NavRoute.Player(bookId)) appState.popBack()
        }
        return
    }
    val playableChapters = remember(book.chapters) { book.chapters.filter { it.hasAudio } }
    val durationMs = if (preferred == currentChapter.index && playback.durationMs > 1000L) playback.durationMs
    else (currentChapter.playableSeconds * 1000.0).toLong().coerceAtLeast(1000L)
    LaunchedEffect(book.id, currentChapter.index) {
        if (preferred != currentChapter.index) {
            appState.preparePlayer(book.id, currentChapter.index)
        }
    }
    val stageBackdrop = rememberLayerBackdrop()
    var activePicker by remember { mutableStateOf(PlayerPicker.NONE) }
    var showOverlayDialog by remember { mutableStateOf(false) }

    var loadingText by remember(book.id, currentChapter.index) { mutableStateOf(false) }
    LaunchedEffect(book.id, currentChapter.index, currentChapter.cues, currentChapter.paragraphs) {
        val ch = currentChapter
        val hasSegments = ch.partialAudio?.segments?.isNotEmpty() == true
        if (ch.cues.isNullOrEmpty() && !hasSegments && ch.paragraphs.isNullOrEmpty()) {
            loadingText = true
            appState.loadChapterParagraphs(book.id, ch.index)
            loadingText = false
        }
    }

    val storyLines = remember(currentChapter, book.cast, durationMs) {
        val ch = currentChapter
        val cues = ch.cues?.filter { it.text.isNotBlank() }.takeIf { !it.isNullOrEmpty() }
            ?: ch.partialAudio?.segments
                ?.filter { it.text.isNotBlank() }
                ?.map {
                    DialogueCue(
                        startSec = it.startSec,
                        endSec = it.endSec,
                        characterId = it.characterId,
                        voiceName = it.voiceName,
                        text = it.text,
                    )
                }
                .orEmpty()
        if (cues.isNotEmpty()) {
            val roles = book.cast.associateBy { it.id }
            cues.mapIndexed { idx, cue ->
                val role = roles[cue.characterId]
                val rawName = role?.name ?: cue.voiceName
                val displaySpeaker = rawName?.takeIf {
                    it.isNotBlank() && it != "旁白" && role?.roleType != "narrator"
                }
                PlayerStoryLine(
                    index = idx,
                    text = cue.text.trim(),
                    speakerName = displaySpeaker,
                    startSec = cue.startSec.coerceAtLeast(0.0),
                    endSec = cue.endSec.coerceAtLeast(cue.startSec + 0.1),
                )
            }
        } else {
            val paragraphs = ch.paragraphs?.map { it.trim() }?.filter { it.isNotEmpty() }.orEmpty()
            if (paragraphs.isEmpty()) {
                emptyList()
            } else {
                val totalDurationSec = (durationMs / 1000.0).coerceAtLeast(1.0)
                val totalChars = paragraphs.sumOf { it.length.coerceAtLeast(1) }.toDouble()
                var cursor = 0.0
                paragraphs.mapIndexed { idx, para ->
                    val weight = para.length.coerceAtLeast(1) / totalChars
                    val start = cursor
                    val end = if (idx == paragraphs.lastIndex) totalDurationSec else cursor + totalDurationSec * weight
                    cursor = end
                    PlayerStoryLine(
                        index = idx,
                        text = para,
                        speakerName = null,
                        startSec = start,
                        endSec = end,
                    )
                }
            }
        }
    }

    var displayPosMs by remember(book.id, currentChapter.index) { mutableLongStateOf(playback.positionMs) }
    LaunchedEffect(playback.isAudible, playback.positionMs, playback.speed, durationMs, currentChapter.index) {
        displayPosMs = playback.positionMs.coerceIn(0L, durationMs)
        if (playback.isAudible) {
            var lastTick = SystemClock.uptimeMillis()
            while (true) {
                kotlinx.coroutines.delay(32L)
                val now = SystemClock.uptimeMillis()
                val delta = ((now - lastTick) * playback.speed).toLong()
                lastTick = now
                displayPosMs = (displayPosMs + delta).coerceIn(0L, durationMs)
            }
        }
    }

    var scrubbing by remember(book.id, currentChapter.index) { mutableStateOf<Long?>(null) }
    // Let the clock update the seek bar independently of text layout and the glass controls.
    val position = remember(book.id, currentChapter.index) { derivedStateOf { scrubbing ?: displayPosMs } }
    val seeking by remember(position) { derivedStateOf { scrubbing != null } }
    val activeLineIndex by remember(storyLines, position) {
        derivedStateOf {
            val seconds = position.value / 1000.0
            val direct = storyLines.indexOfFirst { seconds >= it.startSec && seconds < it.endSec }
            if (direct >= 0) direct else storyLines.indexOfLast { seconds >= it.startSec }.coerceAtLeast(0)
        }
    }
    val spokenChars by remember(storyLines, position, activeLineIndex) {
        derivedStateOf {
            val line = storyLines.getOrNull(activeLineIndex) ?: return@derivedStateOf 0
            val span = (line.endSec - line.startSec).coerceAtLeast(0.05)
            val progress = ((position.value / 1000.0 - line.startSec) / span).coerceIn(0.0, 1.0)
            val offset = (line.text.length * progress).toInt()
            if (line.text.getOrNull(offset)?.isLowSurrogate() == true) (offset - 1).coerceAtLeast(0) else offset
        }
    }

    val listState = rememberLazyListState()
    var stageHeightPx by remember { mutableIntStateOf(0) }
    val leadingSpace = if (smallHeight) 12.dp else 32.dp
    val centerBiasPx = (stageHeightPx * 0.29f - with(LocalDensity.current) { leadingSpace.toPx() }).roundToInt().coerceAtLeast(0)
    var isFollowing by remember { mutableStateOf(true) }
    var userDragging by remember { mutableStateOf(false) }
    var activeTextLayout by remember(activeLineIndex, currentChapter.index) { mutableStateOf<TextLayoutResult?>(null) }
    var activeTextTopPx by remember(activeLineIndex, currentChapter.index) { mutableIntStateOf(0) }

    val activeVisualLine by remember(storyLines, position, activeLineIndex) {
        derivedStateOf {
            val layout = activeTextLayout ?: return@derivedStateOf -1
            if (layout.lineCount == 0) return@derivedStateOf -1
            layout.getLineForOffset(spokenChars.coerceAtMost(layout.layoutInput.text.length))
        }
    }

    LaunchedEffect(listState.interactionSource) {
        listState.interactionSource.interactions.collect { interaction ->
            when (interaction) {
                is DragInteraction.Start -> {
                    userDragging = true
                    isFollowing = false
                }
                is DragInteraction.Stop, is DragInteraction.Cancel -> {
                    userDragging = false
                }
            }
        }
    }

    LaunchedEffect(isFollowing, userDragging) {
        if (!isFollowing && !userDragging) {
            kotlinx.coroutines.delay(3500L)
            isFollowing = true
        }
    }

    LaunchedEffect(activeLineIndex, activeVisualLine, activeTextTopPx, currentChapter.index, centerBiasPx, isFollowing, seeking) {
        if (seeking) return@LaunchedEffect
        if (isFollowing && storyLines.isNotEmpty() && stageHeightPx > 0) {
            val targetIdx = activeLineIndex.coerceIn(0, storyLines.lastIndex)
            val layout = activeTextLayout
            val scrollOffset = if (layout != null && activeVisualLine in 0 until layout.lineCount) {
                (activeTextTopPx + layout.getLineTop(activeVisualLine) - centerBiasPx).roundToInt()
            } else {
                val isTargetVisible = listState.layoutInfo.visibleItemsInfo.any { it.index == targetIdx }
                if (isTargetVisible) return@LaunchedEffect
                -centerBiasPx
            }
            listState.animateScrollToItem(
                index = targetIdx,
                scrollOffset = scrollOffset,
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvasBrush),
    ) {
        AmbientGalleryCanvas(
            modifier = Modifier.fillMaxSize().layerBackdrop(stageBackdrop),
            strength = 0.44f,
        )
        CompositionLocalProvider(LocalCanvasBackdrop provides stageBackdrop) {
            PlayerLayout(
                modifier = Modifier.align(Alignment.TopCenter)
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                    .widthIn(max = if (smallHeight) 960.dp else 640.dp)
                    .fillMaxSize().statusBarsPadding().navigationBarsPadding()
                    .padding(horizontal = metrics.gutter, vertical = if (smallHeight) 5.dp else 10.dp),
                story = {
                    StageHeader(
                        backdrop = stageBackdrop, title = currentChapter.title.ifBlank { "第 ${currentChapter.index} 章" },
                        subtitle = book.title, icon = Icons.Rounded.KeyboardArrowDown,
                        label = "收起播放器", onBack = { appState.popBack() },
                    ) {
                        GlassIconButton(Icons.Rounded.GraphicEq, "配音设置", { appState.navigateTo(NavRoute.CastStudio(book.id)) }, grouped = true)
                        GlassIconButton(Icons.Rounded.AutoStories, "阅读本章", { appState.openReader(book.id, currentChapter.index) }, grouped = true)
                    }
                    Spacer(Modifier.height(if (smallHeight) 2.dp else 8.dp))

                    // Audio-Synced Flowing Story Stage
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .onSizeChanged { stageHeightPx = it.height },
                    ) {
                        if (storyLines.isEmpty()) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (loadingText) {
                                    CircularProgressIndicator(color = colors.accent, modifier = Modifier.size(28.dp))
                                } else {
                                    Text(
                                        text = playback.activeCueText ?: "暂无章节正文",
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = colors.inkSecondary,
                                    )
                                }
                            }
                        } else {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalFadingEdge(if (smallHeight) 12.dp else 32.dp, if (smallHeight) 16.dp else 40.dp),
                                contentPadding = PaddingValues(top = leadingSpace, bottom = if (smallHeight) 50.dp else 140.dp),
                                verticalArrangement = Arrangement.spacedBy(16.dp),
                            ) {
                                itemsIndexed(storyLines, key = { _, line -> "${currentChapter.index}:${line.index}" }) { idx, line ->
                                    val isActive = idx == activeLineIndex
                                    val isNext = idx == activeLineIndex + 1
                                    val targetAlpha = when {
                                        isActive -> 1f
                                        isNext -> 0.72f
                                        idx < activeLineIndex -> 0.52f
                                        else -> 0.49f
                                    }
                                    val lineAlpha by animateFloatAsState(
                                        targetValue = targetAlpha,
                                        animationSpec = tween(durationMillis = 320),
                                        label = "storyLineAlpha",
                                    )
                                    if (isActive) {
                                        val cardShape = RoundedCornerShape(22.dp)
                                        Column(
                                            modifier = Modifier.fillMaxWidth()
                                                .liquidGlassContainer(shape = cardShape, backdrop = stageBackdrop)
                                                .clip(cardShape)
                                                .drawBehind {
                                                    drawRoundRect(
                                                        brush = Brush.verticalGradient(listOf(colors.accent.copy(alpha = 0.70f), colors.accent)),
                                                        topLeft = Offset(10.dp.toPx(), 14.dp.toPx()),
                                                        size = Size(3.dp.toPx(), (size.height - 28.dp.toPx()).coerceAtLeast(16.dp.toPx())),
                                                        cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                                                    )
                                                }
                                                .clickable {
                                                    isFollowing = true
                                                    appState.seekTo((line.startSec * 1000.0).toLong())
                                                }
                                                .padding(start = 22.dp, end = 16.dp, top = 14.dp, bottom = 14.dp),
                                        ) {
                                            if (!line.speakerName.isNullOrBlank()) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(6.dp)
                                                            .clip(CircleShape)
                                                            .background(colors.accent),
                                                    )
                                                    Text(
                                                        text = line.speakerName,
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = colors.accent,
                                                        fontWeight = FontWeight.SemiBold,
                                                    )
                                                }
                                                Spacer(Modifier.height(6.dp))
                                            }
                                            val spoken = if (playback.isAudible) spokenChars else line.text.length
                                            val sweepText = remember(line.text, colors, spoken) {
                                                buildAnnotatedString {
                                                    append(line.text)
                                                    if (spoken < line.text.length) {
                                                        addStyle(
                                                            SpanStyle(color = colors.inkPrimary.copy(alpha = if (colors.isDark) 0.68f else 0.62f)),
                                                            spoken, line.text.length,
                                                        )
                                                    }
                                                }
                                            }
                                            Text(
                                                text = sweepText,
                                                color = colors.inkPrimary,
                                                fontSize = 19.sp,
                                                lineHeight = 31.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                modifier = Modifier.onPlaced { coords ->
                                                    activeTextTopPx = coords.positionInParent().y.roundToInt()
                                                },
                                                onTextLayout = { activeTextLayout = it },
                                            )
                                        }
                                    } else {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(14.dp))
                                                .clickable {
                                                    isFollowing = true
                                                    appState.seekTo((line.startSec * 1000.0).toLong())
                                                }
                                                .graphicsLayer { alpha = lineAlpha }
                                                .padding(horizontal = 16.dp, vertical = 4.dp),
                                        ) {
                                            if (!line.speakerName.isNullOrBlank()) {
                                                Text(
                                                    text = line.speakerName,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = colors.inkSecondary,
                                                )
                                                Spacer(Modifier.height(2.dp))
                                            }
                                            Text(
                                                text = line.text,
                                                fontSize = 16.sp,
                                                lineHeight = 26.sp,
                                                color = colors.inkPrimary,
                                            )
                                        }
                                    }
                                }
                            }

                            androidx.compose.animation.AnimatedVisibility(
                                visible = !isFollowing,
                                enter = fadeIn(tween(180)),
                                exit = fadeOut(tween(160)),
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(bottom = 10.dp),
                            ) {
                                GlassActionPill(
                                    label = "回到当前",
                                    icon = Icons.Rounded.MyLocation,
                                    primary = true,
                                    onClick = { isFollowing = true },
                                )
                            }
                        }
                    }
                },
                controls = {
                    PlayerTimeline(
                        position, durationMs,
                        onSeek = { scrubbing = it },
                        onFinished = {
                            scrubbing?.let { target ->
                                displayPosMs = target
                                appState.seekTo(target)
                                isFollowing = true
                            }
                            scrubbing = null
                        },
                    )

                    Spacer(Modifier.height(if (smallHeight) 2.dp else 10.dp))

                    val chapterPosition = remember(playableChapters, currentChapter.index) {
                        playableChapters.indexOfFirst { it.index == currentChapter.index }
                    }
                    Row(
                        modifier = Modifier.widthIn(max = 440.dp).fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceEvenly,
                    ) {
                        LiquidGlassOrbButton(
                            icon = Icons.Rounded.SkipPrevious,
                            contentDescription = "上一章", enabled = chapterPosition > 0,
                            onClick = { appState.skipChapter(-1) },
                            size = 44.dp,
                            backdrop = stageBackdrop,
                        )
                        LiquidGlassOrbButton(
                            icon = Icons.Rounded.Replay10,
                            contentDescription = "后退 10 秒",
                            onClick = { appState.skipBy(-10_000L) },
                            size = 44.dp,
                            backdrop = stageBackdrop,
                        )
                        Box(
                            modifier = Modifier
                                .size(if (smallHeight) 50.dp else 64.dp)
                                .liquidGlassChrome(
                                    shape = CircleShape,
                                    backdrop = stageBackdrop,
                                    chromaticAberration = playback.isPlaying,
                                    tintOverride = colors.accent.copy(alpha = 0.76f),
                                )
                                .clip(CircleShape)
                                .clickable { appState.togglePlayPause() },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (playback.isPlaying) "暂停" else "播放",
                                tint = colors.onAccent,
                                modifier = Modifier.size(30.dp),
                            )
                        }
                        LiquidGlassOrbButton(
                            icon = Icons.Rounded.Forward10,
                            contentDescription = "前进 10 秒",
                            onClick = { appState.skipBy(10_000L) },
                            size = 44.dp,
                            backdrop = stageBackdrop,
                        )
                        LiquidGlassOrbButton(
                            icon = Icons.Rounded.SkipNext,
                            contentDescription = "下一章", enabled = chapterPosition < playableChapters.lastIndex,
                            onClick = { appState.skipChapter(1) },
                            size = 44.dp,
                            backdrop = stageBackdrop,
                        )
                    }

                    Spacer(Modifier.height(if (smallHeight) 6.dp else 14.dp))
                    StageBar(stageBackdrop) {
                        StageAction(Icons.AutoMirrored.Rounded.List, "目录") { activePicker = PlayerPicker.QUEUE }
                        StageAction(Icons.Rounded.RecordVoiceOver, "声线") { activePicker = PlayerPicker.CAST }
                        StageAction(Icons.Rounded.Speed, "${playback.speed}×", active = playback.speed != 1f) { activePicker = PlayerPicker.SPEED }
                        val timerLabel = when (playback.sleepTimer) {
                            "播完本章" -> "本章"
                            "15 分钟" -> "15′"
                            "30 分钟" -> "30′"
                            else -> "定时"
                        }
                        StageAction(Icons.Rounded.Bedtime, timerLabel, active = playback.sleepTimer != "关闭") {
                            activePicker = PlayerPicker.TIMER
                        }
                        StageAction(
                            icon = Icons.Rounded.Subtitles,
                            label = "字幕",
                            active = appState.preferences.floatingSubtitles,
                        ) {
                            if (appState.preferences.floatingSubtitles) {
                                appState.setFloatingSubtitlesEnabled(false)
                            } else if (appState.canDrawFloatingSubtitles()) {
                                appState.setFloatingSubtitlesEnabled(true)
                            } else {
                                showOverlayDialog = true
                            }
                        }
                    }

                    if (!smallHeight) Spacer(Modifier.height(4.dp))
                },
            )
        }
    }

    val dismiss = { activePicker = PlayerPicker.NONE }
    when (activePicker) {
        PlayerPicker.QUEUE -> ChapterPicker(
            title = "播放目录", chapters = playableChapters, current = playback.chapterIndex,
            onDismiss = dismiss, showAudio = false,
            duration = { formatMillis((it.playableSeconds * 1000).toLong()) },
        ) {
            appState.playBookChapter(book.id, it.index, openPlayer = false)
            dismiss()
        }
        PlayerPicker.CAST -> GlassDialog(onDismiss = dismiss) {
            DialogTitle("角色声线")
            if (book.cast.isEmpty()) {
                Text(
                    "暂无角色", style = MaterialTheme.typography.bodyMedium, color = colors.inkSecondary,
                    modifier = Modifier.align(Alignment.CenterHorizontally).padding(18.dp),
                )
            } else {
                val shape = RoundedCornerShape(18.dp)
                LazyColumn(
                    modifier = Modifier.weight(1f, fill = false).heightIn(max = 340.dp)
                        .liquidGlassInset(shape).clip(shape).verticalFadingEdge(10.dp, 12.dp),
                ) {
                    itemsIndexed(book.cast, key = { _, it -> it.id }) { idx, role ->
                        if (idx > 0) RowDivider()
                        RoleRow(
                            role = role, isAuditioning = appState.auditioningVoiceId == role.voiceId,
                            onAudition = { appState.auditionVoice(appState.resolveVoiceForRole(role), "我是${role.name}。") },
                            onLock = { appState.toggleCharacterLock(book.id, role.id) },
                            onSwap = {
                                dismiss()
                                appState.navigateTo(NavRoute.VoicePicker(book.id, role.id))
                            },
                        )
                    }
                }
            }
            GlassActionPill(
                "配音设置", { dismiss(); appState.navigateTo(NavRoute.CastStudio(book.id)) },
                Modifier.fillMaxWidth().padding(top = 14.dp), primary = true, icon = Icons.Rounded.GraphicEq,
            )
        }
        PlayerPicker.SPEED -> {
            val options = listOf(0.8f, 1.0f, 1.25f, 1.5f, 2.0f)
            ChoiceDialog(
                "播放速度", options.map { "${it}×" }, options.indexOfFirst { kotlin.math.abs(it - playback.speed) < 0.01f }, dismiss,
            ) {
                appState.setPlaybackSpeed(options[it])
                dismiss()
            }
        }
        PlayerPicker.TIMER -> {
            val options = listOf("关闭", "播完本章", "15 分钟", "30 分钟")
            ChoiceDialog("定时关闭", options, options.indexOf(playback.sleepTimer), dismiss) {
                appState.setSleepTimer(options[it])
                dismiss()
            }
        }
        PlayerPicker.NONE -> Unit
    }

    if (showOverlayDialog) {
        FloatingSubtitlePermissionDialog(
            onDismiss = { showOverlayDialog = false },
            onConfirm = {
                showOverlayDialog = false
                appState.requestFloatingSubtitlePermission()
            },
        )
    }
}

@Composable
private fun PlayerLayout(
    modifier: Modifier,
    story: @Composable ColumnScope.() -> Unit,
    controls: @Composable ColumnScope.() -> Unit,
) {
    BoxWithConstraints(modifier) {
        if (maxHeight < 480.dp && maxWidth >= 508.dp) {
            val controlsWidth = (maxWidth * 0.46f).coerceIn(248.dp, 392.dp)
            Row(
                Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f).fillMaxHeight(), content = story)
                Column(
                    Modifier.width(controlsWidth).verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    content = controls,
                )
            }
        } else {
            Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                story()
                Spacer(Modifier.height(8.dp))
                controls()
            }
        }
    }
}

@Composable
private fun PlayerTimeline(
    position: State<Long>,
    durationMs: Long,
    onSeek: (Long) -> Unit,
    onFinished: () -> Unit,
) {
    val colors = LocalLegadoColors.current
    val shown = position.value
    GlassSlider(
        value = (shown.toFloat() / durationMs).coerceIn(0f, 1f),
        onValueChange = { ratio -> onSeek((ratio * durationMs).toLong()) },
        label = "播放进度",
        onValueChangeFinished = onFinished,
    )
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        val elapsed = remember(shown / 1000) { formatMillis(shown) }
        val total = remember(durationMs) { formatMillis(durationMs) }
        Text(elapsed, style = MaterialTheme.typography.labelMedium, color = colors.inkSecondary)
        Text(total, style = MaterialTheme.typography.labelMedium, color = colors.inkSecondary)
    }
}

@Composable
internal fun FloatingSubtitlePermissionDialog(
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    ConfirmDialog(
        "开启悬浮字幕", "后台显示字幕需要悬浮窗权限。", "前往授权", onDismiss,
        destructive = false, onConfirm = onConfirm,
    )
}

private fun formatMillis(ms: Long): String {
    val sec = (ms / 1000L).coerceAtLeast(0L)
    val m = sec / 60L
    val s = sec % 60L
    return String.format(Locale.getDefault(), "%02d:%02d", m, s)
}
