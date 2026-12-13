// SPDX-License-Identifier: GPL-3.0-only
package io.legado.app.inkaura

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.text.Layout
import android.text.SpannableString
import android.text.Spanned
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import android.text.style.ForegroundColorSpan
import android.util.TypedValue
import android.view.Display
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowManager
import android.view.animation.AccelerateDecelerateInterpolator
import android.view.animation.DecelerateInterpolator
import android.widget.LinearLayout
import io.legado.app.inkaura.model.AppPreferences
import kotlin.math.abs
import kotlin.math.roundToInt

/** Lightweight immutable line cue displayed inside the system-wide floating subtitle capsule. */
internal data class SubtitleCue(
    val startSec: Double,
    val endSec: Double,
    val speakerName: String?,
    val text: String,
)

/** Cue playlist for one playable chapter keyed by "<bookId>:<chapterIndex>". */
internal data class SubtitleTrack(
    val mediaId: String,
    val bookTitle: String,
    val chapterTitle: String,
    val cues: List<SubtitleCue>,
)

/** Visual & interaction customization synced from FloatingSubtitleSettingsScreen. */
internal data class SubtitleStyleConfig(
    val fontSizeSp: Float,
    val maxLines: Int,
    val bgOpacity: Float,
    val showSpeaker: Boolean,
    val locked: Boolean,
) {
    constructor(preferences: AppPreferences = AppPreferences()) : this(
        fontSizeSp = preferences.floatingSubtitleFontSp,
        maxLines = preferences.floatingSubtitleLines,
        bgOpacity = preferences.floatingSubtitleOpacity,
        showSpeaker = preferences.floatingSubtitleShowSpeaker,
        locked = preferences.floatingSubtitleLocked,
    )
}

/** Live bridge exposed by [ChapterPlaybackService] so controls keep working when UI stops. */
internal interface ServicePlayerBridge {
    fun mediaId(): String?
    fun positionMs(): Long
    fun durationMs(): Long
    fun isPlaying(): Boolean
    fun playWhenReady(): Boolean
    fun togglePlayPause()
    fun skipByMs(deltaMs: Long)
}

/**
 * Manages the system-wide Liquid Glass floating subtitle window (`TYPE_APPLICATION_OVERLAY`).
 * Features continuous vertical teleprompter scrolling for long paragraphs, position-locking
 * that keeps playback controls usable, and an animated detached 5-action bottom dock.
 */
internal object DesktopSubtitleManager {
    private const val PREFS_NAME = "inkaura_desktop_subtitle"
    private const val KEY_POS_Y = "pos_y"
    private const val DEFAULT_POS_Y_DP = 112f
    private const val CONTROLS_AUTO_HIDE_MS = 4500L
    private const val TICK_INTERVAL_MS = 60L

    private val mainHandler = Handler(Looper.getMainLooper())

    private var appContext: Context? = null
    private var enabled = false
    private var appInForeground = true
    private var dismissedForBackground = false
    private var controlsVisible = false
    private var styleConfig = SubtitleStyleConfig()
    private var savedPosY = -1
    private var prefsLoaded = false

    private var tracks: Map<String, SubtitleTrack> = emptyMap()
    private var serviceBridge: ServicePlayerBridge? = null
    private var fallbackTogglePlayPause: (() -> Unit)? = null
    private var fallbackSkipByMs: ((Long) -> Unit)? = null
    private var onLockChangedCallback: ((Boolean) -> Unit)? = null

    private var fallbackMediaId: String? = null
    private var fallbackPosMs = 0L
    private var fallbackDurationMs = 0L
    private var fallbackIsPlaying = false
    private var fallbackSpeed = 1.0f
    private var fallbackWallMs = 0L

    private var overlayView: FloatingSubtitleContainer? = null
    private var windowParams: WindowManager.LayoutParams? = null
    private var lastCueKey: String? = null

    private val autoHideControlsRunnable = Runnable {
        if (controlsVisible) {
            controlsVisible = false
            overlayView?.setControlsVisible(false, animated = true)
        }
    }

    private val tickerRunnable = object : Runnable {
        override fun run() {
            if (overlayView == null) return
            renderCurrentFrame()
            mainHandler.postDelayed(this, TICK_INTERVAL_MS)
        }
    }

