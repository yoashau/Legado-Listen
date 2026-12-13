// SPDX-License-Identifier: GPL-3.0-only
package io.legado.app.inkaura.ui.shell

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.SaveableStateHolder
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberCombinedBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import io.legado.app.inkaura.model.BookItem
import io.legado.app.inkaura.model.NavRoute
import io.legado.app.inkaura.model.PlaybackSnapshot
import io.legado.app.inkaura.model.PrimaryTab
import io.legado.app.inkaura.state.LegadoAppState
import io.legado.app.inkaura.ui.components.BookDiscCover
import io.legado.app.inkaura.ui.glass.AmbientGlassScreen
import io.legado.app.inkaura.ui.glass.GlassModalHostOverlay
import io.legado.app.inkaura.ui.glass.GlassModalHostState
import io.legado.app.inkaura.ui.glass.LiquidGlassFloatingDock
import io.legado.app.inkaura.ui.glass.LocalGlassModalHost
import io.legado.app.inkaura.ui.glass.glassFinish
import io.legado.app.inkaura.ui.glass.liquidGlassChrome
import io.legado.app.inkaura.ui.screens.AISettingsScreen
import io.legado.app.inkaura.ui.screens.AppearanceScreen
import io.legado.app.inkaura.ui.screens.BookDetailScreen
import io.legado.app.inkaura.ui.screens.BookSearchScreen
import io.legado.app.inkaura.ui.screens.BookSearchSession
import io.legado.app.inkaura.ui.screens.BookshelfScreen
import io.legado.app.inkaura.ui.screens.CastStudioScreen
import io.legado.app.inkaura.ui.screens.DataBackupScreen
import io.legado.app.inkaura.ui.screens.DiscoverScreen
import io.legado.app.inkaura.ui.screens.EditBookScreen
import io.legado.app.inkaura.ui.screens.FloatingSubtitleSettingsScreen
import io.legado.app.inkaura.ui.screens.ListenScreen
import io.legado.app.inkaura.ui.screens.MeScreen
import io.legado.app.inkaura.ui.screens.PlayerScreen
import io.legado.app.inkaura.ui.screens.ReaderScreen
import io.legado.app.inkaura.ui.screens.SourcesScreen
import io.legado.app.inkaura.ui.screens.SynthesisTasksScreen
import io.legado.app.inkaura.ui.screens.VoiceGroupDetailScreen
import io.legado.app.inkaura.ui.screens.VoiceLibraryScreen
import io.legado.app.inkaura.ui.screens.VoicePickerScreen
import io.legado.app.inkaura.ui.theme.AmbientGalleryCanvas
import io.legado.app.inkaura.ui.theme.IridescenceMotion
import io.legado.app.inkaura.ui.theme.LegadoTheme
import io.legado.app.inkaura.ui.theme.LocalCanvasBackdrop
import io.legado.app.inkaura.ui.theme.LocalIridescence
import io.legado.app.inkaura.ui.theme.LocalLegadoColors
import io.legado.app.inkaura.ui.theme.LocalPageBackdrop
import io.legado.app.inkaura.ui.theme.LocalPageMetrics
import io.legado.app.inkaura.ui.theme.observeLight

@Composable
internal fun LegadoRoot(appState: LegadoAppState) {
    LegadoTheme(
        themeMode = appState.preferences.themeMode,
        glassClarity = appState.preferences.glassClarity,
    ) {
        val colors = LocalLegadoColors.current
        LaunchedEffect(colors.isDark) {
            appState.notifySystemDark(colors.isDark)
        }
        LegadoShell(appState = appState)
    }
}

