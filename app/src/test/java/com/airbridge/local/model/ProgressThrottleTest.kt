package com.airbridge.local.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProgressThrottleTest {

    @Test
    fun the_first_sample_always_goes() {
        assertTrue(ProgressThrottle().shouldEmit(nowMs = 1_000L, deltaBytes = 1L))
    }

    @Test
    fun small_updates_wait_for_the_interval() {
        val throttle = ProgressThrottle(intervalMs = 500L, minBytes = 1_000L)
        assertTrue(throttle.shouldEmit(0L, 10L))
        assertFalse(throttle.shouldEmit(200L, 10L))
        assertFalse(throttle.shouldEmit(499L, 10L))
        assertTrue(throttle.shouldEmit(500L, 10L))
        assertFalse(throttle.shouldEmit(600L, 10L))
    }

    @Test
    fun a_big_jump_goes_before_the_interval() {
        val throttle = ProgressThrottle(intervalMs = 500L, minBytes = 1_000L)
        assertTrue(throttle.shouldEmit(0L, 10L))
        assertFalse(throttle.shouldEmit(100L, 400L))
        // 400 + 700 crosses the byte limit, so no need to wait for 500 ms.
        assertTrue(throttle.shouldEmit(100L, 700L))
    }

    @Test
    fun reset_lets_the_next_one_through() {
        val throttle = ProgressThrottle(intervalMs = 500L, minBytes = 1_000L)
        assertTrue(throttle.shouldEmit(0L, 10L))
        assertFalse(throttle.shouldEmit(10L, 10L))
        throttle.reset()
        assertTrue(throttle.shouldEmit(10L, 10L))
    }
}
