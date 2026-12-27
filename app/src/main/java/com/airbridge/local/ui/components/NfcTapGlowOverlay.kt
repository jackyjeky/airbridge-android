package com.airbridge.local.ui.components

import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.airbridge.local.ui.theme.AbTheme
import com.airbridge.local.ui.theme.IosPalette

/** IDE preview only: it never reaches the app's UI. */
@Preview(showBackground = true, widthDp = 360, heightDp = 240)
@Composable
private fun NfcTapGlowPreview() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(if (isSystemInDarkTheme()) IosPalette.DarkCanvas else IosPalette.LightCanvas)
    ) {
        NameDropEruptionOverlay(
            eruptionTrigger = 1L,
            nfcReady = true,
            modifier = Modifier.matchParentSize()
        )
    }
}

private const val NAME_DROP_DURATION_MS = 750
private const val REDUCE_MOTION_DURATION_MS = 350

/**
 * Isolated Android 13+ (API 33) AGSL liquid light wave shader.
 * Sweeps downward from top-center: specular white core -> #3DDC97 -> #00A878 -> transparent.
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private object Api33NameDropShader {
    private const val AGSL_SOURCE = """
        uniform float2 iResolution;
        uniform float iProgress;

        half4 main(float2 fragCoord) {
            float2 uv = fragCoord / max(iResolution, float2(1.0));
            float aspect = iResolution.y / max(iResolution.x, 1.0);
            float2 origin = float2(0.5, 0.0);
            float2 d = float2(uv.x - origin.x, (uv.y - origin.y) * aspect * 0.85);
            float dist = length(d);

            float front = iProgress * 1.18;
            float waveWidth = 0.14 + 0.10 * iProgress;
            float band = exp(-pow((dist - front) / max(waveWidth, 0.01), 2.0));
            float crest = exp(-pow((dist - front - 0.03) / 0.055, 2.0));
            float fill = (1.0 - smoothstep(front - 0.28, front + 0.02, dist)) * exp(-dist * 1.35);
            float core = exp(-dist * 4.5) * (1.0 - smoothstep(0.0, 0.55, iProgress));

            float fadeIn = smoothstep(0.0, 0.08, iProgress);
            float fadeOut = 1.0 - smoothstep(0.52, 1.0, iProgress);
            float env = fadeIn * fadeOut;

            float ripple = 0.86 + 0.14 * sin(dist * 28.0 - iProgress * 16.0);

            float3 cWhite = float3(1.0, 1.0, 1.0);
            float3 cMint  = float3(0.239, 0.863, 0.592);
            float3 cDeep  = float3(0.0, 0.659, 0.471);

            float wDeep = fill * 0.65 * ripple;
            float wMint = band * 0.90 * ripple;
            float wWhite = crest * 0.78 + core * 0.82;
            float wSum = max(wDeep + wMint + wWhite, 0.0001);
            float3 rgb = clamp((cDeep * wDeep + cMint * wMint + cWhite * wWhite) / wSum, 0.0, 1.0);

            float alpha = clamp((fill * 0.34 + band * 0.50 + crest * 0.44 + core * 0.52) * env, 0.0, 0.88);
            return half4(half3(rgb * alpha), half(alpha));
        }
    """

    @Composable
    fun Draw(
        progress: Float,
        mint: Color,
        deep: Color,
        modifier: Modifier = Modifier
    ) {
        val shader = remember { runCatching { RuntimeShader(AGSL_SOURCE) }.getOrNull() }
        if (shader == null) {
            NameDropCanvasEruption(
                progress = progress,
                mint = mint,
                deep = deep,
                modifier = modifier
            )
            return
        }
        Canvas(modifier = modifier) {
            if (progress <= 0f || size.width <= 0f || size.height <= 0f) return@Canvas
            shader.setFloatUniform("iResolution", size.width, size.height)
            shader.setFloatUniform("iProgress", progress.coerceIn(0f, 1f))
            drawRect(brush = ShaderBrush(shader))
        }
    }
}

@Composable
private fun NameDropCanvasEruption(
    progress: Float,
    mint: Color,
    deep: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val center = Offset(size.width * 0.5f, 0f)
        val fade = (1f - progress).coerceIn(0f, 1f)
        val radius = size.width * (0.14f + 0.92f * progress)
        if (radius > 0f) {
            drawCircle(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0f to Color.White.copy(alpha = 0.52f * fade),
                        0.35f to mint.copy(alpha = 0.42f * fade),
                        0.70f to deep.copy(alpha = 0.24f * fade),
                        1f to Color.Transparent
                    ),
                    center = center,
                    radius = radius
                ),
                radius = radius,
                center = center
            )
        }
        for ((delay, color) in listOf(0f to mint, 0.14f to Color.White, 0.26f to deep)) {
            val p = ((progress - delay) / (1f - delay)).coerceIn(0f, 1f)
            if (p <= 0f) continue
            drawCircle(
                color = color.copy(alpha = (1f - p) * 0.55f),
                radius = size.width * (0.08f + 0.72f * p),
                center = center,
                style = Stroke(width = (3.0f * (1f - p) + 0.6f) * density)
            )
        }
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    mint.copy(alpha = 0.16f * fade),
                    Color.Transparent
                ),
                startY = 0f,
                endY = size.height * 0.24f
            ),
            size = Size(size.width, size.height * 0.24f)
        )
    }
}

/**
 * 3-phase NameDrop-style top-edge NFC feedback overlay.
 * - Phase 1 (standby): gentle ambient breathing hugging top-center (`alpha 0.12 <-> 0.28`, `2600ms`).
 * - Phase 2 (eruption): AGSL liquid optical wave on API 33+ (~750ms) with radial/ring fallback below API 33.
 * - Reduce Motion: soft 350ms crossfade glow with zero sweeping wave.
 * Never intercepts pointer touches.
 */
