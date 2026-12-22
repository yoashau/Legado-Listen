// SPDX-License-Identifier: GPL-3.0-only
// Liquid Glass optics & damped physics modeled after BiliPai v0.12.7 (GPL-3.0) & Kyant0 Backdrop.
package io.legado.app.inkaura.ui.glass

import android.graphics.Shader
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.dialog
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.RuntimeShaderCache
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.effects.vibrancy
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.highlight.HighlightStyle
import com.kyant.backdrop.shadow.InnerShadow
import com.kyant.backdrop.shadow.Shadow
import io.legado.app.inkaura.model.GlassClarityPreset
import io.legado.app.inkaura.model.PrimaryTab
import io.legado.app.inkaura.ui.theme.AmbientGalleryCanvas
import io.legado.app.inkaura.ui.theme.LocalCanvasBackdrop
import io.legado.app.inkaura.ui.theme.LocalGlassClarity
import io.legado.app.inkaura.ui.theme.LocalLegadoColors
import io.legado.app.inkaura.ui.theme.LocalPageBackdrop
import io.legado.app.inkaura.ui.theme.LocalPageMetrics
import kotlin.math.abs
import kotlin.math.roundToInt

@Immutable
internal data class LiquidGlassSpec(
    val blurDp: Dp,
    val refractionHeightDp: Dp,
    val refractionAmountDp: Dp,
    val surfaceColor: Color,
    val selectionTint: Color,
    val rimAlpha: Float,
    val shadowAlpha: Float,
)

internal fun resolveLiquidGlassSpec(clarity: GlassClarityPreset, isDark: Boolean): LiquidGlassSpec =
    when (clarity) {
        GlassClarityPreset.CLEAR -> LiquidGlassSpec(
            blurDp = 12.dp,
            refractionHeightDp = 16.dp,
            refractionAmountDp = 26.dp,
            surfaceColor = if (isDark) Color(0xFF141B26).copy(alpha = 0.48f) else Color.White.copy(alpha = 0.45f),
            selectionTint = if (isDark) Color(0xFF72A9F2).copy(alpha = 0.18f) else Color.White.copy(alpha = 0.28f),
            rimAlpha = if (isDark) 0.26f else 0.42f,
            shadowAlpha = if (isDark) 0.30f else 0.08f,
        )
        GlassClarityPreset.BALANCED -> LiquidGlassSpec(
            blurDp = 18.dp,
            refractionHeightDp = 14.dp,
            refractionAmountDp = 22.dp,
            surfaceColor = if (isDark) Color(0xFF151C28).copy(alpha = 0.60f) else Color.White.copy(alpha = 0.55f),
            selectionTint = if (isDark) Color(0xFF72A9F2).copy(alpha = 0.24f) else Color.White.copy(alpha = 0.44f),
            rimAlpha = if (isDark) 0.22f else 0.36f,
            shadowAlpha = if (isDark) 0.32f else 0.09f,
        )
        GlassClarityPreset.FROSTED -> LiquidGlassSpec(
            blurDp = 25.dp,
            refractionHeightDp = 10.dp,
            refractionAmountDp = 15.dp,
            surfaceColor = if (isDark) Color(0xFF161D29).copy(alpha = 0.76f) else Color.White.copy(alpha = 0.68f),
            selectionTint = if (isDark) Color(0xFF72A9F2).copy(alpha = 0.26f) else Color.White.copy(alpha = 0.50f),
            rimAlpha = if (isDark) 0.18f else 0.30f,
            shadowAlpha = if (isDark) 0.34f else 0.10f,
        )
    }

@Immutable
internal data class ContainerGlassSpec(
    val blurDp: Dp,
    val refractionHeightDp: Dp,
    val refractionAmountDp: Dp,
    val surfaceColor: Color,
    val rimAlpha: Float,
    val shadowAlpha: Float,
)

internal fun resolveContainerGlassSpec(clarity: GlassClarityPreset, isDark: Boolean): ContainerGlassSpec =
    when (clarity) {
        GlassClarityPreset.CLEAR -> ContainerGlassSpec(
            blurDp = 8.dp,
            refractionHeightDp = 14.dp,
            refractionAmountDp = 16.dp,
            surfaceColor = if (isDark) Color(0xFF162030).copy(alpha = 0.30f) else Color.White.copy(alpha = 0.18f),
            rimAlpha = if (isDark) 0.20f else 0.34f,
            shadowAlpha = if (isDark) 0.26f else 0.055f,
        )
        GlassClarityPreset.BALANCED -> ContainerGlassSpec(
            blurDp = 12.dp,
            refractionHeightDp = 11.dp,
            refractionAmountDp = 12.dp,
            surfaceColor = if (isDark) Color(0xFF162030).copy(alpha = 0.40f) else Color.White.copy(alpha = 0.26f),
            rimAlpha = if (isDark) 0.17f else 0.28f,
            shadowAlpha = if (isDark) 0.28f else 0.065f,
        )
        GlassClarityPreset.FROSTED -> ContainerGlassSpec(
            blurDp = 20.dp,
            refractionHeightDp = 7.dp,
            refractionAmountDp = 8.dp,
            surfaceColor = if (isDark) Color(0xFF162030).copy(alpha = 0.54f) else Color.White.copy(alpha = 0.38f),
            rimAlpha = if (isDark) 0.14f else 0.24f,
            shadowAlpha = if (isDark) 0.32f else 0.075f,
        )
    }

