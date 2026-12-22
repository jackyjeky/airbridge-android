package com.airbridge.local.server

import com.airbridge.local.model.TransferMode
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SenderGateTest {

    @Test
    fun a_shared_wifi_send_asks_the_sender_first() {
        assertTrue(SenderGate.requiresApproval(TransferMode.SEND, sharedWifi = true, granted = false))
        // One yes covers the whole batch.
        assertFalse(SenderGate.requiresApproval(TransferMode.SEND, sharedWifi = true, granted = true))
    }

    @Test
    fun our_own_hotspot_is_instant() {
        assertFalse(SenderGate.requiresApproval(TransferMode.SEND, sharedWifi = false, granted = false))
    }

    @Test
    fun receiving_never_asks_the_sender() {
        assertFalse(SenderGate.requiresApproval(TransferMode.RECEIVE, sharedWifi = true, granted = false))
    }
}
