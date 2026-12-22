package com.airbridge.local.server

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionLifecycleTest {

    @Test
    fun the_first_of_three_files_does_not_close_the_session() {
        assertFalse(
            SessionLifecycle.shouldAutoCloseOnDownload(
                finishedFiles = 1,
                fileCount = 3,
                reachedEnd = true,
                batchComplete = false
            )
        )
    }

    @Test
    fun an_early_range_chunk_does_not_close_the_session() {
        assertFalse(SessionLifecycle.reachedEnd(startOffset = 0, bytesSent = 100, totalBytes = 1_000))
        assertFalse(
            SessionLifecycle.shouldAutoCloseOnDownload(
                finishedFiles = 0,
                fileCount = 1,
                reachedEnd = false,
                batchComplete = false
            )
        )
    }

    @Test
    fun the_last_byte_of_a_single_file_closes_it() {
        assertTrue(SessionLifecycle.reachedEnd(startOffset = 900, bytesSent = 100, totalBytes = 1_000))
        assertTrue(
            SessionLifecycle.shouldAutoCloseOnDownload(
                finishedFiles = 1,
                fileCount = 1,
                reachedEnd = true,
                batchComplete = false
            )
        )
    }

    @Test
    fun a_complete_batch_closes_it() {
        assertTrue(
            SessionLifecycle.shouldAutoCloseOnDownload(
                finishedFiles = 3,
                fileCount = 3,
                reachedEnd = true,
                batchComplete = false
            )
        )
        // The browser saying "all triggered" is enough even if a file lagged.
        assertTrue(
            SessionLifecycle.shouldAutoCloseOnDownload(
                finishedFiles = 1,
                fileCount = 3,
                reachedEnd = true,
                batchComplete = true
            )
        )
    }

    @Test
    fun an_empty_file_never_counts_as_reaching_the_end() {
        assertFalse(SessionLifecycle.reachedEnd(0, 0, 0))
    }
}
