package com.airbridge.local.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class EtaTest {

    @Test
    fun nothing_while_the_speed_is_unknown_or_tiny() {
        assertNull(Eta.estimate(1_000_000, 0.0))
        assertNull(Eta.estimate(1_000_000, 10_000.0))
        assertNull(Eta.estimate(0, 1_000_000.0))
    }

    @Test
    fun seconds() {
        assertEquals(Eta.Span.Seconds(12), Eta.estimate(1_200_000, 100_000.0))
        assertEquals(Eta.Span.Seconds(59), Eta.estimate(5_900_000, 100_000.0))
    }

    @Test
    fun minutes_and_seconds() {
        assertEquals(Eta.Span.Minutes(2, 10), Eta.estimate(13_000_000, 100_000.0))
        assertEquals(Eta.Span.Minutes(59, 59), Eta.estimate(359_900_000, 100_000.0))
    }

    @Test
    fun hours_for_a_very_large_file() {
        assertEquals(Eta.Span.Hours(1, 1), Eta.estimate(366_000_000, 100_000.0))
    }

    @Test
    fun the_smoothed_speed_leans_on_the_old_value() {
        assertEquals(100.0, Eta.smooth(0.0, 100.0), 0.001)
        assertEquals(120.0, Eta.smooth(100.0, 200.0), 0.001)
    }

    @Test
    fun active_total_uses_state_total_outside_batch_mode() {
        val total = Eta.activeTotalBytes(
            batchMode = false,
            batchTotalBytes = 0L,
            stateTotalBytes = 50_000_000L
        )
        assertEquals(50_000_000L, total)
        assertEquals(Eta.Span.Seconds(40), Eta.estimate(total - 10_000_000L, 1_000_000.0))

        assertEquals(
            80_000_000L,
            Eta.activeTotalBytes(
                batchMode = true,
                batchTotalBytes = 80_000_000L,
                stateTotalBytes = 50_000_000L
            )
        )
    }
}
