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
import androidx.compose.ui.zIndex
import com.airbridge.local.ui.theme.AbTheme
import com.airbridge.local.ui.theme.IosPalette
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.PI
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

private const val NAME_DROP_DURATION_MS = 1150
private const val REDUCE_MOTION_DURATION_MS = 380
private const val AURORA_CYCLE_MS = 2800

/**
 * Slim bezel-hugging specular aurora rendered along the top 96dp edge while pairing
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

            // Layer 1: soft ambient mint-emerald aurora hugging top-center bezel (~96dp)
            float yDip = ny * (1.0 - 0.14 * wave * horiz);
            float auroraBody = exp(-yDip * 2.2) * (1.0 - smoothstep(0.58, 1.0, ny));
            float aurora = auroraBody * horiz * (0.78 + 0.22 * wave) * breath;

            // Layer 2: luminous mint-white rim spilling visibly below camera cutout (y = 0..44dp)
            float yDp = fragCoord.y / max(iDensity, 0.5);
            float rimBand = exp(-(yDp * yDp) / 480.0) * exp(-(dx * dx) * 1.35) * (0.80 + 0.20 * wave) * breath;
            float rimEdge = exp(-(yDp * yDp) / 22.0) * exp(-(dx * dx) * 1.15) * (0.82 + 0.18 * wave) * breath;

            float3 cIceWhite = float3(0.910, 1.0, 0.965);
            float3 cMint     = float3(0.239, 0.863, 0.592);
            float3 cEmerald  = float3(0.0, 0.659, 0.471);

            float coreMix = clamp(rimEdge * 0.85 + rimBand * 0.55 + exp(-yDip * 6.0) * 0.35, 0.0, 1.0);
            float3 auroraCol = mix(cMint, cIceWhite, coreMix);
            if (iIsDark < 0.5) {
                auroraCol = mix(cEmerald, cMint, 0.50 + 0.50 * coreMix);
                auroraCol = mix(auroraCol, cIceWhite, clamp(rimEdge * 0.65 + rimBand * 0.28, 0.0, 1.0));
            }

            float darkScale = (iIsDark > 0.5) ? 1.0 : 0.82;
            float alpha = clamp((aurora * 0.34 + rimBand * 0.28 + rimEdge * 0.16) * darkScale, 0.0, 0.54);
            float3 rgb = clamp(auroraCol * (0.95 + 0.15 * rimBand), 0.0, 1.0);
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
            if (!size.width.isFinite() || !size.height.isFinite() || size.width <= 0f || size.height <= 0f) return@Canvas
            if (!density.isFinite() || density <= 0f) return@Canvas
            val safePhase = if (phase.isFinite()) phase else 0f
            shader.setFloatUniform("iResolution", size.width, size.height)
            shader.setFloatUniform("iPhase", safePhase)
            shader.setFloatUniform("iDensity", density)
            shader.setFloatUniform("iIsDark", if (isDark) 1f else 0f)
            drawRect(brush = ShaderBrush(shader))
        }
    }
}

/**
 * Full-screen Android 13+ (API 33) AGSL RenderEffect calibrated for Apple NameDrop feel (1150ms):
 * 1. `0.00 -> 0.18`: bright elliptical liquid droplet swells at top-center bezel first.
 * 2. `0.15 -> 0.78`: wide asymmetric Gaussian liquid wave sweeps smoothly (`1 - (1 - u)^2.6`)
 *    with boosted upper-mid convex lens warp and radial RGB chromatic aberration.
 * 3. `0.78 -> 1.00`: all light clears cleanly back to pure OLED black with zero lingering haze.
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
            float maxDim = max(res.x, res.y);
            float p = clamp(iProgress, 0.0, 1.0);

            float2 origin = float2(res.x * 0.5, 0.0);
            float2 delta = fragCoord - origin;
            float dist = length(delta);
            float2 dir = delta / max(dist, 1.0);
            float nx = (fragCoord.x - origin.x) / max(res.x * 0.5, 1.0);
            float ny = fragCoord.y / max(res.y, 1.0);

            // Organic fluid noise modulation (2-octave trig)
            float fNoise = 0.5 + 0.5 * (
                0.60 * sin(nx * 5.5 + p * 7.5 + ny * 3.5) +
                0.40 * sin(nx * 10.0 - p * 10.5 + sin(ny * 6.0) * 1.3)
            );

            // Phase 1 (0.00 -> 0.18 prominent swell at top-center, clean decay < 0.60):
            // Flat elliptical bezel-hugging liquid droplet at top-center
            float dropIn   = smoothstep(0.0, 0.17, p);
            float hotIn    = smoothstep(0.0, 0.075, p);
            float bloomOut = 1.0 - smoothstep(0.22, 0.58, p);
            float hotOut   = 1.0 - smoothstep(0.20, 0.44, p);
            float rimOut   = 1.0 - smoothstep(0.22, 0.60, p);

            float swellSize = mix(0.26, 1.0, dropIn) * mix(0.30, 1.0, bloomOut);
            float rx = max(res.x * 0.46 * swellSize, 1.0);
            float centerDip = 1.0 + 0.36 * exp(-(nx * nx) * 4.2) * dropIn * bloomOut;
            float ryBase = min(74.0 * dens, res.y * 0.105);
            float ry = max(ryBase * swellSize * centerDip, 1.0);

            float fluidEdge = 1.0 + 0.10 * (fNoise - 0.5);
            float ex = (fragCoord.x - origin.x) / (rx * fluidEdge);
            float ey = fragCoord.y / (ry * fluidEdge);
            float eDist2 = ex * ex + ey * ey;
            float yCutoff = 1.0 - smoothstep(ry * 1.45, ry * 2.35, fragCoord.y);

            float dropletBody = exp(-eDist2 * 1.85) * yCutoff * dropIn * bloomOut;
            float hotCore     = exp(-eDist2 * 5.20) * yCutoff * hotIn * hotOut;
            float yDp = fragCoord.y / dens;
            float topRim = exp(-(yDp * yDp) / 10.0) * exp(-(nx * nx) * (1.5 / max(swellSize, 0.35))) * hotIn * rimOut;

            // Phase 2 (0.16 -> 0.88): smooth liquid wave sweep across screen (~680-750ms visible)
            float u = clamp((p - 0.16) / 0.72, 0.0, 1.0);
            float s = u * u * (3.0 - 2.0 * u);
            float q = 1.0 - (1.0 - u) * (1.0 - u);
            float ease = mix(s, q, 0.25);

            float waveR = ease * 1.15 * maxDim;
            float bandW = mix(0.22, 0.28, ease) * maxDim;
            float signedD = dist - waveR;
            float sigmaFront = bandW * 0.26;
            float sigmaBack  = bandW * 0.56;
            float sigma = (signedD >= 0.0) ? sigmaFront : sigmaBack;
            float uBand = signedD / max(sigma, 1.0);
            float waveEnv = exp(-(uBand * uBand));
            float waveGate = smoothstep(0.0, 0.09, u) * (1.0 - smoothstep(0.76, 1.0, u));

            // Convex lens warp (boosted in upper-mid screen) + softened RGB chromatic aberration
            float radialSafe = smoothstep(0.0, 20.0 * dens, dist);
            float upperMidBoost = 1.0 + 0.42 * (1.0 - smoothstep(0.08, 0.72, dist / maxDim));
            float lensMagnify = uBand * exp(-(uBand * uBand) * 1.15);
            float rippleSwell = waveEnv * 0.92 + lensMagnify * 0.58;
            float waveDisp = rippleSwell * waveGate * 24.0 * dens * upperMidBoost * radialSafe;
            float dropDisp = dropletBody * 11.0 * dens * radialSafe;
            float2 refracted = fragCoord - dir * (waveDisp + dropDisp);

            float chromaEnv = exp(-(uBand * uBand) * 1.55) * waveGate;
            float chromaScale = clamp(dens * 0.36, 0.75, 1.15);
            float chromaPx = (2.4 + 0.85 * (1.0 - u)) * chromaScale * chromaEnv
                           + dropletBody * 1.25 * chromaScale * radialSafe;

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

            // Restrained translucent liquid sheen (~55-60% softer ring glow; zero thin neon ring)
            float crestBand = exp(-(uBand * uBand) * 2.4) * waveGate;
            float leadShift = (signedD - bandW * 0.08) / max(bandW * 0.28, 1.0);
            float leadSheen = exp(-(leadShift * leadShift)) * waveGate;
            float caustic = 0.82 + 0.18 * fNoise;

            float3 cWhite = float3(1.0, 1.0, 1.0);
            float3 cIce   = float3(0.933, 1.0, 0.976);
            float3 cAqua  = float3(0.498, 1.0, 0.831);
            float3 cMint  = float3(0.239, 0.863, 0.592);
            float3 cCyan  = float3(0.361, 0.882, 1.0);
            float3 cDeep  = float3(0.0, 0.580, 0.420);

            float3 dropletCol = mix(cMint, cAqua, clamp(0.55 + 0.35 * fNoise, 0.0, 1.0));
            float3 domeLight  = dropletCol * (dropletBody * 0.62)
                              + cIce * (hotCore * 0.45)
                              + cWhite * (hotCore * 0.95 + topRim * 0.90);
            float3 waveSheen  = (cIce * (crestBand * 0.24)
                              + cCyan * (leadSheen * 0.13)
                              + cMint * (waveEnv * waveGate * 0.08)) * caustic;
            float3 glow = clamp(domeLight + waveSheen, 0.0, 1.0);

            float3 outRgb;
            if (iIsDark > 0.5) {
                outRgb = 1.0 - (1.0 - baseRgb) * (1.0 - glow);
            } else {
                float glowEnergy = clamp(dropletBody * 0.44 + crestBand * 0.24 + leadSheen * 0.14 + waveEnv * waveGate * 0.06, 0.0, 0.62);
                float3 lightTint = mix(cDeep, cCyan, clamp(leadSheen * 1.4, 0.0, 0.60));
                lightTint = mix(lightTint, cAqua, clamp(dropletBody * 0.55, 0.0, 0.50));
                outRgb = mix(baseRgb, lightTint, glowEnergy * 0.50);
                outRgb = mix(outRgb, cWhite, clamp(hotCore * 0.78 + topRim * 0.65 + crestBand * 0.26, 0.0, 0.88));
            }
            outRgb = clamp(outRgb, 0.0, 1.0);
            float outA = max(baseA, clamp(dropletBody * 0.50 + hotCore * 0.70 + crestBand * 0.28, 0.0, 1.0));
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
        if (!size.width.isFinite() || !size.height.isFinite() || size.width <= 0f || size.height <= 0f) return@Canvas
        if (!density.isFinite() || density <= 0f) return@Canvas
        val safePhase = if (phase.isFinite()) phase else 0f
        val angle = (safePhase * 2.0 * PI).toFloat()
        val driftX = size.width * (0.5f + 0.045f * sin(angle))
        val breath = 0.72f + 0.28f * (0.5f + 0.5f * sin(angle))
        val scale = if (isDark) 1f else 0.82f

        // Layer 1: soft ambient mint-emerald aurora hugging top-center bezel (~96dp)
        val bodyH = size.height * 0.96f
        val bodyW = size.width * 0.88f
        drawOval(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0f to ice.copy(alpha = 0.34f * breath * scale),
                    0.34f to mint.copy(alpha = 0.28f * breath * scale),
                    0.72f to deep.copy(alpha = 0.12f * breath * scale),
                    1f to Color.Transparent
                ),
                center = Offset(driftX, 0f),
                radius = bodyW * 0.5f
            ),
            topLeft = Offset(driftX - bodyW * 0.5f, -bodyH * 0.72f),
            size = Size(bodyW, bodyH * 1.44f)
        )

        // Layer 2: soft luminous mint-white band spilling visibly below camera cutout (y = 0..34dp)
        val bandW = size.width * 0.74f
        val bandH = 34.dp.toPx().coerceAtMost(size.height * 0.52f)
        drawOval(
            brush = Brush.radialGradient(
                colorStops = arrayOf(
                    0f to ice.copy(alpha = 0.48f * breath * scale),
                    0.45f to mint.copy(alpha = 0.34f * breath * scale),
                    1f to Color.Transparent
                ),
                center = Offset(driftX, 0f),
                radius = bandW * 0.5f
            ),
            topLeft = Offset(driftX - bandW * 0.5f, -bandH),
            size = Size(bandW, bandH * 2f)
        )

        // Layer 3: crisp subtle rim hairline along y = 0
        val rimW = size.width * 0.62f
        val rimH = 4.dp.toPx()
        drawRect(
            brush = Brush.horizontalGradient(
                colorStops = arrayOf(
                    0f to Color.Transparent,
                    0.26f to mint.copy(alpha = 0.32f * breath * scale),
                    0.50f to ice.copy(alpha = 0.46f * breath * scale),
                    0.74f to mint.copy(alpha = 0.32f * breath * scale),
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

private fun smoothstepFloat(edge0: Float, edge1: Float, x: Float): Float {
    val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

@Composable
private fun NameDropCanvasEruption(
    progress: Float,
    modifier: Modifier = Modifier
) {
    val ice = Color(0xFFEEFFF9)
    val mint = Color(0xFF3DDC97)
    val aqua = Color(0xFF7FFFD4)
    val cyan = Color(0xFF5CE1FF)

    Canvas(modifier = modifier) {
        if (size.width <= 0f || size.height <= 0f) return@Canvas
        val p = progress.coerceIn(0f, 1f)
        val center = Offset(size.width * 0.5f, 0f)
        val maxDim = maxOf(size.width, size.height)

        // Phase 1 (0.00 -> 0.18 swell, peak 0.17..0.22, clean decay by 0.58):
        // Elliptical bezel-hugging white -> aqua -> mint droplet
        val dropIn = smoothstepFloat(0f, 0.17f, p)
        val hotIn = smoothstepFloat(0f, 0.075f, p)
        val bloomOut = 1f - smoothstepFloat(0.22f, 0.58f, p)
        val hotOut = 1f - smoothstepFloat(0.20f, 0.44f, p)
        val swell = (0.26f + 0.74f * dropIn) * (0.30f + 0.70f * bloomOut)
        val dropletAlpha = dropIn * bloomOut

        if (dropletAlpha > 0.005f) {
            val rx = (size.width * 0.46f * swell).coerceAtLeast(1f)
            val ry = (minOf(92.dp.toPx(), size.height * 0.12f) * swell).coerceAtLeast(1f)
            val hotAlpha = hotIn * hotOut
            val scaleY = (ry / rx).coerceAtLeast(0.05f)
            drawContext.canvas.save()
            drawContext.canvas.translate(center.x, 0f)
            drawContext.canvas.scale(1f, scaleY)
            drawOval(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0f to Color.White.copy(alpha = (0.86f * hotAlpha + 0.28f * dropletAlpha).coerceIn(0f, 1f)),
                        0.32f to aqua.copy(alpha = (0.52f * dropletAlpha).coerceIn(0f, 1f)),
                        0.68f to mint.copy(alpha = (0.20f * dropletAlpha).coerceIn(0f, 1f)),
                        1f to Color.Transparent
                    ),
                    center = Offset.Zero,
                    radius = rx
                ),
                topLeft = Offset(-rx, -rx),
                size = Size(rx * 2f, rx * 2f)
            )
            drawContext.canvas.restore()
        }

        // Phase 2 (0.16 -> 0.88): smooth wide translucent liquid wave band (~55% softer, no sonar rings)
        val u = ((p - 0.16f) / 0.72f).coerceIn(0f, 1f)
        val waveGate = smoothstepFloat(0f, 0.09f, u) * (1f - smoothstepFloat(0.76f, 1f, u))
        if (waveGate > 0.005f) {
            val s = u * u * (3f - 2f * u)
            val q = 1f - (1f - u) * (1f - u)
            val ease = s * 0.75f + q * 0.25f
            val waveR = ease * 1.15f * maxDim
            val bandW = (0.22f + 0.06f * ease) * maxDim

            val shiftFactors = floatArrayOf(0.08f, 0f, -0.14f)
            val outerFactors = floatArrayOf(0.28f, 0.30f, 0.36f)
            val innerFactors = floatArrayOf(0.26f, 0.48f, 0.72f)
            val bandColors = arrayOf(cyan, ice, mint)
            val alphaWeights = floatArrayOf(0.13f, 0.24f, 0.09f)

            for (i in shiftFactors.indices) {
                val bandCenterR = waveR + bandW * shiftFactors[i]
                val outerR = (bandCenterR + bandW * outerFactors[i]).coerceAtLeast(2f)
                val innerStop = ((bandCenterR - bandW * innerFactors[i]) / outerR).coerceIn(0f, 0.94f)
                val peakStop = (bandCenterR / outerR).coerceIn(innerStop + 0.01f, 0.98f)
                val peakAlpha = (alphaWeights[i] * waveGate).coerceIn(0f, 1f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colorStops = arrayOf(
                            0f to Color.Transparent,
                            innerStop to Color.Transparent,
                            peakStop to bandColors[i].copy(alpha = peakAlpha),
                            1f to Color.Transparent
                        ),
                        center = center,
                        radius = outerR
                    ),
                    radius = outerR,
                    center = center
                )
            }
        }
    }
}

/**
 * Full-screen optical NameDrop wrapper applied around the root screen content.
 * - Idle: `renderEffect = null` (**0% GPU overhead**); optional slim `80dp` edge-hugging
 *   specular aurora when [standbyAurora] is true.
 * - Active tap (`0ms -> 1150ms`): API 33+ AGSL `RenderEffect` elliptical top droplet swell
 *   (`0.00 -> 0.18`), smooth wide asymmetric liquid wave sweep (`0.16 -> 0.88`, `maxR = 1.15`)
 *   with boosted upper-mid convex lens warp and subtle RGB chromatic aberration, clean recoil,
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
                    pullYDp.animateTo(-6f, tween(durationMillis = 200, easing = FastOutSlowInEasing))
                    pullYDp.animateTo(-1.5f, tween(durationMillis = 610, easing = FastOutSlowInEasing))
                    pullYDp.animateTo(0f, spring(dampingRatio = 0.78f, stiffness = 360f))
                }
                launch {
                    scaleAnim.snapTo(1f)
                    scaleAnim.animateTo(1.018f, tween(durationMillis = 200, easing = FastOutSlowInEasing))
                    scaleAnim.animateTo(1.005f, tween(durationMillis = 610, easing = FastOutSlowInEasing))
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
                        size.width.isFinite() &&
                        size.height.isFinite() &&
                        size.width > 0f &&
                        size.height > 0f &&
                        density.isFinite() &&
                        density > 0f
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

        // Standby slim specular aurora rendered above Connect scrim/shadow (zero full-screen shader cost)
        if (standbyAurora && progress == 0f) {
            StandbySpecularAurora(
                reduceMotion = reduceMotion,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(96.dp)
                    .align(Alignment.TopCenter)
                    .zIndex(50f)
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
                    .height(96.dp)
                    .align(Alignment.TopCenter)
                    .zIndex(50f)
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
