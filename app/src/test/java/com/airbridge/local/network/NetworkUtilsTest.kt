package com.airbridge.local.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NetworkUtilsTest {

    @Test
    fun the_wifi_qr_payload_is_the_standard_wpa_form() {
        val payload = NetworkUtils.buildWifiQrPayload("AirBridge", "12345678")
        assertEquals("WIFI:T:WPA;S:AirBridge;P:12345678;;", payload)
        assertFalse(payload.contains("WPA2"))
        assertFalse(payload.contains("H:false"))
        assertTrue(payload.endsWith(";;"))
    }

    @Test
    fun special_characters_are_escaped() {
        val payload = NetworkUtils.buildWifiQrPayload("A;B", "p:a,s\"s\\x")
        assertEquals("WIFI:T:WPA;S:A\\;B;P:p\\:a\\,s\\\"s\\\\x;;", payload)
    }

    @Test
    fun a_hidden_network_is_only_marked_when_asked() {
        assertFalse(NetworkUtils.buildWifiQrPayload("S", "P").contains("H:"))
    }
}
