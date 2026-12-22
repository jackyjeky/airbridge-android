package com.airbridge.local.server

import com.airbridge.local.model.TransferPhase

/** When a one-shot session may close itself after a download. */
object SessionLifecycle {

    /** Time left, never negative. */
    fun remainingMs(deadlineElapsedMs: Long?, nowElapsedMs: Long): Long {
        if (deadlineElapsedMs == null) return 0L
        return (deadlineElapsedMs - nowElapsedMs).coerceAtLeast(0L)
    }

    /** The countdown `M:SS` shown only in the last minute; null before that. */
    fun countdownText(remainingMs: Long): String? {
        if (remainingMs > 60_000L) return null
        val seconds = (remainingMs + 999L) / 1000L
        return "%d:%02d".format(seconds / 60, seconds % 60)
    }

    /** An idle timeout only ends a session that is still waiting for the peer. */
    fun idleTimeoutMayClose(phase: TransferPhase): Boolean =
        phase == TransferPhase.WAITING_CONNECTION

    /** The range reached the file's last byte (a resumed chunk usually does not). */
    fun reachedEnd(startOffset: Long, bytesSent: Long, totalBytes: Long): Boolean =
        totalBytes > 0L && startOffset + bytesSent >= totalBytes

    /**
     * A session closes after the transfer that finished it: the last byte of a
     * single file, the last file of a batch, or the browser saying the batch
     * was triggered. Never after the first file of several, never mid-range.
     */
    fun shouldAutoCloseOnDownload(
        finishedFiles: Int,
        fileCount: Int,
        reachedEnd: Boolean,
        batchComplete: Boolean
    ): Boolean {
        if (batchComplete) return true
        if (!reachedEnd) return false
        return fileCount <= 1 || finishedFiles >= fileCount
    }
}
