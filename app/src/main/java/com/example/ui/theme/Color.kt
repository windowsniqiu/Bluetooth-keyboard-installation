package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.example.data.AppThemeColor
import com.example.data.DEFAULT_CUSTOM_COLOR_ARGB
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

// Plain Light Surface Tokens
val PlainBgLight = Color(0xFFF5F6F8)
val PlainSurfaceLight = Color(0xFFFFFFFF)
val PlainSurfaceAltLight = Color(0xFFECEEF2)
val PlainSurfaceHighLight = Color(0xFFE3E6EC)
val PlainBorderLight = Color(0xFFD0D5DD)
val PlainBorderSubtleLight = Color(0xFFE4E7EC)
val PlainTextPrimaryLight = Color(0xFF101828)
val PlainTextSecondaryLight = Color(0xFF667085)

// Plain Dark Surface Tokens
val PlainBgDark = Color(0xFF141619)
val PlainSurfaceDark = Color(0xFF1C1F24)
val PlainSurfaceAltDark = Color(0xFF252930)
val PlainSurfaceHighDark = Color(0xFF2E333B)
val PlainBorderDark = Color(0xFF3E444E)
val PlainBorderSubtleDark = Color(0xFF2B3038)
val PlainTextPrimaryDark = Color(0xFFF2F4F7)
val PlainTextSecondaryDark = Color(0xFF98A2B3)

val PlainConnectedGreen = Color(0xFF15803D)
val PlainConnectedBg = Color(0xFFDCFCE7)
val PlainConnectedGreenDark = Color(0xFF4ADE80)
val PlainConnectedBgDark = Color(0xFF143320)

val PlainErrorRed = Color(0xFFB91C1C)
val PlainErrorBg = Color(0xFFFEE2E2)
val PlainErrorRedDark = Color(0xFFF87171)
val PlainErrorBgDark = Color(0xFF3B1818)

data class ThemeColorPalette(
    val lightPrimary: Color,
    val lightOnPrimary: Color,
    val lightContainer: Color,
    val lightOnContainer: Color,
    val darkPrimary: Color,
    val darkOnPrimary: Color,
    val darkContainer: Color,
    val darkOnContainer: Color,
    val swatchPreview: Color
)

fun paletteFor(
    color: AppThemeColor,
    customColorArgb: Int = DEFAULT_CUSTOM_COLOR_ARGB
): ThemeColorPalette = when (color) {
    AppThemeColor.SLATE -> ThemeColorPalette(
        lightPrimary = Color(0xFF344054),
        lightOnPrimary = Color.White,
        lightContainer = Color(0xFFE2E8F0),
        lightOnContainer = Color(0xFF101828),
        darkPrimary = Color(0xFFD0D5DD),
        darkOnPrimary = Color(0xFF101828),
        darkContainer = Color(0xFF343A46),
        darkOnContainer = Color(0xFFF2F4F7),
        swatchPreview = Color(0xFF475467)
    )
    AppThemeColor.BLUE -> ThemeColorPalette(
        lightPrimary = Color(0xFF1D4ED8),
        lightOnPrimary = Color.White,
        lightContainer = Color(0xFFDBEAFE),
        lightOnContainer = Color(0xFF1E3A8A),
        darkPrimary = Color(0xFF60A5FA),
        darkOnPrimary = Color(0xFF0B1F3A),
        darkContainer = Color(0xFF1E3A5F),
        darkOnContainer = Color(0xFFDBEAFE),
        swatchPreview = Color(0xFF2563EB)
    )
    AppThemeColor.GREEN -> ThemeColorPalette(
        lightPrimary = Color(0xFF15803D),
        lightOnPrimary = Color.White,
        lightContainer = Color(0xFFDCFCE7),
        lightOnContainer = Color(0xFF14532D),
        darkPrimary = Color(0xFF4ADE80),
        darkOnPrimary = Color(0xFF052E16),
        darkContainer = Color(0xFF143D24),
        darkOnContainer = Color(0xFFDCFCE7),
        swatchPreview = Color(0xFF16A34A)
    )
    AppThemeColor.AMBER -> ThemeColorPalette(
        lightPrimary = Color(0xFFB45309),
        lightOnPrimary = Color.White,
        lightContainer = Color(0xFFFEF3C7),
        lightOnContainer = Color(0xFF78350F),
        darkPrimary = Color(0xFFFBBF24),
        darkOnPrimary = Color(0xFF3B1E00),
        darkContainer = Color(0xFF472F0A),
        darkOnContainer = Color(0xFFFEF3C7),
        swatchPreview = Color(0xFFD97706)
    )
    AppThemeColor.INDIGO -> ThemeColorPalette(
        lightPrimary = Color(0xFF4338CA),
        lightOnPrimary = Color.White,
        lightContainer = Color(0xFFE0E7FF),
        lightOnContainer = Color(0xFF312E81),
        darkPrimary = Color(0xFF818CF8),
        darkOnPrimary = Color(0xFF16134A),
        darkContainer = Color(0xFF2A2663),
        darkOnContainer = Color(0xFFE0E7FF),
        swatchPreview = Color(0xFF4F46E5)
    )
    AppThemeColor.CRIMSON -> ThemeColorPalette(
        lightPrimary = Color(0xFFB91C1C),
        lightOnPrimary = Color.White,
        lightContainer = Color(0xFFFEE2E2),
        lightOnContainer = Color(0xFF7F1D1D),
        darkPrimary = Color(0xFFF87171),
        darkOnPrimary = Color(0xFF450A0A),
        darkContainer = Color(0xFF4C1919),
        darkOnContainer = Color(0xFFFEE2E2),
        swatchPreview = Color(0xFFDC2626)
    )
    AppThemeColor.CUSTOM -> buildCustomPalette(Color(customColorArgb))
}

