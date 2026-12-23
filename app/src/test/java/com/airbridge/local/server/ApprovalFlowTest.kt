package com.airbridge.local.server

import com.airbridge.local.model.TransferPhase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ApprovalFlowTest {

    @Test
    fun a_closed_session_never_asks_again() {
        listOf(
            TransferPhase.DECLINED,
            TransferPhase.COMPLETED,
            TransferPhase.CANCELLED,
            TransferPhase.TIMEOUT,
            TransferPhase.ERROR
        ).forEach { phase ->
            assertTrue(phase.name, ApprovalFlow.isClosed(phase))
            assertFalse(phase.name, ApprovalFlow.mayPromptSender(phase, granted = false))
            assertFalse(phase.name, ApprovalFlow.mayAnswerIncoming(phase))
        }
    }

    @Test
    fun a_waiting_sender_is_asked_once() {
        assertTrue(ApprovalFlow.mayPromptSender(TransferPhase.WAITING_CONNECTION, granted = false))
        // The card is already up: do not ask again.
        assertFalse(ApprovalFlow.mayPromptSender(TransferPhase.WAITING_APPROVAL, granted = false))
        // One yes covers the whole batch.
        assertFalse(ApprovalFlow.mayPromptSender(TransferPhase.WAITING_CONNECTION, granted = true))
    }

    @Test
    fun an_incoming_upload_is_answered_only_while_waiting() {
        assertTrue(ApprovalFlow.mayAnswerIncoming(TransferPhase.WAITING_APPROVAL))
        assertFalse(ApprovalFlow.mayAnswerIncoming(TransferPhase.TRANSFERRING))
        assertFalse(ApprovalFlow.mayAnswerIncoming(TransferPhase.WAITING_CONNECTION))
    }

    @Test
    fun every_phase_has_a_known_closed_answer() {
        assertEquals(
            setOf(TransferPhase.COMPLETED, TransferPhase.DECLINED, TransferPhase.CANCELLED, TransferPhase.TIMEOUT, TransferPhase.ERROR),
            TransferPhase.entries.filter { ApprovalFlow.isClosed(it) }.toSet()
        )
    }
}
