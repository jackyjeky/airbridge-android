package com.airbridge.local.server

import java.util.concurrent.ConcurrentHashMap

/**
 * Which files of the current download run already reached the browser.
 *
 * The Ktor engine answers several downloads at once, so the set is
 * concurrent. The one-shot rule stays the same: the session closes when the
 * run covered every file, when the browser said it triggered them all and no
 * stream is still open, or after the last byte of a single file.
 */
class DownloadLedger {

    private val finished: MutableSet<String> = ConcurrentHashMap.newKeySet()

    @Volatile
    private var batchComplete = false

    /** Records one file as fully streamed; false when it was already counted. */
    fun markFinished(id: String): Boolean = finished.add(id)

    /** The browser asked to end the session (all downloads were triggered). */
    fun markBatchComplete() {
        batchComplete = true
    }

    fun isBatchComplete(): Boolean = batchComplete

    fun finishedCount(): Int = finished.size

    fun finishedIds(): Set<String> = finished.toSet()

    fun hasFinished(): Boolean = finished.isNotEmpty()

    fun containsAll(ids: Collection<String>): Boolean = finished.containsAll(ids)

    fun reset() {
        finished.clear()
        batchComplete = false
    }

    /** The one-shot decision for the run that just ended. */
    fun shouldClose(fileCount: Int, activeDownloads: Int, reachedEnd: Boolean): Boolean =
        SessionLifecycle.shouldAutoCloseOnDownload(
            finishedFiles = finished.size,
            fileCount = fileCount,
            reachedEnd = reachedEnd,
            batchComplete = batchComplete && activeDownloads == 0
        )
}

/** Position-based download URLs: an index outside the list is never a file. */
object DownloadSelection {

    /** The file at [index], or null for a negative or past-the-end index. */
    fun <T> fileAt(files: List<T>, index: Int): T? =
        if (index in files.indices) files[index] else null
}