    fun canDrawOverlays(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(context)

    fun setFallbackTransport(
        onTogglePlayPause: () -> Unit,
        onSkipByMs: (Long) -> Unit,
    ) {
        fallbackTogglePlayPause = onTogglePlayPause
        fallbackSkipByMs = onSkipByMs
    }

    fun setOnLockChanged(callback: (Boolean) -> Unit) {
        onLockChangedCallback = callback
    }

    fun updateStyle(context: Context, config: SubtitleStyleConfig) {
        runOnMain(context) { _ ->
            styleConfig = config.copy(
                fontSizeSp = config.fontSizeSp.coerceIn(14f, 26f),
                maxLines = config.maxLines.coerceIn(1, 3),
                bgOpacity = config.bgOpacity.coerceIn(0.45f, 0.95f),
            )
            overlayView?.applyStyle(styleConfig)
            renderCurrentFrame()
        }
    }

    fun resetPosition(context: Context) {
        runOnMain(context) { ctx ->
            val info = resolveDisplayInfo(ctx)
            val defaultY = dpToPx(info.context, DEFAULT_POS_Y_DP)
            savedPosY = defaultY
            prefsLoaded = true
            ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putInt(KEY_POS_Y, defaultY)
                .apply()
            val curParams = windowParams
            val view = overlayView
            if (curParams != null && view != null) {
                curParams.y = defaultY
                val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
                runCatching { wm?.updateViewLayout(view, curParams) }
            }
        }
    }

    fun setEnabled(context: Context, enable: Boolean) {
        runOnMain(context) { ctx ->
            loadPrefsIfNeeded(ctx)
            enabled = enable
            if (!enable) {
                dismissedForBackground = false
                controlsVisible = false
                hideOverlay(ctx)
            } else {
                syncVisibility(ctx)
            }
        }
    }

    fun setAppForeground(context: Context, foreground: Boolean) {
        runOnMain(context) { ctx ->
            loadPrefsIfNeeded(ctx)
            appInForeground = foreground
            if (foreground) {
                dismissedForBackground = false
                controlsVisible = false
                hideOverlay(ctx)
            } else {
                syncVisibility(ctx)
            }
        }
    }

    fun attachServiceBridge(context: Context, bridge: ServicePlayerBridge?) {
        runOnMain(context) { ctx ->
            serviceBridge = bridge
            syncVisibility(ctx)
        }
    }

    fun onServicePlaybackChanged(context: Context) {
        runOnMain(context) { ctx ->
            syncVisibility(ctx)
        }
    }

    fun hideOnServiceDestroy(context: Context) {
        runOnMain(context) { ctx ->
            serviceBridge = null
            if (!fallbackIsPlaying) {
                hideOverlay(ctx)
            }
        }
    }

    fun updateTracks(context: Context, newTracks: Map<String, SubtitleTrack>) {
        runOnMain(context) { _ ->
            tracks = newTracks
            renderCurrentFrame()
            appContext?.let(::syncVisibility)
        }
    }

    fun updatePlaybackSnapshot(
        context: Context,
        mediaId: String?,
        positionMs: Long,
        durationMs: Long,
        isPlaying: Boolean,
        speed: Float,
    ) {
        runOnMain(context) { ctx ->
            fallbackMediaId = mediaId
            fallbackPosMs = positionMs.coerceAtLeast(0L)
            fallbackDurationMs = durationMs.coerceAtLeast(0L)
            fallbackIsPlaying = isPlaying
            fallbackSpeed = speed.coerceIn(0.5f, 3.0f)
            fallbackWallMs = SystemClock.uptimeMillis()
            syncVisibility(ctx)
        }
    }

    private fun runOnMain(context: Context, block: (Context) -> Unit) {
        val ctx = context.applicationContext.also { appContext = it }
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block(ctx)
        } else {
            mainHandler.post { block(ctx) }
        }
    }

    private data class DisplayInfo(
        val context: Context,
        val widthPx: Int,
        val heightPx: Int,
    )

