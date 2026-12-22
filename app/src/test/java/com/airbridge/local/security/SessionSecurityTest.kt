package com.airbridge.local.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionSecurityTest {

    @Test
    fun tokens_are_url_safe_and_unique_enough() {
        val seen = HashSet<String>()
        repeat(200) {
            val token = SessionSecurity.newToken()
            assertEquals(SessionSecurity.TOKEN_LENGTH, token.length)
            assertTrue(SessionSecurity.validToken(token))
            assertTrue("a token repeated: $token", seen.add(token))
        }
    }

    @Test
    fun a_token_is_checked_by_length_and_alphabet() {
        val token = SessionSecurity.newToken()
        assertFalse(SessionSecurity.validToken(token.dropLast(1)))
        assertFalse(SessionSecurity.validToken("$token!"))
        assertFalse(SessionSecurity.validToken(token.replace(token[0], '/')))
        assertFalse(SessionSecurity.validToken(""))
        assertTrue(SessionSecurity.validToken("abcDEF1234567890"))
    }

    @Test
    fun pins_are_four_digits() {
        repeat(100) {
            val pin = SessionSecurity.newPin()
            assertEquals(4, pin.length)
            assertTrue(pin, pin.all { it.isDigit() })
        }
    }

    @Test
    fun the_comparison_is_exact_and_handles_missing_values() {
        assertTrue(SessionSecurity.constantTimeEquals("1234", "1234"))
        assertFalse(SessionSecurity.constantTimeEquals("1234", "1235"))
        assertFalse(SessionSecurity.constantTimeEquals("1234", "12345"))
        assertFalse(SessionSecurity.constantTimeEquals(null, "1234"))
        assertFalse(SessionSecurity.constantTimeEquals("1234", null))
        assertNotEquals("0427", "427")
    }

    @Test
    fun a_pin_is_four_digits_only() {
        assertTrue(SessionSecurity.validPinFormat("0427"))
        assertTrue(SessionSecurity.validPinFormat("9999"))
        assertFalse(SessionSecurity.validPinFormat("427"))
        assertFalse(SessionSecurity.validPinFormat("12345"))
        assertFalse(SessionSecurity.validPinFormat("12a4"))
        assertFalse(SessionSecurity.validPinFormat(""))
    }
}
