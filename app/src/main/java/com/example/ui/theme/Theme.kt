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

private val VibeDarkColorScheme = darkColorScheme(
    primary = VibeViolet,
    onPrimary = Color.White,
    primaryContainer = VibeVioletDeep,
    onPrimaryContainer = VibeTextPrimaryDark,
    secondary = VibeMagenta,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF3A1D54),
    onSecondaryContainer = Color(0xFFF6D9FF),
    tertiary = VibeCyan,
    onTertiary = Color(0xFF062030),
    background = VibeObsidian,
    onBackground = VibeTextPrimaryDark,
    surface = VibeNightSurface,
    onSurface = VibeTextPrimaryDark,
    surfaceVariant = VibeCardDark,
    onSurfaceVariant = VibeTextSecondaryDark,
    surfaceContainerLowest = VibeObsidian,
    surfaceContainerLow = VibeNightSurface,
    surfaceContainer = VibeCardDark,
    surfaceContainerHigh = VibeElevatedDark,
    surfaceContainerHighest = Color(0xFF2F2847),
    outline = VibeBorderDark,
    outlineVariant = Color(0xFF241E36),
    error = VibeErrorDark,
    onError = Color(0xFF3B0813),
)

private val VibeLightColorScheme = lightColorScheme(
    primary = VibeLightPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE9DDFF),
    onPrimaryContainer = Color(0xFF24005A),
    secondary = Color(0xFFC026D3),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFAE8FF),
    onSecondaryContainer = Color(0xFF4A044E),
    tertiary = Color(0xFF0284C7),
    onTertiary = Color.White,
    background = VibeLightBg,
    onBackground = VibeTextPrimaryLight,
    surface = VibeLightSurface,
    onSurface = VibeTextPrimaryLight,
    surfaceVariant = VibeLightCard,
    onSurfaceVariant = VibeTextSecondaryLight,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = VibeLightBg,
    surfaceContainer = VibeLightCard,
    surfaceContainerHigh = Color(0xFFE4DDF5),
    surfaceContainerHighest = Color(0xFFDAD0EE),
    outline = VibeLightBorder,
    outlineVariant = Color(0xFFEBE4F9),
    error = VibeErrorLight,
    onError = Color.White,
)

private val VibeShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun VibeTheme(
    themeMode: String = "dark",
    isBengali: Boolean = false,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        "light" -> false
        "system" -> isSystemInDarkTheme()
        else -> true
    }
    MaterialTheme(
        colorScheme = if (useDark) VibeDarkColorScheme else VibeLightColorScheme,
        typography = buildVibeTypography(isBengali = isBengali),
        shapes = VibeShapes,
        content = content
    )
}