    private fun resolveDisplayInfo(ctx: Context): DisplayInfo {
        val dm = ctx.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
        val display = dm?.getDisplay(Display.DEFAULT_DISPLAY)
        val displayCtx = if (display != null) ctx.createDisplayContext(display) else ctx
        val overlayCtx = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            runCatching {
                displayCtx.createWindowContext(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, null)
            }.getOrDefault(displayCtx)
        } else {
            displayCtx
        }
        val wm = (overlayCtx.getSystemService(Context.WINDOW_SERVICE) as? WindowManager)
            ?: (displayCtx.getSystemService(Context.WINDOW_SERVICE) as? WindowManager)
            ?: (ctx.getSystemService(Context.WINDOW_SERVICE) as? WindowManager)
        val winBounds = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && wm != null) {
            wm.currentWindowMetrics.bounds
        } else {
            null
        }
        val liveMetrics = android.util.DisplayMetrics()
        @Suppress("DEPRECATION")
        display?.getMetrics(liveMetrics)
        val displayMetrics = displayCtx.resources.displayMetrics
        val overlayMetrics = overlayCtx.resources.displayMetrics
        val sysMetrics = android.content.res.Resources.getSystem().displayMetrics
        val w = listOfNotNull(
            winBounds?.width()?.takeIf { it > 0 },
            liveMetrics.widthPixels.takeIf { it > 0 },
            displayMetrics.widthPixels.takeIf { it > 0 },
            overlayMetrics.widthPixels.takeIf { it > 0 },
            sysMetrics.widthPixels.takeIf { it > 0 },
        ).minOrNull() ?: 1080
        val h = listOfNotNull(
            winBounds?.height()?.takeIf { it > 0 },
            liveMetrics.heightPixels.takeIf { it > 0 },
            displayMetrics.heightPixels.takeIf { it > 0 },
            overlayMetrics.heightPixels.takeIf { it > 0 },
            sysMetrics.heightPixels.takeIf { it > 0 },
        ).minOrNull() ?: 1920
        return DisplayInfo(overlayCtx, w, h)
    }

    private fun loadPrefsIfNeeded(ctx: Context) {
        if (prefsLoaded) return
        prefsLoaded = true
        val info = resolveDisplayInfo(ctx)
        val prefs = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        savedPosY = prefs.getInt(KEY_POS_Y, dpToPx(info.context, DEFAULT_POS_Y_DP))
    }

    private fun resolveMediaId(): String? = serviceBridge?.mediaId() ?: fallbackMediaId

    private fun resolveIsPlaying(): Boolean {
        val bridge = serviceBridge
        if (bridge != null && bridge.mediaId() != null) {
            return bridge.isPlaying() || bridge.playWhenReady()
        }
        return fallbackIsPlaying
    }

    private fun resolvePositionMs(): Long {
        val bridge = serviceBridge
        if (bridge != null && bridge.mediaId() != null) {
            return bridge.positionMs().coerceAtLeast(0L)
        }
        if (!fallbackIsPlaying) return fallbackPosMs
        val elapsed = (SystemClock.uptimeMillis() - fallbackWallMs).coerceAtLeast(0L)
        val extrapolated = fallbackPosMs + (elapsed * fallbackSpeed).toLong()
        return if (fallbackDurationMs > 0L) extrapolated.coerceIn(0L, fallbackDurationMs) else extrapolated
    }

    private fun syncVisibility(ctx: Context) {
        loadPrefsIfNeeded(ctx)
        val mediaId = resolveMediaId()
        val playing = resolveIsPlaying()
        val hasOverlay = overlayView != null
        val shouldShow = enabled &&
            !appInForeground &&
            !dismissedForBackground &&
            canDrawOverlays(ctx) &&
            mediaId != null &&
            (playing || hasOverlay)

        if (shouldShow) {
            showOverlay(ctx)
            renderCurrentFrame()
        } else {
            controlsVisible = false
            hideOverlay(ctx)
        }
    }

    private fun showOverlay(ctx: Context) {
        if (overlayView != null) return
        val info = resolveDisplayInfo(ctx)
        val wm = (info.context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager)
            ?: (ctx.getSystemService(Context.WINDOW_SERVICE) as? WindowManager)
            ?: return
        val maxScreenWidthPx = (info.widthPx - dpToPx(info.context, 24f)).coerceAtLeast(240)
        val widthPx = (info.widthPx * 0.92f).roundToInt()
            .coerceAtMost(dpToPx(info.context, 396f))
            .coerceAtMost(maxScreenWidthPx)
        val clampedY = savedPosY.coerceIn(
            dpToPx(info.context, 36f),
            (info.heightPx - dpToPx(info.context, 200f)).coerceAtLeast(dpToPx(info.context, 60f)),
        )
        savedPosY = clampedY

        @Suppress("DEPRECATION")
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val flags = WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL

        val params = WindowManager.LayoutParams(
            widthPx,
            WindowManager.LayoutParams.WRAP_CONTENT,
            type,
            flags,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            x = 0
            y = clampedY
        }

        val view = FloatingSubtitleContainer(
            context = info.context,
            initialStyle = styleConfig,
            onTapSubtitle = {
                controlsVisible = !controlsVisible
                overlayView?.setControlsVisible(controlsVisible, animated = true)
                if (controlsVisible) scheduleControlsAutoHide()
                else mainHandler.removeCallbacks(autoHideControlsRunnable)
            },
            onDragDeltaY = { dy ->
                if (styleConfig.locked) return@FloatingSubtitleContainer
                val curParams = windowParams ?: return@FloatingSubtitleContainer
                val liveInfo = resolveDisplayInfo(ctx)
                val viewH = overlayView?.height ?: dpToPx(liveInfo.context, 120f)
                val maxH = (liveInfo.heightPx - viewH - dpToPx(liveInfo.context, 24f))
                    .coerceAtLeast(dpToPx(liveInfo.context, 48f))
                curParams.y = (curParams.y + dy).coerceIn(dpToPx(liveInfo.context, 28f), maxH)
                savedPosY = curParams.y
                runCatching { wm.updateViewLayout(overlayView, curParams) }
            },
            onDragEnd = {
                ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putInt(KEY_POS_Y, savedPosY)
                    .apply()
            },
            onSeekDeltaMs = { delta ->
                scheduleControlsAutoHide()
                val bridge = serviceBridge
                if (bridge != null && bridge.mediaId() != null) {
                    bridge.skipByMs(delta)
                } else {
                    fallbackSkipByMs?.invoke(delta)
                }
                renderCurrentFrame()
            },
            onTogglePlay = {
                scheduleControlsAutoHide()
                val bridge = serviceBridge
                if (bridge != null && bridge.mediaId() != null) {
                    bridge.togglePlayPause()
                } else {
                    fallbackTogglePlayPause?.invoke()
                }
                renderCurrentFrame()
            },
            onToggleLock = {
                scheduleControlsAutoHide()
                val nextLocked = !styleConfig.locked
                styleConfig = styleConfig.copy(locked = nextLocked)
                overlayView?.applyStyle(styleConfig)
                onLockChangedCallback?.invoke(nextLocked)
            },
            onClose = {
                dismissedForBackground = true
                controlsVisible = false
                hideOverlay(ctx)
            },
        )

        val added = runCatching {
            wm.addView(view, params)
            true
        }.getOrDefault(false)

        if (added) {
            overlayView = view
            windowParams = params
            lastCueKey = null
            mainHandler.removeCallbacks(tickerRunnable)
            mainHandler.post(tickerRunnable)
        }
    }

    private fun hideOverlay(ctx: Context) {
        mainHandler.removeCallbacks(tickerRunnable)
        mainHandler.removeCallbacks(autoHideControlsRunnable)
        val view = overlayView ?: return
        overlayView = null
        windowParams = null
        lastCueKey = null
        val wm = ctx.getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return
        runCatching { wm.removeViewImmediate(view) }
    }

    private fun scheduleControlsAutoHide() {
        mainHandler.removeCallbacks(autoHideControlsRunnable)
        mainHandler.postDelayed(autoHideControlsRunnable, CONTROLS_AUTO_HIDE_MS)
    }

    private fun renderCurrentFrame() {
        val view = overlayView ?: return
        val mediaId = resolveMediaId()
        val track = mediaId?.let { tracks[it] }
        val posMs = resolvePositionMs()
        val playing = resolveIsPlaying()

        if (track == null || track.cues.isEmpty()) {
            view.updateSubtitle(
                speaker = null,
                activeText = track?.chapterTitle ?: "正在后台听书",
                nextText = track?.bookTitle,
                progress = 0f,
                playing = playing,
                cueChanged = lastCueKey != "empty",
            )
            lastCueKey = "empty"
            return
        }

        val posSec = posMs / 1000.0
        val idx = track.cues.indexOfFirst { posSec >= it.startSec && posSec < it.endSec }
            .let { found ->
                if (found >= 0) found
                else track.cues.indexOfLast { posSec >= it.startSec }.coerceAtLeast(0)
            }
        val active = track.cues[idx]
        val next = track.cues.getOrNull(idx + 1)
        val span = (active.endSec - active.startSec).coerceAtLeast(0.05)
        val progress = ((posSec - active.startSec) / span).toFloat().coerceIn(0f, 1f)
        val cueKey = "$mediaId:$idx"
        val changed = cueKey != lastCueKey
        lastCueKey = cueKey

        view.updateSubtitle(
            speaker = if (styleConfig.showSpeaker) active.speakerName else null,
            activeText = active.text,
            nextText = next?.text,
            progress = progress,
            playing = playing,
            cueChanged = changed,
        )
    }

    private fun dpToPx(ctx: Context, dp: Float): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, dp, ctx.resources.displayMetrics).roundToInt()
}

