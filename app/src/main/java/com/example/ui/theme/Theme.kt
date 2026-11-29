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

private val PlainLightColorScheme = lightColorScheme(
    primary = PlainPrimaryLight,
    onPrimary = Color.White,
    primaryContainer = PlainPrimaryContainerLight,
    onPrimaryContainer = PlainTextPrimaryLight,
    secondary = PlainSecondaryLight,
    onSecondary = Color.White,
    secondaryContainer = PlainSecondaryContainerLight,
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

private val PlainDarkColorScheme = darkColorScheme(
    primary = PlainPrimaryDark,
    onPrimary = Color(0xFF101828),
    primaryContainer = PlainPrimaryContainerDark,
    onPrimaryContainer = PlainTextPrimaryDark,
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

val DeckShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(8.dp),
    large = RoundedCornerShape(10.dp),
    extraLarge = RoundedCornerShape(14.dp)
)

@Composable
fun BlueDeckTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) PlainDarkColorScheme else PlainLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = DeckShapes,
        content = content
    )
}
