package com.airbridge.local.server

/** One HTTP byte range, resolved against a file's size. */
data class ByteRange(val start: Long, val end: Long) {
    val length: Long get() = end - start + 1
}

/** What a request's Range header asks for. */
sealed interface RangeRequest {
    data object None : RangeRequest
    data class Partial(val range: ByteRange) : RangeRequest
    data object Unsatisfiable : RangeRequest
}

/** Parsing for resumable downloads, kept pure so it is tested without Android. */
object Resumable {

    /**
     * Reads one `Range: bytes=...` header against a file of [total] bytes.
     * Supports `start-end`, `start-` and `-suffix`; several ranges are cut to
     * the first. An unknown unit is ignored (as RFC 9110 allows), a broken or
     * out-of-bounds one is [RangeRequest.Unsatisfiable].
     */
    fun parseRange(header: String?, total: Long): RangeRequest {
        if (header.isNullOrBlank()) return RangeRequest.None
        if (total <= 0L) return RangeRequest.Unsatisfiable
        val value = header.trim()
        if (!value.startsWith("bytes=", ignoreCase = true)) return RangeRequest.None
        val spec = value.substringAfter('=').substringBefore(',').trim()
        val dash = spec.indexOf('-')
        if (dash < 0) return RangeRequest.Unsatisfiable
        val first = spec.substring(0, dash).trim()
        val last = spec.substring(dash + 1).trim()
        return when {
            first.isEmpty() -> {
                // A suffix: the last N bytes.
                val suffix = last.toLongOrNull() ?: return RangeRequest.Unsatisfiable
                if (suffix <= 0L) return RangeRequest.Unsatisfiable
                val length = suffix.coerceAtMost(total)
                RangeRequest.Partial(ByteRange(total - length, total - 1))
            }
            else -> {
                val start = first.toLongOrNull() ?: return RangeRequest.Unsatisfiable
                if (start >= total) return RangeRequest.Unsatisfiable
                val asked = if (last.isEmpty()) total - 1 else last.toLongOrNull() ?: return RangeRequest.Unsatisfiable
                if (asked < start) return RangeRequest.Unsatisfiable
                RangeRequest.Partial(ByteRange(start, asked.coerceAtMost(total - 1)))
            }
        }
    }

    /** The chunk a partial upload continues at. */
    fun nextChunkIndex(uploadedBytes: Long, chunkSize: Int): Int =
        if (chunkSize <= 0) 0 else (uploadedBytes / chunkSize).toInt()

    /** A chunk may only be written exactly where the partial file ends. */
    fun chunkOffsetAccepted(expectedOffset: Long, givenOffset: Long): Boolean =
        expectedOffset == givenOffset
}
