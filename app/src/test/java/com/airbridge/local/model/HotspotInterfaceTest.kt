package com.airbridge.local.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HotspotInterfaceTest {

    private val sta = Ipv4Binding("wlan0", "192.168.1.44", 24)

    @Test
    fun the_new_ap_interface_wins_over_the_station_wlan0() {
        val after = listOf(sta, Ipv4Binding("ap0", "192.168.43.1", 24))
        assertEquals("ap0", HotspotInterface.softApFrom(listOf(sta), after)?.name)
        assertEquals("192.168.43.1", HotspotInterface.softApFrom(listOf(sta), after)?.address)
        assertEquals("diff_named", HotspotInterface.modeOf(HotspotInterface.softApFrom(listOf(sta), after)))
    }

    @Test
    fun uncommon_new_interface_names_are_still_picked() {
        listOf("ap_br_wlan2", "wlan3", "wifi-ap0", "p2p-wlan0-0").forEach { name ->
            val after = listOf(sta, Ipv4Binding(name, "192.168.210.1", 24))
            assertEquals(name, HotspotInterface.softApFrom(listOf(sta), after)?.name)
        }
    }

    @Test
    fun a_random_subnet_is_just_as_good() {
        val after = listOf(sta, Ipv4Binding("softap0", "192.168.210.1", 24))
        assertEquals("softap0", HotspotInterface.softApFrom(listOf(sta), after)?.name)
    }

    @Test
    fun nothing_new_means_unknown() {
        assertNull(HotspotInterface.softApFrom(listOf(sta), listOf(sta)))
        assertEquals("timeout", HotspotInterface.modeOf(null))
    }

    @Test
    fun a_brand_new_wlan0_address_is_a_last_resort() {
        // With before empty (Wi-Fi was off) a new wlan0 AP address is accepted.
        val fresh = listOf(Ipv4Binding("wlan0", "192.168.43.1", 24))
        assertEquals("192.168.43.1", HotspotInterface.softApFrom(emptyList(), fresh)?.address)
        assertEquals("diff_any", HotspotInterface.modeOf(fresh.first()))
    }

    @Test
    fun the_old_address_of_an_interface_is_ignored() {
        val after = listOf(
            sta, // already known: ignored
            Ipv4Binding("wlan0", "192.168.43.1", 24) // second IPv4 on the same interface
        )
        assertEquals("192.168.43.1", HotspotInterface.softApFrom(listOf(sta), after)?.address)
    }

    @Test
    fun loopback_and_link_local_are_refused() {
        val after = listOf(
            Ipv4Binding("ap0", "127.0.0.1", 8),
            Ipv4Binding("swlan0", "169.254.10.20", 16)
        )
        assertNull(HotspotInterface.softApFrom(emptyList(), after))
        assertFalse(HotspotInterface.isUsable(Ipv4Binding("x", "127.0.0.1", 8)))
        assertFalse(HotspotInterface.isUsable(Ipv4Binding("x", "169.254.1.2", 16)))
        assertTrue(HotspotInterface.isUsable(Ipv4Binding("x", "192.168.43.1", 24)))
    }

    @Test
    fun ap_names_are_recognized_and_wlan0_is_not() {
        assertTrue(HotspotInterface.isApName("ap0"))
        assertTrue(HotspotInterface.isApName("swlan0"))
        assertTrue(HotspotInterface.isApName("softap0"))
        assertTrue(HotspotInterface.isApName("wlan1"))
        assertTrue(HotspotInterface.isApName("wlan3"))
        assertTrue(HotspotInterface.isApName("wifi-ap0"))
        assertTrue(HotspotInterface.isApName("ap_br_wlan2"))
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

    @Test
    fun polling_keeps_trying_until_the_interface_appears() {
        var now = 0L
        var attempt = 0
        val staOnly = listOf(sta)
        val withAp = listOf(sta, Ipv4Binding("ap0", "192.168.43.1", 24))
        val result = SoftApPoller.poll(
            before = staOnly,
            timeoutMs = 6_000L,
            intervalMs = 200L,
            snapshot = {
                attempt++
                if (attempt >= 3) withAp else staOnly
            },
            sleep = { now += it },
            clock = { now }
        )
        assertEquals(3, result.polls)
        assertEquals("ap0", result.binding?.name)
        assertEquals(400L, result.elapsedMs)
    }

    @Test
    fun polling_gives_up_after_the_timeout() {
        var now = 0L
        val result = SoftApPoller.poll(
            before = listOf(sta),
            timeoutMs = 600L,
            intervalMs = 200L,
            snapshot = { listOf(sta) },
            sleep = { now += it },
            clock = { now }
        )
        assertNull(result.binding)
        assertEquals(4, result.polls)
        assertEquals(600L, result.elapsedMs)
    }
}