private fun buildCustomPalette(base: Color): ThemeColorPalette {
    val opaqueBase = base.copy(alpha = 1f)
    val (h, s, l) = rgbToHsl(opaqueBase.red, opaqueBase.green, opaqueBase.blue)

    // Ensure readable contrast on both light and dark surfaces while honoring user's hue/saturation
    val lightPrimary = hslToColor(h, s, l.coerceIn(0.24f, 0.48f))
    val lightOnPrimary = if (lightPrimary.luminance() > 0.42f) Color(0xFF101828) else Color.White
    val lightContainer = hslToColor(h, (s * 0.65f).coerceAtMost(0.75f), 0.90f)
    val lightOnContainer = hslToColor(h, s, 0.18f)

    val darkPrimary = hslToColor(h, s.coerceAtMost(0.85f), l.coerceIn(0.60f, 0.78f))
    val darkOnPrimary = if (darkPrimary.luminance() > 0.42f) Color(0xFF101828) else Color.White
    val darkContainer = hslToColor(h, (s * 0.55f).coerceAtMost(0.65f), 0.23f)
    val darkOnContainer = hslToColor(h, (s * 0.7f), 0.91f)

    return ThemeColorPalette(
        lightPrimary = lightPrimary,
        lightOnPrimary = lightOnPrimary,
        lightContainer = lightContainer,
        lightOnContainer = lightOnContainer,
        darkPrimary = darkPrimary,
        darkOnPrimary = darkOnPrimary,
        darkContainer = darkContainer,
        darkOnContainer = darkOnContainer,
        swatchPreview = opaqueBase
    )
}

internal fun rgbToHsl(r: Float, g: Float, b: Float): Triple<Float, Float, Float> {
    val maxC = max(r, max(g, b))
    val minC = min(r, min(g, b))
    val l = (maxC + minC) / 2f
    if (maxC == minC) {
        return Triple(0f, 0f, l)
    }
    val d = maxC - minC
    val s = if (l > 0.5f) d / (2f - maxC - minC) else d / (maxC + minC)
    val h = when (maxC) {
        r -> ((g - b) / d + (if (g < b) 6f else 0f)) * 60f
        g -> ((b - r) / d + 2f) * 60f
        else -> ((r - g) / d + 4f) * 60f
    }
    return Triple((h + 360f) % 360f, s.coerceIn(0f, 1f), l.coerceIn(0f, 1f))
}

internal fun hslToColor(h: Float, s: Float, l: Float): Color {
    val c = (1f - abs(2f * l - 1f)) * s
    val x = c * (1f - abs((h / 60f) % 2f - 1f))
    val m = l - c / 2f
    val (r1, g1, b1) = when {
        h < 60f -> Triple(c, x, 0f)
        h < 120f -> Triple(x, c, 0f)
        h < 180f -> Triple(0f, c, x)
        h < 240f -> Triple(0f, x, c)
        h < 300f -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
    return Color(
        red = (r1 + m).coerceIn(0f, 1f),
        green = (g1 + m).coerceIn(0f, 1f),
        blue = (b1 + m).coerceIn(0f, 1f),
        alpha = 1f
    )
}
