package com.airbridge.local.server

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WebPageSecurityTest {

    @Test
    fun the_nonce_is_the_only_script_source() {
        val csp = WebPageSecurity.contentSecurityPolicy("abc123")
        assertTrue(csp.contains("script-src 'self' 'nonce-abc123'"))
        assertTrue(csp.contains("style-src 'self' 'nonce-abc123'"))
        assertFalse(csp.contains("script-src 'self' 'unsafe-inline'"))
        assertFalse(csp.contains("unsafe-eval"))
    }

    @Test
    fun framing_plugins_and_base_uri_are_closed() {
        val csp = WebPageSecurity.contentSecurityPolicy("n")
        assertTrue(csp.contains("object-src 'none'"))
        assertTrue(csp.contains("frame-ancestors 'none'"))
        assertTrue(csp.contains("base-uri 'none'"))
        assertTrue(csp.contains("form-action 'self'"))
        assertTrue(csp.contains("default-src 'self'"))
    }

    @Test
    fun a_different_nonce_gives_a_different_policy() {
        assertTrue(
            WebPageSecurity.contentSecurityPolicy("one") !=
                WebPageSecurity.contentSecurityPolicy("two")
        )
    }
}
