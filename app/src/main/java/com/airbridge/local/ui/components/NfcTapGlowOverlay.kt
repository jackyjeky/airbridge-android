package com.airbridge.local.ui.components

import android.graphics.RenderEffect as AndroidRenderEffect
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
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.airbridge.local.ui.theme.AbTheme
import com.airbridge.local.ui.theme.IosPalette
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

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

private const val NAME_DROP_DURATION_MS = 1050
private const val REDUCE_MOTION_DURATION_MS = 380
private const val AURORA_CYCLE_MS = 2800

/**
 * Slim bezel-hugging specular aurora rendered along the top 72dp edge while pairing
 * is waiting for an NFC tap (API 33+ AGSL shader with Canvas fallback below API 33).
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private object Api33StandbyAuroraShader {
    private const val AGSL_SOURCE = """
        uniform float2 iResolution;
        uniform float iPhase;
        uniform float iDensity;
        uniform float iIsDark;

        half4 main(float2 fragCoord) {
            float w = max(iResolution.x, 1.0);
            float h = max(iResolution.y, 1.0);
            float nx = (fragCoord.x - w * 0.5) / (w * 0.5);
            float ny = fragCoord.y / h;
            float angle = iPhase * 6.2831853;

            float driftX = 0.08 * sin(angle) + 0.04 * sin(angle * 2.0 + 1.1);
            float dx = (nx - driftX) * 1.18;
            float horiz = exp(-(dx * dx) * 1.75);

            float wave = 0.5 + 0.5 * (0.62 * sin(nx * 5.0 + angle) + 0.38 * sin(nx * 9.0 - angle * 2.0));
            float breath = 0.72 + 0.28 * (0.5 + 0.5 * sin(angle));

            // Layer 1: slim elliptical aurora tightly hugging top-center bezel (~56-72dp)
            float yDip = ny * (1.0 - 0.14 * wave * horiz);
            float auroraBody = exp(-yDip * 4.4) * (1.0 - smoothstep(0.68, 1.0, ny));
            float aurora = auroraBody * horiz * (0.76 + 0.24 * wave) * breath;

            // Layer 2: crisp 2-4dp specular rim hairline along y = 0
            float yDp = fragCoord.y / max(iDensity, 0.5);
            float rimCore = exp(-(yDp * yDp) / 6.5);
            float rimHoriz = exp(-(dx * dx) * 1.35);
            float rim = rimCore * rimHoriz * (0.78 + 0.22 * wave) * breath;

            float3 cIceWhite = float3(0.910, 1.0, 0.965);
            float3 cMint     = float3(0.239, 0.863, 0.592);
            float3 cEmerald  = float3(0.0, 0.659, 0.471);

            float coreMix = clamp(exp(-yDip * 9.0) * 0.85 + rim * 0.95, 0.0, 1.0);
            float3 auroraCol = mix(cMint, cIceWhite, coreMix);
            if (iIsDark < 0.5) {
                auroraCol = mix(cEmerald, cMint, 0.55 + 0.45 * coreMix);
                auroraCol = mix(auroraCol, cIceWhite, rim * 0.72);
            }

            float darkScale = (iIsDark > 0.5) ? 1.0 : 0.78;
            float alpha = clamp((aurora * 0.58 + rim * 0.82) * darkScale, 0.0, 0.92);
            float3 rgb = clamp(auroraCol * (0.88 + 0.24 * rim), 0.0, 1.0);
            return half4(half3(rgb * alpha), half(alpha));
        }
    """

    @Composable
    fun rememberShader(): RuntimeShader? = remember {
        runCatching { RuntimeShader(AGSL_SOURCE) }.getOrNull()
    }

    @Composable
    fun Draw(
        shader: RuntimeShader,
        phase: Float,
        isDark: Boolean,
        modifier: Modifier = Modifier
    ) {
        Canvas(modifier = modifier) {
            if (size.width <= 0f || size.height <= 0f) return@Canvas
            shader.setFloatUniform("iResolution", size.width, size.height)
            shader.setFloatUniform("iPhase", phase)
            shader.setFloatUniform("iDensity", density)
            shader.setFloatUniform("iIsDark", if (isDark) 1f else 0f)
            drawRect(brush = ShaderBrush(shader))
        }
    }
}

/**
 * Full-screen Android 13+ (API 33) AGSL RenderEffect simulating Apple NameDrop:
 * convex lens refraction, radial chromatic aberration (RGB split), organic top bloom,
 * and a luminous specular cyan/mint shockwave crest across live composable pixels.
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private object Api33NameDropRenderEffect {
    private const val AGSL_SOURCE = """
        uniform shader composable;
        uniform float2 iResolution;
        uniform float iProgress;
        uniform float iDensity;
        uniform float iIsDark;

        float2 clampCoord(float2 coord, float2 res) {
            return clamp(coord, float2(0.5, 0.5), max(res - float2(0.5, 0.5), float2(0.5, 0.5)));
        }

        half4 main(float2 fragCoord) {
            float2 res = max(iResolution, float2(2.0, 2.0));
            float dens = max(iDensity, 0.5);
            float p = clamp(iProgress, 0.0, 1.0);

            float2 origin = float2(res.x * 0.5, 0.0);
            float2 delta = fragCoord - origin;
            float dist = length(delta);
            float2 dir = delta / max(dist, 1.0);

            // Shockwave sweep (140ms -> 720ms+, exponential ease-out)
            float wt = clamp((p - 0.11) / 0.64, 0.0, 1.0);
            float ease = (1.0 - exp(-4.2 * wt)) * 1.01523;
            float maxR = 1.35 * max(res.x, res.y);
            float waveR = ease * maxR;
            float bandW = (34.0 + 48.0 * ease) * dens;
            float signedD = dist - waveR;
            float u = signedD / max(bandW, 1.0);
            float waveEnv = exp(-(u * u));
            float waveGate = smoothstep(0.0, 0.10, wt) * (1.0 - smoothstep(0.68, 1.0, wt));
            float globalFade = 1.0 - smoothstep(0.76, 1.0, p);

            // Convex lens bulge / ripple refraction
            float bulge = (waveEnv * 0.85 - u * exp(-(u * u) * 1.2) * 0.55) * waveGate * globalFade;
            float2 refracted = fragCoord - dir * (bulge * 22.0 * dens);

            // Prismatic chromatic aberration (RGB split) peaking right along wave crest
            float crestEnv = exp(-(u * u) * 2.2) * waveGate * globalFade;
            float chromaPx = (3.5 + 2.5 * (1.0 - wt)) * dens * crestEnv;

            half4 sR = composable.eval(clampCoord(refracted + dir * chromaPx, res));
            half4 sG = composable.eval(clampCoord(refracted, res));
            half4 sB = composable.eval(clampCoord(refracted - dir * chromaPx, res));

            float aR = float(sR.a);
            float aG = float(sG.a);
            float aB = float(sB.a);
            float baseA = clamp(max(aG, 0.5 * (aR + aB)), 0.0, 1.0);
            float3 baseRgb = float3(
                float(sR.r) / max(aR, 0.001),
                float(sG.g) / max(aG, 0.001),
                float(sB.b) / max(aB, 0.001)
            );
            baseRgb = clamp(baseRgb, 0.0, 1.0);

            // Organic fluid noise modulation (2-octave trig)
            float nx = (fragCoord.x - origin.x) / max(res.x * 0.5, 1.0);
            float ny = fragCoord.y / max(res.y, 1.0);
            float fNoise = 0.5 + 0.5 * (
                0.60 * sin(nx * 6.0 + p * 8.5 + ny * 4.0) +
                0.40 * sin(nx * 11.0 - p * 12.0 + sin(ny * 7.0) * 1.4)
            );

            // Top-center magnetic ignition dome (0..450ms) -> smooth recoil into bezel
            float ignite = smoothstep(0.0, 0.133, p);
            float domeHold = 1.0 - smoothstep(0.38, 1.0, p);
            float domeScale = mix(0.28, 1.0, ignite) * mix(0.35, 1.0, domeHold);
            float coreR = max(res.x * 0.52 * domeScale, 1.0);
            float nd = dist / coreR;
            float domeBody = exp(-(nd * nd) * (1.55 - 0.35 * fNoise)) * ignite * domeHold;
            float hotCore = exp(-(nd * nd) * 6.2) * smoothstep(0.0, 0.09, p) * (1.0 - smoothstep(0.22, 0.62, p));
            float yDp = fragCoord.y / dens;
            float topEdge = exp(-(yDp * yDp) / 14.0) * exp(-(nx * nx) * 1.2) * ignite * domeHold;

            // Luminous specular ring + subtle cyan iridescent prism edge
            float uRing = (signedD - 2.0 * dens) / max(11.0 * dens, 1.0);
            float ringSpec = exp(-(uRing * uRing)) * waveGate * globalFade;
            float uCyan = (signedD + 8.0 * dens) / max(18.0 * dens, 1.0);
            float ringCyan = exp(-(uCyan * uCyan)) * waveGate * globalFade;

            float3 cWhite = float3(1.0, 1.0, 1.0);
            float3 cIce   = float3(0.933, 1.0, 0.976);
            float3 cAqua  = float3(0.498, 1.0, 0.831);
            float3 cMint  = float3(0.239, 0.863, 0.592);
            float3 cCyan  = float3(0.361, 0.882, 1.0);
            float3 cDeep  = float3(0.0, 0.580, 0.420);

            float3 bloomCol = mix(cMint, cAqua, clamp(0.45 + 0.45 * fNoise, 0.0, 1.0));
            float3 domeLight = bloomCol * (domeBody * 0.72) + cWhite * (hotCore * 0.92 + topEdge * 0.85);
            float3 ringLight = mix(cAqua, cIce, 0.55) * (ringSpec * 0.95)
                             + cCyan * (ringCyan * 0.46)
                             + cMint * (waveEnv * waveGate * globalFade * 0.24);
            float3 glow = clamp(domeLight + ringLight, 0.0, 1.0);

            float3 outRgb;
            if (iIsDark > 0.5) {
                outRgb = 1.0 - (1.0 - baseRgb) * (1.0 - glow);
            } else {
                float glowEnergy = clamp(domeBody * 0.42 + ringSpec * 0.62 + ringCyan * 0.34 + waveEnv * waveGate * globalFade * 0.16, 0.0, 0.78);
                float3 lightTint = mix(cDeep, cCyan, clamp(ringCyan * 1.4, 0.0, 0.65));
                lightTint = mix(lightTint, cAqua, clamp(domeBody * 0.55, 0.0, 0.50));
                outRgb = mix(baseRgb, lightTint, glowEnergy * 0.58);
                outRgb = mix(outRgb, cWhite, clamp(hotCore * 0.68 + ringSpec * 0.62 + topEdge * 0.58, 0.0, 0.88));
            }
            outRgb = clamp(outRgb, 0.0, 1.0);
            float outA = max(baseA, clamp(domeBody * 0.45 + ringSpec * 0.60, 0.0, 1.0));
            return half4(half3(outRgb * outA), half(outA));
        }
    """

    @Composable
    fun rememberShader(): RuntimeShader? = remember {
        runCatching { RuntimeShader(AGSL_SOURCE) }.getOrNull()
    }

    fun createEffect(
        shader: RuntimeShader,
        width: Float,
        height: Float,
        progress: Float,
        density: Float,
        isDark: Boolean
    ): RenderEffect {
        shader.setFloatUniform("iResolution", width, height)
        shader.setFloatUniform("iProgress", progress.coerceIn(0f, 1f))
        shader.setFloatUniform("iDensity", density)
        shader.setFloatUniform("iIsDark", if (isDark) 1f else 0f)
        return AndroidRenderEffect.createRuntimeShaderEffect(shader, "composable")
            .asComposeRenderEffect()
    }
}

@Composable
private fun StandbyAuroraCanvas(
    phase: Float,
    isDark: Boolean,
    modifier: Modifier = Modifier
) {
    val ice = Color(0xFFE8FFF6)
    val mint = Color(0xFF3DDC97)
    val deep = Color(0xFF00A878)
    Canvas(modifier = modifier) {
        if (size.width <= 0f || size.height <= 0f) return@Canvas
        val angle = (phase * 2.0 * PI).toFloat()
        val driftX = size.width * (0.5f + 0.045f * sin(angle))
        val breath = 0.72f + 0.28f * (0.5f + 0.5f * sin(angle))
        val scale = if (isDark) 1f else 0.78f

        // Layer 1: slim top-edge elliptical aurora (~56-72dp tall)
        val bodyH = size.height * 0.92f
        val bodyW = size.width * 0.86f
        drawOval(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0f to ice.copy(alpha = 0.34f * breath * scale),
                    0.38f to mint.copy(alpha = 0.30f * breath * scale),
                    0.75f to deep.copy(alpha = 0.12f * breath * scale),
                    1f to Color.Transparent
                ),
                center = Offset(driftX, 0f),
                radius = bodyW * 0.5f
            ),
            topLeft = Offset(driftX - bodyW * 0.5f, -bodyH * 0.72f),
            size = Size(bodyW, bodyH * 1.44f)
        )

        // Layer 2: thin specular bezel rim hairline along y = 0
        val rimW = size.width * 0.64f
        val rimH = 3.5.dp.toPx()
        drawRect(
            brush = Brush.horizontalGradient(
                colorStops = arrayOf(
                    0f to Color.Transparent,
                    0.28f to mint.copy(alpha = 0.58f * breath * scale),
                    0.50f to ice.copy(alpha = 0.88f * breath * scale),
                    0.72f to mint.copy(alpha = 0.58f * breath * scale),
                    1f to Color.Transparent
                ),
                startX = driftX - rimW * 0.5f,
                endX = driftX + rimW * 0.5f
            ),
            topLeft = Offset(driftX - rimW * 0.5f, 0f),
            size = Size(rimW, rimH)
        )
    }
}

@Composable
private fun StandbySpecularAurora(
    reduceMotion: Boolean,
    modifier: Modifier = Modifier
) {
    val isDark = AbTheme.isDark
    val phase = if (reduceMotion) {
        0.25f
    } else {
        val transition = rememberInfiniteTransition(label = "nfc-standby-aurora")
        val value by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = AURORA_CYCLE_MS, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "nfc-aurora-phase"
        )
        value
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        val shader = Api33StandbyAuroraShader.rememberShader()
        if (shader != null) {
            Api33StandbyAuroraShader.Draw(
                shader = shader,
                phase = phase,
                isDark = isDark,
                modifier = modifier
            )
            return
        }
    }
    StandbyAuroraCanvas(
        phase = phase,
        isDark = isDark,
        modifier = modifier
    )
}

@Composable
private fun ReduceMotionFadeGlow(
    progress: Float,
    modifier: Modifier = Modifier
) {
    val mint = Color(0xFF3DDC97)
    val ice = Color(0xFFE8FFF6)
    Canvas(modifier = modifier) {
        val alpha = if (progress < 0.42f) {
            (progress / 0.42f) * 0.36f
        } else {
            ((1f - progress) / 0.58f) * 0.36f
        }
        val center = Offset(size.width * 0.5f, 0f)
        val radius = size.width * 0.72f
        if (radius > 0f) {
            drawCircle(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0f to ice.copy(alpha = alpha * 0.90f),
                        0.42f to mint.copy(alpha = alpha),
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

@Composable
private fun NameDropCanvasEruption(
    progress: Float,
    modifier: Modifier = Modifier
) {
    val mint = Color(0xFF3DDC97)
    val aqua = Color(0xFF7FFFD4)
    val cyan = Color(0xFF5CE1FF)
    val deep = Color(0xFF00A878)

    Canvas(modifier = modifier) {
        if (size.width <= 0f || size.height <= 0f) return@Canvas
        val center = Offset(size.width * 0.5f, 0f)
        val maxR = 1.35f * maxOf(size.width, size.height)
        val wt = ((progress - 0.11f) / 0.64f).coerceIn(0f, 1f)
        val ease = (1f - exp((-4.2f * wt).toDouble()).toFloat()) * 1.01523f
        val globalFade = (1f - ((progress - 0.76f) / 0.24f).coerceIn(0f, 1f))
        val domeHold = (1f - ((progress - 0.38f) / 0.62f).coerceIn(0f, 1f))
        val ignite = (progress / 0.133f).coerceIn(0f, 1f)

        // Top-edge luminous white -> aquamarine -> mint bloom
        val coreRadius = size.width * (0.28f + 0.58f * ignite) * (0.4f + 0.6f * domeHold)
        if (coreRadius > 0f && domeHold > 0.01f) {
            drawCircle(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0f to Color.White.copy(alpha = 0.78f * domeHold * ignite),
                        0.34f to aqua.copy(alpha = 0.52f * domeHold * ignite),
                        0.68f to mint.copy(alpha = 0.24f * domeHold * ignite),
                        1f to Color.Transparent
                    ),
                    center = center,
                    radius = coreRadius
                ),
                radius = coreRadius,
                center = center
            )
        }

        // Sweeping specular mint/cyan shockwave rings
        if (wt > 0f) {
            val baseR = ease * maxR
            val offsets = floatArrayOf(0f, -8f, -18f)
            val ringColors = arrayOf(Color.White, cyan, mint)
            val alphaWeights = floatArrayOf(0.88f, 0.56f, 0.44f)
            val strokeDps = floatArrayOf(3.2f, 4.2f, 5.2f)
            for (i in offsets.indices) {
                val r = baseR + offsets[i].dp.toPx()
                if (r <= 4f) continue
                val fade = (1f - wt * 0.85f) * globalFade
                drawCircle(
                    color = ringColors[i].copy(alpha = (alphaWeights[i] * fade).coerceIn(0f, 1f)),
                    radius = r,
                    center = center,
                    style = Stroke(width = (strokeDps[i] * (1f - wt * 0.55f)).dp.toPx())
                )
            }
            // Subtle top-to-bottom sheen fading smoothly
            drawRect(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        deep.copy(alpha = 0.18f * globalFade * domeHold),
                        Color.Transparent
                    ),
                    startY = 0f,
                    endY = size.height * 0.26f
                ),
                size = Size(size.width, size.height * 0.26f)
            )
        }
    }
}

/**
 * Full-screen optical NameDrop wrapper applied around the root screen content.
 * - Idle: `renderEffect = null` (**0% GPU overhead**); optional slim `72dp` edge-hugging
 *   specular aurora when [standbyAurora] is true.
 * - Active tap (`0ms -> 1050ms`): API 33+ AGSL `RenderEffect` convex lens refraction,
 *   radial chromatic aberration (RGB split), organic top bloom, luminous cyan/mint shockwave,
 *   and synchronized 3-stage pull/float/recoil screen motion.
 */