/**
 * Continuous overhead-lit optical glass bevel brush matching OpticalGlassHighlightStyle:
 * soft sky-lit top crest -> continuous faint Fresnel side floor -> subtle bottom bounce.
 */
internal fun glassSpecularRimBrush(isDark: Boolean, subtle: Boolean = true): Brush {
    val topCrest = when {
        isDark && subtle -> Color.White.copy(alpha = 0.22f)
        isDark -> Color.White.copy(alpha = 0.32f)
        subtle -> Color.White.copy(alpha = 0.38f)
        else -> Color.White.copy(alpha = 0.50f)
    }
    val shoulder = topCrest.copy(alpha = topCrest.alpha * 0.45f)
    val sideFloor = topCrest.copy(alpha = topCrest.alpha * 0.24f)
    val bottomBounce = topCrest.copy(alpha = topCrest.alpha * 0.34f)
    return Brush.verticalGradient(
        0.00f to topCrest,
        0.22f to shoulder,
        0.50f to sideFloor,
        0.76f to sideFloor,
        1.00f to bottomBounce,
    )
}

/**
 * Soft interior convex dome sheen adding subtle volumetric depth inside frosted glass pills.
 */
internal fun glassVolumeSheenBrush(isDark: Boolean, subtle: Boolean = true): Brush {
    val crest = when {
        isDark && subtle -> Color.White.copy(alpha = 0.045f)
        isDark -> Color.White.copy(alpha = 0.075f)
        subtle -> Color.White.copy(alpha = 0.14f)
        else -> Color.White.copy(alpha = 0.22f)
    }
    val belly = when {
        isDark && subtle -> Color(0xFF040914).copy(alpha = 0.06f)
        isDark -> Color(0xFF040914).copy(alpha = 0.09f)
        subtle -> Color(0xFF1A3256).copy(alpha = 0.025f)
        else -> Color(0xFF1A3256).copy(alpha = 0.04f)
    }
    return Brush.verticalGradient(
        0.00f to crest,
        0.34f to Color.Transparent,
        0.72f to Color.Transparent,
        1.00f to belly,
    )
}

@Immutable
private data class OpticalGlassHighlightStyle(
    val intensity: Float,
    val keyAngleDeg: Float = -108f,
    val baseRim: Float = 0.24f,
    val keyWeight: Float = 0.72f,
    val bounceWeight: Float = 0.22f,
    val keyFalloff: Float = 1.45f,
    val bounceFalloff: Float = 2.0f,
) : HighlightStyle {
    override val color: Color = Color.White.copy(alpha = intensity)
    override val blendMode: BlendMode = DrawScope.DefaultBlendMode

    override fun DrawScope.createShader(
        shape: Shape,
        runtimeShaderCache: RuntimeShaderCache,
    ): Shader? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return null
        if (size.width <= 0f || size.height <= 0f) return null
        val radii = extractCornerRadii(this, shape)
        val shader = runtimeShaderCache.obtainRuntimeShader("OpticalGlassRimV1", OPTICAL_GLASS_RIM_AGSL)
        shader.setFloatUniform("size", size.width, size.height)
        shader.setFloatUniform("cornerRadii", radii)
        shader.setFloatUniform("keyAngle", Math.toRadians(keyAngleDeg.toDouble()).toFloat())
        shader.setFloatUniform("baseRim", baseRim)
        shader.setFloatUniform("keyWeight", keyWeight)
        shader.setFloatUniform("bounceWeight", bounceWeight)
        shader.setFloatUniform("keyFalloff", keyFalloff)
        shader.setFloatUniform("bounceFalloff", bounceFalloff)
        return shader
    }
}

private fun extractCornerRadii(
    drawScope: DrawScope,
    shape: Shape,
): FloatArray = when (val outline = shape.createOutline(drawScope.size, drawScope.layoutDirection, drawScope)) {
    is Outline.Rounded -> floatArrayOf(
        outline.roundRect.topLeftCornerRadius.x,
        outline.roundRect.topRightCornerRadius.x,
        outline.roundRect.bottomRightCornerRadius.x,
        outline.roundRect.bottomLeftCornerRadius.x,
    )
    is Outline.Rectangle -> floatArrayOf(0f, 0f, 0f, 0f)
    is Outline.Generic -> {
        val fallback = minOf(drawScope.size.width, drawScope.size.height) * 0.5f
        floatArrayOf(fallback, fallback, fallback, fallback)
    }
}

