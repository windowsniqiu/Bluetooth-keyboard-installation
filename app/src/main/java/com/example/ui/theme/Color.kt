package com.example.ui.theme

import androidx.compose.ui.graphics.Color
import com.example.data.AppThemeColor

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

fun paletteFor(color: AppThemeColor): ThemeColorPalette = when (color) {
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
}
