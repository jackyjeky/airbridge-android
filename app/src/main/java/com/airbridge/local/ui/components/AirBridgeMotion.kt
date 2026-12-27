package com.airbridge.local.ui.components

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.airbridge.local.ui.theme.AbTheme

/**
 * AirBridge v1.3 spring physics tokens (Section 8.1).
 * Always honors the manual Reduce Motion toggle via [reduceMotion].
 */
object AirBridgeMotion {
    fun <T> press(reduceMotion: Boolean = false): FiniteAnimationSpec<T> =
        if (reduceMotion) snap() else spring(dampingRatio = 0.80f, stiffness = 800f)

    fun <T> snappy(reduceMotion: Boolean = false): FiniteAnimationSpec<T> =
        if (reduceMotion) snap() else spring(dampingRatio = 0.85f, stiffness = 500f)

    fun <T> sheet(reduceMotion: Boolean = false): FiniteAnimationSpec<T> =
        if (reduceMotion) snap() else spring(dampingRatio = 0.88f, stiffness = 300f)

    fun <T> smooth(reduceMotion: Boolean = false): FiniteAnimationSpec<T> =
        if (reduceMotion) snap() else spring(dampingRatio = 1.00f, stiffness = 380f)

    fun <T> celebrate(reduceMotion: Boolean = false): FiniteAnimationSpec<T> =
        if (reduceMotion) snap() else spring(dampingRatio = 0.65f, stiffness = 320f)

    // Compatibility aliases for existing call sites.
    fun <T> bouncy(): FiniteAnimationSpec<T> = spring(dampingRatio = 0.65f, stiffness = 320f)
    fun <T> gentle(): FiniteAnimationSpec<T> = spring(dampingRatio = 1.00f, stiffness = 380f)
}

/** Platform-native haptic feedback matrix from AirBridge-DESIGN.md v1.3 Section 8.3. */
object AbHaptics {
    fun press(view: View) {
        val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            HapticFeedbackConstants.CONTEXT_CLICK
        } else {
            HapticFeedbackConstants.VIRTUAL_KEY
        }
        view.performHapticFeedback(constant)
    }

    fun tick(view: View) {
        view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
    }

    fun confirm(view: View) {
        val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.CONFIRM
        } else {
            HapticFeedbackConstants.CONTEXT_CLICK
        }
        view.performHapticFeedback(constant)
    }

    fun reject(view: View) {
        val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.REJECT
        } else {
            HapticFeedbackConstants.LONG_PRESS
        }
        view.performHapticFeedback(constant)
    }

    /**
     * NameDrop-style crescendo haptic choreography (bzzzzz-DUP!) synchronized so the
     * primary THUD + CLICK lands right at ~170ms (t = 0.15) when the top droplet breaks
     * into the liquid wave sweep. Falls back to an amplitude waveform or [confirm] when
     * hardware primitives are unavailable.
     */
    fun nfcCrescendo(context: Context, view: View) {
        val played = runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (vibrator == null || !vibrator.hasVibrator()) return@runCatching false

            val effect: VibrationEffect? = when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    vibrator.areAllPrimitivesSupported(
                        VibrationEffect.Composition.PRIMITIVE_LOW_TICK,
                        VibrationEffect.Composition.PRIMITIVE_THUD,
                        VibrationEffect.Composition.PRIMITIVE_CLICK
                    ) -> {
                    // Accelerating crescendo -> ~170ms wave-release THUD/CLICK -> ~325ms soft echo
                    VibrationEffect.startComposition()
                        .addPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, 0.22f, 0)
                        .addPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, 0.42f, 42)
                        .addPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, 0.68f, 34)
                        .addPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, 0.92f, 26)
                        .addPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, 1.0f, 20)
                        .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.88f, 12)
                        .addPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, 0.28f, 115)
                        .compose()
                }
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    vibrator.areAllPrimitivesSupported(
                        VibrationEffect.Composition.PRIMITIVE_QUICK_RISE,
                        VibrationEffect.Composition.PRIMITIVE_THUD,
                        VibrationEffect.Composition.PRIMITIVE_CLICK
                    ) -> {
                    val comp = VibrationEffect.startComposition()
                        .addPrimitive(VibrationEffect.Composition.PRIMITIVE_QUICK_RISE, 0.85f, 0)
                        .addPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, 1.0f, 30)
                        .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.88f, 12)
                    if (vibrator.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_LOW_TICK)) {
                        comp.addPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, 0.28f, 115)
                    }
                    comp.compose()
                }
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
                    vibrator.areAllPrimitivesSupported(
                        VibrationEffect.Composition.PRIMITIVE_QUICK_RISE,
                        VibrationEffect.Composition.PRIMITIVE_CLICK
                    ) -> {
                    VibrationEffect.startComposition()
                        .addPrimitive(VibrationEffect.Composition.PRIMITIVE_QUICK_RISE, 0.82f, 0)
                        .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 1.0f, 32)
                        .compose()
                }
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                    vibrator.hasAmplitudeControl() -> {
                    VibrationEffect.createWaveform(
                        longArrayOf(0L, 14L, 34L, 18L, 28L, 20L, 22L, 20L, 14L, 36L, 12L, 16L, 96L, 18L),
                        intArrayOf(0, 55, 0, 105, 0, 165, 0, 210, 0, 255, 0, 220, 0, 70),
                        -1
                    )
                }
                else -> null
            }

            if (effect != null) {
                vibrator.vibrate(effect)
                true
            } else {
                false
            }
        }.getOrDefault(false)
        if (!played) confirm(view)
    }
}

/**
 * Graphics-layer press scale (0.96) with tactile rebound spring.
 * Skips animation immediately when Reduce Motion is enabled.
 */
@Composable
fun Modifier.pressScale(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.96f
): Modifier {
    val reduceMotion = AbTheme.accessibility.reduceMotion
    val pressed by interactionSource.collectIsPressedAsState()
    if (reduceMotion) {
        return this.graphicsLayer {
            alpha = if (pressed) 0.90f else 1f
        }
    }
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 520f),
        label = "press-scale"
    )
    val fade by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = AirBridgeMotion.snappy(reduceMotion = false),
        label = "press-alpha"
    )
    return this.graphicsLayer {
        scaleX = scale
        scaleY = scale
        alpha = fade
    }
}

/** L1 solid grouped surface card (never blurred, never bordered). */
@Composable
fun Modifier.iosSurfaceCard(
    shape: Shape = RoundedCornerShape(24.dp),
    tint: Color = Color.Unspecified
): Modifier {
    val fill = if (tint != Color.Unspecified) tint else AbTheme.colors.surface
    return this
        .clip(shape)
        .background(fill, shape)
}

/** Borderless tonal pill surface for badges, metadata chips, and copied URLs. */
@Composable
fun Modifier.iosPill(
    shape: Shape = RoundedCornerShape(999.dp),
    tint: Color = Color.Unspecified
): Modifier {
    val fill = if (tint != Color.Unspecified) tint else AbTheme.colors.fill
    return this
        .clip(shape)
        .background(fill, shape)
}

@Composable
fun Modifier.linearCard(
    shape: Shape = RoundedCornerShape(24.dp),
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
    shape: Shape = RoundedCornerShape(24.dp),
    tint: Color = Color.Unspecified
): Modifier = iosSurfaceCard(shape = shape, tint = tint)

@Composable
fun Modifier.airDropCardBorder(@Suppress("UNUSED_PARAMETER") shape: Shape = RoundedCornerShape(24.dp)): Modifier = this
