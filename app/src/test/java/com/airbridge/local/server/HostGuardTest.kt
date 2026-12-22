package com.airbridge.local.server

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HostGuardTest {

    private val ip = "192.168.43.1"
    private val port = 8080

    @Test
    fun the_server_address_is_allowed() {
        assertTrue(HostGuard.isAllowedHostHeader("192.168.43.1:8080", ip, port))
        assertTrue(HostGuard.isAllowedHostHeader("192.168.43.1", ip, 80))
        assertTrue(HostGuard.isAllowedHostHeader("[fe80::1]:8080", "fe80::1", 8080))
    }

    @Test
    fun a_spoofed_domain_or_wrong_port_is_refused() {
        // DNS rebinding: the attacker's domain resolves to the phone.
        assertFalse(HostGuard.isAllowedHostHeader("evil.example:8080", ip, port))
        assertFalse(HostGuard.isAllowedHostHeader("192.168.43.1:9090", ip, port))
        assertFalse(HostGuard.isAllowedHostHeader("192.168.43.1.evil.example", ip, port))
        assertFalse(HostGuard.isAllowedHostHeader("localhost:8080", ip, port))
        assertFalse(HostGuard.isAllowedHostHeader("", ip, port))
        assertFalse(HostGuard.isAllowedHostHeader(null, ip, port))
        // Userinfo or spaces in the authority.
        assertFalse(HostGuard.isAllowedHostHeader("user@192.168.43.1:8080", ip, port))
        assertFalse(HostGuard.isAllowedHostHeader("192.168.43.1:8080 ", ip, port))
    }

    @Test
    fun mutations_must_be_same_origin() {
        assertTrue(HostGuard.isSameOrigin("http://192.168.43.1:8080", "same-origin", ip, port))
        assertTrue(HostGuard.isSameOrigin(null, null, ip, port))
        assertTrue(HostGuard.isSameOrigin(null, "none", ip, port))
        assertFalse(HostGuard.isSameOrigin("http://evil.example", null, ip, port))
        assertFalse(HostGuard.isSameOrigin("http://192.168.43.1:8080", "cross-site", ip, port))
    }
}
