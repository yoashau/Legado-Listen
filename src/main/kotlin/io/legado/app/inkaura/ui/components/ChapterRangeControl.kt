// SPDX-License-Identifier: GPL-3.0-only
package io.legado.app.inkaura.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import io.legado.app.inkaura.model.ChapterRange
import io.legado.app.inkaura.ui.glass.GlassSegments
import io.legado.app.inkaura.ui.glass.glassFinish
import io.legado.app.inkaura.ui.glass.liquidGlassInset
import io.legado.app.inkaura.ui.theme.LocalLegadoColors
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

@Composable
internal fun ChapterRangeControl(
    selection: ChapterRange,
    total: Int,
    current: Int,
    bands: List<IntRange>,
    enabled: Boolean,
    onPick: (RangeEnd) -> Unit,
    onChange: (ChapterRange) -> Unit,
) {
    val presets = remember(current, total) { rangePresets(current, total) }
    Column(Modifier.fillMaxWidth().graphicsLayer { alpha = if (enabled) 1f else 0.68f }) {
        RangeEndpoints(selection, total, enabled, onPick)
        RangeRail(selection, total, bands, enabled, onChange)
        GlassSegments(
            labels = presets.map { it.first },
            selected = presets.indexOfFirst { it.second == selection },
            enabled = enabled,
            onSelect = { onChange(presets[it].second) },
        )
    }
}

@Composable
private fun RangeEndpoints(
    selection: ChapterRange,
    total: Int,
    enabled: Boolean,
    onPick: (RangeEnd) -> Unit,
) {
    val colors = LocalLegadoColors.current
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val style = MaterialTheme.typography.titleSmall
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val spacing = 12.dp
        val separator = 14.dp
        val padding = 4.dp
        val arrow = 16.dp
        val gap = 3.dp
        val available = (maxWidth - spacing * 2 - separator) / 2 - padding * 2 - arrow - gap
        // Reserve the arrow and use one size for both labels throughout a drag.
        val fontSize = remember(measurer, style, total, available, density) {
            val sample = "第 ${"8".repeat(total.toString().length)} 章"
            val width = measurer.measure(sample, style).size.width
            with(density) {
                val ratio = (available.roundToPx() - 1).coerceAtLeast(1).toFloat() / width.coerceAtLeast(1)
                if (ratio >= 1f) style.fontSize else (style.fontSize.toPx() * ratio).toSp()
            }
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RangeEnd.entries.forEach { bound ->
                val index = if (bound == RangeEnd.START) selection.start else selection.end
                val label = if (bound == RangeEnd.START) "起始章节" else "结束章节"
                if (bound == RangeEnd.END) {
                    Box(Modifier.size(separator, 1.5.dp).glassFinish(tint = colors.inkTertiary.copy(alpha = 0.5f)))
                }
                Row(
                    modifier = Modifier.weight(1f).heightIn(min = 44.dp)
                        .liquidGlassInset(CircleShape).clip(CircleShape)
                        .clickable(enabled = enabled, role = Role.Button) { onPick(bound) }
                        .semantics { contentDescription = label }
                        .padding(horizontal = padding, vertical = 7.dp),
                    horizontalArrangement = Arrangement.spacedBy(gap, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "第 $index 章", style = style, fontSize = fontSize, color = colors.inkPrimary,
                        maxLines = 1, modifier = Modifier.weight(1f, fill = false),
                    )
                    Icon(Icons.Rounded.ExpandMore, null, tint = colors.inkSecondary, modifier = Modifier.size(arrow))
                }
            }
        }
    }
}

