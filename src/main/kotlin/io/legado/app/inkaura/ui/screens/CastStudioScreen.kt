// SPDX-License-Identifier: GPL-3.0-only
package io.legado.app.inkaura.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ListAlt
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import io.legado.app.inkaura.model.CastCharacter
import io.legado.app.inkaura.model.ChapterRange
import io.legado.app.inkaura.model.NavRoute
import io.legado.app.inkaura.state.LegadoAppState
import io.legado.app.inkaura.state.castForChapters
import io.legado.app.inkaura.ui.components.ChapterPicker
import io.legado.app.inkaura.ui.components.ChapterRangeControl
import io.legado.app.inkaura.ui.components.ConfirmDialog
import io.legado.app.inkaura.ui.components.FilterField
import io.legado.app.inkaura.ui.components.GalleryEmpty
import io.legado.app.inkaura.ui.components.RangeEnd
import io.legado.app.inkaura.ui.components.SectionTitle
import io.legado.app.inkaura.ui.components.audioBands
import io.legado.app.inkaura.ui.components.clampTo
import io.legado.app.inkaura.ui.components.glassRows
import io.legado.app.inkaura.ui.components.move
import io.legado.app.inkaura.ui.glass.FullScreenTopBar
import io.legado.app.inkaura.ui.glass.GallerySurfaceCard
import io.legado.app.inkaura.ui.glass.GlassActionPill
import io.legado.app.inkaura.ui.glass.GlassIconButton
import io.legado.app.inkaura.ui.glass.GlassLayer
import io.legado.app.inkaura.ui.glass.GlassProgress
import io.legado.app.inkaura.ui.glass.GlassToolGroup
import io.legado.app.inkaura.ui.glass.LiquidGlassOrbButton
import io.legado.app.inkaura.ui.glass.liquidGlassChrome
import io.legado.app.inkaura.ui.glass.verticalFadingEdge
import io.legado.app.inkaura.ui.theme.LocalCanvasBackdrop
import io.legado.app.inkaura.ui.theme.LocalLegadoColors
import io.legado.app.inkaura.ui.theme.LocalPageMetrics

