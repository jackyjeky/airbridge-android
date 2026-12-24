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

/** IDE preview only: it never reaches the app's UI. */
@Preview(showBackground = true, widthDp = 360, heightDp = 240)
@Composable
private fun NfcTapGlowPreview() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(if (isSystemInDarkTheme()) Color.Black else Color(0xFFF2F2F7))
    ) {
        NfcTapGlowOverlay(
            tapTrigger = 1L,
            nfcReady = true,
            modifier = Modifier.matchParentSize()
        )
    }
}

/**
 * The NameDrop-like NFC glow, drawn on top and never taking a touch.
 *
 * While [nfcReady] and untouched, a very soft breathing ellipse sits at the top
 * edge, where the antenna is. When [tapTrigger] changes, one 1.15 s burst runs:
 * a layered radial bloom, two concentric ripples (the second 140 ms later) and
 * a thin edge shimmer, all fading to nothing.
 */
@Composable
fun NfcTapGlowOverlay(tapTrigger: Long, nfcReady: Boolean, modifier: Modifier = Modifier) {
    val dark = isSystemInDarkTheme()
    val accent = if (dark) Color(0xFF0A84FF) else Color(0xFF007AFF)
    val cyan = Color(0xFF5AC8FA)

    val burst = remember { Animatable(0f) }
    LaunchedEffect(tapTrigger) {
        if (tapTrigger == 0L) return@LaunchedEffect
        burst.snapTo(0f)
        burst.animateTo(1f, tween(durationMillis = 1150, easing = FastOutSlowInEasing))
        burst.snapTo(0f)
    }

    val breath = rememberInfiniteTransition(label = "nfc-breath")
    val breathe by breath.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "nfc-alpha"
    )

    Canvas(modifier = modifier) {
        val center = Offset(size.width / 2f, 0f)
        if (nfcReady && burst.value == 0f) {
            // A soft radial glow fading cleanly to transparent before any edge.
            val glowAlpha = 0.08f + 0.14f * breathe
            val glowRadius = size.width * (0.42f + 0.12f * breathe)
            if (glowRadius > 0f) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colorStops = arrayOf(
                            0f to cyan.copy(alpha = glowAlpha * 0.70f),
                            0.45f to accent.copy(alpha = glowAlpha * 0.48f),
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

        // 1. Radial bloom: white core, cyan, Apple blue, transparent.
        val radius = size.width * 0.2f + size.width * 1.05f * t
        if (radius > 0f) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color.White.copy(alpha = 0.30f * fade),
                        cyan.copy(alpha = 0.24f * fade),
                        accent.copy(alpha = 0.14f * fade),
                        Color.Transparent
                    ),
                    center = center,
                    radius = radius
                ),
                radius = radius,
                center = center
            )
        }

        // 2. Two ripples, the second 140 ms behind.
        for ((delay, color) in listOf(0f to cyan, 140f / 1150f to accent)) {
            val p = ((t - delay) / (1f - delay)).coerceIn(0f, 1f)
            if (p <= 0f) continue
            drawCircle(
                color = color.copy(alpha = (1f - p) * 0.55f),
                radius = size.width * 0.12f + size.width * 0.75f * p,
                center = center,
                style = Stroke(width = (3f * (1f - p) + 0.5f) * density)
            )
        }

        // 3. Edge shimmer along the top.
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.20f * fade),
                    cyan.copy(alpha = 0.10f * fade),
                    Color.Transparent
                ),
                startY = 0f,
                endY = size.height * 0.28f
            ),
            size = Size(size.width, size.height * 0.28f)
        )
    }
}
