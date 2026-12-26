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

// Native Apple iOS accents: vibrant Emerald for Send/primary fills, iOS Green for live radar waves.
val AirBridgeEmerald = Color(0xFF10B981)
val AirBridgeEmeraldDark = Color(0xFF10B981)
val AirBridgeEmeraldDeep = Color(0xFF059669)
val AirBridgeIosGreen = Color(0xFF30D158)
val AirBridgeEmeraldTextLight = Color(0xFF047857)
val AirBridgeEmeraldTextDark = Color(0xFF30D158)
val AirBridgeEmeraldOnFill = Color.White

// Kept exported for compatibility with existing call sites; mapped to iOS system tokens.
val AppleBlue = AirBridgeEmerald
val AppleBlueDark = AirBridgeEmerald
val AppleGreen = AirBridgeIosGreen
val AppleGreenDark = AirBridgeIosGreen
val AppleAmber = Color(0xFFFF9F0A)
val AppleAmberDark = Color(0xFFFF9F0A)
val AppleRed = Color(0xFFFF3B30)
val AppleRedDark = Color(0xFFFF453A)

/** Native Apple iOS palette (AirDrop, Control Center iOS 18, Apple Wallet). */
object IosPalette {
    val LightCanvas = Color(0xFFF2F2F7)
    val LightCard = Color(0xFFFFFFFF)
    val LightSub = Color(0xFFE5E5EA)
    val LightInset = Color(0xFFF2F2F7)
    val LightSeparator = Color(0x1F3C3C43)      // rgba(60, 60, 67, 0.12)
    val LightText = Color(0xFF000000)
    val LightSecondary = Color(0xFF6C6C70)
    val LightMuted = Color(0xFF8E8E93)

    val DarkCanvas = Color(0xFF000000)
    val DarkCard = Color(0xFF1C1C1E)
    val DarkSub = Color(0xFF2C2C2E)
    val DarkThumb = Color(0xFF3A3A3C)
    val DarkSeparator = Color(0x5C545458)       // rgba(84, 84, 88, 0.36)
    val DarkText = Color(0xFFFFFFFF)
    val DarkSecondary = Color(0xFF8E8E93)
    val DarkMuted = Color(0xFF636366)
}

/** Compatibility aliases pointing to IosPalette so no call site breaks. */
object LinearPalette {
    val LightCanvas = IosPalette.LightCanvas
    val LightCard = IosPalette.LightCard
    val LightSub = IosPalette.LightSub
    val LightHairline = Color.Transparent
    val LightHairlineStrong = Color.Transparent
    val LightText = IosPalette.LightText
    val LightSecondary = IosPalette.LightSecondary
    val LightMuted = IosPalette.LightMuted

    val DarkCanvas = IosPalette.DarkCanvas
    val DarkCard = IosPalette.DarkCard
    val DarkSub = IosPalette.DarkSub
    val DarkHairline = Color.Transparent
    val DarkHairlineStrong = Color.Transparent
    val DarkText = IosPalette.DarkText
    val DarkSecondary = IosPalette.DarkSecondary
    val DarkMuted = IosPalette.DarkMuted
}

object ApplePalette {
    val LightBackground = IosPalette.LightCanvas
    val LightWash = IosPalette.LightSub
    val LightCard = IosPalette.LightCard
    val LightHairline = Color.Transparent
    val LightText = IosPalette.LightText
    val LightSecondary = IosPalette.LightSecondary
    val LightTertiary = IosPalette.LightMuted
    val LightTrack = IosPalette.LightSub

    val DarkBackground = IosPalette.DarkCanvas
    val DarkCard = IosPalette.DarkCard
    val DarkHairline = Color.Transparent
    val DarkText = IosPalette.DarkText
    val DarkSecondary = IosPalette.DarkSecondary
    val DarkTrack = IosPalette.DarkSub
}

/** SF Pro-inspired optical hierarchy with tabular numerals for transfer telemetry. */
private val AirBridgeTypography = Typography(
    displayMedium = TextStyle(
        fontSize = 44.sp,
        lineHeight = 48.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-1.4).sp,
        fontFeatureSettings = "tnum"
    ),
    headlineMedium = TextStyle(
        fontSize = 26.sp,
        lineHeight = 32.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.6).sp
    ),
    headlineSmall = TextStyle(
        fontSize = 22.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.5).sp
    ),
    titleLarge = TextStyle(
        fontSize = 20.sp,
        lineHeight = 25.sp,
        fontWeight = FontWeight.Bold,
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
        fontSize = 15.sp,
        lineHeight = 21.sp,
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
        fontSize = 15.sp,
        lineHeight = 19.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.1).sp
    ),
    labelMedium = TextStyle(
        fontSize = 13.sp,
        lineHeight = 17.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.sp
    ),
    labelSmall = TextStyle(
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.sp
    )
)

private val LightColors = lightColorScheme(
    primary = AirBridgeEmerald,
    onPrimary = Color.White,
    secondary = AirBridgeIosGreen,
    onSecondary = Color.White,
    tertiary = AppleAmber,
    error = AppleRed,
    background = IosPalette.LightCanvas,
    onBackground = IosPalette.LightText,
    surface = IosPalette.LightCard,
    onSurface = IosPalette.LightText,
    surfaceVariant = IosPalette.LightSub,
    onSurfaceVariant = IosPalette.LightSecondary,
    outline = IosPalette.LightSeparator,
    outlineVariant = IosPalette.LightSeparator
)

private val DarkColors = darkColorScheme(
    primary = AirBridgeEmerald,
    onPrimary = Color.White,
    secondary = AirBridgeIosGreen,
    onSecondary = Color.White,
    tertiary = AppleAmberDark,
    error = AppleRedDark,
    background = IosPalette.DarkCanvas,
    onBackground = IosPalette.DarkText,
    surface = IosPalette.DarkCard,
    onSurface = IosPalette.DarkText,
    surfaceVariant = IosPalette.DarkSub,
    onSurfaceVariant = IosPalette.DarkSecondary,
    outline = IosPalette.DarkSeparator,
    outlineVariant = IosPalette.DarkSeparator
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

/** Accessible emerald text tuned per theme against #F2F2F7/#FFFFFF and #000000/#1C1C1E. */
@Composable
fun successTextColor(): Color =
    if (isSystemInDarkTheme()) AirBridgeEmeraldTextDark else AirBridgeEmeraldTextLight

/** Borderless inset surface inside a card or sheet (#2C2C2E dark / #F2F2F7 light). */
@Composable
fun iosInsetSurfaceColor(): Color =
    if (isSystemInDarkTheme()) IosPalette.DarkSub else IosPalette.LightInset