@Composable
fun NameDropOpticalContainer(
    eruptionTrigger: Long,
    standbyAurora: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val reduceMotion = AbTheme.accessibility.reduceMotion
    val isDark = AbTheme.isDark

    val eruption = remember { Animatable(0f) }
    val pullYDp = remember { Animatable(0f) }
    val scaleAnim = remember { Animatable(1f) }

    LaunchedEffect(eruptionTrigger, reduceMotion) {
        if (eruptionTrigger == 0L) return@LaunchedEffect
        eruption.snapTo(0f)
        if (reduceMotion) {
            pullYDp.snapTo(0f)
            scaleAnim.snapTo(1f)
            eruption.animateTo(
                targetValue = 1f,
                animationSpec = tween(durationMillis = REDUCE_MOTION_DURATION_MS, easing = FastOutSlowInEasing)
            )
            eruption.snapTo(0f)
        } else {
            coroutineScope {
                launch {
                    eruption.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(durationMillis = NAME_DROP_DURATION_MS, easing = LinearEasing)
                    )
                    eruption.snapTo(0f)
                }
                launch {
                    pullYDp.snapTo(0f)
                    pullYDp.animateTo(-5f, tween(durationMillis = 140, easing = FastOutSlowInEasing))
                    pullYDp.animateTo(-2f, tween(durationMillis = 580, easing = FastOutSlowInEasing))
                    pullYDp.animateTo(0f, spring(dampingRatio = 0.78f, stiffness = 360f))
                }
                launch {
                    scaleAnim.snapTo(1f)
                    scaleAnim.animateTo(1.018f, tween(durationMillis = 140, easing = FastOutSlowInEasing))
                    scaleAnim.animateTo(1.008f, tween(durationMillis = 580, easing = FastOutSlowInEasing))
                    scaleAnim.animateTo(1f, spring(dampingRatio = 0.78f, stiffness = 360f))
                }
            }
        }
    }

    val progress = eruption.value
    val shader = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Api33NameDropRenderEffect.rememberShader()
    } else {
        null
    }

    Box(modifier = modifier) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    transformOrigin = TransformOrigin(0.5f, 0f)
                    scaleX = scaleAnim.value
                    scaleY = scaleAnim.value
                    translationY = pullYDp.value.dp.toPx()
                    renderEffect = if (
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                        !reduceMotion &&
                        shader != null &&
                        progress > 0f &&
                        progress < 1f &&
                        size.width > 0f &&
                        size.height > 0f
                    ) {
                        Api33NameDropRenderEffect.createEffect(
                            shader = shader,
                            width = size.width,
                            height = size.height,
                            progress = progress,
                            density = density,
                            isDark = isDark
                        )
                    } else {
                        null
                    }
                },
            content = content
        )

        // Standby slim specular aurora hugging top-center bezel (zero full-screen shader cost)
        if (standbyAurora && progress == 0f) {
            StandbySpecularAurora(
                reduceMotion = reduceMotion,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(72.dp)
                    .align(Alignment.TopCenter)
            )
        }

        // Fallbacks when Reduce Motion is enabled or device runs below Android 13 / shader unavailable
        if (progress > 0f && (reduceMotion || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || shader == null)) {
            if (reduceMotion) {
                ReduceMotionFadeGlow(
                    progress = progress,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                NameDropCanvasEruption(
                    progress = progress,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

/**
 * Overlay-only NameDrop feedback kept for embedded surfaces (e.g. `ShareActivity` sheet)
 * and Compose previews. Upgrades standby phase to the slim bezel-hugging specular aurora.
 */
@Composable
fun NameDropEruptionOverlay(
    eruptionTrigger: Long,
    nfcReady: Boolean,
    modifier: Modifier = Modifier
) {
    val reduceMotion = AbTheme.accessibility.reduceMotion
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

    val t = eruption.value
    Box(modifier = modifier) {
        if (nfcReady && t == 0f) {
            StandbySpecularAurora(
                reduceMotion = reduceMotion,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(72.dp)
                    .align(Alignment.TopCenter)
            )
        }
        if (t > 0f) {
            if (reduceMotion) {
                ReduceMotionFadeGlow(
                    progress = t,
                    modifier = Modifier.matchParentSize()
                )
            } else {
                NameDropCanvasEruption(
                    progress = t,
                    modifier = Modifier.matchParentSize()
                )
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
                        val pulse = sin(offset * PI).toFloat().coerceIn(0f, 1f)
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
