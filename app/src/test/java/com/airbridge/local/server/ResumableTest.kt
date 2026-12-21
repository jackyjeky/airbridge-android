package com.airbridge.local.server

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ResumableTest {

    private val total = 1000L

    private fun partial(header: String?): ByteRange? =
        (Resumable.parseRange(header, total) as? RangeRequest.Partial)?.range

    @Test
    fun no_header_is_a_full_download() {
        assertEquals(RangeRequest.None, Resumable.parseRange(null, total))
        assertEquals(RangeRequest.None, Resumable.parseRange("", total))
        assertEquals(RangeRequest.None, Resumable.parseRange("items=0-1", total))
    }

    @Test
    fun a_closed_range() {
        assertEquals(ByteRange(0, 99), partial("bytes=0-99"))
        assertEquals(100, partial("bytes=0-99")!!.length)
        // An end past the file is cut to it.
        assertEquals(ByteRange(900, 999), partial("bytes=900-5000"))
    }

    @Test
    fun an_open_range_and_a_suffix() {
        assertEquals(ByteRange(50, 999), partial("bytes=50-"))
        assertEquals(ByteRange(980, 999), partial("bytes=-20"))
        // A suffix longer than the file is the whole file.
        assertEquals(ByteRange(0, 999), partial("bytes=-5000"))
        // Several ranges: the first is served.
        assertEquals(ByteRange(0, 9), partial("bytes=0-9,20-29"))
    }

    @Test
    fun invalid_or_out_of_bounds_ranges_are_unsatisfiable() {
        for (header in listOf("bytes=1000-", "bytes=1000-1100", "bytes=10-5", "bytes=abc", "bytes=-", "bytes=0-x")) {
            assertEquals(header, RangeRequest.Unsatisfiable, Resumable.parseRange(header, total))
        }
        // A range on an empty file is never satisfiable.
        assertEquals(RangeRequest.Unsatisfiable, Resumable.parseRange("bytes=0-10", 0))
    }

    @Test
    fun chunks_continue_at_the_file_end() {
        val chunk = 8 * 1024 * 1024
        assertEquals(0, Resumable.nextChunkIndex(0, chunk))
        assertEquals(1, Resumable.nextChunkIndex(chunk.toLong(), chunk))
        assertEquals(1, Resumable.nextChunkIndex(chunk.toLong() + 1, chunk))
        assertEquals(2, Resumable.nextChunkIndex(chunk.toLong() * 2, chunk))
        assertEquals(0, Resumable.nextChunkIndex(100, 0))
    }

    @Test
    fun an_offset_is_only_accepted_at_the_file_end() {
        assertTrue(Resumable.chunkOffsetAccepted(16_777_216, 16_777_216))
        assertFalse(Resumable.chunkOffsetAccepted(16_777_216, 0))
        assertFalse(Resumable.chunkOffsetAccepted(0, 16_777_216))
    }
}