private const val OPTICAL_GLASS_RIM_AGSL = """
uniform float2 size;
uniform float4 cornerRadii;
uniform float keyAngle;
uniform float baseRim;
uniform float keyWeight;
uniform float bounceWeight;
uniform float keyFalloff;
uniform float bounceFalloff;

float radiusAt(float2 centered, float4 radii) {
    if (centered.x >= 0.0) {
        return centered.y <= 0.0 ? radii.y : radii.z;
    } else {
        return centered.y <= 0.0 ? radii.x : radii.w;
    }
}

float2 gradSdRoundedRect(float2 coord, float2 halfSize, float radius) {
    float2 cornerCoord = abs(coord) - (halfSize - float2(radius));
    if (cornerCoord.x > 0.0 || cornerCoord.y > 0.0) {
        return sign(coord) * normalize(max(cornerCoord, 0.0));
    } else {
        float gradX = step(cornerCoord.y, cornerCoord.x);
        return sign(coord) * float2(gradX, 1.0 - gradX);
    }
}

half4 main(float2 coord) {
    float2 halfSize = size * 0.5;
    float2 centeredCoord = coord - halfSize;
    float radius = radiusAt(centeredCoord, cornerRadii);
    float gradRadius = min(radius * 1.5, min(halfSize.x, halfSize.y));
    float2 grad = gradSdRoundedRect(centeredCoord, halfSize, gradRadius);
    float2 lightDir = float2(cos(keyAngle), sin(keyAngle));
    float d = dot(grad, lightDir);
    float keyLobe = pow(max(d, 0.0), keyFalloff);
    float bounceLobe = pow(max(-d, 0.0), bounceFalloff);
    float cornerBoost = 1.0 + 0.18 * smoothstep(0.25, 0.85, abs(grad.x * grad.y) * 2.0);
    float lum = clamp((baseRim + keyWeight * keyLobe + bounceWeight * bounceLobe) * cornerBoost, 0.0, 1.0);
    return half4(1.0, 1.0, 1.0, 1.0) * lum;
}
"""

@Composable
internal fun Modifier.liquidGlassContainer(
    shape: Shape,
    backdrop: Backdrop? = LocalCanvasBackdrop.current,
): Modifier {
    val colors = LocalLegadoColors.current
    val spec = resolveContainerGlassSpec(LocalGlassClarity.current, colors.isDark)

    return if (backdrop != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        this.drawBackdrop(
            backdrop = backdrop,
            shape = { shape },
            highlight = {
                Highlight(
                    width = 0.85.dp,
                    blurRadius = 1.8.dp,
                    alpha = 1f,
                    style = OpticalGlassHighlightStyle(
                        intensity = spec.rimAlpha * 1.85f,
                    ),
                )
            },
            innerShadow = {
                InnerShadow(
                    radius = 8.dp,
                    offset = DpOffset(0.dp, 1.5.dp),
                    color = Color.White.copy(alpha = if (colors.isDark) 0.06f else 0.14f),
                )
            },
            shadow = {
                Shadow(
                    radius = 17.dp,
                    offset = DpOffset(0.dp, 6.dp),
                    color = Color.Black.copy(alpha = spec.shadowAlpha),
                )
            },
            effects = {
                vibrancy()
                blur(spec.blurDp.toPx())
                lens(
                    refractionHeight = spec.refractionHeightDp.toPx(),
                    refractionAmount = spec.refractionAmountDp.toPx(),
                    depthEffect = true,
                    chromaticAberration = false,
                )
            },
            onDrawSurface = {
                drawRect(spec.surfaceColor)
                drawRect(glassVolumeSheenBrush(colors.isDark, subtle = true))
            },
        )
    } else {
        this
            .glassOuterShadow(shape, 17.dp, 6.dp, Color.Black.copy(alpha = spec.shadowAlpha))
            .clip(shape)
            .background(spec.surfaceColor, shape)
            .background(glassVolumeSheenBrush(colors.isDark, subtle = true), shape)
            .border(0.6.dp, glassSpecularRimBrush(colors.isDark, subtle = true), shape)
    }
}

@Composable
internal fun glassControlTint(selected: Boolean = false): Color {
    val dark = LocalLegadoColors.current.isDark
    val tint = resolveLiquidGlassSpec(LocalGlassClarity.current, dark).selectionTint
    // Reserve the blue lens for selected items. Neutral controls still catch the same light.
    return if (dark && !selected) Color(0xFFC3D9F6).copy(alpha = tint.alpha * 0.46f) else tint
}

// Menus, buttons and moving selections use the same lens as the selected tab.
@Composable
internal fun Modifier.liquidGlassInset(
    shape: Shape,
    tint: Color = glassControlTint(),
    layerBlock: (GraphicsLayerScope.() -> Unit)? = null,
): Modifier = liquidGlassChrome(
    shape = shape, backdrop = LocalCanvasBackdrop.current, tintOverride = tint,
    blurOverrideDp = 3.dp, refractionMultiplier = 0.65f, layerBlock = layerBlock,
)

