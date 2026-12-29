package com.wangyicha.ipcheck.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val LightColors = lightColorScheme(
    primary = OceanPrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD3EEF9),
    onPrimaryContainer = OceanDeep,
    secondary = OceanBright,
    onSecondary = Color.White,
    background = OceanSand,
    onBackground = OceanInk,
    surface = OceanCard,
    onSurface = OceanInk,
    surfaceVariant = Color(0xFFE4EEF4),
    onSurfaceVariant = OceanMuted,
    outline = Color(0xFFB7C9D4),
)

private val DarkColors = darkColorScheme(
    primary = OceanFoam,
    onPrimary = OceanDeep,
    primaryContainer = Color(0xFF0E4C6C),
    onPrimaryContainer = Color(0xFFD7F3FF),
    secondary = OceanBright,
    onSecondary = Color.White,
    background = DarkBg,
    onBackground = DarkInk,
    surface = DarkSurface,
    onSurface = DarkInk,
    surfaceVariant = DarkCard,
    onSurfaceVariant = Color(0xFFB7CDD9),
    outline = Color(0xFF3C5A6C),
)

@Composable
fun WangYiChaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = WangYiChaTypography,
        content = content,
    )
}
