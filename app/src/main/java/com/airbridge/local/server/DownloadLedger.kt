package com.airbridge.local.server

import java.util.concurrent.ConcurrentHashMap

/**
 * Which bytes of the current download run already reached the browser.
 *
 * A file is finished only when the union of its delivered ranges covers the
 * whole [0, fileSize): a resumed range or an aborted stream never counts as
 * done. The Ktor engine answers several downloads at once, so the state is
 * guarded by one lock.
 */
class DownloadLedger {

    private val lock = Any()
    private val ranges = HashMap<String, MutableList<LongRange>>()
    private val finished: MutableSet<String> = ConcurrentHashMap.newKeySet()

    @Volatile
    private var batchComplete = false

    /**
     * Adds the bytes `[start, start + written)` of [id] and returns true only
     * when the whole file is covered now.
     */
    fun markRange(id: String, start: Long, written: Long, fileSize: Long): Boolean {
        if (written <= 0L) return fileSize == 0L && start <= 0L
        synchronized(lock) {
            val list = ranges.getOrPut(id) { mutableListOf() }
            list.add(start until (start + written))
            val merged = merge(list)
            ranges[id] = merged
            val complete = merged.any { it.first <= 0L && it.last >= fileSize - 1 }
            if (complete) finished.add(id)
            return complete
        }
    }

    /** Whether this file was already seen in this run (a resume, not a new run). */
    fun knows(id: String): Boolean = synchronized(lock) {
        ranges.containsKey(id) || finished.contains(id)
    }

    /**
     * The unique bytes covered so far, clamped to `[0, fileSize]`: parallel
     * connections that overlap are never counted twice.
     */
    fun coveredBytes(id: String, fileSize: Long): Long = synchronized(lock) {
        val merged = ranges[id] ?: return@synchronized 0L
        merged.sumOf { range ->
            val start = range.first.coerceIn(0L, fileSize)
            val end = (range.last + 1).coerceIn(0L, fileSize)
            (end - start).coerceAtLeast(0L)
        }.coerceIn(0L, fileSize)
    }

    /** Records one file as fully delivered; false when it was already counted. */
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
        synchronized(lock) { ranges.clear() }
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

    /** Sorted, merged intervals: [0,10) + [11,20) stays two ranges. */
    private fun merge(intervals: List<LongRange>): MutableList<LongRange> {
        val sorted = intervals.sortedBy { it.first }
        val out = mutableListOf<LongRange>()
        for (range in sorted) {
            val last = out.lastOrNull()
            if (last != null && range.first <= last.last + 1) {
                out[out.size - 1] = last.first..maxOf(last.last, range.last)
            } else {
                out.add(range)
            }
        }
        return out
    }
}

/** Position-based download URLs: an index outside the list is never a file. */
object DownloadSelection {

    /** The file at [index], or null for a negative or past-the-end index. */
    fun <T> fileAt(files: List<T>, index: Int): T? =
        if (index in files.indices) files[index] else null

    /** Filters [files] by a comma-separated `ids` query param, preserving order. */
    fun <T> selectByIds(files: List<T>, idsParam: String?, idOf: (T) -> String): List<T> {
        if (idsParam.isNullOrBlank()) return files
        val wanted = idsParam.split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        if (wanted.isEmpty()) return files
        return files.filter { idOf(it) in wanted }
    }
}

/**
 * Counts active download streams per file ID so overlapping Range requests
 * for the same file never drop `totalActive` to zero prematurely.
 */
class ActiveDownloadTracker {
    private val counts = HashMap<String, Int>()

    var totalActive: Int = 0
        private set

    fun start(id: String): Int {
        counts[id] = (counts[id] ?: 0) + 1
        totalActive += 1
        return totalActive
    }

    fun finish(id: String): Int {
        val current = counts[id] ?: 0
        if (current <= 0) return totalActive
        if (current == 1) counts.remove(id) else counts[id] = current - 1
        totalActive = (totalActive - 1).coerceAtLeast(0)
        return totalActive
    }

    fun activeCount(id: String): Int = counts[id] ?: 0

    fun reset() {
        counts.clear()
        totalActive = 0
    }
}
