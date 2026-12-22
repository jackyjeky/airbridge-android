package com.airbridge.local.server

import com.airbridge.local.model.TransferMode

/** The same approval gate for chunked uploads as for the plain upload route. */
object UploadGate {

    fun refusal(mode: TransferMode, approvalStatus: String?): Refusal? = when {
        mode != TransferMode.RECEIVE -> Refusal.MODE
        approvalStatus != "APPROVED" -> Refusal.APPROVAL
        else -> null
    }

    /** Why an upload was refused, and the HTTP status the route answers. */
    enum class Refusal(val status: Int, val message: String) {
        MODE(409, "Receive mode is not active"),
        APPROVAL(403, "Upload not approved yet")
    }
}
