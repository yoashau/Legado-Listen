// SPDX-License-Identifier: GPL-3.0-only
package io.legado.app.inkaura.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.BorderColor
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import io.legado.app.inkaura.model.BookItem
import io.legado.app.inkaura.model.ChapterItem
import io.legado.app.inkaura.model.NavRoute
import io.legado.app.inkaura.model.PaperTheme
import io.legado.app.inkaura.model.ReaderSettings
import io.legado.app.inkaura.state.LegadoAppState
import io.legado.app.inkaura.ui.components.ActionMenu
import io.legado.app.inkaura.ui.components.ChapterRow
import io.legado.app.inkaura.ui.components.DialogActionRow
import io.legado.app.inkaura.ui.components.DialogTitle
import io.legado.app.inkaura.ui.components.FilterField
import io.legado.app.inkaura.ui.components.GalleryEmpty
import io.legado.app.inkaura.ui.components.ReaderFlow
import io.legado.app.inkaura.ui.components.ReaderMatch
import io.legado.app.inkaura.ui.components.ReadingAnchor
import io.legado.app.inkaura.ui.components.RowDivider
import io.legado.app.inkaura.ui.components.SectionTitle
import io.legado.app.inkaura.ui.components.StageAction
import io.legado.app.inkaura.ui.components.StageBar
import io.legado.app.inkaura.ui.components.StageHeader
import io.legado.app.inkaura.ui.components.chapterPercent
import io.legado.app.inkaura.ui.components.dialogScroll
import io.legado.app.inkaura.ui.components.findInBook
import io.legado.app.inkaura.ui.components.glassRows
import io.legado.app.inkaura.ui.components.lineAt
import io.legado.app.inkaura.ui.components.lineCount
import io.legado.app.inkaura.ui.glass.AmbientGlassScreen
import io.legado.app.inkaura.ui.glass.FullScreenTopBar
import io.legado.app.inkaura.ui.glass.GlassActionPill
import io.legado.app.inkaura.ui.glass.GlassDialog
import io.legado.app.inkaura.ui.glass.GlassIconButton
import io.legado.app.inkaura.ui.glass.GlassSegments
import io.legado.app.inkaura.ui.glass.GlassSlider
import io.legado.app.inkaura.ui.glass.GlassSwitch
import io.legado.app.inkaura.ui.glass.glassFinish
import io.legado.app.inkaura.ui.glass.verticalFadingEdge
import io.legado.app.inkaura.ui.theme.LocalLegadoColors
import io.legado.app.inkaura.ui.theme.LocalPageMetrics
import java.util.Locale
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private enum class ReaderOverlay { NONE, TOC, TYPOGRAPHY, SEARCH }

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ReaderScreen(
    appState: LegadoAppState,
    bookId: String,
) {
    val colors = LocalLegadoColors.current
    val metrics = LocalPageMetrics.current
    val scope = rememberCoroutineScope()
    val book = appState.books.firstOrNull { it.id == bookId }

    if (book == null) {
        LaunchedEffect(bookId) { if (appState.currentRoute == NavRoute.Reader(bookId)) appState.popBack() }
        return
    }

    val settings = appState.readerSettings
    val paper = if (colors.isDark) {
        PaperTheme.fromId(settings.darkPaper, PaperTheme.INK)
    } else {
        PaperTheme.fromId(settings.lightPaper, PaperTheme.IVORY)
    }
    val paperBg = Color(paper.paperHex)
    val paperText = Color(paper.textHex)

    val chapters = book.chapters
    if (chapters.isEmpty()) {
        LaunchedEffect(bookId) {
            appState.showToast("暂无章节")
            if (appState.currentRoute == NavRoute.Reader(bookId)) appState.popBack()
        }
        return
    }
    val flow = remember(chapters) { ReaderFlow(chapters) }
    val initial = remember(bookId) {
        val index = chapters.firstOrNull { it.index == book.currentChapterIndex }?.index ?: chapters.first().index
        ReadingAnchor(index, appState.readingPositions["$bookId:$index"] ?: 0)
    }
    val listState = remember(bookId) { LazyListState(flow.position(initial.chapter, initial.item)) }
    var anchor by remember(bookId) { mutableStateOf(initial) }
    val chapterIndex = anchor.chapter
    val currentChapter = chapters.getOrNull(chapters.binarySearchBy(chapterIndex) { it.index }) ?: chapters.first()
    val errors = remember(bookId) { mutableStateMapOf<Int, String>() }
    val loading = remember(bookId) { mutableSetOf<Int>() }

    fun load(chapter: ChapterItem) {
        if (chapter.lineCount > 0 || !loading.add(chapter.index)) return
        errors.remove(chapter.index)
        scope.launch {
            try {
                appState.loadChapterParagraphs(bookId, chapter.index).onFailure {
                    if (isActive) errors[chapter.index] = it.message ?: "无法加载本章正文"
                }
            } finally {
                loading.remove(chapter.index)
            }
        }
    }

    var hudVisible by remember { mutableStateOf(false) }
    var activeOverlay by remember { mutableStateOf(ReaderOverlay.NONE) }
    var autoScrolling by remember { mutableStateOf(false) }
    var autoScrollPausedByDrag by remember { mutableStateOf(false) }
    var selectedParagraph by remember { mutableStateOf<Triple<ChapterItem, Int, String>?>(null) }
    var aiExplanation by remember { mutableStateOf<String?>(null) }
    var aiExplaining by remember { mutableStateOf(false) }

    var explanationJob by remember { mutableStateOf<Job?>(null) }
    fun jump(chapter: Int, item: Int?) {
        listState.requestScrollToItem(flow.position(chapter, item ?: 0))
        activeOverlay = ReaderOverlay.NONE
        hudVisible = false
    }
    val sharedPassage = appState.sharedPassage
    LaunchedEffect(bookId, sharedPassage) {
        if (sharedPassage != null && sharedPassage.bookId == bookId) {
            autoScrolling = false
            jump(sharedPassage.chapter, sharedPassage.item)
            appState.consumeSharedPassage()
        }
    }
    fun listen(chapter: ChapterItem) {
        if (!chapter.hasAudio) {
            appState.navigateTo(NavRoute.CastStudio(bookId))
        } else if (appState.playback.bookId == bookId && appState.playback.chapterIndex == chapter.index) {
            if (!appState.playback.isPlaying) appState.togglePlayPause()
            appState.navigateTo(NavRoute.Player(bookId))
        } else {
            appState.playBookChapter(bookId, chapter.index, openPlayer = true)
        }
    }
    val readerBackdrop = rememberLayerBackdrop()

    BackHandler(enabled = activeOverlay != ReaderOverlay.NONE || autoScrolling || hudVisible) {
        when {
            activeOverlay != ReaderOverlay.NONE -> activeOverlay = ReaderOverlay.NONE
            autoScrolling -> autoScrolling = false
            hudVisible -> hudVisible = false
        }
    }

    // When a previous chapter arrives its paragraph count may grow by hundreds.
    // Keep the same visible paragraph and pixel offset even outside LazyColumn's key cache.
    val previousFlow = remember(bookId) { mutableStateOf(flow) }
    if (previousFlow.value !== flow) {
        val first = listState.layoutInfo.visibleItemsInfo.firstOrNull()
        val visible = (first?.key as? Long)?.let(ReadingAnchor::fromKey)
        val offset = listState.firstVisibleItemScrollOffset
        SideEffect {
            previousFlow.value = flow
            if (first != null && visible != null && flow.position(visible.chapter, 0) != first.index - visible.item) {
                listState.requestScrollToItem(flow.position(visible.chapter, visible.item), offset)
            }
        }
    }

    val chapterThreshold = with(LocalDensity.current) { 44.dp.roundToPx() }
    LaunchedEffect(listState, flow, chapterThreshold) {
        snapshotFlow {
            val visible = listState.layoutInfo.visibleItemsInfo
            val top = visible.firstOrNull { it.offset + it.size > 0 } ?: return@snapshotFlow null
            // A new heading just below the top inset belongs to the chapter being read.
            val heading = visible.firstOrNull {
                it.offset in 0..chapterThreshold && (it.key as? Long)?.toInt() == 0
            }
            // A short last chapter may never reach the top of the viewport.
            val lastHeading = if (!listState.canScrollForward && listState.canScrollBackward) {
                visible.lastOrNull { it.key == ReadingAnchor(chapters.last().index, 0).key }
            } else null
            val start = (lastHeading ?: heading ?: top).key as? Long ?: return@snapshotFlow null
            val end = visible.last().key as Long
            ReadingAnchor.fromKey(start) to ReadingAnchor.fromKey(end).chapter
        }.collect { range ->
            val (first, last) = range ?: return@collect
            val start = chapters.binarySearchBy(first.chapter) { it.index }
            val end = chapters.binarySearchBy(last) { it.index }
            if (start < 0 || end < start) return@collect
            anchor = first
            if (chapters[start].lineCount > 0) {
                appState.updateReadingProgress(bookId, first.chapter, first.item)
            }
            for (i in start..end + 1) {
                val chapter = chapters.getOrNull(i) ?: continue
                if (chapter.index !in errors) load(chapter)
            }
            chapters.getOrNull(start - 1)?.let { if (it.index !in errors) load(it) }
        }
    }

    val latestSpeed by rememberUpdatedState(settings.autoScrollSpeed)
    val density = LocalDensity.current

    LaunchedEffect(autoScrolling, listState, flow, activeOverlay, selectedParagraph, aiExplaining, aiExplanation) {
        if (!autoScrolling) {
            autoScrollPausedByDrag = false
            return@LaunchedEffect
        }
        if (activeOverlay != ReaderOverlay.NONE || selectedParagraph != null || aiExplaining || aiExplanation != null) return@LaunchedEffect
        var lastFrameNanos = 0L
        while (isActive && autoScrolling) {
            if (listState.isScrollInProgress) {
                autoScrollPausedByDrag = true
                lastFrameNanos = 0L
                delay(80L)
                continue
            }
            if (autoScrollPausedByDrag) {
                delay(650L)
                if (listState.isScrollInProgress) continue
                autoScrollPausedByDrag = false
                lastFrameNanos = 0L
            }
            val deltaSec = withFrameNanos { now ->
                val dt = if (lastFrameNanos == 0L) 0.016f
                else ((now - lastFrameNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                lastFrameNanos = now
                dt
            }
            val speed = latestSpeed.coerceIn(0.5f, 5.0f)
            val dpPerSec = 18f * speed.toDouble().pow(1.45).toFloat()
            val stepPx = dpPerSec * density.density * deltaSec
            try {
                val consumed = listState.scrollBy(stepPx)
                if (consumed == 0f && !listState.canScrollForward) {
                    if (chapters.last().lineCount > 0) autoScrolling = false
                    else delay(220L)
                }
            } catch (ce: CancellationException) {
                if (!isActive) throw ce
                autoScrollPausedByDrag = true
                lastFrameNanos = 0L
                delay(120L)
            }
        }
    }

    val footerStyle = MaterialTheme.typography.labelMedium
    val footerHeight = with(density) { footerStyle.lineHeight.toDp() } + 12.dp
    val speedLabel = String.format(Locale.US, "%.1f×", settings.autoScrollSpeed)
    val percent by remember(listState, anchor, currentChapter.lineCount) {
        derivedStateOf {
            val first = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == anchor.key }
            val fraction = if (first == null) 0f else -first.offset.toFloat() / first.size.coerceAtLeast(1)
            chapterPercent(currentChapter.lineCount, anchor.item, fraction, !listState.canScrollForward)
        }
    }

    val isBookmarked = appState.bookmarks.any { it.bookId == bookId && it.chapterIndex == chapterIndex }
    val highlights = remember(appState.highlights, bookId) {
        appState.highlights.filter { it.bookId == bookId }.groupBy { it.chapterIndex }
    }
    val horizontalMargin = when (settings.margin) {
        "narrow" -> 16.dp
        "wide" -> 34.dp
        else -> 24.dp
    }
    val fontFamily = when (settings.fontFamily) {
        "sans" -> FontFamily.SansSerif
        "kai" -> FontFamily.Cursive
        else -> FontFamily.Serif
    }

    val hudVisibleNow = hudVisible && activeOverlay == ReaderOverlay.NONE
    val autoHide = autoScrolling && hudVisibleNow && selectedParagraph == null && !aiExplaining && aiExplanation == null
    var lastRelease by remember { mutableStateOf<Long?>(0L) }
    if (autoHide && lastRelease != null) {
        LaunchedEffect(lastRelease, settings.autoScrollSpeed) {
            delay(3_000L)
            hudVisible = false
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(paperBg)
            .pointerInput(autoHide) {
                if (!autoHide) return@pointerInput
                // Observe without consuming taps or drags, even when the slider stays on one step.
                try {
                    awaitPointerEventScope {
                        while (true) {
                            val changes = awaitPointerEvent(PointerEventPass.Initial).changes
                            lastRelease = if (changes.any { it.pressed }) null else changes.first().uptimeMillis
                        }
                    }
                } finally {
                    lastRelease = 0L
                }
            },
    ) {
        // Pure Matte Paper Canvas (recorded into readerBackdrop only for HUD refraction)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(readerBackdrop)
                .background(paperBg)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {
                        if (activeOverlay != ReaderOverlay.NONE) activeOverlay = ReaderOverlay.NONE
                        else hudVisible = !hudVisible
                    },
                ),
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                    .widthIn(max = 720.dp).fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(top = 14.dp, bottom = footerHeight),
                contentPadding = PaddingValues(
                    start = horizontalMargin,
                    end = horizontalMargin,
                    bottom = 80.dp,
                ),
                verticalArrangement = Arrangement.spacedBy((settings.fontSize * 0.72f).dp),
            ) {
                items(
                    count = flow.size,
                    key = { flow.at(it).key },
                    contentType = { if (flow.at(it).item == 0) "heading" else "body" },
                ) { row ->
                    val location = flow.at(row)
                    val chapter = chapters[chapters.binarySearchBy(location.chapter) { it.index }]
                    if (location.item == 0) {
                        val headingAlpha by animateFloatAsState(
                            if (hudVisible && chapter.index == chapterIndex) 0f else 1f, label = "heading",
                        )
                        Column(Modifier.padding(top = 14.dp, bottom = 12.dp).graphicsLayer { alpha = headingAlpha }) {
                            Text(
                                text = chapter.title,
                                fontFamily = fontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = (settings.fontSize + 6).sp,
                                lineHeight = ((settings.fontSize + 6) * 1.4f).sp,
                                color = paperText,
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "${book.title} · ${chapter.index}/${book.totalChapters}",
                                style = MaterialTheme.typography.labelSmall,
                                color = paperText.copy(alpha = 0.52f),
                            )
                        }
                        return@items
                    }
                    val idx = location.item - 1
                    val text = chapter.lineAt(idx)
                    if (text == null) {
                        Box(Modifier.fillParentMaxHeight(0.85f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                            val error = errors[chapter.index]
                            if (error == null) {
                                CircularProgressIndicator(color = colors.accent, modifier = Modifier.size(28.dp))
                            } else {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(error, color = paperText, style = MaterialTheme.typography.bodyMedium)
                                    Spacer(Modifier.height(16.dp))
                                    GlassActionPill("重试加载", { load(chapter) })
                                }
                            }
                        }
                        return@items
                    }
                    val highlighted = highlights[chapter.index]?.any { it.paragraphIndex == idx } == true
                    val display = if (settings.indent) "　　$text" else text
                    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
                    Text(
                        text = display,
                        fontFamily = fontFamily,
                        fontSize = settings.fontSize.sp,
                        lineHeight = (settings.fontSize * settings.lineHeight).sp,
                        color = paperText,
                        onTextLayout = { layout = it },
                        modifier = Modifier
                            .fillMaxWidth()
                            .combinedClickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { hudVisible = !hudVisible },
                                onLongClick = { selectedParagraph = Triple(chapter, idx, text) },
                            )
                            .padding(vertical = 2.dp)
                            .then(if (highlighted) Modifier.drawBehind {
                                val lines = layout ?: return@drawBehind
                                for (line in 0 until lines.lineCount) {
                                    val x = if (line == 0 && settings.indent && lines.getLineEnd(0) > 2) {
                                        lines.getHorizontalPosition(2, true)
                                    } else lines.getLineLeft(line)
                                    val y = minOf(lines.getLineBottom(line) - 1.dp.toPx(), lines.getLineBaseline(line) + 3.5.dp.toPx())
                                    drawLine(
                                        colors.accent.copy(alpha = 0.38f), Offset(x, y),
                                        Offset(lines.getLineRight(line), y), 2.dp.toPx(), StrokeCap.Round,
                                    )
                                }
                            } else Modifier),
                    )
                }
            }

            Row(
                modifier = Modifier.align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                    .widthIn(max = 720.dp).fillMaxWidth().navigationBarsPadding()
                    .height(footerHeight).padding(horizontal = horizontalMargin),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                val ink = paperText.copy(alpha = 0.6f)
                Text(
                    currentChapter.title, modifier = Modifier.weight(1f), style = footerStyle,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, color = ink,
                )
                if (autoScrolling) {
                    Text(if (autoScrollPausedByDrag) "已暂停" else "自动 $speedLabel", style = footerStyle, color = ink)
                }
                percent?.let {
                    Text("$it%", style = footerStyle, color = ink, modifier = Modifier.semantics {
                        contentDescription = "本章进度 $it%"
                    })
                }
            }
        }

        // Brightness dimming veil (never affects HUD clarity)
        if (settings.brightness < 100) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = ((100 - settings.brightness) / 100f * 0.55f).coerceIn(0f, 0.5f))),
            )
        }

        // Unified Crystalline Liquid Glass Reader HUD with subtle atmospheric edge scrims
        AnimatedVisibility(
            visible = hudVisibleNow,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .height(104.dp)
                    .background(Brush.verticalGradient(0f to paperBg, 0.57f to paperBg, 1f to Color.Transparent)),
            )
        }

        AnimatedVisibility(
            visible = hudVisibleNow,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(bottom = footerHeight)
                    .height(if (autoScrolling) 172.dp else 108.dp)
                    .background(Brush.verticalGradient(0f to Color.Transparent, 0.46f to paperBg, 1f to paperBg)),
            )
        }

        AnimatedVisibility(
            visible = hudVisibleNow,
            enter = slideInVertically { -it } + fadeIn(),
            exit = slideOutVertically { -it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                .statusBarsPadding().padding(horizontal = metrics.gutter, vertical = 10.dp),
        ) {
            StageHeader(
                backdrop = readerBackdrop, title = currentChapter.title,
                subtitle = book.title, icon = Icons.AutoMirrored.Rounded.ArrowBack,
                label = "退出阅读", onBack = { appState.popBack() },
            ) {
                GlassIconButton(
                    if (isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                    if (isBookmarked) "取消书签" else "添加书签", grouped = true, tint = if (isBookmarked) colors.accent else colors.inkPrimary,
                    onClick = {
                        val item = anchor.item
                        appState.toggleBookmark(
                            bookId, chapterIndex, currentChapter.title, item,
                            currentChapter.lineAt((item - 1).coerceAtLeast(0)) ?: book.title,
                        )
                    },
                )
                GlassIconButton(Icons.Rounded.Headphones, "从本章听书", { listen(currentChapter) }, grouped = true)
            }
        }

        // Bottom Floating Liquid Glass Reader Controls
        AnimatedVisibility(
            visible = hudVisibleNow,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                .padding(horizontal = metrics.gutter).padding(bottom = footerHeight + 8.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (autoScrolling) {
                    StageBar(readerBackdrop) {
                        Text(
                            speedLabel, style = MaterialTheme.typography.labelMedium,
                            color = colors.inkPrimary, modifier = Modifier.padding(horizontal = 12.dp),
                        )
                        GlassSlider(
                            value = settings.autoScrollSpeed, valueRange = 0.5f..5.0f, steps = 8,
                            onValueChange = { next -> appState.updateReaderSettings { it.copy(autoScrollSpeed = next) } },
                            label = "滚动速度", modifier = Modifier.weight(1f).padding(end = 12.dp),
                        )
                    }
                }
                StageBar(readerBackdrop) {
                    StageAction(
                        icon = Icons.Rounded.ChevronLeft,
                        label = "上章",
                        enabled = chapterIndex > 1,
                        onClick = { jump(chapterIndex - 1, 0) },
                    )
                    StageAction(
                        icon = Icons.AutoMirrored.Rounded.List,
                        label = "目录",
                        onClick = { activeOverlay = ReaderOverlay.TOC },
                    )
                    StageAction(
                        icon = Icons.Rounded.TextFields,
                        label = "排版",
                        onClick = { activeOverlay = ReaderOverlay.TYPOGRAPHY },
                    )
                    StageAction(
                        icon = Icons.Rounded.Search,
                        label = "搜索",
                        onClick = { activeOverlay = ReaderOverlay.SEARCH },
                    )
                    StageAction(
                        icon = if (autoScrolling) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        label = if (autoScrolling) "停止" else "自动",
                        active = autoScrolling,
                        onClick = { autoScrolling = !autoScrolling },
                    )
                    StageAction(
                        icon = Icons.Rounded.ChevronRight,
                        label = "下章",
                        enabled = chapterIndex < book.totalChapters,
                        onClick = { jump(chapterIndex + 1, 0) },
                    )
                }
            }
        }

        // Full-Screen Directory / Bookmarks / Highlights Overlay
        if (activeOverlay == ReaderOverlay.TOC) {
            ReaderDirectoryOverlay(
                appState = appState,
                book = book,
                currentChapterIndex = chapterIndex,
                onSelectChapter = ::jump,
                onClose = { activeOverlay = ReaderOverlay.NONE },
            )
        }

        // Full-Screen In-Book Search Overlay
        if (activeOverlay == ReaderOverlay.SEARCH) {
            ReaderSearchOverlay(
                book = book,
                onJumpToChapter = ::jump,
                onClose = { activeOverlay = ReaderOverlay.NONE },
            )
        }
    }

    if (activeOverlay == ReaderOverlay.TYPOGRAPHY) {
        TypographyDialog(appState, paper, settings, onDismiss = { activeOverlay = ReaderOverlay.NONE })
    }

    selectedParagraph?.let { (selected, pIndex, pText) ->
        ActionMenu("段落", { selectedParagraph = null }, pText) {
            DialogActionRow(
                icon = Icons.Rounded.BorderColor,
                title = if (highlights[selected.index]?.any { it.paragraphIndex == pIndex } == true) "取消划线" else "划线收藏",
                onClick = {
                    selectedParagraph = null
                    appState.toggleHighlight(
                        bookId = bookId,
                        chapterIndex = selected.index,
                        chapterTitle = selected.title,
                        paragraphIndex = pIndex,
                        text = pText,
                    )
                },
            )
            RowDivider(32.dp)
            DialogActionRow(
                icon = Icons.Rounded.AutoAwesome,
                title = "AI 释义",
                onClick = {
                    selectedParagraph = null
                    aiExplaining = true
                    aiExplanation = null
                    explanationJob = scope.launch {
                        appState.explainParagraphWithAI(
                            bookTitle = book.title,
                            chapterTitle = selected.title,
                            paragraph = pText,
                        ).onSuccess { if (isActive) aiExplanation = it }
                            .onFailure { if (isActive) aiExplanation = it.message ?: "释义失败" }
                        if (isActive) aiExplaining = false
                    }
                },
            )
            RowDivider(32.dp)
            DialogActionRow(
                icon = Icons.Rounded.Headphones,
                title = if (selected.hasAudio) "本章听书" else "配音设置",
                onClick = {
                    selectedParagraph = null
                    listen(selected)
                },
            )
        }
    }

    if (aiExplaining || aiExplanation != null) {
        val close = {
            explanationJob?.cancel()
            aiExplaining = false
            aiExplanation = null
        }
        GlassDialog(onDismiss = close) {
            DialogTitle("AI 释义")
            if (aiExplaining) {
                Box(Modifier.fillMaxWidth().padding(20.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp, color = colors.accent)
                }
            } else {
                Text(
                    aiExplanation.orEmpty(), style = MaterialTheme.typography.bodyMedium, color = colors.inkPrimary,
                    modifier = Modifier.weight(1f, fill = false).dialogScroll(),
                )
            }
            GlassActionPill(
                if (aiExplaining) "取消" else "关闭", close, Modifier.fillMaxWidth().padding(top = 14.dp),
            )
        }
    }
}

