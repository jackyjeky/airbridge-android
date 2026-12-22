package com.airbridge.local.model

import org.junit.Assert.assertEquals
import org.junit.Test

class TransferMetricsTest {

    @Test
    fun the_peak_keeps_the_highest_sample() {
        TransferMetrics.reset()
        TransferMetrics.sample(1_000L)
        TransferMetrics.sample(8_000L)
        TransferMetrics.sample(3_000L)
        assertEquals(8_000L, TransferMetrics.peakBytesPerSec)
        assertEquals(0L, TransferMetrics.lastAverageBytesPerSec)
        TransferMetrics.complete(4_500L)
        assertEquals(4_500L, TransferMetrics.lastAverageBytesPerSec)
        TransferMetrics.reset()
        assertEquals(0L, TransferMetrics.peakBytesPerSec)
        assertEquals(0L, TransferMetrics.lastAverageBytesPerSec)
    }
}
