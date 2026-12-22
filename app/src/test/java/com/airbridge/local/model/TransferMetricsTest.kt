package com.airbridge.local.model

import org.junit.Assert.assertEquals
import org.junit.Test

class TransferMetricsTest {

    @Test
    fun the_peak_keeps_the_highest_stable_sample() {
        TransferMetrics.reset()
        // The initial burst is ignored: no window yet.
        TransferMetrics.sample(80_000_000L, elapsedMs = 200L, sentBytes = 4L * 1024 * 1024)
        assertEquals(0L, TransferMetrics.peakBytesPerSec)
        // A real window is kept.
        TransferMetrics.sample(20_000_000L, elapsedMs = 1_200L, sentBytes = 9L * 1024 * 1024)
        TransferMetrics.sample(8_000_000L, elapsedMs = 2_400L, sentBytes = 20L * 1024 * 1024)
        TransferMetrics.sample(3_000_000L, elapsedMs = 3_600L, sentBytes = 30L * 1024 * 1024)
        assertEquals(20_000_000L, TransferMetrics.peakBytesPerSec)
        assertEquals(3_000_000L, TransferMetrics.lastSampleBytesPerSec)
        assertEquals(0L, TransferMetrics.lastAverageBytesPerSec)
        TransferMetrics.complete(4_500L)
        assertEquals(4_500L, TransferMetrics.lastAverageBytesPerSec)
        TransferMetrics.reset()
        assertEquals(0L, TransferMetrics.peakBytesPerSec)
        assertEquals(0L, TransferMetrics.lastAverageBytesPerSec)
        assertEquals(0L, TransferMetrics.lastSampleBytesPerSec)
    }

    @Test
    fun idle_time_is_not_part_of_the_average() {
        // The average is computed by the caller from bytes and active seconds;
        // this object only stores it, so a zero idle sample cannot inflate it.
        TransferMetrics.reset()
        TransferMetrics.sample(0L, elapsedMs = 5_000L, sentBytes = 10L * 1024 * 1024)
        assertEquals(0L, TransferMetrics.peakBytesPerSec)
        TransferMetrics.complete(12_000_000L)
        assertEquals(12_000_000L, TransferMetrics.lastAverageBytesPerSec)
    }

    @Test
    fun parallel_connections_keep_the_peak_and_the_average() {
        TransferMetrics.reset()
        TransferMetrics.sample(13_900_000L, elapsedMs = 1_500L, sentBytes = 20_000_000L)
        TransferMetrics.sample(32_600_000L, elapsedMs = 2_500L, sentBytes = 60_000_000L)
        TransferMetrics.sample(20_000_000L, elapsedMs = 4_000L, sentBytes = 100_000_000L)
        assertEquals(32_600_000L, TransferMetrics.peakBytesPerSec)
        assertEquals(20_000_000L, TransferMetrics.lastSampleBytesPerSec)
        TransferMetrics.complete(81_000_000L)
        assertEquals(81_000_000L, TransferMetrics.lastAverageBytesPerSec)
    }
}
