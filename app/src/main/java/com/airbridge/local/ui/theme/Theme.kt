package com.airbridge.local.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Restrained functional Emerald accent on neutral Obsidian Zinc / Crisp Alabaster canvases.
val AirBridgeEmerald = Color(0xFF10B981)
val AirBridgeEmeraldDark = Color(0xFF10B981)
val AirBridgeEmeraldDeep = Color(0xFF059669)
val AirBridgeEmeraldTextLight = Color(0xFF047857)
val AirBridgeEmeraldTextDark = Color(0xFF34D399)
val AirBridgeEmeraldOnFill = Color(0xFF042117)

// Kept exported for compatibility with existing call sites; mapped to disciplined tokens.
val AppleBlue = AirBridgeEmerald
val AppleBlueDark = AirBridgeEmerald
val AppleGreen = AirBridgeEmerald
val AppleGreenDark = AirBridgeEmerald
val AppleAmber = Color(0xFFF59E0B)
val AppleAmberDark = Color(0xFFF59E0B)
val AppleRed = Color(0xFFEF4444)
val AppleRedDark = Color(0xFFEF4444)

/** Apple HIG & Linear neutral palette: Crisp Alabaster (Light) and Obsidian Zinc (Dark). */
object LinearPalette {
    val LightCanvas = Color(0xFFFAFAFA)
    val LightCard = Color(0xFFFFFFFF)
    val LightSub = Color(0xFFF4F4F5)
    val LightHairline = Color(0x0F000000)       // rgba(0, 0, 0, 0.06)
    val LightHairlineStrong = Color(0x14000000) // rgba(0, 0, 0, 0.08)
    val LightText = Color(0xFF09090B)
    val LightSecondary = Color(0xFF52525B)
    val LightMuted = Color(0xFF71717A)

    val DarkCanvas = Color(0xFF09090B)
    val DarkCard = Color(0xFF111113)
    val DarkSub = Color(0xFF18181B)
    val DarkHairline = Color(0x14FFFFFF)        // rgba(255, 255, 255, 0.08)
    val DarkHairlineStrong = Color(0x1FFFFFFF)  // rgba(255, 255, 255, 0.12)
    val DarkText = Color(0xFFFAFAFA)
    val DarkSecondary = Color(0xFFA1A1AA)
    val DarkMuted = Color(0xFF71717A)
}

/** Legacy alias kept exported so no external reference breaks. */
object ApplePalette {
    val LightBackground = LinearPalette.LightCanvas
    val LightWash = LinearPalette.LightSub
    val LightCard = LinearPalette.LightCard
    val LightHairline = LinearPalette.LightHairline
    val LightText = LinearPalette.LightText
    val LightSecondary = LinearPalette.LightSecondary
    val LightTertiary = LinearPalette.LightMuted
    val LightTrack = LinearPalette.LightSub

    val DarkBackground = LinearPalette.DarkCanvas
    val DarkCard = LinearPalette.DarkCard
    val DarkHairline = LinearPalette.DarkHairline
    val DarkText = LinearPalette.DarkText
    val DarkSecondary = LinearPalette.DarkSecondary
    val DarkTrack = LinearPalette.DarkSub
}

/** Precision typography scale inspired by SF Pro / Inter with tabular metrics. */
private val AirBridgeTypography = Typography(
    displayMedium = TextStyle(
        fontSize = 42.sp,
        lineHeight = 46.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-1.4).sp,
        fontFeatureSettings = "tnum"
    ),
    headlineMedium = TextStyle(
        fontSize = 26.sp,
        lineHeight = 32.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.6).sp
    ),
    headlineSmall = TextStyle(
        fontSize = 22.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.5).sp
    ),
    titleLarge = TextStyle(
        fontSize = 20.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.4).sp
    ),
    titleMedium = TextStyle(
        fontSize = 17.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.3).sp
    ),
    titleSmall = TextStyle(
        fontSize = 15.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.2).sp
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Normal,
        letterSpacing = (-0.1).sp
    ),
    bodySmall = TextStyle(
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Normal,
        letterSpacing = (-0.05).sp
    ),
    labelLarge = TextStyle(
        fontSize = 14.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.1).sp
    ),
    labelMedium = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.sp
    ),
    labelSmall = TextStyle(
        fontSize = 11.5.sp,
        lineHeight = 15.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.05.sp
    )
)

private val LightColors = lightColorScheme(
    primary = AirBridgeEmeraldDeep,
    onPrimary = Color.White,
    secondary = AirBridgeEmerald,
    onSecondary = AirBridgeEmeraldOnFill,
    tertiary = AppleAmber,
    error = AppleRed,
    background = LinearPalette.LightCanvas,
    onBackground = LinearPalette.LightText,
    surface = LinearPalette.LightCard,
    onSurface = LinearPalette.LightText,
    surfaceVariant = LinearPalette.LightSub,
    onSurfaceVariant = LinearPalette.LightSecondary,
    outline = LinearPalette.LightHairline,
    outlineVariant = LinearPalette.LightHairlineStrong
)

private val DarkColors = darkColorScheme(
    primary = AirBridgeEmerald,
    onPrimary = AirBridgeEmeraldOnFill,
    secondary = AirBridgeEmerald,
    onSecondary = AirBridgeEmeraldOnFill,
    tertiary = AppleAmberDark,
    error = AppleRedDark,
    background = LinearPalette.DarkCanvas,
    onBackground = LinearPalette.DarkText,
    surface = LinearPalette.DarkCard,
    onSurface = LinearPalette.DarkText,
    surfaceVariant = LinearPalette.DarkSub,
    onSurfaceVariant = LinearPalette.DarkSecondary,
    outline = LinearPalette.DarkHairline,
    outlineVariant = LinearPalette.DarkHairlineStrong
)

@Composable
fun AirBridgeTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColors else LightColors
    MaterialTheme(colorScheme = colorScheme, typography = AirBridgeTypography) {
        CompositionLocalProvider(
            LocalContentColor provides colorScheme.onBackground,
            content = content
        )
    }
}

/** Accessible emerald text tuned per theme against Crisp Alabaster / Obsidian Zinc. */
@Composable
fun successTextColor(): Color =
    if (isSystemInDarkTheme()) AirBridgeEmeraldTextDark else AirBridgeEmeraldTextLight
