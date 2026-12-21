package com.airbridge.local.network

import org.junit.Assert.assertEquals
import org.junit.Test

class DeviceDetectorTest {

    private val iphone =
        "Mozilla/5.0 (iPhone; CPU iPhone OS 17_0 like Mac OS X) AppleWebKit/605.1.15 " +
            "(KHTML, like Gecko) Version/17.0 Mobile/15E148 Safari/604.1"
    private val ipad =
        "Mozilla/5.0 (iPad; CPU OS 17_0 like Mac OS X) AppleWebKit/605.1.15 " +
            "(KHTML, like Gecko) Version/17.0 Mobile/15E148 Safari/604.1"
    private val android =
        "Mozilla/5.0 (Linux; Android 14; 2602DPT53G) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/120.0 Mobile Safari/537.36"
    private val windows =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 " +
            "(KHTML, like Gecko) Chrome/120.0 Safari/537.36"
    private val mac =
        "Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/605.1.15 " +
            "(KHTML, like Gecko) Version/17.0 Safari/605.1.15"

    @Test
    fun user_agents_name_the_device() {
        assertEquals("iPhone", DeviceDetector.parsePeerLabel(iphone))
        assertEquals("iPad", DeviceDetector.parsePeerLabel(ipad))
        assertEquals("Android", DeviceDetector.parsePeerLabel(android))
        assertEquals("Windows PC", DeviceDetector.parsePeerLabel(windows))
        assertEquals("Mac", DeviceDetector.parsePeerLabel(mac))
    }

    @Test
    fun empty_or_unknown_is_just_a_device() {
        assertEquals("Perangkat", DeviceDetector.parsePeerLabel(null))
        assertEquals("Perangkat", DeviceDetector.parsePeerLabel(""))
        assertEquals("Perangkat", DeviceDetector.parsePeerLabel("SomeClient/1.0"))
    }

    @Test
    fun a_clean_hint_wins_over_the_user_agent() {
        assertEquals("iPad", DeviceDetector.parsePeerLabel(mac, "iPad"))
        // Generic or empty hints leave it to the User-Agent.
        assertEquals("Mac", DeviceDetector.parsePeerLabel(mac, "Perangkat"))
        assertEquals("Mac", DeviceDetector.parsePeerLabel(mac, "  "))
        // The hint is bounded.
        assertEquals(32, DeviceDetector.parsePeerLabel(mac, "x".repeat(80)).length)
    }

    @Test
    fun generic_claims_are_recognized() {
        assertEquals(true, DeviceDetector.isGeneric("perangkat"))
        assertEquals(true, DeviceDetector.isGeneric("Device"))
        assertEquals(false, DeviceDetector.isGeneric("iPad"))
    }
}
