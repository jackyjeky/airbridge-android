package com.airbridge.local.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.tooling.preview.Preview
import com.airbridge.local.ui.theme.AirBridgeEmerald
import com.airbridge.local.ui.theme.LinearPalette

/** IDE preview only: it never reaches the app's UI. */
@Preview(showBackground = true, widthDp = 360, heightDp = 240)
@Composable
private fun NfcTapGlowPreview() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(if (isSystemInDarkTheme()) LinearPalette.DarkCanvas else LinearPalette.LightCanvas)
    ) {
        NfcTapGlowOverlay(
            tapTrigger = 1L,
            nfcReady = true,
            modifier = Modifier.matchParentSize()
        )
    }
}

/**
 * Restrained top-edge NFC feedback overlay in Emerald (#10B981) + white specular.
 * Never intercepts touches; breathes gently while ready and fires clean ripples on tap.
 */
@Composable
fun NfcTapGlowOverlay(tapTrigger: Long, nfcReady: Boolean, modifier: Modifier = Modifier) {
    val emerald = AirBridgeEmerald

    val burst = remember { Animatable(0f) }
    LaunchedEffect(tapTrigger) {
        if (tapTrigger == 0L) return@LaunchedEffect
        burst.snapTo(0f)
        burst.animateTo(1f, tween(durationMillis = 1050, easing = FastOutSlowInEasing))
        burst.snapTo(0f)
    }

    val breath = rememberInfiniteTransition(label = "nfc-breath")
    val breathe by breath.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "nfc-alpha"
    )

    Canvas(modifier = modifier) {
        val center = Offset(size.width / 2f, 0f)
        if (nfcReady && burst.value == 0f) {
            val glowAlpha = 0.05f + 0.06f * breathe
            val glowRadius = size.width * (0.36f + 0.08f * breathe)
            if (glowRadius > 0f) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colorStops = arrayOf(
                            0f to emerald.copy(alpha = glowAlpha),
                            0.55f to emerald.copy(alpha = glowAlpha * 0.35f),
                            1f to Color.Transparent
                        ),
                        center = center,
                        radius = glowRadius
                    ),
                    radius = glowRadius,
                    center = center
                )
            }
        }
        val t = burst.value
        if (t <= 0f) return@Canvas
        val fade = (1f - t).coerceIn(0f, 1f)

        val radius = size.width * 0.16f + size.width * 0.85f * t
        if (radius > 0f) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.22f * fade),
                        emerald.copy(alpha = 0.18f * fade),
                        Color.Transparent
                    ),
                    center = center,
                    radius = radius
                ),
                radius = radius,
                center = center
            )
        }

        for ((delay, color) in listOf(0f to emerald, 140f / 1050f to Color.White)) {
            val p = ((t - delay) / (1f - delay)).coerceIn(0f, 1f)
            if (p <= 0f) continue
            drawCircle(
                color = color.copy(alpha = (1f - p) * 0.42f),
                radius = size.width * 0.10f + size.width * 0.65f * p,
                center = center,
                style = Stroke(width = (2.2f * (1f - p) + 0.5f) * density)
            )
        }

        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    emerald.copy(alpha = 0.12f * fade),
                    Color.Transparent
                ),
                startY = 0f,
                endY = size.height * 0.20f
            ),
            size = Size(size.width, size.height * 0.20f)
        )
    }
}