@Composable
internal fun Modifier.glassMenuSurface(): Modifier {
    val shape = RoundedCornerShape(18.dp)
    return liquidGlassInset(shape).clip(shape)
}

// Text entry is recessed so it stays distinct from the actions next to it.
@Composable
private fun Modifier.liquidGlassField(shape: Shape): Modifier {
    val colors = LocalLegadoColors.current
    val backdrop = LocalCanvasBackdrop.current
    val spec = resolveContainerGlassSpec(LocalGlassClarity.current, colors.isDark)
    val surfaceTint = Color(0xFF081B36).copy(alpha = if (colors.isDark) 0.24f else 0.055f)

    return if (backdrop != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        this.drawBackdrop(
            backdrop = backdrop,
            shape = { shape },
            shadow = null,
            highlight = {
                Highlight(
                    width = 0.70.dp,
                    blurRadius = 1.5.dp,
                    alpha = 1f,
                    style = OpticalGlassHighlightStyle(
                        intensity = if (colors.isDark) 0.22f else 0.40f,
                    ),
                )
            },
            effects = {
                vibrancy()
                blur((spec.blurDp * 0.6f).toPx())
                lens(
                    refractionHeight = (spec.refractionHeightDp * 0.64f).toPx(),
                    refractionAmount = (spec.refractionAmountDp * 0.75f).toPx(),
                    depthEffect = true,
                    chromaticAberration = false,
                )
            },
            onDrawSurface = {
                drawRect(surfaceTint)
                drawRect(glassVolumeSheenBrush(colors.isDark, subtle = true))
            },
        )
    } else {
        this
            .background(surfaceTint, shape)
            .background(glassVolumeSheenBrush(colors.isDark, subtle = true), shape)
            .border(0.6.dp, glassSpecularRimBrush(colors.isDark, subtle = true), shape)
    }
}

@Composable
internal fun Modifier.liquidGlassChrome(
    shape: Shape,
    backdrop: Backdrop? = LocalPageBackdrop.current ?: LocalCanvasBackdrop.current,
    chromaticAberration: Boolean = false,
    refractionMultiplier: Float = 1f,
    tintOverride: Color? = null,
    blurOverrideDp: Dp? = null,
    layerBlock: (GraphicsLayerScope.() -> Unit)? = null,
): Modifier {
    val colors = LocalLegadoColors.current
    val clarity = LocalGlassClarity.current
    val spec = resolveLiquidGlassSpec(clarity, colors.isDark)
    val surfaceTint = tintOverride ?: spec.surfaceColor

    return if (backdrop != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        this.drawBackdrop(
            backdrop = backdrop,
            shape = { shape },
            highlight = {
                Highlight(
                    width = 0.95.dp,
                    blurRadius = 1.6.dp,
                    alpha = 1f,
                    style = OpticalGlassHighlightStyle(
                        intensity = spec.rimAlpha * 1.72f,
                    ),
                )
            },
            innerShadow = {
                InnerShadow(
                    radius = 10.dp,
                    offset = DpOffset(0.dp, 2.dp),
                    color = Color.White.copy(alpha = if (colors.isDark) 0.08f else 0.16f),
                )
            },
            shadow = {
                Shadow(
                    radius = 13.dp,
                    offset = DpOffset(0.dp, 4.dp),
                    color = Color.Black.copy(alpha = spec.shadowAlpha),
                )
            },
            effects = {
                vibrancy()
                blur((blurOverrideDp ?: spec.blurDp).toPx())
                lens(
                    refractionHeight = (spec.refractionHeightDp * refractionMultiplier).toPx(),
                    refractionAmount = (spec.refractionAmountDp * refractionMultiplier).toPx(),
                    depthEffect = true,
                    chromaticAberration = chromaticAberration,
                )
            },
            layerBlock = layerBlock,
            onDrawSurface = {
                drawRect(surfaceTint)
                drawRect(glassVolumeSheenBrush(colors.isDark, subtle = false))
            },
        )
    } else {
        val fallbackTint = if (colors.isDark) {
            Brush.verticalGradient(
                listOf(Color(0xFF222C3D).copy(alpha = 0.88f), Color(0xFF151C28).copy(alpha = 0.86f)),
            )
        } else {
            Brush.verticalGradient(
                listOf(Color.White.copy(alpha = 0.90f), Color(0xFFEEF3FA).copy(alpha = 0.82f)),
            )
        }
        this
            .then(if (layerBlock != null) Modifier.graphicsLayer(layerBlock) else Modifier)
            .glassOuterShadow(shape, 13.dp, 4.dp, Color.Black.copy(alpha = spec.shadowAlpha))
            .then(
                if (tintOverride != null) Modifier.background(tintOverride, shape)
                else Modifier.background(fallbackTint, shape),
            )
            .background(glassVolumeSheenBrush(colors.isDark, subtle = false), shape)
            .border(0.65.dp, glassSpecularRimBrush(colors.isDark, subtle = false), shape)
            .clip(shape)
    }
}

