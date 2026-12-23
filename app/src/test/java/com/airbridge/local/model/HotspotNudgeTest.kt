package com.airbridge.local.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HotspotNudgeTest {

    @Test
    fun the_link_stays_quiet_before_fifteen_seconds() {
        assertFalse(HotspotNudge.shouldHighlight(0, peerConnected = false, band = HotspotBandPreference.GHZ_5))
        assertFalse(
            HotspotNudge.shouldHighlight(
                HotspotNudge.NUDGE_AFTER_MS - 1,
                peerConnected = false,
                band = HotspotBandPreference.GHZ_5
            )
        )
    }

    @Test
    fun the_link_is_highlighted_after_fifteen_seconds_without_a_peer() {
        assertTrue(
            HotspotNudge.shouldHighlight(
                HotspotNudge.NUDGE_AFTER_MS,
                peerConnected = false,
                band = HotspotBandPreference.GHZ_5
            )
        )
    }

    @Test
    fun a_connected_device_or_a_2_4_hotspot_never_highlights_it() {
        assertFalse(
            HotspotNudge.shouldHighlight(
                HotspotNudge.NUDGE_AFTER_MS * 2,
                peerConnected = true,
                band = HotspotBandPreference.GHZ_5
            )
        )
        assertFalse(
            HotspotNudge.shouldHighlight(
                HotspotNudge.NUDGE_AFTER_MS * 2,
                peerConnected = false,
                band = HotspotBandPreference.GHZ_2_4
            )
        )
    }
}
