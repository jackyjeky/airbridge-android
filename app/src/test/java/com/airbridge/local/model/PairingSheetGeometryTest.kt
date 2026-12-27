package com.airbridge.local.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PairingSheetGeometryTest {

    @Test
    fun standard_detent_values_match_spec() {
        val half = PairingSheetGeometry.compute(0f)
        assertEquals(0f, half.clampedProgress, 0.0001f)
        assertEquals(10f, half.outerInsetDp, 0.0001f)
        assertEquals(36f, half.topRadiusDp, 0.0001f)
        assertEquals(36f, half.bottomRadiusDp, 0.0001f)

        val mid = PairingSheetGeometry.compute(0.5f)
        assertEquals(0.5f, mid.clampedProgress, 0.0001f)
        assertEquals(5f, mid.outerInsetDp, 0.0001f)
        assertEquals(30f, mid.topRadiusDp, 0.0001f)
        assertEquals(18f, mid.bottomRadiusDp, 0.0001f)

        val full = PairingSheetGeometry.compute(1f)
        assertEquals(1f, full.clampedProgress, 0.0001f)
        assertEquals(0f, full.outerInsetDp, 0.0001f)
        assertEquals(24f, full.topRadiusDp, 0.0001f)
        assertEquals(0f, full.bottomRadiusDp, 0.0001f)
    }

    @Test
    fun spring_overshoot_and_undershoot_never_produce_negative_dp() {
        val samples = floatArrayOf(-0.5f, -0.01f, 1.005f, 1.25f, 2.0f)
        for (raw in samples) {
            val metrics = PairingSheetGeometry.compute(raw)
            assertTrue("clampedProgress out of range for $raw", metrics.clampedProgress in 0f..1f)
            assertTrue("outerInsetDp negative for $raw", metrics.outerInsetDp.isFinite() && metrics.outerInsetDp >= 0f)
            assertTrue("topRadiusDp negative for $raw", metrics.topRadiusDp.isFinite() && metrics.topRadiusDp >= 0f)
            assertTrue("bottomRadiusDp negative for $raw", metrics.bottomRadiusDp.isFinite() && metrics.bottomRadiusDp >= 0f)
        }
    }

    @Test
    fun non_finite_inputs_fall_back_safely() {
        val nonFinite = floatArrayOf(Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY)
        for (raw in nonFinite) {
            val metrics = PairingSheetGeometry.compute(raw)
            assertEquals(0f, metrics.clampedProgress, 0.0001f)
            assertTrue(metrics.outerInsetDp.isFinite() && metrics.outerInsetDp >= 0f)
            assertTrue(metrics.topRadiusDp.isFinite() && metrics.topRadiusDp >= 0f)
            assertTrue(metrics.bottomRadiusDp.isFinite() && metrics.bottomRadiusDp >= 0f)
        }
    }

    @Test
    fun clamp_alpha_bounds_and_handles_non_finite() {
        assertEquals(0f, PairingSheetGeometry.clampAlpha(-0.2f), 0.0001f)
        assertEquals(0.5f, PairingSheetGeometry.clampAlpha(0.5f), 0.0001f)
        assertEquals(1f, PairingSheetGeometry.clampAlpha(1.2f), 0.0001f)
        assertEquals(0f, PairingSheetGeometry.clampAlpha(Float.NaN), 0.0001f)
        assertEquals(0f, PairingSheetGeometry.clampAlpha(Float.POSITIVE_INFINITY), 0.0001f)
    }
}
