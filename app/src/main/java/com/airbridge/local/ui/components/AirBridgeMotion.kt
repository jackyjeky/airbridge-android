package com.airbridge.local.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.airbridge.local.ui.theme.IosPalette

/** Apple-like fluid spring curves: zero harsh overshoot on reveals, crisp tactile response on taps. */
object AirBridgeMotion {
    fun <T> bouncy() = spring<T>(
        dampingRatio = 0.78f,
        stiffness = Spring.StiffnessMediumLow
    )

    fun <T> snappy() = spring<T>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMedium
    )

    fun <T> gentle() = spring<T>(
        dampingRatio = 0.90f,
        stiffness = Spring.StiffnessMediumLow
    )
}

/**
 * Instant iOS-style press scale drawn on the graphics layer so layout, focus,
 * and accessibility bounds remain untouched.
 */
@Composable
fun Modifier.pressScale(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.965f
): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMedium),
        label = "press-scale"
    )
    val fade by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = AirBridgeMotion.snappy(),
        label = "press-alpha"
    )
    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
        alpha = fade
    }
}

/**
 * Native Apple iOS elevated card surface: pure tonal separation (#1C1C1E on #000000,
 * #FFFFFF on #F2F2F7) with generous squircle rounding and zero rigid border strokes.
 */
@Composable
fun Modifier.iosSurfaceCard(
    shape: Shape = RoundedCornerShape(26.dp),
    tint: Color = Color.Unspecified
): Modifier {
    val dark = isSystemInDarkTheme()
    val fill = when {
        tint != Color.Unspecified -> tint
        dark -> IosPalette.DarkCard
        else -> IosPalette.LightCard
    }
    return this
        .clip(shape)
        .background(fill, shape)
}

/** Borderless tonal pill surface for badges, status chips, and copied URLs. */
@Composable
fun Modifier.iosPill(
    shape: Shape = RoundedCornerShape(999.dp),
    tint: Color = Color.Unspecified
): Modifier {
    val dark = isSystemInDarkTheme()
    val fill = when {
        tint != Color.Unspecified -> tint
        dark -> IosPalette.DarkSub
        else -> IosPalette.LightSub
    }
    return this
        .clip(shape)
        .background(fill, shape)
}

/** Compatibility delegates mapped strictly to borderless iOS surfaces. */
@Composable
fun Modifier.linearCard(
    shape: Shape = RoundedCornerShape(26.dp),
    tint: Color = Color.Unspecified,
    @Suppress("UNUSED_PARAMETER") borderTint: Color = Color.Unspecified
): Modifier = iosSurfaceCard(shape = shape, tint = tint)

@Composable
fun Modifier.linearSubtlePill(
    shape: Shape = RoundedCornerShape(999.dp),
    tint: Color = Color.Unspecified
): Modifier = iosPill(shape = shape, tint = tint)

@Composable
fun Modifier.appleGlassSurface(
    shape: Shape = RoundedCornerShape(26.dp),
    tint: Color = Color.Unspecified
): Modifier = iosSurfaceCard(shape = shape, tint = tint)

/** Borderless no-op so legacy call sites never reintroduce rigid 1.dp card borders. */
@Composable
fun Modifier.airDropCardBorder(@Suppress("UNUSED_PARAMETER") shape: Shape = RoundedCornerShape(26.dp)): Modifier = this
