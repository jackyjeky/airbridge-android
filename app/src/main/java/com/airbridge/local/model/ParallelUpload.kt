package com.airbridge.local.model

/** Sizing rules for the parallel chunk upload, shared by the server and the tests. */
object ParallelUpload {

    const val CHUNK_BYTES = 8 * 1024 * 1024
    const val CONCURRENCY = 4
    const val MIN_PARALLEL_BYTES = 8L * 1024 * 1024
    const val MAX_RETRIES = 2

    /** Small files keep the proven single-stream path. */
    fun usesParallel(size: Long): Boolean = size >= MIN_PARALLEL_BYTES

    fun chunkCount(totalBytes: Long, chunkSize: Int = CHUNK_BYTES): Int =
        if (totalBytes <= 0L) 0 else ((totalBytes + chunkSize - 1) / chunkSize).toInt()

    /** The half-open [start, end) of chunk [index]. */
    fun chunkRange(index: Int, totalBytes: Long, chunkSize: Int = CHUNK_BYTES): LongRange {
        val start = index.toLong() * chunkSize
        val end = minOf(start + chunkSize, totalBytes)
        return start until end
    }

    /** True when [offset, offset + length) stays inside the declared file. */
    fun offsetAccepted(offset: Long, length: Long, totalBytes: Long): Boolean =
        offset >= 0L && length > 0L && offset + length <= totalBytes
}

/**
 * The byte ranges already written by the parallel workers, accepted in any
 * order. Two workers can never claim the same byte twice.
 */
class ChunkRanges(private val totalBytes: Long) {

    private val ranges = mutableListOf<LongRange>()
    private var covered = 0L

    /** Claims [offset, offset + length); false on overlap or out of bounds. */
    @Synchronized
    fun accept(offset: Long, length: Long): Boolean {
        if (!ParallelUpload.offsetAccepted(offset, length, totalBytes)) return false
        val end = offset + length - 1
        if (ranges.any { it.first <= end && offset <= it.last }) return false
        ranges += offset..end
        covered += length
        return true
    }

    /** Gives a claim back after a short or failed write, so it can be retried. */
    @Synchronized
    fun discard(offset: Long, length: Long) {
        val end = offset + length - 1
        val index = ranges.indexOfFirst { it.first == offset && it.last == end }
        if (index >= 0) {
            ranges.removeAt(index)
            covered -= length
        }
    }

    @Synchronized
    fun coveredBytes(): Long = covered

    @Synchronized
    fun complete(): Boolean = covered == totalBytes
}