private enum class GlassCardVariant { SUBTITLE_BODY, BOTTOM_DOCK }

private class FloatingSubtitleContainer(
    context: Context,
    initialStyle: SubtitleStyleConfig,
    private val onTapSubtitle: () -> Unit,
    private val onDragDeltaY: (Int) -> Unit,
    private val onDragEnd: () -> Unit,
    onSeekDeltaMs: (Long) -> Unit,
    onTogglePlay: () -> Unit,
    onToggleLock: () -> Unit,
    onClose: () -> Unit,
) : LinearLayout(context) {

    private val density = context.resources.displayMetrics.density
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private var styleConfig = initialStyle
    private var showControls = false

    private val subtitleCard: GlassCapsuleLayout
    private val karaokeView: KaraokeSubtitleView
    private val bottomDock: GlassCapsuleLayout
    private val playControl: SubtitleControlIconView
    private val lockControl: SubtitleControlIconView

    init {
        orientation = VERTICAL
        clipChildren = false
        clipToPadding = false

        karaokeView = KaraokeSubtitleView(context, initialStyle)
        subtitleCard = GlassCapsuleLayout(
            context = context,
            variant = GlassCardVariant.SUBTITLE_BODY,
            cornerDp = 22f,
            opacity = initialStyle.bgOpacity,
        ).apply {
            orientation = VERTICAL
            addView(karaokeView, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        }

        var downRawY = 0f
        var lastRawY = 0f
        var dragging = false
        subtitleCard.isClickable = true
        subtitleCard.setOnTouchListener { _, ev ->
            when (ev.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downRawY = ev.rawY
                    lastRawY = ev.rawY
                    dragging = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dy = ev.rawY - lastRawY
                    if (!styleConfig.locked) {
                        if (!dragging && abs(ev.rawY - downRawY) > touchSlop) {
                            dragging = true
                        }
                        if (dragging && abs(dy) >= 0.5f) {
                            lastRawY = ev.rawY
                            onDragDeltaY(dy.roundToInt())
                        }
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (dragging) {
                        onDragEnd()
                    } else if (abs(ev.rawY - downRawY) <= touchSlop * 2f) {
                        onTapSubtitle()
                    }
                    dragging = false
                    true
                }
                MotionEvent.ACTION_CANCEL -> {
                    if (dragging) onDragEnd()
                    dragging = false
                    true
                }
                else -> false
            }
        }

        bottomDock = GlassCapsuleLayout(
            context = context,
            variant = GlassCardVariant.BOTTOM_DOCK,
            cornerDp = 21f,
            opacity = (initialStyle.bgOpacity + 0.08f).coerceAtMost(0.94f),
        ).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            val pH = (10f * density).roundToInt()
            setPadding(pH, 0, pH, 0)
            visibility = View.GONE
            alpha = 0f
        }

        val btnH = (42f * density).roundToInt()
        val rewindBtn = SubtitleControlIconView(context, ControlIcon.REWIND_5) { onSeekDeltaMs(-5_000L) }
        playControl = SubtitleControlIconView(context, ControlIcon.PLAY) { onTogglePlay() }
        val forwardBtn = SubtitleControlIconView(context, ControlIcon.FORWARD_5) { onSeekDeltaMs(5_000L) }
        val separator = View(context).apply {
            setBackgroundColor(0x24FFFFFF)
        }
        lockControl = SubtitleControlIconView(
            context,
            if (initialStyle.locked) ControlIcon.LOCK else ControlIcon.LOCK_OPEN,
        ) { onToggleLock() }.apply {
            setAccentHighlight(initialStyle.locked)
        }
        val closeBtn = SubtitleControlIconView(context, ControlIcon.CLOSE) { onClose() }

        bottomDock.addView(rewindBtn, LayoutParams(0, btnH, 1.25f))
        bottomDock.addView(playControl, LayoutParams(0, btnH, 1.30f))
        bottomDock.addView(forwardBtn, LayoutParams(0, btnH, 1.25f))
        bottomDock.addView(
            separator,
            LayoutParams((0.75f * density).roundToInt().coerceAtLeast(1), (16f * density).roundToInt()).apply {
                leftMargin = (2f * density).roundToInt()
                rightMargin = (2f * density).roundToInt()
            },
        )
        bottomDock.addView(lockControl, LayoutParams(0, btnH, 0.90f))
        bottomDock.addView(closeBtn, LayoutParams(0, btnH, 0.90f))

        addView(subtitleCard, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT))
        addView(
            bottomDock,
            LayoutParams(LayoutParams.MATCH_PARENT, (42f * density).roundToInt()).apply {
                topMargin = (7f * density).roundToInt()
            },
        )
    }

    fun applyStyle(config: SubtitleStyleConfig) {
        styleConfig = config
        subtitleCard.setOpacity(config.bgOpacity)
        bottomDock.setOpacity((config.bgOpacity + 0.08f).coerceAtMost(0.94f))
        lockControl.setIcon(if (config.locked) ControlIcon.LOCK else ControlIcon.LOCK_OPEN)
        lockControl.setAccentHighlight(config.locked)
        karaokeView.applyStyle(config)
    }

    fun setControlsVisible(visible: Boolean, animated: Boolean) {
        if (showControls == visible && animated) return
        showControls = visible
        bottomDock.animate().cancel()
        if (visible) {
            bottomDock.visibility = View.VISIBLE
            if (animated) {
                if (bottomDock.alpha < 0.05f) {
                    bottomDock.alpha = 0f
                    bottomDock.translationY = -10f * density
                    bottomDock.scaleX = 0.94f
                    bottomDock.scaleY = 0.94f
                }
                bottomDock.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(220L)
                    .setInterpolator(DecelerateInterpolator(2.2f))
                    .withEndAction(null)
                    .start()
            } else {
                bottomDock.alpha = 1f
                bottomDock.translationY = 0f
                bottomDock.scaleX = 1f
                bottomDock.scaleY = 1f
            }
        } else {
            if (animated && bottomDock.visibility == View.VISIBLE) {
                bottomDock.animate()
                    .alpha(0f)
                    .translationY(-8f * density)
                    .scaleX(0.95f)
                    .scaleY(0.95f)
                    .setDuration(180L)
                    .setInterpolator(AccelerateDecelerateInterpolator())
                    .withEndAction {
                        if (!showControls) {
                            bottomDock.visibility = View.GONE
                        }
                    }
                    .start()
            } else {
                bottomDock.alpha = 0f
                bottomDock.visibility = View.GONE
            }
        }
    }

    fun updateSubtitle(
        speaker: String?,
        activeText: String,
        nextText: String?,
        progress: Float,
        playing: Boolean,
        cueChanged: Boolean,
    ) {
        playControl.setIcon(if (playing) ControlIcon.PAUSE else ControlIcon.PLAY)
        playControl.setAccentHighlight(playing)
        karaokeView.updateContent(speaker, activeText, nextText, progress, cueChanged)
    }
}

