package com.airbridge.local.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BandStrategyTest {

    @Test
    fun with_5ghz_support_the_probe_is_tried_first() {
        val plan = BandStrategy.plan(androidQPlus = true, supports5Ghz = true)
        assertEquals(HotspotEngine.LOCAL_ONLY_5GHZ_PROBE, plan.engine)
        assertTrue(plan.fiveGhz)
        assertTrue(plan.mayFallback)
    }

    @Test
    fun without_android_q_or_5ghz_support_it_stays_on_the_standard_hotspot() {
        listOf(
            BandStrategy.plan(androidQPlus = false, supports5Ghz = true),
            BandStrategy.plan(androidQPlus = true, supports5Ghz = false),
            BandStrategy.plan(androidQPlus = false, supports5Ghz = false)
        ).forEach { plan ->
            assertEquals(HotspotEngine.LOCAL_ONLY, plan.engine)
            assertEquals(false, plan.fiveGhz)
            assertEquals(false, plan.mayFallback)
        }
    }

    @Test
    fun a_failed_probe_falls_back_exactly_once() {
        val first = BandStrategy.plan(androidQPlus = true, supports5Ghz = true)
        val second = BandStrategy.afterFailure(first)
        assertEquals(BandPlan(HotspotEngine.LOCAL_ONLY, fiveGhz = false, mayFallback = false), second)
        assertNull(BandStrategy.afterFailure(second!!))
    }

    @Test
    fun the_emergency_2_4_link_only_shows_on_a_5ghz_hotspot() {
        assertTrue(BandStrategy.shows24GhzLink(HotspotBandPreference.GHZ_5))
        assertFalse(BandStrategy.shows24GhzLink(HotspotBandPreference.GHZ_2_4))
        assertFalse(BandStrategy.shows24GhzLink(HotspotBandPreference.AUTO))
    }

    @Test
    fun the_standard_hotspot_has_no_fallback() {
        val plan = BandStrategy.plan(androidQPlus = true, supports5Ghz = false)
        assertNull(BandStrategy.afterFailure(plan))
    }
}
