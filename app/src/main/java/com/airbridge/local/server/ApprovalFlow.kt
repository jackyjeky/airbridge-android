package com.airbridge.local.server

import com.airbridge.local.model.TransferPhase

/**
 * The one-shot approval rules, shared by the sender gate and the incoming
 * uploads: a closed session never asks again and never accepts a new answer.
 */
object ApprovalFlow {

    /** A session that is over: no prompt and no new answer. */
    fun isClosed(phase: TransferPhase): Boolean = when (phase) {
        TransferPhase.DECLINED,
        TransferPhase.COMPLETED,
        TransferPhase.CANCELLED,
        TransferPhase.TIMEOUT,
        TransferPhase.ERROR -> true
        else -> false
    }

    /** May the sender-approval card be shown (or shown again) now? */
    fun mayPromptSender(phase: TransferPhase, granted: Boolean): Boolean =
        !granted && phase != TransferPhase.WAITING_APPROVAL && !isClosed(phase)

    /** May an incoming upload answer still be accepted now? */
    fun mayAnswerIncoming(phase: TransferPhase): Boolean =
        phase == TransferPhase.WAITING_APPROVAL
}
