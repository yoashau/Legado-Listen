// SPDX-License-Identifier: GPL-3.0-only
package io.legado.app.inkaura.ui.glass

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.legado.app.inkaura.ui.theme.LocalLegadoColors
import kotlin.math.roundToInt

// Small controls share the surrounding lens. Keep their edge light without another blur per row.
@Composable
internal fun Modifier.glassFinish(
    shape: Shape = CircleShape,
    tint: Color = LocalLegadoColors.current.accentSoft,
    raised: Boolean = false,
): Modifier {
    val dark = LocalLegadoColors.current.isDark
    return this
        .then(if (raised) Modifier.shadow(4.dp, shape, spotColor = Color(0x64213554)) else Modifier)
        .background(tint, shape)
        .background(glassVolumeSheenBrush(dark, subtle = !raised), shape)
        .border(if (raised) 0.9.dp else 0.65.dp, glassSpecularRimBrush(dark, subtle = !raised), shape)
        .clip(shape)
}

@Composable
internal fun GlassIconButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = LocalLegadoColors.current.inkPrimary,
    selected: Boolean = false,
    grouped: Boolean = false,
    enabled: Boolean = true,
    busy: Boolean = false,
) {
    val colors = LocalLegadoColors.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.88f else 1f, spring(0.64f, 540f), label = "tool")
    Box(
        modifier = modifier.size(40.dp)
            .clip(CircleShape)
            .clickable(interaction, indication = null, role = Role.Button, enabled = enabled, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier.size(34.dp).graphicsLayer { scaleX = scale; scaleY = scale }
                .then(when {
                    selected -> Modifier.glassFinish(tint = colors.accent.copy(alpha = 0.18f))
                    grouped && !pressed -> Modifier
                    else -> Modifier.glassFinish(tint = colors.accent.copy(alpha = if (pressed) 0.16f else 0.08f))
                }),
            contentAlignment = Alignment.Center,
        ) {
            if (busy) {
                androidx.compose.material3.CircularProgressIndicator(
                    modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = colors.accent,
                )
            } else {
                Icon(
                    icon, null, modifier = Modifier.size(18.dp),
                    tint = when {
                        !enabled -> colors.inkTertiary
                        selected -> colors.accent
                        else -> tint
                    },
                )
            }
        }
    }
}

