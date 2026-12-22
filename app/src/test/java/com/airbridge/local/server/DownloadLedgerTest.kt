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
}
