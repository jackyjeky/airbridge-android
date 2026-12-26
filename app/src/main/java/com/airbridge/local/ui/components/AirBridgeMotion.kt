package com.airbridge.local.ui.components

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp

/** Apple-ish motion: bouncy for something arriving, snappy for something moving. */
object AirBridgeMotion {
    fun <T> bouncy() = spring<T>(
        dampingRatio = Spring.DampingRatioMediumBouncy,
        stiffness = Spring.StiffnessMediumLow
    )

    fun <T> snappy() = spring<T>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMedium
    )

    fun <T> gentle() = spring<T>(
        dampingRatio = 0.88f,
        stiffness = Spring.StiffnessMediumLow
    )
}

/**
 * A soft press: the element shrinks a little and fades, drawn in the graphics
 * layer only, so ripple, focus and accessibility are untouched.
 */
@Composable
fun Modifier.pressScale(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.96f
): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = AirBridgeMotion.snappy(),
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
 * The frosted card of the AirDrop look: a translucent fill and a specular hairline.
 * The blur stays on the decorative ambient layer behind it (a radial wash),
 * which costs nothing and is safe on every API level; content, and above all
 * the QR code, is always drawn on an opaque surface.
 */
@Composable
fun Modifier.appleGlassSurface(
    shape: Shape = RoundedCornerShape(26.dp),
    tint: Color = Color.Unspecified
): Modifier {
    val dark = isSystemInDarkTheme()
    val fill = when {
        tint != Color.Unspecified -> tint
        dark -> Color(0xFF1C1C1E).copy(alpha = 0.82f)
        else -> Color.White.copy(alpha = 0.84f)
    }
    val hairlineBrush = if (dark) {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.24f),
                Color.White.copy(alpha = 0.08f)
            )
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.92f),
                Color(0xFF3C3C43).copy(alpha = 0.12f)
            )
        )
    }
    return this
        .clip(shape)
        .background(fill, shape)
        .border(0.9.dp, hairlineBrush, shape)
}

/** The thin card outline of the iOS grouped look, for surfaces drawn by Material. */
@Composable
fun Modifier.airDropCardBorder(shape: Shape = RoundedCornerShape(26.dp)): Modifier {
    val dark = isSystemInDarkTheme()
    val hairline = if (dark) {
        Color.White.copy(alpha = 0.08f)
    } else {
        Color.Black.copy(alpha = 0.06f)
    }
    return border(1.dp, hairline, shape)
}
