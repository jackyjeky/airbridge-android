package com.airbridge.local.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BandStrategyTest {

    @Test
    fun the_compatible_choice_goes_straight_to_local_only() {
        val plan = BandStrategy.plan(HotspotBandPreference.GHZ_2_4, androidQPlus = true, supports5Ghz = true)
        assertEquals(HotspotEngine.LOCAL_ONLY, plan.engine)
        assertEquals(false, plan.fiveGhz)
    }

    @Test
    fun auto_stays_on_the_proven_local_only_hotspot() {
        assertEquals(
            BandPlan(HotspotEngine.LOCAL_ONLY, fiveGhz = false, mayFallback = false),
            BandStrategy.plan(HotspotBandPreference.AUTO, androidQPlus = true, supports5Ghz = true)
        )
    }

    @Test
    fun five_ghz_tries_the_reflection_probe_first_when_supported() {
        val plan = BandStrategy.plan(HotspotBandPreference.GHZ_5, androidQPlus = true, supports5Ghz = true)
        assertEquals(HotspotEngine.LOCAL_ONLY_5GHZ_PROBE, plan.engine)
        assertTrue(plan.fiveGhz)
        assertTrue(plan.mayFallback)
    }

    @Test
    fun without_android_q_or_5ghz_support_it_stays_on_local_only() {
        listOf(
            BandStrategy.plan(HotspotBandPreference.AUTO, androidQPlus = false, supports5Ghz = true),
            BandStrategy.plan(HotspotBandPreference.AUTO, androidQPlus = true, supports5Ghz = false),
            BandStrategy.plan(HotspotBandPreference.GHZ_5, androidQPlus = false, supports5Ghz = false)
        ).forEach { plan ->
            assertEquals(HotspotEngine.LOCAL_ONLY, plan.engine)
            assertEquals(false, plan.fiveGhz)
        }
    }

    @Test
    fun a_failed_wifi_direct_falls_back_exactly_once() {
        val first = BandStrategy.plan(HotspotBandPreference.GHZ_5, androidQPlus = true, supports5Ghz = true)
        val second = BandStrategy.afterFailure(first)
        assertEquals(BandPlan(HotspotEngine.LOCAL_ONLY, fiveGhz = false, mayFallback = false), second)
        assertNull(BandStrategy.afterFailure(second!!))
    }

    @Test
    fun local_only_has_no_fallback() {
        val plan = BandStrategy.plan(HotspotBandPreference.GHZ_2_4, androidQPlus = true, supports5Ghz = true)
        assertNull(BandStrategy.afterFailure(plan))
    }
}
