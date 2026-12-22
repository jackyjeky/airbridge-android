package com.airbridge.local.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PinLimiterTest {

    @Test
    fun the_fifth_wrong_pin_locks_the_session() {
        val limiter = PinLimiter()
        repeat(PinLimiter.MAX_ATTEMPTS - 1) { assertFalse(limiter.onFailure()) }
        assertFalse(limiter.locked())
        assertTrue(limiter.onFailure())
        assertTrue(limiter.locked())
        assertEquals(PinLimiter.MAX_ATTEMPTS, limiter.attempts())
    }

    @Test
    fun a_new_session_starts_again() {
        val limiter = PinLimiter()
        repeat(PinLimiter.MAX_ATTEMPTS) { limiter.onFailure() }
        assertTrue(limiter.locked())
        limiter.reset()
        assertFalse(limiter.locked())
        assertEquals(0, limiter.attempts())
    }
}
