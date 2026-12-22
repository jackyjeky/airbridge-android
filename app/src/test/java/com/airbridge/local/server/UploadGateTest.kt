package com.airbridge.local.server

import com.airbridge.local.model.TransferMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UploadGateTest {

    @Test
    fun only_an_approved_receive_session_may_write() {
        assertNull(UploadGate.refusal(TransferMode.RECEIVE, "APPROVED"))
        assertEquals(UploadGate.Refusal.APPROVAL, UploadGate.refusal(TransferMode.RECEIVE, "PENDING"))
        assertEquals(UploadGate.Refusal.APPROVAL, UploadGate.refusal(TransferMode.RECEIVE, null))
        assertEquals(UploadGate.Refusal.APPROVAL, UploadGate.refusal(TransferMode.RECEIVE, "DECLINED"))
        assertEquals(UploadGate.Refusal.MODE, UploadGate.refusal(TransferMode.SEND, "APPROVED"))
        assertEquals(UploadGate.Refusal.MODE, UploadGate.refusal(TransferMode.IDLE, null))
    }

    @Test
    fun the_status_codes_are_403_and_409() {
        assertEquals(403, UploadGate.Refusal.APPROVAL.status)
        assertEquals(409, UploadGate.Refusal.MODE.status)
    }
}
