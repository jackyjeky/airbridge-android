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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.airbridge.local.ui.theme.LinearPalette

/** Precision spring curves: taut for transitions, gentle for reveals. */
object AirBridgeMotion {
    fun <T> bouncy() = spring<T>(
        dampingRatio = 0.72f,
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
 * Tactile spring-scale press feedback drawn solely in the graphics layer so
 * layout, focus, ripples, and accessibility semantics stay untouched.
 */
@Composable
fun Modifier.pressScale(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.972f
): Modifier {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMedium),
        label = "press-scale"
    )
    val fade by animateFloatAsState(
        targetValue = if (pressed) 0.94f else 1f,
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
 * Clean Apple & Linear card surface: flat neutral fill (#FFFFFF / #111113) with
 * a crisp 1.dp hairline border and zero dirty drop shadow.
 */
@Composable
fun Modifier.linearCard(
    shape: Shape = RoundedCornerShape(24.dp),
    tint: Color = Color.Unspecified,
    borderTint: Color = Color.Unspecified
): Modifier {
    val dark = isSystemInDarkTheme()
    val fill = when {
        tint != Color.Unspecified -> tint
        dark -> LinearPalette.DarkCard
        else -> LinearPalette.LightCard
    }
    val borderColor = when {
        borderTint != Color.Unspecified -> borderTint
        dark -> LinearPalette.DarkHairline
        else -> LinearPalette.LightHairline
    }
    return this
        .clip(shape)
        .background(fill, shape)
        .border(1.dp, borderColor, shape)
}

/** Subtle neutral pill surface for device identity, status tags, and chips. */
@Composable
fun Modifier.linearSubtlePill(
    shape: Shape = RoundedCornerShape(999.dp),
    tint: Color = Color.Unspecified
): Modifier {
    val dark = isSystemInDarkTheme()
    val fill = when {
        tint != Color.Unspecified -> tint
        dark -> LinearPalette.DarkSub
        else -> LinearPalette.LightSub
    }
    val hairline = if (dark) LinearPalette.DarkHairline else LinearPalette.LightHairline
    return this
        .clip(shape)
        .background(fill, shape)
        .border(1.dp, hairline, shape)
}

/** Delegates cleanly to the new flat hairline Linear card primitive. */
@Composable
fun Modifier.appleGlassSurface(
    shape: Shape = RoundedCornerShape(24.dp),
    tint: Color = Color.Unspecified
): Modifier = linearCard(shape = shape, tint = tint)

/** Crisp 1.dp hairline border aligned with Obsidian Zinc / Crisp Alabaster. */
@Composable
fun Modifier.airDropCardBorder(shape: Shape = RoundedCornerShape(20.dp)): Modifier {
    val hairline = if (isSystemInDarkTheme()) {
        LinearPalette.DarkHairline
    } else {
        LinearPalette.LightHairline
    }
    return border(1.dp, hairline, shape)
}
