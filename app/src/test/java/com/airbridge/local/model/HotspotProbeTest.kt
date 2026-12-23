package com.airbridge.local.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.lang.reflect.InvocationTargetException

class HotspotProbeTest {

    private val band24 = 1
    private val band5 = 2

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

    @Test
    fun the_probe_chain_is_dual_then_five_then_standard_and_stops() {
        assertEquals(ProbeStage.FIVE, HotspotProbe.nextStage(ProbeStage.DUAL))
        assertEquals(ProbeStage.STANDARD, HotspotProbe.nextStage(ProbeStage.FIVE))
        assertNull(HotspotProbe.nextStage(ProbeStage.STANDARD))
    }

    @Test
    fun a_dual_band_list_names_both_bands() {
        assertEquals("2.4 GHz + 5 GHz", HotspotProbe.bandListLabel(intArrayOf(band24, band5), band24, band5))
        assertEquals("5 GHz", HotspotProbe.bandListLabel(intArrayOf(band5), band24, band5))
        assertEquals("2.4 GHz", HotspotProbe.bandListLabel(intArrayOf(band24), band24, band5))
        assertEquals("none", HotspotProbe.bandListLabel(null, band24, band5))
        assertEquals("unknown(7)", HotspotProbe.bandListLabel(intArrayOf(7), band24, band5))
    }

    @Test
    fun the_channel_pairs_are_printed_with_their_band() {
        assertEquals(
            "2.4 GHz:6 · 5 GHz:36",
            HotspotProbe.channelListLabel(listOf(band24 to 6, band5 to 36), band24, band5)
        )
        assertEquals("none", HotspotProbe.channelListLabel(emptyList(), band24, band5))
        assertEquals(
            "band 9:44",
            HotspotProbe.channelListLabel(listOf(9 to 44), band24, band5)
        )
    }
}
