package com.airbridge.local.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.airbridge.local.R

/**
 * AirBridge v1.3 19-token palette (Light + OLED Dark).
 * Never substitute Apple system blue (#007AFF) or enable Material You dynamic color.
 */
@Immutable
data class AbColors(
    val bg: Color,
    val surface: Color,
    val surface2: Color,
    val label: Color,
    val label2: Color,
    val label3: Color,
    val separator: Color,
    val fill: Color,
    val accent: Color,
    val onAccent: Color,
    /** Dots/rings drawn over [surface] only in Light Mode (3.06:1 on white, 2.74:1 on bg). */
    val accentVivid: Color,
    val accentSoft: Color,
    val glow: Color,
    val info: Color,
    val warning: Color,
    val danger: Color,
    val glass: Color,
    val rim: Color,
    val scrim: Color
)

val LightAb = AbColors(
    bg = Color(0xFFF2F2F7),
    surface = Color(0xFFFFFFFF),
    surface2 = Color(0xFFF7F7FA),
    label = Color(0xFF111113),
    label2 = Color(0xFF636366),
    label3 = Color(0x4D3C3C43),
    separator = Color(0x2E3C3C43),
    fill = Color(0x1F767680),
    accent = Color(0xFF007A55),
    onAccent = Color(0xFFFFFFFF),
    accentVivid = Color(0xFF00A878),
    accentSoft = Color(0xFFE3F4ED),
    glow = Color(0x2400A878),
    info = Color(0xFF006CDB),
    warning = Color(0xFF8A5300),
    danger = Color(0xFFC4001A),
    glass = Color(0xBDF9F9FB),
    rim = Color(0xEBFFFFFF),
    scrim = Color(0x47000000)
)

val DarkAb = AbColors(
    bg = Color(0xFF000000),
    // BitChord's dark ladder (its Theme.kt): pure black background,
    // #0D0D0F surface, #1C1C1E surface variant, #2C2C2E outline/thumbs.
    // AirBridge previously started one step up (#1C1C1E surface).
    surface = Color(0xFF0D0D0F),
    surface2 = Color(0xFF1C1C1E),
    label = Color(0xFFFFFFFF),
    label2 = Color(0xFF98989F),
    label3 = Color(0x4DEBEBF5),
    separator = Color(0x8C545458),
    fill = Color(0x3D767680),
    accent = Color(0xFF3DDC97),
    onAccent = Color(0xFF00281A),
    accentVivid = Color(0xFF3DDC97),
    accentSoft = Color(0xFF12362A),
    glow = Color(0x333DDC97),
    info = Color(0xFF4DA3FF),
    warning = Color(0xFFFFB340),
    danger = Color(0xFFFF6961),
    glass = Color(0xB80D0D0F),
    rim = Color(0x2EFFFFFF),
    scrim = Color(0x8F000000)
)

@Immutable
data class AbAccessibility(
    val reduceTransparency: Boolean = false,
    val reduceMotion: Boolean = false
)

val InterFontFamily = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold)
)

/** Dynamic Type hierarchy aligned with AirBridge-DESIGN.md v1.3 Section 4. */
@Immutable
data class AbTypeScale(
    val largeTitle: TextStyle,
    val title1: TextStyle,
    val title2: TextStyle,
    val headline: TextStyle,
    val body: TextStyle,
    val subhead: TextStyle,
    val footnote: TextStyle,
    val caption2: TextStyle,
    val speed: TextStyle
)

// BitChord sets type one weight lighter than asked (measured against
// Apple Music: its Bold titles draw as Semibold) and opens small text up
// (+0.2sp tracking at 16sp). Titles/headline follow that here; the speed
// numerals keep Bold, as BitChord keeps its display sizes heavy.
val DefaultAbTypeScale = AbTypeScale(
    largeTitle = TextStyle(
        fontFamily = InterFontFamily,
        fontSize = 34.sp,
        lineHeight = 41.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.024).em
    ),
    title1 = TextStyle(
        fontFamily = InterFontFamily,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.020).em
    ),
    title2 = TextStyle(
        fontFamily = InterFontFamily,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.018).em
    ),
    headline = TextStyle(
        fontFamily = InterFontFamily,
        fontSize = 17.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = (-0.015).em
    ),
    body = TextStyle(
        fontFamily = InterFontFamily,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.Normal,
        letterSpacing = 0.012.em
    ),
    subhead = TextStyle(
        fontFamily = InterFontFamily,
        fontSize = 14.5.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.010.em
    ),
    footnote = TextStyle(
        fontFamily = InterFontFamily,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        fontWeight = FontWeight.Normal,
        letterSpacing = 0.020.em
    ),
    caption2 = TextStyle(
        fontFamily = InterFontFamily,
        fontSize = 10.5.sp,
        lineHeight = 13.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.030.em
    ),
    speed = TextStyle(
        fontFamily = InterFontFamily,
        fontSize = 56.sp,
        lineHeight = 56.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-0.032).em,
        fontFeatureSettings = "tnum"
    )
)

val LocalAbColors = staticCompositionLocalOf { LightAb }
val LocalAbAccessibility = staticCompositionLocalOf { AbAccessibility() }
val LocalAbIsDark = staticCompositionLocalOf { false }

object AbTheme {
    val colors: AbColors
        @Composable
        @ReadOnlyComposable
        get() = LocalAbColors.current

    val accessibility: AbAccessibility
        @Composable
        @ReadOnlyComposable
        get() = LocalAbAccessibility.current

    val isDark: Boolean
        @Composable
        @ReadOnlyComposable
        get() = LocalAbIsDark.current

