package com.airbridge.local.server

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadLedgerTest {

    @Test
    fun one_of_three_keeps_the_session_open() {
        val ledger = DownloadLedger()
        assertTrue(ledger.markFinished("a"))
        assertFalse(ledger.shouldClose(fileCount = 3, activeDownloads = 0, reachedEnd = true))
        assertEquals(1, ledger.finishedCount())
        assertEquals(setOf("a"), ledger.finishedIds())
    }

    @Test
    fun all_three_close_the_session() {
        val ledger = DownloadLedger()
        ledger.markFinished("a")
        ledger.markFinished("b")
        assertFalse(ledger.shouldClose(fileCount = 3, activeDownloads = 1, reachedEnd = true))
        ledger.markFinished("c")
        assertTrue(ledger.shouldClose(fileCount = 3, activeDownloads = 0, reachedEnd = true))
    }

    @Test
    fun the_browser_finishing_closes_what_is_left() {
        val ledger = DownloadLedger()
        ledger.markFinished("a")
        ledger.markBatchComplete()
        // A stream is still running: it is not cut.
        assertFalse(ledger.shouldClose(fileCount = 3, activeDownloads = 1, reachedEnd = true))
        assertTrue(ledger.shouldClose(fileCount = 3, activeDownloads = 0, reachedEnd = true))
    }

    @Test
    fun a_single_file_closes_on_its_last_byte() {
        val ledger = DownloadLedger()
        ledger.markFinished("only")
        assertTrue(ledger.shouldClose(fileCount = 1, activeDownloads = 0, reachedEnd = true))
        // A range request that did not reach the end keeps it open.
        assertFalse(ledger.shouldClose(fileCount = 1, activeDownloads = 0, reachedEnd = false))
    }

    @Test
    fun a_file_is_counted_once() {
        val ledger = DownloadLedger()
        assertTrue(ledger.markFinished("a"))
        assertFalse(ledger.markFinished("a"))
        assertEquals(1, ledger.finishedCount())
    }

    @Test
    fun reset_forgets_the_previous_run() {
        val ledger = DownloadLedger()
        ledger.markFinished("a")
        ledger.markBatchComplete()
        ledger.reset()
        assertFalse(ledger.hasFinished())
        assertFalse(ledger.isBatchComplete())
        assertEquals(0, ledger.finishedCount())
    }

    @Test
    fun a_half_sent_video_is_not_finished() {
        val ledger = DownloadLedger()
        val total = 327_540_000L
        assertFalse(ledger.markRange("video", 0L, 256_940_000L, total))
        assertFalse(ledger.hasFinished())
        assertFalse(ledger.shouldClose(fileCount = 1, activeDownloads = 0, reachedEnd = false))
        // The browser resumes from where it stopped.
        assertTrue(ledger.markRange("video", 256_940_000L, total - 256_940_000L, total))
        assertTrue(ledger.hasFinished())
        assertTrue(ledger.shouldClose(fileCount = 1, activeDownloads = 0, reachedEnd = true))
    }

    @Test
    fun ranges_out_of_order_still_cover_the_file() {
        val ledger = DownloadLedger()
        assertFalse(ledger.markRange("f", 100L, 100L, 200L))
        assertFalse(ledger.markRange("f", 0L, 50L, 200L))
        assertTrue(ledger.markRange("f", 50L, 50L, 200L))
    }

    @Test
    fun a_head_or_empty_answer_never_finishes_a_file() {
        val ledger = DownloadLedger()
        assertFalse(ledger.markRange("f", 0L, 0L, 200L))
        assertFalse(ledger.hasFinished())
    }

    @Test
    fun a_known_id_is_a_resume_not_a_new_run() {
        val ledger = DownloadLedger()
        assertFalse(ledger.knows("f"))
        ledger.markRange("f", 0L, 10L, 200L)
        assertTrue(ledger.knows("f"))
    }

    @Test
    fun three_parallel_ranges_cover_the_video_once() {
        // The exact 5473.mp4 log: 327_541_511 B over 3 overlapping connections.
        val ledger = DownloadLedger()
        val total = 327_541_511L
        assertFalse(ledger.markRange("5473", 0L, 118_226_944L, total)) // CLIENT_CLOSED
        assertFalse(ledger.markRange("5473", 109_180_503L, 120_586_240L, total)) // IOException
        assertTrue(ledger.markRange("5473", 218_361_006L, 109_180_505L, total)) // OK
        assertTrue(ledger.hasFinished())
        // Unique bytes, never the raw 347_993_689 sum.
        assertEquals(total, ledger.coveredBytes("5473", total))
    }

    @Test
    fun a_one_byte_gap_keeps_the_file_open() {
        val ledger = DownloadLedger()
        val total = 327_541_511L
        assertFalse(ledger.markRange("f", 0L, 109_180_502L, total)) // one byte early
        assertFalse(ledger.markRange("f", 109_180_503L, 120_586_240L, total))
        assertFalse(ledger.markRange("f", 218_361_006L, 109_180_505L, total))
        assertFalse("a 1-byte gap is not complete", ledger.hasFinished())
        assertTrue(ledger.coveredBytes("f", total) < total)
    }

    @Test
    fun a_single_cut_stream_is_not_finished() {
        val ledger = DownloadLedger()
        val total = 327_541_511L
        assertFalse(ledger.markRange("f", 0L, 118_226_944L, total))
        assertFalse(ledger.hasFinished())
        assertEquals(118_226_944L, ledger.coveredBytes("f", total))
    }
}

class DownloadSelectionTest {

    private val files = listOf("first", "second", "third")

    @Test
    fun every_position_of_the_list_is_reachable() {
        assertSame("first", DownloadSelection.fileAt(files, 0))
        assertSame("second", DownloadSelection.fileAt(files, 1))
        assertSame("third", DownloadSelection.fileAt(files, 2))
    }

    @Test
    fun negative_indices_are_refused() {
        assertNull(DownloadSelection.fileAt(files, -1))
        assertNull(DownloadSelection.fileAt(files, Int.MIN_VALUE))
    }

    @Test
    fun past_the_end_indices_are_refused() {
        assertNull(DownloadSelection.fileAt(files, 3))
        assertNull(DownloadSelection.fileAt(files, Int.MAX_VALUE))
        assertNull(DownloadSelection.fileAt(emptyList<String>(), 0))
    }

    @Test
    fun select_by_ids_filters_preserving_order() {
        val items = listOf("a", "b", "c", "d")
        assertEquals(items, DownloadSelection.selectByIds(items, null) { it })
        assertEquals(items, DownloadSelection.selectByIds(items, "  ") { it })
        assertEquals(listOf("b", "d"), DownloadSelection.selectByIds(items, "d, b") { it })
        assertEquals(emptyList<String>(), DownloadSelection.selectByIds(items, "x,y") { it })
    }

    @Test
    fun active_download_tracker_handles_overlapping_streams_for_same_file() {
        val tracker = ActiveDownloadTracker()
        assertEquals(1, tracker.start("video"))
        assertEquals(2, tracker.start("video"))
        assertEquals(2, tracker.activeCount("video"))

        assertEquals(1, tracker.finish("video"))
        assertEquals(1, tracker.activeCount("video"))
        assertEquals(0, tracker.finish("video"))
        assertEquals(0, tracker.activeCount("video"))
        assertEquals(0, tracker.finish("video"))

        tracker.start("a")
        tracker.reset()
        assertEquals(0, tracker.totalActive)
    }
}
