package com.airbridge.local.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val AppleBlue = Color(0xFF007AFF)
val AppleBlueDark = Color(0xFF0A84FF)
val AppleGreen = Color(0xFF34C759)
val AppleRed = Color(0xFFFF3B30)

private val LightColors = lightColorScheme(
    primary = AppleBlue,
    onPrimary = Color.White,
    secondary = AppleGreen,
    error = AppleRed,
    background = Color(0xFFF2F5FA),
    onBackground = Color(0xFF0F172A),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFE9EEF5),
    onSurfaceVariant = Color(0xFF526072)
)

private val DarkColors = darkColorScheme(
    primary = AppleBlueDark,
    onPrimary = Color.White,
    secondary = AppleGreen,
    error = Color(0xFFFF453A),
    background = Color(0xFF090D16),
    onBackground = Color(0xFFF8FAFC),
    surface = Color(0xFF161B26),
    onSurface = Color(0xFFF8FAFC),
    surfaceVariant = Color(0xFF222938),
    onSurfaceVariant = Color(0xFF98A2B3)
)

@Composable
fun AirBridgeTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content
    )
}
