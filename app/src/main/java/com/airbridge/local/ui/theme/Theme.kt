package com.airbridge.local.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color

// iOS system colours: the AirDrop look in Light, the same names in Dark.
val AppleBlue = Color(0xFF007AFF)
val AppleBlueDark = Color(0xFF0A84FF)
val AppleGreen = Color(0xFF34C759)
val AppleGreenDark = Color(0xFF30D158)
val AppleAmber = Color(0xFFFF9500)
val AppleAmberDark = Color(0xFFFF9F0A)
val AppleRed = Color(0xFFFF3B30)
val AppleRedDark = Color(0xFFFF453A)

/** The grouped background, card, hairline and text of the iOS look. */
object ApplePalette {
    val LightBackground = Color(0xFFF2F2F7)
    val LightWash = Color(0xFFE5F1FF)
    val LightCard = Color(0xCCFFFFFF) // white, 80%
    val LightHairline = Color(0x1A3C3C43) // rgba(60, 60, 67, 0.10)
    val LightText = Color(0xFF1C1C1E)
    val LightSecondary = Color(0xFF6E6E73)
    val LightTertiary = Color(0xFF8E8E93)
    val LightTrack = Color(0xFFE5E5EA)

    val DarkBackground = Color(0xFF000000)
    val DarkCard = Color(0xFF1C1C1E)
    val DarkHairline = Color(0x33FFFFFF)
    val DarkText = Color(0xFFFFFFFF)
    val DarkSecondary = Color(0xFF8E8E93)
    val DarkTrack = Color(0xFF2C2C2E)
}

private val LightColors = lightColorScheme(
    primary = AppleBlue,
    onPrimary = Color.White,
    secondary = AppleGreen,
    tertiary = AppleAmber,
    error = AppleRed,
    background = ApplePalette.LightBackground,
    onBackground = ApplePalette.LightText,
    surface = Color.White,
    onSurface = ApplePalette.LightText,
    surfaceVariant = ApplePalette.LightTrack,
    onSurfaceVariant = ApplePalette.LightSecondary
)

private val DarkColors = darkColorScheme(
    primary = AppleBlueDark,
    onPrimary = Color.White,
    secondary = AppleGreenDark,
    tertiary = AppleAmberDark,
    error = AppleRedDark,
    background = ApplePalette.DarkBackground,
    onBackground = ApplePalette.DarkText,
    surface = ApplePalette.DarkCard,
    onSurface = ApplePalette.DarkText,
    surfaceVariant = ApplePalette.DarkTrack,
    onSurfaceVariant = ApplePalette.DarkSecondary
)

@Composable
fun AirBridgeTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColors else LightColors
    MaterialTheme(colorScheme = colorScheme) {
        // Text and icons outside a Surface would fall back to black: give the
        // whole tree the readable colour of the background instead.
        CompositionLocalProvider(
            LocalContentColor provides colorScheme.onBackground,
            content = content
        )
    }
}

/** Readable green text: the bright iOS green only passes contrast on dark backgrounds. */
@Composable
fun successTextColor(): Color = if (isSystemInDarkTheme()) AppleGreen else Color(0xFF1B7F37)
