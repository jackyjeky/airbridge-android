package com.airbridge.local.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HotspotSubnetTest {

    @Test
    fun the_prefix_comes_from_the_real_address() {
        // LocalOnlyHotspot picks a random /24: never a hardcoded 192.168.43.
        assertEquals("192.168.232", HotspotSubnet.prefix("192.168.232.1"))
        assertEquals("10.42.7", HotspotSubnet.prefix("10.42.7.9"))
        assertNull(HotspotSubnet.prefix("bukan-ip"))
        assertNull(HotspotSubnet.prefix("1.2.3.999"))
        assertNull(HotspotSubnet.prefix("1.2.3"))
    }

    @Test
    fun candidates_cover_a_random_subnet_and_skip_the_server() {
        val list = HotspotSubnet.candidates("192.168.232.1")
        assertEquals(253, list.size)
        assertTrue(list.contains("192.168.232.57"))
        assertFalse(list.contains("192.168.232.1"))
        assertFalse(list.contains("192.168.232.0"))
        assertFalse(list.contains("192.168.232.255"))
        // A different random subnet works the same way.
        assertTrue(HotspotSubnet.candidates("10.0.5.9").contains("10.0.5.1"))
        assertTrue(HotspotSubnet.candidates("10.0.5.9").contains("10.0.5.254"))
        assertFalse(HotspotSubnet.candidates("10.0.5.9").contains("10.0.5.9"))
    }

    @Test
    fun same_subnet_ignores_self_and_bad_hosts() {
        assertTrue(HotspotSubnet.sameSubnet("192.168.232.57", "192.168.232.1"))
        assertFalse(HotspotSubnet.sameSubnet("192.168.232.1", "192.168.232.1"))
        assertFalse(HotspotSubnet.sameSubnet("192.168.233.57", "192.168.232.1"))
        assertFalse(HotspotSubnet.sameSubnet("192.168.232.0", "192.168.232.1"))
        assertFalse(HotspotSubnet.sameSubnet("192.168.232.255", "192.168.232.1"))
        assertFalse(HotspotSubnet.sameSubnet("bukan-ip", "192.168.232.1"))
    }

    @Test
    fun the_last_octet_is_all_a_log_needs() {
        assertEquals("57", HotspotSubnet.lastOctet("192.168.232.57"))
        assertNull(HotspotSubnet.lastOctet("bukan-ip"))
        assertNull(HotspotSubnet.lastOctet("1.2.3.999"))
    }
}