@Composable
internal fun CastStudioScreen(appState: LegadoAppState, bookId: String) {
    val colors = LocalLegadoColors.current
    val metrics = LocalPageMetrics.current
    val book = appState.books.firstOrNull { it.id == bookId }
    if (book == null) {
        LaunchedEffect(bookId) { if (appState.currentRoute == NavRoute.CastStudio(bookId)) appState.popBack() }
        return
    }
    val total = book.totalChapters.coerceAtLeast(1)
    val analysis = appState.castAnalyses[bookId]
    val initial = analysis?.range ?: book.lastCastRange
        ?: ChapterRange(book.currentChapterIndex, book.currentChapterIndex + 2)
    var start by rememberSaveable(bookId) { mutableIntStateOf(initial.start) }
    var end by rememberSaveable(bookId) { mutableIntStateOf(initial.end) }
    val range = (analysis?.range ?: ChapterRange(start, end)).clampTo(total)
    fun select(next: ChapterRange) {
        start = next.start
        end = next.end
    }
    var confirmRestart by remember(bookId) { mutableStateOf(false) }
    var pickingBound by remember(bookId) { mutableStateOf<RangeEnd?>(null) }
    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    val scroll = rememberLazyListState()
    DisposableEffect(Unit) { onDispose { appState.stopAudition() } }
    val chapters = remember(book.chapters, range) { book.chapters.filter { it.index in range.start..range.end } }
    val selectedCast = remember(book.cast, chapters, book.mergedSpeakers) {
        castForChapters(book.cast, chapters, book.mergedSpeakers)
    }
    val count = selectedCast.count { it.roleType != "narrator" }
    if (searching) {
        val roles = remember(selectedCast, query) { filterCast(selectedCast, query) }
        val close = { searching = false; query = "" }
        BackHandler(onBack = close)
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
            FullScreenTopBar("搜索角色", close, subtitle = book.title)
            FilterField(
                query, { query = it }, "角色、别名或音色",
                Modifier.padding(horizontal = metrics.gutter, vertical = 10.dp), autoFocus = true,
            )
            key(query) {
                LazyColumn(Modifier.fillMaxSize().verticalFadingEdge(14.dp, 22.dp), contentPadding = metrics.listPadding) {
                    if (roles.isEmpty()) item { GalleryEmpty(Icons.Rounded.Search, "未找到角色") }
                    roleRows(roles, book.id, appState)
                }
            }
        }
        return
    }
    val bands = remember(book.chapters) { audioBands(book.chapters) }
    val analyzed = chapters.count { it.castIdentified }
    val complete = chapters.isNotEmpty() && analyzed == chapters.size
    val analysisLabel = when {
        complete -> "重新识别"
        analyzed > 0 || chapters.any { it.castOffset > 0 } -> "继续识别"
        else -> "识别角色"
    }
    val playable = chapters.firstOrNull { it.hasAudio }
    val ready = chapters.count { it.hasAudio }
    val allReady = chapters.isNotEmpty() && chapters.all { it.status == "ready" && it.hasAudio }
    val tasks = remember(appState.books) {
        appState.synthesisTasks.filter { it.bookId == bookId && (it.status == "queued" || it.status == "generating") }
    }
    val active = tasks.firstOrNull { it.status == "generating" }
    val layer = rememberLayerBackdrop()
    val canvas = LocalCanvasBackdrop.current
    val background = if (canvas != null) rememberCombinedBackdrop(canvas, layer) else layer
    val play: () -> Unit = {
        val target = playable ?: book.chapters.firstOrNull { it.hasAudio }
        if (target != null) {
            if (appState.playback.bookId == book.id && appState.playback.chapterIndex == target.index) {
                if (!appState.playback.isPlaying) appState.togglePlayPause()
                appState.navigateTo(NavRoute.Player(book.id))
            } else appState.playBookChapter(book.id, target.index, openPlayer = true)
        }
    }
    fun withKey(action: () -> Unit) {
        if (appState.aiSettings.configured) action()
        else appState.showToast("请先在「模型设置」中添加密钥")
    }
    Box(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
        Column(Modifier.fillMaxSize().layerBackdrop(layer)) {
            FullScreenTopBar(
                title = "配音设置", subtitle = book.title, onBack = { appState.popBack() },
                trailing = {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (selectedCast.size > 8) {
                            LiquidGlassOrbButton(Icons.Rounded.Search, "搜索角色", { searching = true })
                        }
                        LiquidGlassOrbButton(
                            Icons.AutoMirrored.Rounded.ListAlt, "合成队列",
                            badgeDot = appState.activeSynthesisCount > 0,
                            onClick = { appState.navigateTo(NavRoute.SynthesisTasks) },
                        )
                    }
                },
            )
            LazyColumn(
                Modifier.fillMaxSize().verticalFadingEdge(14.dp, 104.dp), state = scroll,
                contentPadding = PaddingValues(start = metrics.gutter, end = metrics.gutter, top = 12.dp, bottom = 116.dp),
            ) {
                item("range") {
                    GallerySurfaceCard(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(metrics.inset), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            SectionTitle("章节范围")
                            if (total > 1 && book.chapters.isNotEmpty()) {
                                ChapterRangeControl(
                                    selection = range, total = total, current = book.currentChapterIndex,
                                    bands = bands, enabled = analysis == null, onPick = { pickingBound = it },
                                    onChange = ::select,
                                )
                            }
                            if (ready > 0 || analysis != null || total == 1) {
                                val status = when {
                                    analysis != null -> "已识别 $analyzed/${chapters.size} 章"
                                    ready > 0 -> "已配音 $ready/${chapters.size} 章"
                                    else -> "共 ${chapters.size} 章"
                                }
                                if (analysis != null) GlassProgress(analyzed.toFloat() / chapters.size.coerceAtLeast(1))
                                Text(status, style = MaterialTheme.typography.bodySmall, color = colors.inkSecondary)
                            }
                        }
                    }
                }
                if (tasks.isNotEmpty()) {
                    item("queue") {
                        GallerySurfaceCard(Modifier.fillMaxWidth().padding(top = 14.dp)) {
                            Column(Modifier.padding(horizontal = metrics.inset, vertical = 10.dp)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        when {
                                            book.generationPaused -> "合成已暂停"
                                            active != null -> "第 ${active.chapterIndex} 章 · ${active.percent}%"
                                            else -> "合成排队中"
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                        color = colors.inkPrimary, modifier = Modifier.weight(1f),
                                    )
                                    GlassActionPill(
                                        if (book.generationPaused) "继续" else "暂停",
                                        icon = if (book.generationPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                        onClick = { appState.toggleBookSynthesisPaused(book.id) },
                                    )
                                }
                                if (active != null) GlassProgress(active.percent / 100f, Modifier.padding(vertical = 8.dp))
                            }
                        }
                    }
                }
                if (selectedCast.isNotEmpty()) {
                    roleRows(selectedCast, book.id, appState, title = if (count > 0) "角色配音 · $count" else "角色配音")
                }
                if (count == 0 && analysis == null) {
                    val message = when {
                        complete || allReady -> "所选章节仅有旁白"
                        analyzed > 0 -> "继续识别其余章节"
                        else -> "所选章节尚未识别角色"
                    }
                    item("empty") { GalleryEmpty(Icons.Rounded.RecordVoiceOver, message, Modifier.padding(top = 16.dp)) }
                }
            }
        }
        GlassLayer(
            modifier = Modifier.align(Alignment.BottomCenter).padding(horizontal = metrics.gutter, vertical = 14.dp)
                .widthIn(max = 436.dp).fillMaxWidth(),
            surface = { liquidGlassChrome(CircleShape, backdrop = background) },
        ) {
            Row(
                modifier = Modifier.padding(9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val short = metrics.compact || androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.15f
                if (analysis == null) {
                    GlassActionPill(
                        label = analysisLabel,
                        icon = if (short || (!allReady && bands.isNotEmpty())) null else Icons.Rounded.AutoAwesome,
                        modifier = Modifier.weight(1f), enabled = chapters.isNotEmpty(),
                        onClick = {
                            withKey {
                                if (complete) confirmRestart = true
                                else appState.analyzeBookCast(book.id, range.start, range.end)
                            }
                        },
                    )
                } else {
                    GlassActionPill(
                        label = if (analysis.pausing) "暂停中" else "暂停识别",
                        icon = if (short) null else Icons.Rounded.Pause,
                        enabled = !analysis.pausing, modifier = Modifier.weight(1f),
                        onClick = { appState.pauseCastAnalysis(book.id) },
                    )
                }
                if (allReady) {
                    GlassActionPill(
                        "开始听书", play, Modifier.weight(1f), primary = true,
                        icon = if (short) null else Icons.Rounded.Headphones,
                    )
                } else {
                    if (bands.isNotEmpty()) GlassIconButton(Icons.Rounded.Headphones, "听书", play)
                    GlassActionPill(
                        "开始合成", modifier = Modifier.weight(1f), primary = true,
                        icon = if (short || bands.isNotEmpty()) null else Icons.Rounded.GraphicEq,
                        enabled = chapters.isNotEmpty() && analysis == null,
                        onClick = { withKey { appState.startChapterSynthesis(book.id, range.start, range.end) } },
                    )
                }
            }
        }
    }

    if (confirmRestart) {
        ConfirmDialog(
            "重新识别", "重新识别 ${chapters.size} 章可能产生额外费用。", "重新识别",
            onDismiss = { confirmRestart = false }, destructive = false,
        ) {
            confirmRestart = false
            appState.analyzeBookCast(book.id, range.start, range.end, restart = true)
        }
    }
    pickingBound?.let { bound ->
        val first = bound == RangeEnd.START
        ChapterPicker(
            title = if (first) "起始章节" else "结束章节",
            chapters = book.chapters, current = if (first) range.start else range.end,
            range = range.start..range.end, onDismiss = { pickingBound = null },
        ) {
            select(range.move(bound, it.index))
            pickingBound = null
        }
    }
}

