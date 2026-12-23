package com.airbridge.local.model

import org.junit.Assert.assertEquals
import org.junit.Test
import java.lang.reflect.InvocationTargetException

class HotspotProbeTest {

    @Test
    fun a_reflective_failure_shows_its_real_cause() {
        val shown = HotspotProbe.describe(InvocationTargetException(IllegalStateException("radio busy")))
        assertEquals("IllegalStateException: radio busy", shown)
    }

    @Test
    fun a_plain_failure_keeps_its_own_class() {
        assertEquals("SecurityException: denied", HotspotProbe.describe(SecurityException("denied")))
    }

    @Test
    fun a_failure_without_a_message_is_still_readable() {
        assertEquals("LinkageError: -", HotspotProbe.describe(LinkageError()))
    }

    @Test
    fun the_fallback_happens_exactly_once() {
        assertEquals(ProbeDecision.USE_STANDARD, HotspotProbe.afterFailure(fallbackUsed = false))
        assertEquals(ProbeDecision.GIVE_UP, HotspotProbe.afterFailure(fallbackUsed = true))
    }
}