/**
 * Circular Liquid Glass button modeled after BiliPai's AppLiquidGlassBackToTopButton:
 * live refraction, directional specular highlight and elastic press feedback.
 */
@Composable
internal fun LiquidGlassOrbButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    iconSize: Dp = 20.dp,
    badgeDot: Boolean = false,
    enabled: Boolean = true,
    tint: Color = LocalLegadoColors.current.inkPrimary,
    backdrop: Backdrop? = LocalPageBackdrop.current ?: LocalCanvasBackdrop.current,
) {
    val colors = LocalLegadoColors.current
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.90f else 1.0f,
        animationSpec = spring(dampingRatio = 0.56f, stiffness = 560f),
        label = "orbScale",
    )

    Box(
        modifier = modifier
            .size(size)
            .liquidGlassChrome(
                shape = CircleShape,
                backdrop = backdrop,
                chromaticAberration = pressed,
                refractionMultiplier = if (pressed) 1.2f else 0.92f,
                layerBlock = {
                    scaleX = scale
                    scaleY = scale
                },
            )
            .clip(CircleShape)
            .clickable(
                enabled = enabled,
                role = Role.Button,
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onClick()
                },
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = if (enabled) tint else colors.inkTertiary.copy(alpha = 0.54f),
            modifier = Modifier.size(iconSize),
        )
        if (badgeDot) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(9.dp)
                    .size(7.dp)
                    .background(colors.accent, CircleShape)
                    .border(0.6.dp, glassSpecularRimBrush(colors.isDark, subtle = false), CircleShape),
            )
        }
    }
}

// Only the shell is sampled by the moving lens. The foreground is typeset once.
@Composable
internal fun LiquidGlassFloatingDock(
    tabs: List<PrimaryTab>,
    selectedTab: PrimaryTab,
    onSelectTab: (PrimaryTab) -> Unit,
    iconForTab: (PrimaryTab, Boolean) -> ImageVector,
    modifier: Modifier = Modifier,
    pageBackdrop: Backdrop? = LocalPageBackdrop.current,
) {
    val colors = LocalLegadoColors.current
    GlassSelectionBar(
        count = tabs.size, selected = tabs.indexOf(selectedTab), onSelect = { onSelectTab(tabs[it]) },
        modifier = modifier, itemHeight = 58.dp,
        surface = { liquidGlassChrome(CircleShape, backdrop = pageBackdrop) },
    ) { i, active ->
        val tab = tabs[i]
        val tint = if (active) colors.accent else colors.inkPrimary.copy(alpha = 0.76f)
        Icon(iconForTab(tab, active), null, tint = tint, modifier = Modifier.size(21.dp))
        Text(
            tab.label, style = MaterialTheme.typography.labelSmall, color = tint,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium, maxLines = 1,
        )
    }
}

@Composable
internal fun GlassSelectionBar(
    count: Int,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier,
    itemHeight: Dp,
    enabled: Boolean = true,
    surface: @Composable Modifier.() -> Modifier = { liquidGlassPanel(CircleShape, LocalCanvasBackdrop.current) },
    item: @Composable (Int, Boolean) -> Unit,
) {
    require(count > 0)
    val haptic = LocalHapticFeedback.current
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val onChange by rememberUpdatedState(onSelect)
    val current by rememberUpdatedState(selected)
    var drag by remember(count, enabled) { mutableStateOf<Float?>(null) }
    val target = drag ?: selected.coerceIn(0, count - 1).toFloat()
    val position by animateFloatAsState(
        target, spring(dampingRatio = 0.74f, stiffness = if (drag != null) 1350f else 405f),
        label = "selection",
    )
    fun select(index: Int) {
        if (index == current) return
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        onChange(index)
    }
    BoxWithConstraints(
        modifier = modifier.fillMaxWidth().selectableGroup()
            .graphicsLayer { alpha = if (enabled) 1f else 0.58f }
            .pointerInput(count, enabled, rtl) {
                if (!enabled) return@pointerInput
                fun at(x: Float): Float {
                    val start = if (rtl) size.width - x else x
                    return ((start - 4.dp.toPx()) * count / (size.width - 8.dp.toPx()).coerceAtLeast(1f) - 0.5f)
                        .coerceIn(0f, (count - 1).toFloat())
                }
                detectHorizontalDragGestures(
                    onDragStart = { drag = at(it.x) },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        drag = at(change.position.x)
                    },
                    onDragEnd = {
                        drag?.let { select(it.roundToInt()) }
                        drag = null
                    },
                    onDragCancel = { drag = null },
                )
            },
    ) {
        val slot = (maxWidth - 8.dp) / count
        val focus = drag?.roundToInt() ?: selected
        GlassLayer(Modifier.fillMaxWidth(), surface) {
            if (focus in 0 until count) {
                Box(Modifier.matchParentSize().padding(4.dp)) {
                    Box(
                        Modifier.width(slot).fillMaxHeight()
                            .offset { IntOffset((position * slot.toPx()).roundToInt(), 0) }
                            .liquidGlassInset(CircleShape, tint = glassControlTint(selected = true)) {
                                val stretch = (abs(position - target) * 0.12f).coerceAtMost(0.17f)
                                scaleX = 1f + stretch
                                scaleY = 1f - stretch / 3f
                            },
                    )
                }
            }
            Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                repeat(count) { i ->
                    Column(
                        modifier = Modifier.weight(1f).heightIn(min = itemHeight).clip(CircleShape)
                            .selectable(
                                selected = i == selected, enabled = enabled, role = Role.Tab,
                                interactionSource = null, indication = null,
                            ) { select(i) }
                            .padding(horizontal = 3.dp, vertical = 5.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically),
                    ) {
                        item(i, i == focus)
                    }
                }
            }
        }
    }
}

