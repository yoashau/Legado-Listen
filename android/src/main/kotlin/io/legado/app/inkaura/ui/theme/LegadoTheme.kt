// SPDX-License-Identifier: GPL-3.0-only
package io.legado.app.inkaura.ui.theme

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kyant.backdrop.Backdrop
import io.legado.app.inkaura.model.GlassClarityPreset
import io.legado.app.inkaura.model.ThemeMode

@Immutable
data class LegadoColors(
    val isDark: Boolean,
    val canvasTop: Color,
    val canvasMid: Color,
    val canvasBottom: Color,
    val inkPrimary: Color,
    val inkSecondary: Color,
    val inkTertiary: Color,
    val accent: Color,
    val accentSoft: Color,
    val onAccent: Color,
    val cardSurface: Color,
    val cardBorder: Color,
    val hairline: Color,
    val danger: Color,
    val success: Color,
    val warning: Color,
) {
    val canvasBrush: Brush
        get() = Brush.verticalGradient(listOf(canvasTop, canvasMid, canvasBottom))
}

val LightLegadoColors = LegadoColors(
    isDark = false,
    canvasTop = Color(0xFFF4F7FC),
    canvasMid = Color(0xFFE9EFF7),
    canvasBottom = Color(0xFFDFE8F4),
    inkPrimary = Color(0xFF141B24),
    inkSecondary = Color(0xFF566374),
    inkTertiary = Color(0xFF627389),
    accent = Color(0xFF255E9D),
    accentSoft = Color(0xFF255E9D).copy(alpha = 0.12f),
    onAccent = Color(0xFFFFFFFF),
    cardSurface = Color(0xFFFFFFFF).copy(alpha = 0.34f),
    cardBorder = Color(0xFFFFFFFF).copy(alpha = 0.45f),
    hairline = Color(0xFF141B24).copy(alpha = 0.08f),
    danger = Color(0xFFC94A4A),
    success = Color(0xFF2E8555),
    warning = Color(0xFFB87624),
)

val DarkLegadoColors = LegadoColors(
    isDark = true,
    canvasTop = Color(0xFF141C2A),
    canvasMid = Color(0xFF0F1520),
    canvasBottom = Color(0xFF090E17),
    inkPrimary = Color(0xFFEDF2FA),
    inkSecondary = Color(0xFF9BA7B8),
    inkTertiary = Color(0xFF91A0B7),
    accent = Color(0xFF91BEFF),
    accentSoft = Color(0xFF91BEFF).copy(alpha = 0.16f),
    onAccent = Color(0xFF07111E),
    cardSurface = Color(0xFF1A2230).copy(alpha = 0.64f),
    cardBorder = Color(0xFFFFFFFF).copy(alpha = 0.13f),
    hairline = Color(0xFFFFFFFF).copy(alpha = 0.09f),
    danger = Color(0xFFE36B6B),
    success = Color(0xFF4EB87A),
    warning = Color(0xFFE09E46),
)

val LocalLegadoColors = staticCompositionLocalOf { LightLegadoColors }
val LocalGlassClarity = staticCompositionLocalOf { GlassClarityPreset.BALANCED }
val LocalPageBackdrop = staticCompositionLocalOf<Backdrop?> { null }
val LocalCanvasBackdrop = staticCompositionLocalOf<Backdrop?> { null }

private val LegadoTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.5).sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.2).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 25.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 21.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 10.sp,
        lineHeight = 13.sp,
    ),
)

@Composable
fun LegadoTheme(
    themeMode: ThemeMode,
    glassClarity: GlassClarityPreset,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val colors = if (isDark) DarkLegadoColors else LightLegadoColors
    val materialScheme = if (isDark) {
        darkColorScheme(
            primary = colors.accent,
            onPrimary = colors.onAccent,
            background = colors.canvasMid,
            surface = colors.cardSurface,
            onBackground = colors.inkPrimary,
            onSurface = colors.inkPrimary,
            error = colors.danger,
        )
    } else {
        lightColorScheme(
            primary = colors.accent,
            onPrimary = colors.onAccent,
            background = colors.canvasMid,
            surface = colors.cardSurface,
            onBackground = colors.inkPrimary,
            onSurface = colors.inkPrimary,
            error = colors.danger,
        )
    }
    val metrics = PageMetrics.forWidth(LocalConfiguration.current.screenWidthDp.dp)

    CompositionLocalProvider(
        LocalLegadoColors provides colors,
        LocalGlassClarity provides glassClarity,
        LocalPageMetrics provides metrics,
    ) {
        MaterialTheme(
            colorScheme = materialScheme,
            typography = LegadoTypography,
            content = content,
        )
    }
}

/**
 * Glass samples one moving light field. A static wash is used without runtime shaders.
 */
@Composable
internal fun AmbientGalleryCanvas(
    modifier: Modifier = Modifier,
    strength: Float = 1f,
) {
    val colors = LocalLegadoColors.current
    if (android.os.Build.VERSION.SDK_INT >= 33) {
        Iridescence(modifier, strength)
        return
    }
    val aura1 = if (colors.isDark) Color(0xFF53667F) else Color(0xFF8D9FB1)
    val aura2 = if (colors.isDark) Color(0xFF1B232F) else Color.White
    Canvas(
        modifier = modifier.background(colors.canvasBrush),
    ) {
        val maxDim = size.maxDimension.coerceAtLeast(1f)
        val w = size.width
        val h = size.height

        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    aura1.copy(alpha = if (colors.isDark) 0.31f else 0.34f),
                    Color.Transparent,
                ),
                center = Offset(w * 0.14f, h * 0.12f),
                radius = maxDim * 0.72f,
            ),
        )
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    aura2.copy(alpha = if (colors.isDark) 0.26f else 0.29f),
                    Color.Transparent,
                ),
                center = Offset(w * 0.88f, h * 0.38f),
                radius = maxDim * 0.68f,
            ),
        )
        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(
                    aura1.copy(alpha = if (colors.isDark) 0.23f else 0.26f),
                    Color.Transparent,
                ),
                center = Offset(w * 0.30f, h * 0.88f),
                radius = maxDim * 0.75f,
            ),
        )
    }
}