@Composable
fun NameDropEruptionOverlay(
    eruptionTrigger: Long,
    nfcReady: Boolean,
    modifier: Modifier = Modifier
) {
    val reduceMotion = AbTheme.accessibility.reduceMotion
    val mint = Color(0xFF3DDC97)
    val deep = Color(0xFF00A878)

    val eruption = remember { Animatable(0f) }
    LaunchedEffect(eruptionTrigger, reduceMotion) {
        if (eruptionTrigger == 0L) return@LaunchedEffect
        eruption.snapTo(0f)
        if (reduceMotion) {
            eruption.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = REDUCE_MOTION_DURATION_MS, easing = FastOutSlowInEasing)
            )
        } else {
            eruption.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = NAME_DROP_DURATION_MS, easing = LinearEasing)
            )
        }
        eruption.snapTo(0f)
    }

    val breathe = if (nfcReady && !reduceMotion && eruption.value == 0f) {
        val transition = rememberInfiniteTransition(label = "nfc-standby-breath")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2600, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "nfc-standby-alpha"
        )
        value
    } else {
        0.25f
    }

    val t = eruption.value
    Box(modifier = modifier) {
        // Phase 1: subtle standby ambient glow hugging top-center edge
        if (nfcReady && t == 0f) {
            Canvas(modifier = Modifier.matchParentSize()) {
                val glowAlpha = if (reduceMotion) 0.16f else (0.12f + 0.16f * breathe)
                val radius = size.width * (if (reduceMotion) 0.40f else (0.36f + 0.08f * breathe))
                val center = Offset(size.width * 0.5f, 0f)
                if (radius > 0f) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colorStops = arrayOf(
                                0f to mint.copy(alpha = glowAlpha),
                                0.52f to deep.copy(alpha = glowAlpha * 0.38f),
                                1f to Color.Transparent
                            ),
                            center = center,
                            radius = radius
                        ),
                        radius = radius,
                        center = center
                    )
                }
            }
        }

        // Phase 2: eruption glow
        if (t > 0f) {
            when {
                reduceMotion -> {
                    val alpha = if (t < 0.45f) (t / 0.45f) * 0.35f else ((1f - t) / 0.55f) * 0.35f
                    Canvas(modifier = Modifier.matchParentSize()) {
                        val center = Offset(size.width * 0.5f, 0f)
                        val radius = size.width * 0.72f
                        drawCircle(
                            brush = Brush.radialGradient(
                                colorStops = arrayOf(
                                    0f to Color.White.copy(alpha = alpha * 0.85f),
                                    0.45f to mint.copy(alpha = alpha),
                                    1f to Color.Transparent
                                ),
                                center = center,
                                radius = radius
                            ),
                            radius = radius,
                            center = center
                        )
                    }
                }
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> {
                    Api33NameDropShader.Draw(
                        progress = t,
                        mint = mint,
                        deep = deep,
                        modifier = Modifier.matchParentSize()
                    )
                }
                else -> {
                    NameDropCanvasEruption(
                        progress = t,
                        mint = mint,
                        deep = deep,
                        modifier = Modifier.matchParentSize()
                    )
                }
            }
        }
    }
}