@Composable
private fun TypographyDialog(
    appState: LegadoAppState,
    paper: PaperTheme,
    settings: ReaderSettings,
    onDismiss: () -> Unit,
) {
    val colors = LocalLegadoColors.current
    val families = listOf("serif", "sans", "kai")
    val margins = listOf("narrow", "standard", "wide")
    val papers = PaperTheme.entries.filter { it.isDark == colors.isDark }
    var fontSize by remember(settings.fontSize) { mutableFloatStateOf(settings.fontSize.toFloat()) }
    var brightness by remember(settings.brightness) { mutableFloatStateOf(settings.brightness.toFloat()) }
    GlassDialog(onDismiss = onDismiss) {
        DialogTitle("阅读排版")
        Column(
            Modifier.weight(1f, fill = false).dialogScroll().padding(vertical = 2.dp),
            verticalArrangement = Arrangement.spacedBy(if (LocalPageMetrics.current.compact) 10.dp else 14.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                papers.forEach { theme ->
                    val active = paper == theme
                    val shape = RoundedCornerShape(16.dp)
                    Box(
                        modifier = Modifier.weight(1f).heightIn(min = 46.dp)
                            .glassFinish(shape, Color(theme.paperHex).copy(alpha = 0.95f))
                            .then(if (active) Modifier.border(1.5.dp, colors.accent, shape) else Modifier)
                            .semantics { selected = active }
                            .clickable {
                                appState.updateReaderSettings {
                                    if (theme.isDark) it.copy(darkPaper = theme.id) else it.copy(lightPaper = theme.id)
                                }
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(theme.label, style = MaterialTheme.typography.labelMedium, color = Color(theme.textHex))
                    }
                }
            }
            Column {
                SectionTitle("字号")
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GlassIconButton(
                        Icons.Rounded.Remove, "减小字号", enabled = settings.fontSize > 14,
                        onClick = { appState.updateReaderSettings { it.copy(fontSize = (it.fontSize - 1).coerceAtLeast(14)) } },
                    )
                    GlassSlider(
                        fontSize, { fontSize = it }, "字号", Modifier.weight(1f), 14f..26f, steps = 11,
                        onValueChangeFinished = { appState.updateReaderSettings { it.copy(fontSize = fontSize.roundToInt()) } },
                    )
                    Text(fontSize.roundToInt().toString(), style = MaterialTheme.typography.labelMedium, color = colors.inkSecondary)
                    GlassIconButton(
                        Icons.Rounded.Add, "增大字号", enabled = settings.fontSize < 26,
                        onClick = { appState.updateReaderSettings { it.copy(fontSize = (it.fontSize + 1).coerceAtMost(26)) } },
                    )
                }
            }
            PresetSetting("字体", listOf("宋体", "黑体", "楷韵"), families.indexOf(settings.fontFamily)) { i ->
                appState.updateReaderSettings { it.copy(fontFamily = families[i]) }
            }
            PresetSetting("边距", listOf("窄距", "标准", "宽距"), margins.indexOf(settings.margin)) { i ->
                appState.updateReaderSettings { it.copy(margin = margins[i]) }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("首行缩进", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = colors.inkPrimary)
                GlassSwitch(
                    settings.indent,
                    onCheckedChange = { v -> appState.updateReaderSettings { it.copy(indent = v) } },
                    modifier = Modifier.semantics { contentDescription = "首行缩进" },
                )
            }
            Column {
                SectionTitle("亮度")
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    GlassSlider(
                        brightness, { brightness = it }, "亮度", Modifier.weight(1f), valueRange = 35f..100f,
                        onValueChangeFinished = { appState.updateReaderSettings { it.copy(brightness = brightness.roundToInt()) } },
                    )
                    Text(
                        "${brightness.roundToInt()}%", style = MaterialTheme.typography.labelMedium,
                        color = colors.inkSecondary, modifier = Modifier.width(42.dp),
                    )
                }
            }
        }
        GlassActionPill(
            "恢复默认", { appState.resetReaderTypography() }, Modifier.fillMaxWidth().padding(top = 12.dp),
        )
    }
}

