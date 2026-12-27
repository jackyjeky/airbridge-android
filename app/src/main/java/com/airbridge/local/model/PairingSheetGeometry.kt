package com.airbridge.local.model

/** Clamped geometry metrics for the Pairing inset floating sheet. */
data class PairingSheetMetrics(
    val clampedProgress: Float,
    val outerInsetDp: Float,
    val topRadiusDp: Float,
    val bottomRadiusDp: Float
)

/**
 * Pure-Kotlin geometry guards keeping Pairing sheet padding, corner radii, and
 * backdrop scrim alpha finite and non-negative even if an animation overshoots.
 */
object PairingSheetGeometry {
    fun compute(expandProgress: Float): PairingSheetMetrics {
        val p = if (expandProgress.isFinite()) expandProgress.coerceIn(0f, 1f) else 0f
        return PairingSheetMetrics(
            clampedProgress = p,
            outerInsetDp = (10f * (1f - p)).coerceAtLeast(0f),
            topRadiusDp = (36f - 12f * p).coerceAtLeast(0f),
            bottomRadiusDp = (36f * (1f - p)).coerceAtLeast(0f)
        )
    }

    fun clampAlpha(alpha: Float): Float =
        if (alpha.isFinite()) alpha.coerceIn(0f, 1f) else 0f
}
