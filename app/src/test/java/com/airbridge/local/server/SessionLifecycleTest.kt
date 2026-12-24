package com.airbridge.local.server

import com.airbridge.local.model.NetworkChoice
import com.airbridge.local.model.TransferPhase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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

    @Test
    fun the_idle_countdown_is_hidden_until_the_last_minute() {
        assertEquals(90_000L, SessionLifecycle.remainingMs(100_000L, 10_000L))
        assertEquals(0L, SessionLifecycle.remainingMs(100_000L, 150_000L))
        assertEquals(0L, SessionLifecycle.remainingMs(null, 10_000L))

        assertNull(SessionLifecycle.countdownText(61_000L))
        assertEquals("1:00", SessionLifecycle.countdownText(60_000L))
        assertEquals("0:59", SessionLifecycle.countdownText(59_000L))
        assertEquals("0:01", SessionLifecycle.countdownText(1L))
        assertEquals("0:00", SessionLifecycle.countdownText(0L))
    }

    @Test
    fun only_a_waiting_session_may_time_out() {
        assertTrue(SessionLifecycle.idleTimeoutMayClose(TransferPhase.WAITING_CONNECTION))
        assertFalse(SessionLifecycle.idleTimeoutMayClose(TransferPhase.TRANSFERRING))
        // A partial multi-file run waits for the next download: it may time out too.
        assertTrue(
            SessionLifecycle.idleTimeoutMayClose(
                TransferPhase.TRANSFERRING,
                awaitingMoreFiles = true
            )
        )
        assertFalse(
            SessionLifecycle.idleTimeoutMayClose(
                TransferPhase.COMPLETED,
                awaitingMoreFiles = true
            )
        )
        assertFalse(SessionLifecycle.idleTimeoutMayClose(TransferPhase.COMPLETED))
        assertFalse(SessionLifecycle.idleTimeoutMayClose(TransferPhase.TIMEOUT))
    }

    @Test
    fun network_loss_is_flagged_only_on_shared_wifi_before_transfer() {
        assertTrue(
            SessionLifecycle.shouldFlagNetworkLost(
                phase = TransferPhase.STARTING,
                isUsingHotspot = false,
                networkChoice = NetworkChoice.AUTO
            )
        )
        assertTrue(
            SessionLifecycle.shouldFlagNetworkLost(
                phase = TransferPhase.WAITING_CONNECTION,
                isUsingHotspot = false,
                networkChoice = NetworkChoice.AUTO
            )
        )
        assertFalse(
            SessionLifecycle.shouldFlagNetworkLost(
                phase = TransferPhase.WAITING_CONNECTION,
                isUsingHotspot = true,
                networkChoice = NetworkChoice.AUTO
            )
        )
        assertFalse(
            SessionLifecycle.shouldFlagNetworkLost(
                phase = TransferPhase.STARTING,
                isUsingHotspot = false,
                networkChoice = NetworkChoice.FORCE_HOTSPOT
            )
        )
        assertFalse(
            SessionLifecycle.shouldFlagNetworkLost(
                phase = TransferPhase.TRANSFERRING,
                isUsingHotspot = false,
                networkChoice = NetworkChoice.AUTO
            )
        )
        assertFalse(
            SessionLifecycle.shouldFlagNetworkLost(
                phase = TransferPhase.COMPLETED,
                isUsingHotspot = false,
                networkChoice = NetworkChoice.AUTO
            )
        )
        assertFalse(
            SessionLifecycle.shouldFlagNetworkLost(
                phase = TransferPhase.IDLE,
                isUsingHotspot = false,
                networkChoice = NetworkChoice.AUTO
            )
        )
    }
}