private class GlassCapsuleLayout(
    context: Context,
    private val variant: GlassCardVariant,
    private val cornerDp: Float,
    private var opacity: Float,
) : LinearLayout(context) {

    private val density = context.resources.displayMetrics.density
    private val cornerPx = cornerDp * density
    private val rect = RectF()
    private val clipPath = Path()
    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val auraPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val sheenPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 0.7f * density
    }

    init {
        setWillNotDraw(false)
        elevation = if (variant == GlassCardVariant.BOTTOM_DOCK) 10f * density else 8f * density
    }

    fun setOpacity(newOpacity: Float) {
        opacity = newOpacity.coerceIn(0.45f, 0.95f)
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val inset = 0.5f * density
        rect.set(inset, inset, w - inset, h - inset)
        clipPath.reset()
        clipPath.addRoundRect(rect, cornerPx, cornerPx, Path.Direction.CW)

        val topAlpha = (opacity * 255).roundToInt().coerceIn(95, 244)
        val botAlpha = ((opacity + 0.06f).coerceAtMost(0.96f) * 255).roundToInt().coerceIn(110, 246)
        val topRgb = if (variant == GlassCardVariant.BOTTOM_DOCK) 0x152033 else 0x121C2E
        val botRgb = if (variant == GlassCardVariant.BOTTOM_DOCK) 0x0C1320 else 0x090F1B
        bgPaint.shader = LinearGradient(
            0f,
            0f,
            0f,
            h,
            (topAlpha shl 24) or topRgb,
            (botAlpha shl 24) or botRgb,
            Shader.TileMode.CLAMP,
        )
        canvas.drawRoundRect(rect, cornerPx, cornerPx, bgPaint)

        canvas.save()
        canvas.clipPath(clipPath)
        auraPaint.shader = RadialGradient(
            w * 0.22f,
            h * 0.16f,
            w * 0.66f,
            intArrayOf(0x2070A8FE, 0x0070A8FE),
            floatArrayOf(0f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawRect(rect, auraPaint)
        sheenPaint.shader = LinearGradient(
            0f,
            0f,
            0f,
            h,
            intArrayOf(0x14FFFFFF, 0x00FFFFFF, 0x00000000, 0x18040812),
            floatArrayOf(0f, 0.35f, 0.72f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawRect(rect, sheenPaint)
        canvas.restore()

        // Continuous optical glass Fresnel + bottom bounce rim matching OpticalGlassHighlightStyle
        rimPaint.shader = LinearGradient(
            0f,
            0f,
            0f,
            h,
            intArrayOf(0x38FFFFFF, 0x1AFFFFFF, 0x0EFFFFFF, 0x0EFFFFFF, 0x18FFFFFF),
            floatArrayOf(0f, 0.22f, 0.50f, 0.76f, 1f),
            Shader.TileMode.CLAMP,
        )
        canvas.drawRoundRect(rect, cornerPx, cornerPx, rimPaint)
        super.onDraw(canvas)
    }
}

private enum class ControlIcon { REWIND_5, PLAY, PAUSE, FORWARD_5, LOCK, LOCK_OPEN, CLOSE }

private class SubtitleControlIconView(
    context: Context,
    private var iconType: ControlIcon,
    onAction: () -> Unit,
) : View(context) {
    private val density = context.resources.displayMetrics.density
    private var highlight = false

    private val bgPillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x287FB3FF
    }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        strokeWidth = 1.75f * density
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val tinyTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 7.6f * density
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
    }
    private val path = Path()
    private val rect = RectF()

    init {
        isClickable = true
        setOnClickListener { onAction() }
    }

    fun setIcon(icon: ControlIcon) {
        if (iconType != icon) {
            iconType = icon
            invalidate()
        }
    }

    fun setAccentHighlight(active: Boolean) {
        if (highlight != active) {
            highlight = active
            invalidate()
        }
    }

    override fun onDraw(canvas: Canvas) {
        val cx = width / 2f
        val cy = height / 2f
        val tint = if (highlight) 0xFF7FB3FF.toInt() else 0xEDEAF2FF.toInt()
        strokePaint.color = tint
        fillPaint.color = tint
        tinyTextPaint.color = tint

        if (highlight && (iconType == ControlIcon.PLAY || iconType == ControlIcon.PAUSE || iconType == ControlIcon.LOCK)) {
            val pillW = 32f * density
            val pillH = 26f * density
            rect.set(cx - pillW / 2f, cy - pillH / 2f, cx + pillW / 2f, cy + pillH / 2f)
            canvas.drawRoundRect(rect, pillH / 2f, pillH / 2f, bgPillPaint)
        }

        val r = 7.4f * density
        when (iconType) {
            ControlIcon.REWIND_5 -> {
                // Counter-clockwise 9 -> 6 -> 3 -> 12 o'clock with arrowhead pointing left
                rect.set(cx - r, cy - r, cx + r, cy + r)
                canvas.drawArc(rect, 180f, -270f, false, strokePaint)
                val aw = 2.6f * density
                path.reset()
                path.moveTo(cx + aw * 0.9f, cy - r - aw)
                path.lineTo(cx - aw * 0.25f, cy - r)
                path.lineTo(cx + aw * 0.9f, cy - r + aw)
                canvas.drawPath(path, strokePaint)
                canvas.drawText("5", cx, cy + 2.8f * density, tinyTextPaint)
            }
            ControlIcon.PLAY -> {
                path.reset()
                path.moveTo(cx - 4.2f * density, cy - 6f * density)
                path.lineTo(cx + 6.2f * density, cy)
                path.lineTo(cx - 4.2f * density, cy + 6f * density)
                path.close()
                canvas.drawPath(path, fillPaint)
            }
            ControlIcon.PAUSE -> {
                val bw = 2.6f * density
                val bh = 11.2f * density
                rect.set(cx - 4.4f * density, cy - bh / 2f, cx - 4.4f * density + bw, cy + bh / 2f)
                canvas.drawRoundRect(rect, bw / 2f, bw / 2f, fillPaint)
                rect.set(cx + 1.8f * density, cy - bh / 2f, cx + 1.8f * density + bw, cy + bh / 2f)
                canvas.drawRoundRect(rect, bw / 2f, bw / 2f, fillPaint)
            }
            ControlIcon.FORWARD_5 -> {
                // Clockwise 3 -> 6 -> 9 -> 12 o'clock with arrowhead pointing right
                rect.set(cx - r, cy - r, cx + r, cy + r)
                canvas.drawArc(rect, 0f, 270f, false, strokePaint)
                val aw = 2.6f * density
                path.reset()
                path.moveTo(cx - aw * 0.9f, cy - r - aw)
                path.lineTo(cx + aw * 0.25f, cy - r)
                path.lineTo(cx - aw * 0.9f, cy - r + aw)
                canvas.drawPath(path, strokePaint)
                canvas.drawText("5", cx, cy + 2.8f * density, tinyTextPaint)
            }
            ControlIcon.LOCK -> {
                rect.set(cx - 5f * density, cy - 1.2f * density, cx + 5f * density, cy + 6.6f * density)
                canvas.drawRoundRect(rect, 1.8f * density, 1.8f * density, strokePaint)
                rect.set(cx - 3.2f * density, cy - 6.4f * density, cx + 3.2f * density, cy + 0.6f * density)
                canvas.drawArc(rect, 180f, 180f, false, strokePaint)
            }
            ControlIcon.LOCK_OPEN -> {
                rect.set(cx - 5f * density, cy - 0.6f * density, cx + 5f * density, cy + 6.8f * density)
                canvas.drawRoundRect(rect, 1.8f * density, 1.8f * density, strokePaint)
                rect.set(cx - 3.2f * density, cy - 7.0f * density, cx + 3.2f * density, cy + 0.2f * density)
                canvas.drawArc(rect, 180f, 130f, false, strokePaint)
            }
            ControlIcon.CLOSE -> {
                val d = 4.6f * density
                canvas.drawLine(cx - d, cy - d, cx + d, cy + d, strokePaint)
                canvas.drawLine(cx + d, cy - d, cx - d, cy + d, strokePaint)
            }
        }
    }
}

private class KaraokeSubtitleView(
    context: Context,
    initialStyle: SubtitleStyleConfig,
) : View(context) {

    private val density = context.resources.displayMetrics.density
    private val scaledDensity = context.resources.displayMetrics.scaledDensity

    private val padH = (16f * density).roundToInt()
    private val padTop = (11f * density).roundToInt()
    private val padBottom = (12f * density).roundToInt()

    private var viewportLines = initialStyle.maxLines.coerceIn(1, 3)
    private var speakerName: String? = null
    private var activeText: String = ""
    private var nextText: String? = null
    private var lineProgress: Float = 0f

    private var speakerLayout: StaticLayout? = null
    private var activeLayout: StaticLayout? = null
    private var nextLayout: StaticLayout? = null
    private var lastContentWidth = 0
    private var viewportHeightPx = 0
    private var maxScrollPx = 0
    private var currentScrollY = 0f

    private val speakerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 11.5f * scaledDensity
        color = 0xFF93BCFF.toInt()
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        setShadowLayer(3f * density, 0f, 1f * density, 0xB8040812.toInt())
    }
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF7FB3FF.toInt()
    }
    private val activePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = initialStyle.fontSizeSp * scaledDensity
        color = 0xFFFFFFFF.toInt()
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        setShadowLayer(4f * density, 0f, 1.5f * density, 0xCC040812.toInt())
    }
    private val nextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 12.5f * scaledDensity
        color = 0xFFA7B8D6.toInt()
        setShadowLayer(3f * density, 0f, 1f * density, 0xAA040812.toInt())
    }
    private val maskPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
    }

    fun applyStyle(config: SubtitleStyleConfig) {
        val nextSize = config.fontSizeSp * scaledDensity
        val changed = abs(activePaint.textSize - nextSize) > 0.25f || viewportLines != config.maxLines
        activePaint.textSize = nextSize
        viewportLines = config.maxLines.coerceIn(1, 3)
        if (changed) {
            lastContentWidth = 0
            requestLayout()
        }
        invalidate()
    }

    fun updateContent(
        speaker: String?,
        active: String,
        next: String?,
        progress: Float,
        cueChanged: Boolean,
    ) {
        val layoutChanged = speakerName != speaker || activeText != active || nextText != next
        speakerName = speaker
        activeText = active
        nextText = next
        lineProgress = progress.coerceIn(0f, 1f)

        if (layoutChanged) {
            lastContentWidth = 0
            if (cueChanged) currentScrollY = 0f
            requestLayout()
        } else if (lastContentWidth > 0) {
            activeLayout = buildActiveLayout(lastContentWidth)
            advanceScroll(immediate = cueChanged)
        }
        invalidate()
    }

    private fun buildActiveLayout(contentWidth: Int): StaticLayout {
        val safeText = activeText.ifEmpty { " " }
        val spannable = SpannableString(safeText)
        if (lineProgress > 0.015f && safeText.isNotBlank()) {
            val splitIdx = (safeText.length * lineProgress).roundToInt().coerceIn(0, safeText.length)
            spannable.setSpan(ForegroundColorSpan(0xFFFFFFFF.toInt()), 0, splitIdx, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            if (splitIdx < safeText.length) {
                spannable.setSpan(ForegroundColorSpan(0xFFB3C5E3.toInt()), splitIdx, safeText.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        } else {
            spannable.setSpan(ForegroundColorSpan(0xFFFFFFFF.toInt()), 0, safeText.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        return StaticLayout.Builder.obtain(spannable, 0, spannable.length, activePaint, contentWidth)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setIncludePad(false)
            .setLineSpacing(2f * density, 1.06f)
            .build()
    }

    private fun rebuildLayouts(contentWidth: Int, snapScroll: Boolean) {
        if (contentWidth <= 0) return
        lastContentWidth = contentWidth
        speakerLayout = speakerName?.takeIf { it.isNotBlank() }?.let { spk ->
            StaticLayout.Builder.obtain(spk, 0, spk.length, speakerPaint, contentWidth)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setIncludePad(false)
                .setMaxLines(1)
                .setEllipsize(TextUtils.TruncateAt.END)
                .build()
        }
        val active = buildActiveLayout(contentWidth)
        activeLayout = active

        viewportHeightPx = if (active.lineCount >= viewportLines) {
            active.getLineBottom(viewportLines - 1)
        } else {
            active.height
        }
        maxScrollPx = (active.height - viewportHeightPx).coerceAtLeast(0)

        nextLayout = if (active.lineCount < viewportLines && viewportLines >= 2) {
            nextText?.takeIf { it.isNotBlank() }?.let { nxt ->
                StaticLayout.Builder.obtain(nxt, 0, nxt.length, nextPaint, contentWidth)
                    .setAlignment(Layout.Alignment.ALIGN_CENTER)
                    .setIncludePad(false)
                    .setMaxLines(1)
                    .setEllipsize(TextUtils.TruncateAt.END)
                    .build()
            }
        } else null

        advanceScroll(immediate = snapScroll)
    }

    private fun computeTargetScroll(): Float {
        val active = activeLayout ?: return 0f
        if (maxScrollPx <= 0 || activeText.isBlank()) return 0f
        val exactChar = (activeText.length * lineProgress).coerceIn(0f, activeText.length.toFloat())
        val charIdx = exactChar.toInt().coerceIn(0, activeText.length)
        val lineIdx = active.getLineForOffset(charIdx).coerceIn(0, active.lineCount - 1)
        val lineStart = active.getLineStart(lineIdx)
        val lineEnd = active.getLineEnd(lineIdx).coerceAtLeast(lineStart + 1)
        val frac = ((exactChar - lineStart) / (lineEnd - lineStart).toFloat()).coerceIn(0f, 1f)
        val lineTop = active.getLineTop(lineIdx).toFloat()
        val lineBottom = active.getLineBottom(lineIdx).toFloat()
        val activeCenterY = lineTop + (lineBottom - lineTop) * (0.35f + 0.30f * frac)
        return (activeCenterY - viewportHeightPx * 0.45f).coerceIn(0f, maxScrollPx.toFloat())
    }

    private fun advanceScroll(immediate: Boolean) {
        val target = computeTargetScroll()
        if (immediate || abs(target - currentScrollY) > viewportHeightPx * 0.9f) {
            currentScrollY = target
        } else {
            currentScrollY += (target - currentScrollY) * 0.28f
        }
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val contentWidth = (width - padH * 2).coerceAtLeast(1)
        rebuildLayouts(contentWidth, snapScroll = currentScrollY == 0f)

        var totalH = padTop + padBottom + viewportHeightPx
        speakerLayout?.let { totalH += it.height + (3f * density).roundToInt() }
        nextLayout?.let { totalH += (5f * density).roundToInt() + it.height }
        setMeasuredDimension(width, resolveSize(totalH, heightMeasureSpec))
    }

    override fun onDraw(canvas: Canvas) {
        val contentWidth = (width - padH * 2).coerceAtLeast(1)
        if (activeLayout == null || lastContentWidth != contentWidth) {
            rebuildLayouts(contentWidth, snapScroll = true)
        }
        var yCursor = padTop.toFloat()

        speakerLayout?.let { sl ->
            val spkW = sl.getLineWidth(0)
            val dotR = 2.6f * density
            val gap = 5f * density
            val groupLeft = padH + (contentWidth - (dotR * 2f + gap + spkW)) / 2f
            canvas.drawCircle(groupLeft + dotR, yCursor + sl.height / 2f, dotR, dotPaint)
            canvas.save()
            canvas.translate(groupLeft + dotR * 2f + gap, yCursor)
            sl.draw(canvas)
            canvas.restore()
            yCursor += sl.height + 3f * density
        }

        activeLayout?.let { al ->
            val vpBottom = yCursor + viewportHeightPx
            if (maxScrollPx > 0) {
                val layer = canvas.saveLayer(0f, yCursor, width.toFloat(), vpBottom, null)
                canvas.save()
                canvas.clipRect(padH.toFloat(), yCursor, (padH + contentWidth).toFloat(), vpBottom)
                canvas.translate(padH.toFloat(), yCursor - currentScrollY)
                al.draw(canvas)
                canvas.restore()

                val fadeH = (9f * density).coerceAtMost(viewportHeightPx * 0.28f)
                if (currentScrollY > 2f) {
                    maskPaint.shader = LinearGradient(
                        0f,
                        yCursor,
                        0f,
                        yCursor + fadeH,
                        0xFF000000.toInt(),
                        0x00000000,
                        Shader.TileMode.CLAMP,
                    )
                    canvas.drawRect(padH.toFloat(), yCursor, (padH + contentWidth).toFloat(), yCursor + fadeH, maskPaint)
                }
                if (currentScrollY < maxScrollPx - 2f) {
                    maskPaint.shader = LinearGradient(
                        0f,
                        vpBottom - fadeH,
                        0f,
                        vpBottom,
                        0x00000000,
                        0xFF000000.toInt(),
                        Shader.TileMode.CLAMP,
                    )
                    canvas.drawRect(padH.toFloat(), vpBottom - fadeH, (padH + contentWidth).toFloat(), vpBottom, maskPaint)
                }
                canvas.restoreToCount(layer)
            } else {
                canvas.save()
                canvas.translate(padH.toFloat(), yCursor)
                al.draw(canvas)
                canvas.restore()
            }
            yCursor = vpBottom
        }

        nextLayout?.let { nl ->
            yCursor += 5f * density
            canvas.save()
            canvas.translate(padH.toFloat(), yCursor)
            nl.draw(canvas)
            canvas.restore()
        }
    }
}
