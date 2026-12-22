package com.airbridge.local.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EtaTest {

    @Test
    fun nothing_while_the_speed_is_unknown_or_tiny() {
        assertNull(Eta.formatEta(1_000_000, 0.0))
        assertNull(Eta.formatEta(1_000_000, 10_000.0))
        assertNull(Eta.formatEta(0, 1_000_000.0))
    }

    @Test
    fun seconds() {
        assertEquals("~12 dtk lagi", Eta.formatEta(1_200_000, 100_000.0))
        assertEquals("~59 dtk lagi", Eta.formatEta(5_900_000, 100_000.0))
    }

    @Test
    fun minutes_and_seconds() {
        assertEquals("~2 mnt 10 dtk lagi", Eta.formatEta(13_000_000, 100_000.0))
        assertEquals("~59 mnt 59 dtk lagi", Eta.formatEta(359_900_000, 100_000.0))
    }

    @Test
    fun hours_for_a_very_large_file() {
        assertEquals("~1 jam 1 mnt lagi", Eta.formatEta(366_000_000, 100_000.0))
    }

    @Test
    fun the_smoothed_speed_leans_on_the_old_value() {
        assertEquals(100.0, Eta.smooth(0.0, 100.0), 0.001)
        assertEquals(120.0, Eta.smooth(100.0, 200.0), 0.001)
    }
}