@Composable
private fun LegadoShell(appState: LegadoAppState) {
    val colors = LocalLegadoColors.current
    val appStageBackdrop = rememberLayerBackdrop()
    val modalHost = remember { GlassModalHostState() }
    val tabState = rememberSaveableStateHolder()
    val routeState = rememberSaveableStateHolder()
    val stack = appState.backStack.toList()
    val route = stack.last()
    val searchRoute = stack.filterIsInstance<NavRoute.BookSearch>().lastOrNull()
    val search = remember(searchRoute) { searchRoute?.let(::BookSearchSession) }

    BackHandler(enabled = route != NavRoute.Main || appState.activeTab != PrimaryTab.BOOKSHELF) {
        appState.popBack()
    }

    val motion = remember {
        if (android.os.Build.VERSION.SDK_INT >= 33 && android.animation.ValueAnimator.areAnimatorsEnabled()) {
            IridescenceMotion()
        } else null
    }
    CompositionLocalProvider(LocalGlassModalHost provides modalHost, LocalIridescence provides motion) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(colors.canvasBrush)
                .observeLight(if (route is NavRoute.Reader) null else motion),
        ) {
            // Stage wrapper for Layers 0-3 (never reads appStageBackdrop inside -> strictly acyclic DAG)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .layerBackdrop(appStageBackdrop)
                    .then(if (modalHost.entries.isNotEmpty()) Modifier.clearAndSetSemantics {} else Modifier),
            ) {
                AnimatedContent(
                    targetState = stack,
                    contentKey = { it.lastIndex to it.last() },
                    transitionSpec = {
                        val from = initialState.last()
                        val to = targetState.last()
                        when {
                            (from is NavRoute.Reader && to is NavRoute.Player) ||
                                (from is NavRoute.Player && to is NavRoute.Reader) ->
                                (fadeIn(tween(250)) + scaleIn(tween(300), initialScale = 0.975f)) togetherWith
                                    (fadeOut(tween(210)) + scaleOut(tween(250), targetScale = 1.025f))
                            targetState.size < initialState.size ->
                                (fadeIn(tween(200)) + slideInHorizontally(tween(260)) { -it / 12 }) togetherWith
                                    (slideOutHorizontally(tween(260)) { it / 4 } + fadeOut(tween(190)))
                            else ->
                                (slideInHorizontally(tween(260)) { it / 4 } + fadeIn(tween(210))) togetherWith
                                    (slideOutHorizontally(tween(260)) { -it / 12 } + fadeOut(tween(170)))
                        }
                    },
                    label = "secondaryRoute",
                ) { routes ->
                    val activeRoute = routes.last()
                    if (activeRoute == NavRoute.Main) {
                        PrimaryStage(appState, tabState)
                    } else {
                        val routeKey = "${routes.lastIndex}:$activeRoute"
                        DisposableEffect(routeKey) {
                            onDispose {
                                if (appState.backStack.getOrNull(routes.lastIndex) != activeRoute) {
                                    routeState.removeState(routeKey)
                                }
                            }
                        }
                        routeState.SaveableStateProvider(routeKey) {
                            when (activeRoute) {
                                is NavRoute.Reader -> CompositionLocalProvider(
                                    LocalCanvasBackdrop provides null,
                                    LocalPageBackdrop provides null,
                                ) {
                                    ReaderScreen(appState, activeRoute.bookId)
                                }
                                is NavRoute.Player -> CompositionLocalProvider(
                                    LocalCanvasBackdrop provides null,
                                    LocalPageBackdrop provides null,
                                ) {
                                    PlayerScreen(appState, activeRoute.bookId)
                                }
                                else -> AmbientGlassScreen {
                                    when (activeRoute) {
                                        is NavRoute.BookDetail -> BookDetailScreen(appState, activeRoute.bookId)
                                        is NavRoute.BookSearch -> {
                                            val session = remember(activeRoute) { search ?: BookSearchSession(activeRoute) }
                                            BookSearchScreen(appState, session)
                                        }
                                        NavRoute.Sources -> SourcesScreen(appState)
                                        is NavRoute.CastStudio -> CastStudioScreen(appState, activeRoute.bookId)
                                        NavRoute.SynthesisTasks -> SynthesisTasksScreen(appState)
                                        is NavRoute.EditBook -> EditBookScreen(appState, activeRoute.bookId)
                                        NavRoute.AISettings -> AISettingsScreen(appState)
                                        NavRoute.VoiceLibrary -> VoiceLibraryScreen(appState)
                                        is NavRoute.VoicePicker -> VoicePickerScreen(appState, activeRoute.bookId, activeRoute.roleId)
                                        is NavRoute.VoiceGroup -> VoiceGroupDetailScreen(appState, activeRoute.groupKey, activeRoute.title)
                                        NavRoute.Appearance -> AppearanceScreen(appState)
                                        NavRoute.FloatingSubtitleSettings -> FloatingSubtitleSettingsScreen(appState)
                                        NavRoute.DataBackup -> DataBackupScreen(appState)
                                        NavRoute.Main, is NavRoute.Reader, is NavRoute.Player -> Unit
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Layer 4: In-window unified Liquid Glass modal host over radial vignette scrim
            GlassModalHostOverlay(host = modalHost, backdrop = appStageBackdrop)

            // Layer 5: Top Floating Liquid Glass Toast
            AnimatedVisibility(
                visible = appState.toastMessage != null,
                enter = fadeIn(tween(180)),
                exit = fadeOut(tween(160)),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(top = 72.dp, start = 24.dp, end = 24.dp),
            ) {
                val msg = appState.toastMessage ?: return@AnimatedVisibility
                val toastTint = if (colors.isDark) {
                    Color(0xFF101826).copy(alpha = 0.56f)
                } else {
                    Color(0xFFF4F8FF).copy(alpha = 0.52f)
                }
                Box(
                    modifier = Modifier
                        .liquidGlassChrome(
                            shape = CircleShape,
                            backdrop = appStageBackdrop,
                            tintOverride = toastTint,
                            blurOverrideDp = 18.dp,
                            refractionMultiplier = 0.85f,
                        )
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Medium,
                        color = colors.inkPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun PrimaryStage(appState: LegadoAppState, tabState: SaveableStateHolder) {
    val colors = LocalLegadoColors.current
    val playingBook = appState.playingBook
    val layout = LocalConfiguration.current
    val sideBySide = playingBook != null && layout.screenHeightDp < 500
    val collapsed = sideBySide && layout.screenWidthDp < 550
    val canvasBackdrop = rememberLayerBackdrop()
    val pageBackdrop = rememberLayerBackdrop()
    val fullPageBackdrop = rememberCombinedBackdrop(canvasBackdrop, pageBackdrop)
    Box(Modifier.fillMaxSize()) {
        // Layer 0: Ambient gallery backdrop for all container cards and header glass buttons.
        AmbientGalleryCanvas(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(canvasBackdrop),
        )

        // Layer 1: Primary scrollable content captured into pageBackdrop (transparent background so Layer 0 shines through).
        // LocalCanvasBackdrop is exposed to containers/cards; LocalPageBackdrop is cleared to prevent cycles.
        val tabBottomPadding = (if (playingBook != null && !sideBySide) 182.dp else 112.dp) +
            WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        Box(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(pageBackdrop)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal)),
            contentAlignment = Alignment.TopCenter,
        ) {
            CompositionLocalProvider(
                LocalCanvasBackdrop provides canvasBackdrop,
                LocalPageBackdrop provides null,
            ) {
                Crossfade(
                    modifier = Modifier.widthIn(max = 840.dp),
                    targetState = appState.activeTab,
                    animationSpec = tween(220),
                    label = "primaryTab",
                ) { tab ->
                    tabState.SaveableStateProvider(tab.name) {
                        when (tab) {
                            PrimaryTab.BOOKSHELF -> BookshelfScreen(appState, tabBottomPadding)
                            PrimaryTab.DISCOVER -> DiscoverScreen(appState, tabBottomPadding)
                            PrimaryTab.LISTEN -> ListenScreen(appState, tabBottomPadding)
                            PrimaryTab.ME -> MeScreen(appState, tabBottomPadding)
                        }
                    }
                }
            }
        }

        // Layer 2: Floating Mini Player + 4-Tab Liquid Glass Bottom Dock sampling combined (canvas + page) backdrop.
        CompositionLocalProvider(
            LocalPageBackdrop provides fullPageBackdrop,
            LocalCanvasBackdrop provides canvasBackdrop,
        ) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .drawBehind {
                        val fade = 36.dp.toPx()
                        drawRect(
                            brush = Brush.verticalGradient(
                                0f to Color.Transparent,
                                0.42f to colors.canvasBottom.copy(alpha = 0.94f),
                                1f to colors.canvasBottom.copy(alpha = 0.98f),
                                startY = -fade, endY = size.height,
                            ),
                            topLeft = Offset(0f, -fade),
                            size = Size(size.width, size.height + fade),
                        )
                    }
                    .navigationBarsPadding()
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                    .padding(horizontal = if (collapsed) 12.dp else 16.dp, vertical = if (sideBySide) 8.dp else 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                val miniPlayer: @Composable () -> Unit = {
                    if (playingBook != null) {
                        MiniPlayerCapsule(
                            book = playingBook,
                            playback = appState.playback,
                            onOpenPlayer = { appState.navigateTo(NavRoute.Player(playingBook.id)) },
                            onTogglePlay = { appState.togglePlayPause() },
                            compact = sideBySide || LocalPageMetrics.current.compact,
                            collapsed = collapsed,
                        )
                    }
                }
                val navigation: @Composable () -> Unit = {
                    LiquidGlassFloatingDock(
                        tabs = PrimaryTab.entries,
                        selectedTab = appState.activeTab,
                        onSelectTab = { appState.activeTab = it },
                        iconForTab = { tab, selected ->
                            when (tab) {
                                PrimaryTab.BOOKSHELF -> if (selected) Icons.Rounded.AutoStories else Icons.Outlined.AutoStories
                                PrimaryTab.DISCOVER -> if (selected) Icons.Rounded.Explore else Icons.Outlined.Explore
                                PrimaryTab.LISTEN -> if (selected) Icons.Rounded.Headphones else Icons.Outlined.Headphones
                                PrimaryTab.ME -> if (selected) Icons.Rounded.Person else Icons.Outlined.Person
                            }
                        },
                    )
                }
                if (sideBySide) {
                    Row(
                        Modifier.widthIn(max = 760.dp).fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(if (collapsed) 8.dp else 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.weight(1f)) { navigation() }
                        Box(if (collapsed) Modifier.width(106.dp) else Modifier.weight(0.86f)) { miniPlayer() }
                    }
                } else {
                    Column(Modifier.widthIn(max = 460.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        miniPlayer()
                        navigation()
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniPlayerCapsule(
    book: BookItem,
    playback: PlaybackSnapshot,
    onOpenPlayer: () -> Unit,
    onTogglePlay: () -> Unit,
    compact: Boolean,
    collapsed: Boolean,
) {
    val colors = LocalLegadoColors.current
    val preferred = playback.chapterIndex.takeIf { playback.bookId == book.id }
    val chapterTitle = remember(book, preferred) { book.playableChapter(preferred)?.title ?: book.currentChapterTitle }
    val progressRatio = if (playback.durationMs > 0) {
        (playback.positionMs.toFloat() / playback.durationMs.toFloat()).coerceIn(0f, 1f)
    } else 0f

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)
            .liquidGlassChrome(shape = CircleShape, refractionMultiplier = 0.9f)
            .clip(CircleShape)
            .semantics { if (collapsed) contentDescription = "打开播放器 · ${book.title} · $chapterTitle" }
            .clickable(onClick = onOpenPlayer),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 58.dp)
                .padding(horizontal = 9.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BookDiscCover(
                theme = book.coverTheme,
                size = 40.dp,
                coverUrl = book.coverUrl,
                sourceOrigin = book.nativeSourceKey,
            )
            if (!collapsed) {
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = book.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.inkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        val speaker = playback.activeSpeakerName?.takeIf { it.length <= 8 && !compact }
                        if (!speaker.isNullOrBlank()) {
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = speaker,
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.accent,
                                maxLines = 1,
                            )
                        }
                    }
                    Text(
                        text = chapterTitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.inkSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .glassFinish(tint = colors.accent.copy(alpha = 0.76f), raised = true)
                    .clickable(onClick = onTogglePlay),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = if (playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (playback.isPlaying) "暂停" else "播放",
                    tint = colors.onAccent,
                    modifier = Modifier.size(20.dp),
                )
            }
        }

        // Delicate mist-blue progress hairline at the bottom edge of the capsule
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(horizontal = 24.dp)
                .fillMaxWidth()
                .height(2.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progressRatio)
                    .fillMaxHeight()
                    .background(colors.accent.copy(alpha = 0.82f), CircleShape),
            )
        }
    }
}
