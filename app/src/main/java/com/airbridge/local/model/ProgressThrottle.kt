package com.airbridge.local.model

/**
 * Limits progress updates to one per [intervalMs] or per [minBytes], whichever
 * comes first, so a fast stream does not recompose the UI on every read.
 * Thread-safe: the server answers several downloads at once.
 */
class ProgressThrottle(
    private val intervalMs: Long = DEFAULT_INTERVAL_MS,
    private val minBytes: Long = DEFAULT_MIN_BYTES
) {

    private var lastEmitMs = -1L
    private var pendingBytes = 0L

    @Synchronized
    fun shouldEmit(nowMs: Long, deltaBytes: Long): Boolean {
        pendingBytes += deltaBytes
        val due = lastEmitMs < 0L ||
            nowMs - lastEmitMs >= intervalMs ||
            pendingBytes >= minBytes
        if (due) {
            lastEmitMs = nowMs
            pendingBytes = 0L
        }
        return due
    }

    @Synchronized
    fun reset() {
        lastEmitMs = -1L
        pendingBytes = 0L
    }

    companion object {
        const val DEFAULT_INTERVAL_MS = 500L
        const val DEFAULT_MIN_BYTES = 2L * 1024 * 1024
    }
}