@Composable
private fun ReaderDirectoryOverlay(
    appState: LegadoAppState,
    book: BookItem,
    currentChapterIndex: Int,
    onSelectChapter: (Int, Int?) -> Unit,
    onClose: () -> Unit,
) {
    val metrics = LocalPageMetrics.current
    var tab by remember { mutableIntStateOf(0) }
    val bookmarks = appState.bookmarks.filter { it.bookId == book.id }
    val highlights = appState.highlights.filter { it.bookId == book.id }
    val directory = rememberLazyListState(
        initialFirstVisibleItemIndex = (book.chapters.indexOfFirst { it.index == currentChapterIndex } - 3).coerceAtLeast(0),
    )
    val marks = rememberLazyListState()
    val lines = rememberLazyListState()
    AmbientGlassScreen {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            FullScreenTopBar(book.title, onClose, subtitle = "共 ${book.totalChapters} 章")
            GlassSegments(
                listOf("目录", "书签", "划线"), tab, { tab = it },
                Modifier.padding(horizontal = metrics.gutter, vertical = 8.dp),
            )
            LazyColumn(
                modifier = Modifier.fillMaxSize().verticalFadingEdge(14.dp, 22.dp),
                contentPadding = metrics.listPadding,
                state = when (tab) { 0 -> directory; 1 -> marks; else -> lines },
            ) {
                when (tab) {
                    0 -> glassRows(book.chapters, key = { "chapter:${it.index}" }) { ch ->
                        ChapterRow(ch, ch.index == currentChapterIndex, { onSelectChapter(ch.index, null) })
                    }
                    1 -> {
                        if (bookmarks.isEmpty()) item { GalleryEmpty(Icons.Rounded.BookmarkBorder, "暂无书签") }
                        glassRows(bookmarks, key = { "mark:${it.id}" }) { bm ->
                            ExcerptRow(
                                bm.chapterTitle, bm.excerpt,
                                onClick = { onSelectChapter(bm.chapterIndex, bm.paragraphIndex) },
                                onRemove = { appState.removeBookmark(bm.id) },
                            )
                        }
                    }
                    else -> {
                        if (highlights.isEmpty()) item { GalleryEmpty(Icons.Rounded.BorderColor, "暂无划线") }
                        glassRows(highlights, key = { "line:${it.id}" }) { hl ->
                            ExcerptRow(
                                hl.chapterTitle, hl.text,
                                onClick = { onSelectChapter(hl.chapterIndex, hl.paragraphIndex + 1) },
                                onRemove = { appState.removeHighlight(hl.id) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExcerptRow(title: String, text: String?, onClick: () -> Unit, onRemove: (() -> Unit)? = null) {
    val colors = LocalLegadoColors.current
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick)
            .padding(horizontal = LocalPageMetrics.current.inset, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, color = colors.accent, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (!text.isNullOrBlank()) {
                Text(text, style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary, maxLines = 3, overflow = TextOverflow.Ellipsis)
            }
        }
        if (onRemove != null) GlassIconButton(Icons.Rounded.DeleteOutline, "删除", onRemove, tint = colors.inkSecondary)
    }
}

@Composable
private fun ReaderSearchOverlay(
    book: BookItem,
    onJumpToChapter: (Int, Int?) -> Unit,
    onClose: () -> Unit,
) {
    val metrics = LocalPageMetrics.current
    var query by remember { mutableStateOf("") }
    val term = query.trim()
    var matches by remember { mutableStateOf<List<ReaderMatch>>(emptyList()) }
    var searching by remember { mutableStateOf(false) }
    LaunchedEffect(term, book.chapters) {
        matches = emptyList()
        searching = term.isNotBlank()
        if (searching) {
            delay(120L)
            matches = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                findInBook(book.chapters, term)
            }
            searching = false
        }
    }
    AmbientGlassScreen {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
            FullScreenTopBar("书内搜索", onClose, subtitle = book.title)
            FilterField(
                query, { query = it }, "章节或正文",
                modifier = Modifier.padding(horizontal = metrics.gutter, vertical = 10.dp),
                autoFocus = true,
            )
            key(term) {
                LazyColumn(Modifier.fillMaxSize().verticalFadingEdge(14.dp, 22.dp), contentPadding = metrics.listPadding) {
                    if (!searching && matches.isEmpty() && term.isNotEmpty()) {
                        item { GalleryEmpty(Icons.Rounded.Search, "未找到匹配内容") }
                    }
                    glassRows(matches, key = { it.chapter }) { match ->
                        ExcerptRow(match.title, match.snippet, { onJumpToChapter(match.chapter, match.item) })
                    }
                }
            }
        }
    }
}
