package com.airbridge.local.model

/** What the system Back should do in the current screen, decided without Android. */
enum class BackAction {
    /** Close the top overlay, sheet, dialog or approval card. */
    DISMISS_OVERLAY,

    /** The feature tour goes one slide back. */
    PREVIOUS_TOUR_SLIDE,

    /** A finished session goes back to the idle screen. */
    RETURN_IDLE,

    /** An active session without a running transfer: ask before closing it. */
    CONFIRM_CLOSE_SESSION,

    /** Bytes are moving: ask before stopping the transfer. */
    CONFIRM_STOP_TRANSFER,

    /** Nothing to handle: leave Back to the system. */
    SYSTEM_EXIT
}

/**
 * The Back priority of the whole app: overlays first, then the session state.
 * Pure Kotlin, so every branch is a plain JVM test.
 */
object BackNavigator {

    fun resolve(
        phase: TransferPhase,
        tourOpen: Boolean = false,
        tourSlide: Int = 0,
        historyOpen: Boolean = false,
        diagnosticsOpen: Boolean = false,
        settingsOpen: Boolean = false,
        approvalDialogOpen: Boolean = false,
        stopDialogOpen: Boolean = false,
        closeDialogOpen: Boolean = false
    ): BackAction = when {
        // The tour pages back through its slides before it closes.
        tourOpen && tourSlide > 0 -> BackAction.PREVIOUS_TOUR_SLIDE
        tourOpen || historyOpen || diagnosticsOpen || settingsOpen ||
            approvalDialogOpen || stopDialogOpen || closeDialogOpen -> BackAction.DISMISS_OVERLAY
        // A finished session keeps its card until Back returns to Idle.
        phase == TransferPhase.COMPLETED ||
            phase == TransferPhase.DECLINED ||
            phase == TransferPhase.CANCELLED ||
            phase == TransferPhase.ERROR ||
            phase == TransferPhase.TIMEOUT -> BackAction.RETURN_IDLE
        // A running transfer is never stopped silently.
        phase == TransferPhase.TRANSFERRING -> BackAction.CONFIRM_STOP_TRANSFER
        // A waiting session (QR, hotspot, approval) asks before it closes.
        phase != TransferPhase.IDLE -> BackAction.CONFIRM_CLOSE_SESSION
        else -> BackAction.SYSTEM_EXIT
    }
}
