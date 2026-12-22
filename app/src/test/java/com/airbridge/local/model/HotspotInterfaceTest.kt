package com.airbridge.local.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HotspotInterfaceTest {

    private val sta = Ipv4Binding("wlan0", "192.168.1.42", 24)

    @Test
    fun the_new_ap_interface_wins_over_the_station_wlan0() {
        val before = listOf(sta)
        val after = listOf(
            sta,
            Ipv4Binding("ap0", "192.168.43.1", 24)
        )
        assertEquals("ap0", HotspotInterface.softApFrom(before, after)?.name)
        assertEquals("192.168.43.1", HotspotInterface.softApFrom(before, after)?.address)
    }

    @Test
    fun a_random_subnet_is_just_as_good() {
        val before = listOf(sta)
        val after = listOf(sta, Ipv4Binding("swlan0", "192.168.210.1", 24))
        assertEquals("swlan0", HotspotInterface.softApFrom(before, after)?.name)
    }

    @Test
    fun no_new_interface_means_unknown_not_wlan0() {
        assertNull(HotspotInterface.softApFrom(listOf(sta), listOf(sta)))
        // A new address on the station interface is still not an AP.
        val after = listOf(Ipv4Binding("wlan0", "192.168.1.99", 24))
        assertNull(HotspotInterface.softApFrom(listOf(sta), after))
    }

    @Test
    fun ap_names_are_recognized_and_wlan0_is_not() {
        assertTrue(HotspotInterface.isApName("ap0"))
        assertTrue(HotspotInterface.isApName("swlan0"))
        assertTrue(HotspotInterface.isApName("softap0"))
        assertTrue(HotspotInterface.isApName("wlan1"))
        assertFalse(HotspotInterface.isApName("wlan0"))
        assertFalse(HotspotInterface.isApName("rmnet0"))
    }

    @Test
    fun the_router_gateway_is_not_probed() {
        val self = "192.168.43.1"
        assertTrue(HotspotInterface.isProbeable("192.168.43.57", self))
        assertFalse(HotspotInterface.isProbeable("192.168.43.1", self)) // us
        assertFalse(HotspotInterface.isProbeable("192.168.43.0", self))
        assertFalse(HotspotInterface.isProbeable("192.168.43.255", self))
        assertFalse(HotspotInterface.isProbeable("192.168.1.57", self))

        // If the AP is not .1, the .1 gateway of that /24 is skipped too.
        val oddSelf = "192.168.43.9"
        assertFalse(HotspotInterface.isProbeable("192.168.43.1", oddSelf))
        assertTrue(HotspotInterface.isProbeable("192.168.43.57", oddSelf))
    }
}