// Record only the parent surface. Descendants never sample the labels or the page behind it.
@Composable
internal fun GlassLayer(
    modifier: Modifier,
    surface: @Composable Modifier.() -> Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val layer = rememberLayerBackdrop()
    Box(modifier, propagateMinConstraints = true) {
        Box(Modifier.matchParentSize().layerBackdrop(layer).surface())
        CompositionLocalProvider(LocalCanvasBackdrop provides layer, LocalPageBackdrop provides null) {
            content()
        }
    }
}

// A cool base leaves room for the highlights on the controls above it.
@Composable
private fun Modifier.liquidGlassPanel(shape: Shape, backdrop: Backdrop?): Modifier {
    val colors = LocalLegadoColors.current
    val spec = resolveLiquidGlassSpec(LocalGlassClarity.current, colors.isDark)
    val tint = if (colors.isDark) spec.surfaceColor else colors.canvasBottom.copy(alpha = spec.surfaceColor.alpha)
    val live = backdrop != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    return liquidGlassChrome(shape, backdrop, tintOverride = if (live) tint else tint.copy(alpha = 0.94f))
}

/**
 * Dual-tier Liquid Glass content container card.
 * Uses soft-blur AGSL refraction + top-lit specular hairline rim + subtle inner luminance.
 */
@Composable
internal fun GallerySurfaceCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(cornerRadius)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (onClick != null && pressed) 0.982f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
        label = "cardScale",
    )

    GlassLayer(
        modifier = modifier.graphicsLayer { scaleX = scale; scaleY = scale },
        surface = { liquidGlassContainer(shape) },
    ) {
        Column(
            modifier = Modifier.clip(shape).then(
                if (onClick != null) Modifier.clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = onClick,
                ) else Modifier,
            ),
            content = content,
        )
    }
}

/**
 * Softly feathers the top and bottom scroll boundaries of a scrollable viewport instead of hard clipping.
 */
internal fun Modifier.verticalFadingEdge(
    topEdgeHeight: Dp = 18.dp,
    bottomEdgeHeight: Dp = 26.dp,
): Modifier = this
    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
    .drawWithContent {
        drawContent()
        val h = size.height
        if (h <= 1f) return@drawWithContent
        val topPx = topEdgeHeight.toPx().coerceIn(0f, h * 0.4f)
        val bottomPx = bottomEdgeHeight.toPx().coerceIn(0f, h * 0.4f)
        if (topPx > 0.5f) {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Transparent, Color.Black),
                    startY = 0f,
                    endY = topPx,
                ),
                size = Size(size.width, topPx),
                blendMode = BlendMode.DstIn,
            )
        }
        if (bottomPx > 0.5f) {
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(Color.Black, Color.Transparent),
                    startY = h - bottomPx,
                    endY = h,
                ),
                topLeft = Offset(0f, h - bottomPx),
                size = Size(size.width, bottomPx),
                blendMode = BlendMode.DstIn,
            )
        }
    }

@Composable
internal fun AmbientGlassScreen(
    content: @Composable BoxScope.() -> Unit,
) {
    val screenCanvasBackdrop = rememberLayerBackdrop()
    Box(modifier = Modifier.fillMaxSize().pointerInput(Unit) { detectTapGestures {} }) {
        AmbientGalleryCanvas(
            modifier = Modifier
                .fillMaxSize()
                .layerBackdrop(screenCanvasBackdrop),
            strength = 0.74f,
        )
        CompositionLocalProvider(
            LocalCanvasBackdrop provides screenCanvasBackdrop,
            LocalPageBackdrop provides null,
        ) {
            Box(
                modifier = Modifier.align(Alignment.TopCenter)
                    .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                    .widthIn(max = 720.dp).fillMaxSize(),
                content = content,
            )
        }
    }
}