internal fun filterCast(roles: List<CastCharacter>, text: String): List<CastCharacter> {
    val query = text.trim().ifEmpty { return roles }
    return roles.filter { role ->
        role.name.contains(query, true) || role.aliases?.contains(query, true) == true ||
            role.roleLabel.contains(query, true) || role.voiceName.contains(query, true)
    }
}

private fun LazyListScope.roleRows(
    roles: List<CastCharacter>, bookId: String, appState: LegadoAppState, title: String? = null,
) {
    glassRows(roles, title = title, key = { "role:${it.id}" }) { role ->
        RoleRow(
            role,
            isAuditioning = appState.auditioningVoiceId == role.voiceId,
            onAudition = { appState.auditionVoice(appState.resolveVoiceForRole(role), "我是${role.name}。") },
            onLock = { appState.toggleCharacterLock(bookId, role.id) },
            onSwap = { appState.navigateTo(NavRoute.VoicePicker(bookId, role.id)) },
        )
    }
}

@Composable
internal fun RoleRow(
    role: CastCharacter,
    isAuditioning: Boolean,
    onAudition: () -> Unit,
    onLock: () -> Unit,
    onSwap: () -> Unit,
) {
    val colors = LocalLegadoColors.current
    Row(
        Modifier.fillMaxWidth()
            .padding(start = LocalPageMetrics.current.inset, end = 10.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            val showDetail = !LocalPageMetrics.current.compact && role.roleLabel.isNotBlank() &&
                role.roleLabel != role.name && role.roleLabel != "小说人物"
            val detail = MaterialTheme.typography.bodySmall.toSpanStyle().copy(color = colors.inkSecondary)
            val name = remember(role.name, role.roleLabel, showDetail, detail) {
                buildAnnotatedString {
                    append(role.name)
                    if (showDetail) withStyle(detail) { append("  "); append(role.roleLabel) }
                }
            }
            Text(
                name, style = MaterialTheme.typography.titleSmall, color = colors.inkPrimary,
                fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Text(role.voiceName, style = MaterialTheme.typography.bodySmall, color = colors.accent, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        GlassToolGroup {
            GlassIconButton(
                Icons.AutoMirrored.Rounded.VolumeUp, "试听", onAudition,
                grouped = true, busy = isAuditioning,
            )
            GlassIconButton(
                if (role.locked) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                if (role.locked) "解锁" else "锁定", onLock, selected = role.locked,
                grouped = true, tint = colors.inkSecondary,
            )
            GlassIconButton(Icons.Rounded.SwapHoriz, "换声", onSwap, grouped = true)
        }
    }
}

@Composable
internal fun VoicePickerScreen(appState: LegadoAppState, bookId: String, roleId: String) {
    val role = appState.books.find { it.id == bookId }?.cast?.find { it.id == roleId }
    if (role == null) {
        LaunchedEffect(bookId, roleId) {
            if (appState.currentRoute == NavRoute.VoicePicker(bookId, roleId)) appState.popBack()
        }
        return
    }
    val metrics = LocalPageMetrics.current
    val voices = remember(appState.aiSettings.speechModel, appState.voiceLibrary, appState.voiceCatalog) {
        appState.allAvailableVoices()
    }
    var query by rememberSaveable { mutableStateOf("") }
    val filtered = remember(voices, query) { filterVoiceAlternatives(voices, query) }
    DisposableEffect(Unit) { onDispose { appState.stopAudition() } }
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().imePadding()) {
        FullScreenTopBar("选择音色", { appState.popBack() }, subtitle = role.name)
        FilterField(query, { query = it }, "音色、性别、作品或风格", Modifier.padding(horizontal = metrics.gutter, vertical = 10.dp))
        if (filtered.isEmpty()) {
            GalleryEmpty(
                Icons.Rounded.RecordVoiceOver, if (query.isBlank()) "暂无可用音色" else "未找到音色",
                Modifier.padding(metrics.listPadding),
            )
        } else {
            VoiceList(filtered, query) { voice ->
                val chosen = voice.id == role.voiceId && (role.voiceProvider == null || voice.provider == role.voiceProvider)
                VoiceRowContent(
                    voice, showWorkPrefix = true,
                    isAuditioning = appState.auditioningVoiceId == voice.id,
                    onAudition = { appState.auditionVoice(voice) },
                    selected = chosen, onSelect = {
                        if (!chosen) appState.swapCharacterVoice(bookId, roleId, voice)
                        appState.popBack()
                    },
                )
            }
        }
    }
}