/** Backwards-compatible wrapper delegating to [NameDropEruptionOverlay]. */
@Composable
fun NfcTapGlowOverlay(
    tapTrigger: Long,
    nfcReady: Boolean,
    modifier: Modifier = Modifier
) {
    NameDropEruptionOverlay(
        eruptionTrigger = tapTrigger,
        nfcReady = nfcReady,
        modifier = modifier
    )
}

/**
 * Staggered 3-arc NFC signal indicator that morphs cleanly into a solid emerald
 * checkmark once the peer iPhone finishes reading the NDEF payload.
 */
@Composable
fun StaggeredNfcWaveIcon(
    active: Boolean,
    confirmed: Boolean,
    size: Dp = 20.dp,
    modifier: Modifier = Modifier
) {
    val colors = AbTheme.colors
    val reduceMotion = AbTheme.accessibility.reduceMotion

    val wavePhase = if (active && !confirmed && !reduceMotion) {
        val transition = rememberInfiniteTransition(label = "nfc-arcs")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1800, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "nfc-arcs-phase"
        )
        value
    } else {
        0f
    }

    val confirmScale by animateFloatAsState(
        targetValue = if (confirmed) 1f else 0.6f,
        animationSpec = if (reduceMotion) {
            tween(120)
        } else {
            spring(dampingRatio = 0.60f, stiffness = 420f)
        },
        label = "nfc-confirm-morph"
    )

    val popScale = remember { Animatable(1f) }
    LaunchedEffect(confirmed, reduceMotion) {
        if (confirmed && !reduceMotion) {
            popScale.snapTo(0.6f)
            popScale.animateTo(
                targetValue = 1f,
                animationSpec = keyframes {
                    durationMillis = 360
                    0.6f at 0
                    1.08f at 160
                    1.0f at 360
                }
            )
        } else {
            popScale.snapTo(1f)
        }
    }

    AnimatedContent(
        targetState = confirmed,
        transitionSpec = {
            fadeIn(tween(if (reduceMotion) 80 else 180)) togetherWith
                fadeOut(tween(if (reduceMotion) 80 else 120))
        },
        label = "nfc-icon-state",
        modifier = modifier.size(size)
    ) { isConfirmed ->
        if (isConfirmed) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val s = if (reduceMotion) confirmScale else popScale.value
                        scaleX = s
                        scaleY = s
                    }
                    .clip(CircleShape)
                    .background(colors.accent),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = colors.onAccent,
                    modifier = Modifier.size(size * 0.68f)
                )
            }
        } else {
            val baseColor = if (active) colors.accent else colors.label2
            Canvas(modifier = Modifier.fillMaxSize()) {
                val stroke = (1.65.dp).toPx()
                val origin = Offset(this.size.width * 0.24f, this.size.height * 0.76f)
                drawCircle(
                    color = baseColor.copy(alpha = if (active) 0.92f else 0.70f),
                    radius = this.size.minDimension * 0.08f,
                    center = origin
                )
                val radii = floatArrayOf(0.28f, 0.50f, 0.72f)
                radii.forEachIndexed { idx, factor ->
                    val r = this.size.minDimension * factor
                    val arcAlpha = if (active && !reduceMotion) {
                        val offset = ((wavePhase - idx * 0.22f) % 1f + 1f) % 1f
                        val pulse = kotlin.math.sin(offset * Math.PI).toFloat().coerceIn(0f, 1f)
                        0.28f + 0.72f * pulse
                    } else if (active) {
                        0.85f - idx * 0.12f
                    } else {
                        0.55f
                    }
                    drawArc(
                        color = baseColor.copy(alpha = arcAlpha),
                        startAngle = -88f,
                        sweepAngle = 86f,
                        useCenter = false,
                        topLeft = Offset(origin.x - r, origin.y - r),
                        size = Size(r * 2f, r * 2f),
                        style = Stroke(width = stroke, cap = StrokeCap.Round)
                    )
                }
            }
        }
    }
}