@Composable
private fun RangeRail(
    selection: ChapterRange,
    total: Int,
    bands: List<IntRange>,
    enabled: Boolean,
    onChange: (ChapterRange) -> Unit,
) {
    val colors = LocalLegadoColors.current
    val haptic = LocalHapticFeedback.current
    val selected by rememberUpdatedState(selection)
    val update by rememberUpdatedState(onChange)
    var dragging by remember(total, enabled) { mutableStateOf<RangeEnd?>(null) }
    val motion = if (dragging == null) spring<Float>(0.86f, 500f) else snap()
    val left by animateFloatAsState(chapterFraction(selection.start, total), motion, label = "start")
    val right by animateFloatAsState(chapterFraction(selection.end, total), motion, label = "end")
    val magnification by animateFloatAsState(
        if (dragging == null) 1f else 1.19f, spring(0.7f, 530f), label = "rangeHandle",
    )

    Canvas(
        Modifier.fillMaxWidth().height(54.dp)
            .pointerInput(total, enabled) {
                if (!enabled) return@pointerInput
                val inset = 16.dp.toPx()
                fun ratio(x: Float) = ((x - inset) / (size.width - 2 * inset).coerceAtLeast(1f)).coerceIn(0f, 1f)
                awaitEachGesture {
                    val down = awaitFirstDown()
                    val start = selected
                    val startAt = 1f + (total - 1) * ratio(down.position.x)
                    val merged = (chapterFraction(start.end, total) - chapterFraction(start.start, total)) *
                        (size.width - 2 * inset) < 22.dp.toPx()
                    val nearHandle = abs((startAt - (start.start + start.end) / 2f) / (total - 1)) *
                        (size.width - 2 * inset) < 18.dp.toPx()
                    var bound: RangeEnd? = null
                    var last = start
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (change.isConsumed || event.changes.size != 1) break
                            val delta = change.position - down.position
                            if (bound == null) {
                                if (abs(delta.y) > viewConfiguration.touchSlop && abs(delta.y) > abs(delta.x)) break
                                if (change.pressed && abs(delta.x) < viewConfiguration.touchSlop) continue
                                bound = if (merged && nearHandle && change.pressed) {
                                    if (delta.x < 0f) RangeEnd.START else RangeEnd.END
                                } else start.nearestBound(startAt, delta.x)
                                dragging = bound
                            }
                            change.consume()
                            val index = chapterAt(ratio(change.position.x), total)
                            val next = when (bound) {
                                RangeEnd.START -> start.copy(start = min(index, start.end))
                                RangeEnd.END -> start.copy(end = max(index, start.start))
                            }
                            if (next != last) {
                                update(next)
                                last = next
                            }
                            if (!change.pressed) {
                                if (last != start) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                break
                            }
                        }
                    } finally {
                        dragging = null
                    }
                }
            },
    ) {
        val inset = 16.dp.toPx()
        val width = size.width - inset * 2
        val y = center.y
        fun pos(fraction: Float) = inset + width * fraction.coerceIn(0f, 1f)
        val a = pos(min(left, right))
        val b = pos(max(left, right))
        val trackHeight = 7.dp.toPx()
        val trackStart = Offset(inset, y)
        val trackEnd = Offset(size.width - inset, y)
        drawLine(colors.inkSecondary.copy(alpha = 0.18f), trackStart, trackEnd, trackHeight, StrokeCap.Round)
        drawLine(colors.accent.copy(alpha = 0.73f), Offset(a, y), Offset(b, y), trackHeight, StrokeCap.Round)
        val glass = Brush.verticalGradient(
            listOf(Color.White.copy(alpha = 0.5f), Color.Transparent),
            startY = y - trackHeight * 0.5f, endY = y + trackHeight * 0.5f,
        )
        drawLine(glass, trackStart, trackEnd, trackHeight, StrokeCap.Round)
        bands.forEach { band ->
            val first = pos(chapterFraction(band.first, total))
            val last = pos(chapterFraction(band.last, total))
            drawLine(
                colors.success.copy(alpha = 0.90f),
                Offset(first, y + 14.dp.toPx()), Offset(max(first + 1f, last), y + 14.dp.toPx()),
                2.dp.toPx(), StrokeCap.Round,
            )
        }
        fun handle(start: Float, end: Float, active: Boolean) {
            val radius = 11.dp.toPx() * (if (active) magnification else 1f)
            val corner = CornerRadius(radius)
            val origin = Offset(start - radius, y - radius)
            val bounds = Size(end - start + radius * 2, radius * 2)
            drawRoundRect(colors.accent.copy(alpha = 0.18f), origin + Offset(0f, 2.dp.toPx()), bounds, corner)
            drawRoundRect(
                Brush.verticalGradient(
                    listOf(Color(0xFFFDFEFF), Color(0xFFCCDEFA)), y - radius, y + radius,
                ),
                origin, bounds, corner,
            )
            drawRoundRect(
                Color.White.copy(alpha = 0.94f), origin, bounds, corner, style = Stroke(1.dp.toPx()),
            )
            val dot = if (colors.isDark) Color(0xFF326397) else colors.accent
            drawCircle(dot.copy(alpha = 0.83f), 3.dp.toPx(), Offset((start + end) / 2, y))
        }
        if (b - a < 23.dp.toPx()) handle(a, b, true)
        else {
            handle(a, a, dragging == RangeEnd.START)
            handle(b, b, dragging == RangeEnd.END)
        }
    }
}