    val type: AbTypeScale = DefaultAbTypeScale
}

// Compatibility exports mapped strictly to v1.3 emerald/mint tokens so secondary
// activities (ShareActivity, TileOptionsActivity, FeatureTour, NfcTapGlowOverlay)
// inherit the v1.3 identity automatically.
val AirBridgeEmerald = LightAb.accent
val AirBridgeEmeraldDark = DarkAb.accent
val AirBridgeEmeraldDeep = LightAb.accent
val AirBridgeIosGreen = DarkAb.accent
val AirBridgeEmeraldTextLight = LightAb.accent
val AirBridgeEmeraldTextDark = DarkAb.accent
val AirBridgeEmeraldOnFill = LightAb.onAccent

val AppleBlue = LightAb.info
val AppleBlueDark = DarkAb.info
val AppleGreen = LightAb.accent
val AppleGreenDark = DarkAb.accent
val AppleAmber = LightAb.warning
val AppleAmberDark = DarkAb.warning
val AppleRed = LightAb.danger
val AppleRedDark = DarkAb.danger

object IosPalette {
    val LightCanvas = LightAb.bg
    val LightCard = LightAb.surface
    val LightSub = LightAb.surface2
    val LightInset = LightAb.bg
    val LightSeparator = LightAb.separator
    val LightText = LightAb.label
    val LightSecondary = LightAb.label2
    val LightMuted = LightAb.label3

    val DarkCanvas = DarkAb.bg
    val DarkCard = DarkAb.surface
    val DarkSub = DarkAb.surface2
    val DarkThumb = Color(0xFF2C2C2E)
    val DarkSeparator = DarkAb.separator
    val DarkText = DarkAb.label
    val DarkSecondary = DarkAb.label2
    val DarkMuted = DarkAb.label3
}

private val AirBridgeTypography = Typography(
    displayMedium = DefaultAbTypeScale.speed,
    headlineLarge = DefaultAbTypeScale.largeTitle,
    headlineMedium = DefaultAbTypeScale.title1,
    headlineSmall = DefaultAbTypeScale.title2,
    titleLarge = DefaultAbTypeScale.title2,
    titleMedium = DefaultAbTypeScale.headline,
    titleSmall = DefaultAbTypeScale.subhead.copy(fontWeight = FontWeight.SemiBold),
    bodyLarge = DefaultAbTypeScale.body,
    bodyMedium = DefaultAbTypeScale.body.copy(fontSize = 15.5.sp),
    bodySmall = DefaultAbTypeScale.footnote,
    labelLarge = DefaultAbTypeScale.headline.copy(fontSize = 16.sp),
    labelMedium = DefaultAbTypeScale.subhead.copy(fontSize = 13.5.sp),
    labelSmall = DefaultAbTypeScale.footnote.copy(fontSize = 12.sp, fontWeight = FontWeight.Medium)
)

private val LightColors = lightColorScheme(
    primary = LightAb.accent,
    onPrimary = LightAb.onAccent,
    secondary = LightAb.accent,
    onSecondary = LightAb.onAccent,
    tertiary = LightAb.warning,
    error = LightAb.danger,
    onError = Color.White,
    background = LightAb.bg,
    onBackground = LightAb.label,
    surface = LightAb.surface,
    onSurface = LightAb.label,
    surfaceVariant = LightAb.surface2,
    onSurfaceVariant = LightAb.label2,
    outline = LightAb.separator,
    outlineVariant = LightAb.separator
)

private val DarkColors = darkColorScheme(
    primary = DarkAb.accent,
    onPrimary = DarkAb.onAccent,
    secondary = DarkAb.accent,
    onSecondary = DarkAb.onAccent,
    tertiary = DarkAb.warning,
    error = DarkAb.danger,
    onError = Color(0xFF1A0002),
    background = DarkAb.bg,
    onBackground = DarkAb.label,
    surface = DarkAb.surface,
    onSurface = DarkAb.label,
    surfaceVariant = DarkAb.surface2,
    onSurfaceVariant = DarkAb.label2,
    outline = DarkAb.separator,
    outlineVariant = DarkAb.separator
)

@Composable
fun AirBridgeTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    reduceTransparency: Boolean = false,
    reduceMotion: Boolean = false,
    content: @Composable () -> Unit
) {
    val abColors = if (darkTheme) DarkAb else LightAb
    val colorScheme = if (darkTheme) DarkColors else LightColors
    val accessibility = AbAccessibility(
        reduceTransparency = reduceTransparency,
        reduceMotion = reduceMotion
    )
    CompositionLocalProvider(
        LocalAbColors provides abColors,
        LocalAbAccessibility provides accessibility,
        LocalAbIsDark provides darkTheme,
        LocalContentColor provides abColors.label
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AirBridgeTypography,
            // BitChord's 20–28dp corner rhythm for cards, sheets and popups,
            // replacing the Material defaults this theme previously fell back to.
            shapes = Shapes(
                extraSmall = RoundedCornerShape(12.dp),
                small = RoundedCornerShape(16.dp),
                medium = RoundedCornerShape(20.dp),
                large = RoundedCornerShape(24.dp),
                extraLarge = RoundedCornerShape(28.dp),
            ),
            content = content
        )
    }
}

/** Accessible emerald text token (#007A55 Light / #3DDC97 Dark). */
@Composable
@ReadOnlyComposable
fun successTextColor(): Color = AbTheme.colors.accent

/** Nested tonal surface inside a card or sheet (#F7F7FA Light / #2C2C2E Dark). */
@Composable
@ReadOnlyComposable
fun iosInsetSurfaceColor(): Color = AbTheme.colors.surface2
