package com.airbridge.local.model

/**
 * The throughput of the last transfer, kept in memory for the hidden
 * diagnostics panel: the average at completion and the highest sample.
 */
object TransferMetrics {

    @Volatile
    var lastAverageBytesPerSec: Long = 0L
        private set

    @Volatile
    var peakBytesPerSec: Long = 0L
        private set

    @Synchronized
    fun sample(speedBytesPerSec: Long) {
        if (speedBytesPerSec > peakBytesPerSec) peakBytesPerSec = speedBytesPerSec
    }

    fun complete(averageBytesPerSec: Long) {
        lastAverageBytesPerSec = averageBytesPerSec.coerceAtLeast(0L)
    }

    @Synchronized
    fun reset() {
        lastAverageBytesPerSec = 0L
        peakBytesPerSec = 0L
    }
}
