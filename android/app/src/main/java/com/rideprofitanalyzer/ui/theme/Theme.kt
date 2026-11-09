package com.rideprofitanalyzer.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColors = darkColorScheme(
    primary = BrandColors.Violet,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF2A2160),
    onPrimaryContainer = Color(0xFFE4DEFF),
    secondary = BrandColors.Cyan,
    onSecondary = Color(0xFF00222A),
    background = BrandColors.Ink950,
    onBackground = BrandColors.Fog100,
    surface = BrandColors.Ink950,
    onSurface = BrandColors.Fog100,
    surfaceVariant = BrandColors.Ink800,
    onSurfaceVariant = BrandColors.Fog300,
    surfaceContainerLowest = Color(0xFF07080A),
    surfaceContainerLow = BrandColors.Ink900,
    surfaceContainer = BrandColors.Ink850,
    surfaceContainerHigh = BrandColors.Ink800,
    surfaceContainerHighest = BrandColors.Ink750,
    outline = BrandColors.Ink600,
    outlineVariant = BrandColors.Ink700,
    error = Color(0xFFFF5A5F),
    onError = Color.White,
)

private val LightColors = lightColorScheme(
    primary = BrandColors.VioletLightMode,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE7E1FF),
    onPrimaryContainer = Color(0xFF1E1052),
    secondary = Color(0xFF0891B2),
    onSecondary = Color.White,
    background = BrandColors.Paper,
    onBackground = BrandColors.Ink950,
    surface = BrandColors.Paper,
    onSurface = BrandColors.Ink950,
    surfaceVariant = Color(0xFFE9ECF1),
    onSurfaceVariant = BrandColors.Slate500,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color(0xFFF0F2F5),
    surfaceContainerHighest = Color(0xFFE9ECF1),
    outline = Color(0xFFC9CED6),
    outlineVariant = Color(0xFFE3E6EB),
    error = Color(0xFFD92D20),
    onError = Color.White,
)

/**
 * RideProfit theme. Uses the brand palette rather than Material You dynamic
 * colour, so the app looks the same on every phone. Follows the system
 * light/dark setting; dark is the primary design (night driving).
 */
@Composable
fun RideProfitTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = RideProfitTypography,
        content = content,
    )
}
