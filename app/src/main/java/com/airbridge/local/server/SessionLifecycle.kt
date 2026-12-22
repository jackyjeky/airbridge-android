package com.airbridge.local.server

/** When a one-shot session may close itself after a download. */
object SessionLifecycle {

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