@Composable
internal fun GlassActionPill(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    primary: Boolean = false,
    enabled: Boolean = true,
    destructive: Boolean = false,
) {
    val colors = LocalLegadoColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.955f else 1f,
        animationSpec = spring(dampingRatio = 0.7f, stiffness = 500f),
        label = "pillScale",
    )
    val actionColor = if (destructive) colors.danger else colors.accent
    val fg = when {
        !enabled -> colors.inkTertiary
        primary -> colors.onAccent
        else -> colors.inkPrimary
    }

    val control = glassControlTint()
    val tint = when {
        !enabled -> control.copy(alpha = control.alpha * 0.45f)
        primary -> actionColor.copy(alpha = if (colors.isDark) 0.68f else 0.78f)
        else -> control
    }

    Row(
        modifier = modifier
            .heightIn(min = 42.dp)
            .liquidGlassInset(CircleShape, tint = tint) {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .clickable(
                role = Role.Button, enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick,
            )
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(5.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LiquidGlassRefreshIndicator(
    state: PullToRefreshState,
    isRefreshing: Boolean,
    modifier: Modifier = Modifier,
) {
    if (!isRefreshing && state.distanceFraction <= 0.03f) return
    val colors = LocalLegadoColors.current
    val progress = state.distanceFraction.coerceIn(0f, 1.2f)
    val transition = rememberInfiniteTransition(label = "refreshSpin")
    val spinAngle by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 880, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "refreshArcAngle",
    )

    Box(
        modifier = modifier
            .graphicsLayer {
                val active = if (isRefreshing) 1f else progress.coerceIn(0f, 1f)
                alpha = if (isRefreshing) 1f else (progress * 1.4f).coerceIn(0f, 1f)
                val s = if (isRefreshing) 1f else 0.72f + active * 0.28f
                scaleX = s
                scaleY = s
                translationY = if (isRefreshing) 0f else (active - 1f) * 24.dp.toPx()
            }
            .size(38.dp)
            .liquidGlassChrome(
                shape = CircleShape,
                backdrop = LocalCanvasBackdrop.current,
                refractionMultiplier = 0.85f,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(18.dp)) {
            val stroke = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
            drawArc(
                color = colors.accent.copy(alpha = 0.16f),
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                style = stroke,
            )
            drawArc(
                color = colors.accent,
                startAngle = if (isRefreshing) spinAngle - 90f else -90f + progress * 140f,
                sweepAngle = if (isRefreshing) 220f else (progress * 260f).coerceIn(28f, 290f),
                useCenter = false,
                style = stroke,
            )
        }
    }
}

@Composable
internal fun FullScreenTopBar(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    trailing: @Composable BoxScope.() -> Unit = {},
) {
    val colors = LocalLegadoColors.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = LocalPageMetrics.current.gutter, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LiquidGlassOrbButton(
            icon = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = "返回",
            onClick = onBack,
            size = 44.dp,
            iconSize = 20.dp,
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleLarge,
                color = colors.inkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.inkSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        Box(Modifier.padding(start = 6.dp), contentAlignment = Alignment.CenterEnd, content = trailing)
    }
}

internal class GlassModalEntry(
    val key: Any,
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    var onDismiss by mutableStateOf(onDismiss)
    var content by mutableStateOf(content)
}

internal class GlassModalHostState {
    val entries = mutableStateListOf<GlassModalEntry>()
}

internal val LocalGlassModalHost = staticCompositionLocalOf<GlassModalHostState?> { null }

@Composable
internal fun GlassModalHostOverlay(
    host: GlassModalHostState,
    backdrop: Backdrop,
) {
    val colors = LocalLegadoColors.current
    val currentEntry = host.entries.lastOrNull()
    val visible = currentEntry != null

    BackHandler(enabled = visible) {
        currentEntry?.onDismiss?.invoke()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(190)),
            exit = fadeOut(tween(150)),
            modifier = Modifier.fillMaxSize(),
        ) {
            val scrimBrush = Brush.radialGradient(
                colors = if (colors.isDark) {
                    listOf(
                        Color(0xFF040812).copy(alpha = 0.46f),
                        Color(0xFF02040A).copy(alpha = 0.72f),
                    )
                } else {
                    listOf(
                        Color(0xFF0D1729).copy(alpha = 0.19f),
                        Color(0xFF08101E).copy(alpha = 0.38f),
                    )
                },
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(scrimBrush)
                    .pointerInput(currentEntry) {
                        detectTapGestures { currentEntry?.onDismiss?.invoke() }
                    },
            )
        }

        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(200)) + scaleIn(initialScale = 0.94f, animationSpec = tween(220)),
            exit = fadeOut(tween(150)) + scaleOut(targetScale = 0.96f, animationSpec = tween(150)),
            modifier = Modifier
                .align(Alignment.Center)
                .systemBarsPadding()
                .imePadding()
                .padding(horizontal = LocalPageMetrics.current.gutter, vertical = 12.dp),
        ) {
            // Retain the last panel only while AnimatedVisibility plays its exit.
            var previous by remember { mutableStateOf(currentEntry) }
            if (currentEntry != null) SideEffect { previous = currentEntry }
            val active = currentEntry ?: previous ?: return@AnimatedVisibility
            val shape = RoundedCornerShape(28.dp)
            GlassLayer(
                Modifier.widthIn(max = 428.dp).fillMaxWidth()
                    .semantics {
                        dialog()
                        dismiss { currentEntry?.onDismiss?.invoke(); true }
                    }
                    .pointerInput(Unit) { detectTapGestures {} },
                surface = { liquidGlassPanel(shape, backdrop) },
            ) {
                key(active.key) {
                    Column(
                        modifier = Modifier.fillMaxWidth().clip(shape)
                            .padding(if (LocalPageMetrics.current.compact) 16.dp else 20.dp),
                        content = active.content,
                    )
                }
                if (!visible) {
                    Box(Modifier.matchParentSize().pointerInput(Unit) { detectTapGestures {} })
                }
            }
        }
    }
}

