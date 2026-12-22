package com.airbridge.local.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StabilityTipTest {

    @Test
    fun all_four_combinations() {
        assertTrue(StabilityTip.shouldShow(false, false))
        assertFalse(StabilityTip.shouldShow(true, false))
        assertFalse(StabilityTip.shouldShow(false, true))
        assertFalse(StabilityTip.shouldShow(true, true))
    }

    @Test
    fun only_other_hosts_of_this_subnet_are_probed() {
        val self = "192.168.43.1"
        assertTrue(PeerFilter.isCandidate("192.168.43.5", self))
        assertFalse(PeerFilter.isCandidate(self, self))
        assertFalse(PeerFilter.isCandidate("192.168.43.0", self))
        assertFalse(PeerFilter.isCandidate("192.168.43.255", self))
        assertFalse(PeerFilter.isCandidate("192.168.44.5", self))
        assertFalse(PeerFilter.isCandidate("bukan-ip", self))
    }

    @Test
    fun the_filter_follows_a_random_hotspot_subnet() {
        // LocalOnlyHotspot does not use 192.168.43.x on every phone.
        val self = "192.168.232.1"
        assertTrue(PeerFilter.isCandidate("192.168.232.57", self))
        assertFalse(PeerFilter.isCandidate(self, self))
        assertFalse(PeerFilter.isCandidate("192.168.43.57", self))
        assertFalse(PeerFilter.isCandidate("192.168.232.0", self))
        assertFalse(PeerFilter.isCandidate("192.168.232.255", self))
    }
}
