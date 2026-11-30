package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColorScheme = lightColorScheme(
    primary = SaffronPrimary,
    onPrimary = Color.White,
    primaryContainer = SaffronContainer,
    onPrimaryContainer = OnSaffronContainer,
    secondary = DeepTealSecondary,
    onSecondary = Color.White,
    secondaryContainer = DeepTealContainer,
    onSecondaryContainer = OnDeepTealContainer,
    tertiary = SafeEmeraldGreen,
    onTertiary = Color.White,
    tertiaryContainer = SafeEmeraldContainer,
    onTertiaryContainer = Color(0xFF052912),
    error = ScamAlertRed,
    onError = Color.White,
    errorContainer = ScamAlertContainer,
    onErrorContainer = Color(0xFF410002),
    background = WarmCreamBackground,
    onBackground = Color(0xFF1A1614),
    surface = WarmSurface,
    onSurface = Color(0xFF1A1614),
    surfaceVariant = WarmSurfaceVariant,
    onSurfaceVariant = Color(0xFF453C36)
)

private val DarkHighContrastColorScheme = darkColorScheme(
    primary = SaffronBright,
    onPrimary = Color(0xFF2B0E00),
    primaryContainer = Color(0xFF8C3900),
    onPrimaryContainer = Color(0xFFFFDBC7),
    secondary = Color(0xFF6CE3E8),
    onSecondary = Color(0xFF003638),
    secondaryContainer = DeepTealSecondary,
    onSecondaryContainer = Color(0xFFB7F4F7),
    tertiary = Color(0xFF75E69B),
    onTertiary = Color(0xFF00391A),
    error = Color(0xFFFF897D),
    onError = Color(0xFF690005),
    background = DarkTealBackground,
    onBackground = Color(0xFFF6F8F8),
    surface = DarkTealSurface,
    onSurface = Color(0xFFF6F8F8),
    surfaceVariant = DarkTealSurfaceVariant,
    onSurfaceVariant = Color(0xFFD5E4E5)
)

@Composable
fun SaathiTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    highContrast: Boolean = false,
    textScaleMultiplier: Float = 1.0f,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme || highContrast) {
        DarkHighContrastColorScheme
    } else {
        LightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = saathiTypography(textScaleMultiplier),
        content = content
    )
}
