package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.AppThemeColor
import com.example.data.AppThemeMode
import com.example.data.DEFAULT_CUSTOM_COLOR_ARGB

val DeckShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(8.dp),
    large = RoundedCornerShape(10.dp),
    extraLarge = RoundedCornerShape(14.dp)
)

@Composable
fun BlueDeckTheme(
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    themeColor: AppThemeColor = AppThemeColor.SLATE,
    customThemeColorArgb: Int = DEFAULT_CUSTOM_COLOR_ARGB,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
    }

    val palette = paletteFor(themeColor, customThemeColorArgb)

    val colorScheme = if (isDark) {
        darkColorScheme(
            primary = palette.darkPrimary,
            onPrimary = palette.darkOnPrimary,
            primaryContainer = palette.darkContainer,
            onPrimaryContainer = palette.darkOnContainer,
            secondary = PlainTextSecondaryDark,
            onSecondary = Color(0xFF101828),
            secondaryContainer = PlainSurfaceAltDark,
            onSecondaryContainer = PlainTextPrimaryDark,
            tertiary = PlainConnectedGreenDark,
            onTertiary = Color(0xFF052E16),
            tertiaryContainer = PlainConnectedBgDark,
            onTertiaryContainer = Color(0xFFBBF7D0),
            error = PlainErrorRedDark,
            onError = Color(0xFF450A0A),
            errorContainer = PlainErrorBgDark,
            onErrorContainer = Color(0xFFFECACA),
            background = PlainBgDark,
            onBackground = PlainTextPrimaryDark,
            surface = PlainSurfaceDark,
            onSurface = PlainTextPrimaryDark,
            surfaceVariant = PlainSurfaceAltDark,
            onSurfaceVariant = PlainTextSecondaryDark,
            surfaceContainerLowest = PlainBgDark,
            surfaceContainerLow = PlainSurfaceDark,
            surfaceContainer = PlainSurfaceAltDark,
            surfaceContainerHigh = PlainSurfaceHighDark,
            surfaceContainerHighest = Color(0xFF383E48),
            outline = PlainBorderDark,
            outlineVariant = PlainBorderSubtleDark
        )
    } else {
        lightColorScheme(
            primary = palette.lightPrimary,
            onPrimary = palette.lightOnPrimary,
            primaryContainer = palette.lightContainer,
            onPrimaryContainer = palette.lightOnContainer,
            secondary = Color(0xFF475467),
            onSecondary = Color.White,
            secondaryContainer = PlainSurfaceAltLight,
            onSecondaryContainer = PlainTextPrimaryLight,
            tertiary = PlainConnectedGreen,
            onTertiary = Color.White,
            tertiaryContainer = PlainConnectedBg,
            onTertiaryContainer = Color(0xFF14532D),
            error = PlainErrorRed,
            onError = Color.White,
            errorContainer = PlainErrorBg,
            onErrorContainer = Color(0xFF7F1D1D),
            background = PlainBgLight,
            onBackground = PlainTextPrimaryLight,
            surface = PlainSurfaceLight,
            onSurface = PlainTextPrimaryLight,
            surfaceVariant = PlainSurfaceAltLight,
            onSurfaceVariant = PlainTextSecondaryLight,
            surfaceContainerLowest = PlainSurfaceLight,
            surfaceContainerLow = PlainBgLight,
            surfaceContainer = PlainSurfaceAltLight,
            surfaceContainerHigh = PlainSurfaceHighLight,
            surfaceContainerHighest = Color(0xFFD8DCE3),
            outline = PlainBorderLight,
            outlineVariant = PlainBorderSubtleLight
        )
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = DeckShapes,
        content = content
    )
}