@Composable
internal fun GlassToolGroup(modifier: Modifier = Modifier, content: @Composable RowScope.() -> Unit) {
    val colors = LocalLegadoColors.current
    Row(
        modifier = modifier.glassFinish(tint = colors.accent.copy(alpha = if (colors.isDark) 0.10f else 0.065f))
            .padding(horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

@Composable
internal fun GlassSegments(
    labels: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    require(labels.isNotEmpty())
    val colors = LocalLegadoColors.current
    val haptics = LocalHapticFeedback.current
    val onChange by rememberUpdatedState(onSelect)
    var drag by remember(labels.size, enabled) { mutableStateOf<Float?>(null) }
    val position by animateFloatAsState(
        targetValue = drag ?: selected.coerceAtLeast(0).toFloat(),
        animationSpec = spring(dampingRatio = 0.77f, stiffness = if (drag != null) 1150f else 470f),
        label = "segment",
    )
    BoxWithConstraints(
        modifier = modifier.fillMaxWidth().selectableGroup()
            .graphicsLayer { alpha = if (enabled) 1f else 0.58f }
            .liquidGlassInset(shape = CircleShape)
            .padding(4.dp)
            .pointerInput(labels.size, enabled) {
                if (!enabled) return@pointerInput
                fun at(x: Float) = (x * labels.size / size.width.coerceAtLeast(1) - 0.5f)
                    .coerceIn(0f, labels.lastIndex.toFloat())
                detectHorizontalDragGestures(
                    onDragStart = { drag = at(it.x) },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        drag = at(change.position.x)
                    },
                    onDragEnd = {
                        drag?.let { onChange(it.roundToInt()) }
                        drag = null
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    },
                    onDragCancel = { drag = null },
                )
            },
    ) {
        val width = maxWidth / labels.size
        if (selected in labels.indices || drag != null) {
            Box(Modifier.matchParentSize()) {
                Box(
                    modifier = Modifier.width(width).fillMaxHeight()
                        .graphicsLayer {
                            translationX = position * size.width
                            scaleX = if (drag != null) 1.045f else 1f
                            scaleY = if (drag != null) 0.96f else 1f
                        }
                        .glassFinish(
                            tint = if (colors.isDark) Color(0xFF577AA9).copy(alpha = 0.52f)
                            else Color.White.copy(alpha = 0.52f),
                            raised = true,
                        ),
                )
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            labels.forEachIndexed { i, label ->
                val active = (drag?.roundToInt() ?: selected) == i
                val tint by animateColorAsState(
                    if (active) colors.accent else colors.inkSecondary, label = "segmentInk",
                )
                Box(
                    modifier = Modifier.weight(1f).heightIn(min = 36.dp)
                        .clip(CircleShape)
                        .selectable(
                            selected = i == selected, enabled = enabled, role = Role.Tab,
                            interactionSource = null, indication = null,
                        ) {
                            if (i != selected) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onChange(i)
                        }
                        .padding(horizontal = 3.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        label, color = tint, style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
internal fun GlassSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalLegadoColors.current
    val offset by animateFloatAsState(if (checked) 1f else 0f, spring(0.72f, 510f), label = "switch")
    val tint by animateColorAsState(
        if (checked) colors.accent.copy(alpha = 0.68f) else colors.inkSecondary.copy(alpha = 0.20f),
        label = "switchTint",
    )
    Box(
        modifier = modifier.heightIn(min = 44.dp)
            .toggleable(checked, interactionSource = null, indication = null, role = Role.Switch, onValueChange = onCheckedChange),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(48.dp, 28.dp).glassFinish(tint = tint).padding(3.dp)) {
            Box(Modifier.size(22.dp).graphicsLayer { translationX = 20.dp.toPx() * offset }
                .glassFinish(tint = Color.White.copy(alpha = 0.92f), raised = true))
        }
    }
}

@Composable
internal fun GlassProgress(
    value: Float,
    modifier: Modifier = Modifier,
    thickness: Dp = 5.dp,
    accessible: Boolean = true,
) {
    val colors = LocalLegadoColors.current
    val fraction = value.coerceIn(0f, 1f)
    Box(
        modifier.fillMaxWidth().height(thickness)
            .then(if (accessible) Modifier.semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(fraction, 0f..1f)
            } else Modifier)
            .glassFinish(tint = colors.inkSecondary.copy(alpha = 0.17f)),
    ) {
        if (fraction > 0f) {
            Box(
                Modifier.fillMaxHeight().fillMaxWidth(fraction)
                    .background(Brush.horizontalGradient(listOf(colors.accent.copy(alpha = 0.66f), colors.accent)), CircleShape)
                    .background(glassVolumeSheenBrush(colors.isDark, subtle = false), CircleShape),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun GlassSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    steps: Int = 0,
    onValueChangeFinished: (() -> Unit)? = null,
) {
    val colors = LocalLegadoColors.current
    val interaction = remember { MutableInteractionSource() }
    val dragging by interaction.collectIsDraggedAsState()
    val pressed by interaction.collectIsPressedAsState()
    val magnify by animateFloatAsState(if (dragging || pressed) 1.22f else 1f, spring(0.7f, 520f), label = "thumb")
    Slider(
        value = value.coerceIn(valueRange), onValueChange = onValueChange, steps = steps,
        modifier = modifier.fillMaxWidth().semantics { contentDescription = label },
        valueRange = valueRange, interactionSource = interaction, onValueChangeFinished = onValueChangeFinished,
        thumb = {
            Box(
                Modifier.size(24.dp).graphicsLayer { scaleX = magnify; scaleY = magnify }
                    .glassFinish(tint = colors.accent.copy(alpha = 0.72f), raised = true)
                    .border(2.dp, Color.White.copy(alpha = 0.84f), CircleShape),
            )
        },
        track = { state ->
            GlassProgress(
                value = (state.value - valueRange.start) / (valueRange.endInclusive - valueRange.start),
                thickness = 6.dp, accessible = false,
            )
        },
    )
}

@Composable
internal fun GlassTextButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    description: String = label,
    enabled: Boolean = true,
) {
    val colors = LocalLegadoColors.current
    Box(
        modifier.heightIn(min = 40.dp).clip(CircleShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold,
            color = if (enabled) colors.accent else colors.inkTertiary, maxLines = 1,
            modifier = Modifier.glassFinish(tint = colors.cardSurface)
                .padding(horizontal = 13.dp, vertical = 7.dp),
        )
    }
}
