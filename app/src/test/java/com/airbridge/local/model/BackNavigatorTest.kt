package com.airbridge.local.model

import org.junit.Assert.assertEquals
import org.junit.Test

class BackNavigatorTest {

    @Test
    fun an_idle_screen_leaves_back_to_the_system() {
        assertEquals(BackAction.SYSTEM_EXIT, BackNavigator.resolve(TransferPhase.IDLE))
    }

    @Test
    fun every_overlay_closes_before_the_session_is_touched() {
        listOf(
            BackNavigator.resolve(TransferPhase.TRANSFERRING, historyOpen = true),
            BackNavigator.resolve(TransferPhase.WAITING_CONNECTION, diagnosticsOpen = true),
            BackNavigator.resolve(TransferPhase.IDLE, settingsOpen = true),
            BackNavigator.resolve(TransferPhase.WAITING_APPROVAL, approvalDialogOpen = true),
            BackNavigator.resolve(TransferPhase.TRANSFERRING, stopDialogOpen = true),
            BackNavigator.resolve(TransferPhase.WAITING_CONNECTION, closeDialogOpen = true)
        ).forEach { assertEquals(BackAction.DISMISS_OVERLAY, it) }
    }

    @Test
    fun the_tour_walks_back_through_its_slides_then_closes() {
        assertEquals(
            BackAction.PREVIOUS_TOUR_SLIDE,
            BackNavigator.resolve(TransferPhase.IDLE, tourOpen = true, tourSlide = 2)
        )
        assertEquals(
            BackAction.DISMISS_OVERLAY,
            BackNavigator.resolve(TransferPhase.IDLE, tourOpen = true, tourSlide = 0)
        )
    }

    @Test
    fun a_finished_session_returns_to_idle() {
        listOf(
            TransferPhase.COMPLETED,
            TransferPhase.DECLINED,
            TransferPhase.CANCELLED,
            TransferPhase.ERROR,
            TransferPhase.TIMEOUT
        ).forEach { phase ->
            assertEquals(phase.name, BackAction.RETURN_IDLE, BackNavigator.resolve(phase))
        }
    }

    @Test
    fun a_running_transfer_asks_before_stopping() {
        assertEquals(
            BackAction.CONFIRM_STOP_TRANSFER,
            BackNavigator.resolve(TransferPhase.TRANSFERRING)
        )
    }

    @Test
    fun a_waiting_session_asks_before_closing() {
        listOf(
            TransferPhase.STARTING,
            TransferPhase.WAITING_CONNECTION,
            TransferPhase.WAITING_APPROVAL
        ).forEach { phase ->
            assertEquals(phase.name, BackAction.CONFIRM_CLOSE_SESSION, BackNavigator.resolve(phase))
        }
    }
}
