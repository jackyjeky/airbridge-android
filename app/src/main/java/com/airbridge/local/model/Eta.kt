package com.airbridge.local.model

/** A short time estimate for a running transfer. */
object Eta {

    /** Below this speed an estimate jumps around more than it helps. */
    private const val MIN_SPEED = 50_000.0 // bytes per second

    /**
     * "~12 dtk lagi", "~2 mnt 10 dtk lagi" or "~1 jam 5 mnt lagi"; null while
     * the remaining bytes or the (smoothed) speed are too small to trust.
     */
    fun formatEta(remainingBytes: Long, smoothedBytesPerSec: Double): String? {
        if (remainingBytes <= 0L || smoothedBytesPerSec < MIN_SPEED) return null
        val seconds = (remainingBytes / smoothedBytesPerSec).toLong()
        if (seconds < 1L) return null
        return when {
            seconds < 60L -> "~$seconds dtk lagi"
            seconds < 3_600L -> "~${seconds / 60} mnt ${seconds % 60} dtk lagi"
            else -> "~${seconds / 3_600} jam ${(seconds % 3_600) / 60} mnt lagi"
        }
    }

    /** The running average, so a single burst does not move the estimate. */
    fun smooth(previous: Double, sample: Double): Double =
        if (previous <= 0.0) sample else previous * 0.8 + sample * 0.2
}
