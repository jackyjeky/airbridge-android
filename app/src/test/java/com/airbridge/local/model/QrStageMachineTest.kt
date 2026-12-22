package com.airbridge.local.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QrStageMachineTest {

    @Test
    fun starts_on_wifi_only_for_our_hotspot() {
        assertEquals(QrStage.WIFI, QrStageMachine().apply { start(true) }.stage)
        assertEquals(QrStage.LINK, QrStageMachine().apply { start(false) }.stage)
    }

    @Test
    fun a_seen_peer_advances_exactly_once() {
        val machine = QrStageMachine().apply { start(true) }
        assertTrue(machine.peerSeen())
        assertEquals(QrStage.LINK, machine.stage)
        assertFalse("only one automatic step", machine.peerSeen())
    }

    @Test
    fun a_manual_choice_is_not_overridden() {
        val machine = QrStageMachine().apply { start(true) }
        machine.showWifi()
        assertFalse(machine.peerSeen())
        assertEquals(QrStage.WIFI, machine.stage)
    }

    @Test
    fun after_a_manual_return_the_auto_step_never_fires_again() {
        val machine = QrStageMachine().apply { start(true) }
        assertTrue(machine.peerSeen())
        assertEquals(QrStage.LINK, machine.stage)
        // The user goes back to the Wi-Fi QR on purpose.
        machine.showWifi()
        assertFalse(machine.peerSeen())
        assertEquals(QrStage.WIFI, machine.stage)
    }
}
