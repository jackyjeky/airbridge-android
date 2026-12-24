package com.airbridge.local.model

/**
 * A short time estimate for a running transfer, as structured data: the UI
 * turns it into text with its own localized resources, while the JVM tests
 * check the numbers without an Android context.
 */
object Eta {

    /** Below this speed an estimate jumps around more than it helps. */
    private const val MIN_SPEED = 50_000.0 // bytes per second

    /** One estimate: seconds, minutes and seconds, or hours and minutes. */
    sealed interface Span {
        data class Seconds(val seconds: Long) : Span
        data class Minutes(val minutes: Long, val seconds: Long) : Span
        data class Hours(val hours: Long, val minutes: Long) : Span
    }

    /**
     * The remaining time, or null while the remaining bytes or the (smoothed)
     * speed are too small to trust.
     */
    fun estimate(remainingBytes: Long, smoothedBytesPerSec: Double): Span? {
        if (remainingBytes <= 0L || smoothedBytesPerSec < MIN_SPEED) return null
        val seconds = (remainingBytes / smoothedBytesPerSec).toLong()
        if (seconds < 1L) return null
        return when {
            seconds < 60L -> Span.Seconds(seconds)
            seconds < 3_600L -> Span.Minutes(seconds / 60, seconds % 60)
            else -> Span.Hours(seconds / 3_600, (seconds % 3_600) / 60)
        }
    }

    /** The running average, so a single burst does not move the estimate. */
    fun smooth(previous: Double, sample: Double): Double =
        if (previous <= 0.0) sample else previous * 0.8 + sample * 0.2

    /** Total bytes for ETA: the batch sum in multi-file send mode, otherwise the session total. */
    fun activeTotalBytes(batchMode: Boolean, batchTotalBytes: Long, stateTotalBytes: Long): Long =
        if (batchMode) batchTotalBytes else stateTotalBytes
}
