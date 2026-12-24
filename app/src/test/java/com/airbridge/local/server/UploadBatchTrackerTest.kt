package com.airbridge.local.server

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UploadBatchTrackerTest {

    @Test
    fun single_large_chunked_file_completes_once_even_with_explicit_complete() {
        val tracker = UploadBatchTracker()
        tracker.register("t1", expectedFiles = 1)

        assertEquals(
            UploadBatchTracker.ChunkProgress.BatchFinished(1, 1),
            tracker.onChunkFileCompleted("t1")
        )
        assertFalse(tracker.onExplicitComplete("t1"))
        assertEquals(
            UploadBatchTracker.ChunkProgress.AlreadyFinished,
            tracker.onChunkFileCompleted("t1")
        )
    }

    @Test
    fun multi_file_all_chunked_batch_finishes_on_last_file_only() {
        val tracker = UploadBatchTracker()
        tracker.register("t2", expectedFiles = 2)

        assertEquals(
            UploadBatchTracker.ChunkProgress.InProgress(1, 2),
            tracker.onChunkFileCompleted("t2")
        )
        assertEquals(
            UploadBatchTracker.ChunkProgress.BatchFinished(2, 2),
            tracker.onChunkFileCompleted("t2")
        )
        assertFalse(tracker.onExplicitComplete("t2"))
    }

    @Test
    fun mixed_batch_finishes_once_on_explicit_complete() {
        val tracker = UploadBatchTracker()
        tracker.register("t3", expectedFiles = 2)

        assertEquals(
            UploadBatchTracker.ChunkProgress.InProgress(1, 2),
            tracker.onChunkFileCompleted("t3")
        )
        assertTrue(tracker.onExplicitComplete("t3"))
        assertFalse(tracker.onExplicitComplete("t3"))
    }

    @Test
    fun single_small_file_completes_once_on_explicit_complete() {
        val tracker = UploadBatchTracker()
        tracker.register("t4", expectedFiles = 1)

        assertTrue(tracker.onExplicitComplete("t4"))
        assertFalse(tracker.onExplicitComplete("t4"))
    }

    @Test
    fun reset_clears_prior_finished_state() {
        val tracker = UploadBatchTracker()
        tracker.register("t5", expectedFiles = 1)
        assertTrue(tracker.onExplicitComplete("t5"))
        assertFalse(tracker.onExplicitComplete("t5"))

        tracker.reset()
        assertTrue(tracker.onExplicitComplete("t5"))
    }

    @Test
    fun mixed_batch_counts_small_files_with_onSingleFileSaved_before_complete() {
        val tracker = UploadBatchTracker()
        tracker.register("t6", expectedFiles = 3)

        assertEquals(
            UploadBatchTracker.ChunkProgress.InProgress(1, 3),
            tracker.onSingleFileSaved("t6")
        )
        assertEquals(
            UploadBatchTracker.ChunkProgress.InProgress(2, 3),
            tracker.onChunkFileCompleted("t6")
        )
        assertEquals(
            UploadBatchTracker.ChunkProgress.BatchFinished(3, 3),
            tracker.onChunkFileCompleted("t6")
        )
        assertFalse(tracker.onExplicitComplete("t6"))
    }
}
