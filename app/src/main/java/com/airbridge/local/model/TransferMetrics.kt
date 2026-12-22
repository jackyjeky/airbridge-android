package com.airbridge.local.model

/**
 * The throughput of the last transfer, kept in memory for the hidden
 * diagnostics panel: the average at completion, the highest stable sample,
 * and the latest live sample.
 */
object TransferMetrics {

    /** The first second or 8 MB is the socket buffer filling, not real speed. */
    const val WARMUP_MS = 1000L
    const val WARMUP_BYTES = 8L * 1024 * 1024

    @Volatile
    var lastAverageBytesPerSec: Long = 0L
        private set

    @Volatile
    var peakBytesPerSec: Long = 0L
        private set

    @Volatile
    var lastSampleBytesPerSec: Long = 0L
        private set

    @Synchronized
    fun sample(speedBytesPerSec: Long, elapsedMs: Long, sentBytes: Long) {
        // Ignore the initial burst: it would fake a huge peak.
        if (elapsedMs < WARMUP_MS || sentBytes < WARMUP_BYTES) return
        lastSampleBytesPerSec = speedBytesPerSec
        if (speedBytesPerSec > peakBytesPerSec) peakBytesPerSec = speedBytesPerSec
    }

    fun complete(averageBytesPerSec: Long) {
        lastAverageBytesPerSec = averageBytesPerSec.coerceAtLeast(0L)
    }

    @Synchronized
    fun reset() {
        lastAverageBytesPerSec = 0L
        peakBytesPerSec = 0L
        lastSampleBytesPerSec = 0L
    }
}