@Composable
internal fun GlassDialog(
    onDismiss: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    val host = LocalGlassModalHost.current
    if (host != null) {
        val entryKey = remember { Any() }
        val entry = remember(entryKey) { GlassModalEntry(entryKey, onDismiss, content) }
        SideEffect {
            entry.onDismiss = onDismiss
            entry.content = content
        }
        DisposableEffect(host, entry) {
            host.entries.add(entry)
            onDispose {
                host.entries.remove(entry)
            }
        }
        return
    }

    val shape = RoundedCornerShape(28.dp)
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        CompositionLocalProvider(
            LocalCanvasBackdrop provides null,
            LocalPageBackdrop provides null,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .liquidGlassPanel(shape, backdrop = null)
                        .clip(shape)
                        .padding(20.dp),
                    content = content,
                )
            }
        }
    }
}

@Composable
internal fun GalleryTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else 6,
    leadingIcon: ImageVector? = null,
    trailing: (@Composable () -> Unit)? = null,
    isPassword: Boolean = false,
    enabled: Boolean = true,
    keyboardType: KeyboardType = if (isPassword) KeyboardType.Password else KeyboardType.Text,
    autoFocus: Boolean = false,
    onImeAction: (() -> Unit)? = null,
) {
    val colors = LocalLegadoColors.current
    val shape = RoundedCornerShape(if (singleLine) 18.dp else 20.dp)
    var focused by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    if (autoFocus && enabled) {
        LaunchedEffect(Unit) {
            kotlinx.coroutines.delay(120L)
            runCatching { focusRequester.requestFocus() }
            keyboardController?.show()
        }
    }
    BasicTextField(
        value = value,
        onValueChange = onValueChange,
        enabled = enabled,
        singleLine = singleLine,
        minLines = minLines,
        maxLines = maxLines,
        textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.inkPrimary),
        cursorBrush = androidx.compose.ui.graphics.SolidColor(colors.accent),
        keyboardOptions = KeyboardOptions(
            keyboardType = keyboardType,
            imeAction = if (onImeAction != null) ImeAction.Search else ImeAction.Default,
        ),
        keyboardActions = if (onImeAction != null) {
            KeyboardActions(
                onSearch = {
                    keyboardController?.hide()
                    onImeAction()
                },
            )
        } else KeyboardActions.Default,
        visualTransformation = if (isPassword) {
            androidx.compose.ui.text.input.PasswordVisualTransformation()
        } else androidx.compose.ui.text.input.VisualTransformation.None,
        modifier = modifier.fillMaxWidth()
            .focusRequester(focusRequester)
            .onFocusChanged { focused = it.isFocused }
            .semantics { contentDescription = placeholder },
        decorationBox = { input ->
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 46.dp)
                    .liquidGlassField(shape)
                    .then(if (focused) Modifier.border(1.dp, colors.accent.copy(alpha = 0.45f), shape) else Modifier)
                    .clip(shape)
                    .padding(start = 14.dp, end = if (trailing != null) 4.dp else 14.dp, top = 3.dp, bottom = 3.dp),
                verticalAlignment = if (singleLine) Alignment.CenterVertically else Alignment.Top,
            ) {
                if (leadingIcon != null) {
                    Icon(leadingIcon, null, tint = colors.inkSecondary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(10.dp))
                }
                Box(Modifier.weight(1f).padding(vertical = 9.dp)) {
                    if (value.isEmpty()) {
                        Text(
                            text = placeholder,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.inkTertiary,
                            maxLines = if (singleLine) 1 else 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    input()
                }
                if (trailing != null) {
                    Spacer(Modifier.width(8.dp))
                    trailing()
                }
            }
        },
    )
}
