package com.airbridge.local.server

import com.airbridge.local.model.TransferMode

/** Whether a shared Wi-Fi session needs the sender's OK before anything is shown. */
object SenderGate {

    /**
     * Only a SEND session on a shared Wi-Fi (not our own hotspot) asks, and only
     * until the sender allowed it once: one answer covers the whole batch.
     */
    fun requiresApproval(mode: TransferMode, sharedWifi: Boolean, granted: Boolean): Boolean =
        mode == TransferMode.SEND && sharedWifi && !granted
}
