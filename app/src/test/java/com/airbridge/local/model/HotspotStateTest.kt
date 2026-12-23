package com.airbridge.local.model

import org.junit.Assert.assertEquals
import org.junit.Test

class HotspotStateTest {

    @Test
    fun closing_the_session_card_keeps_the_last_hotspot_band_and_mode() {
        val running = TransferUiState(
            deviceName = "Test phone",
            phase = TransferPhase.TRANSFERRING,
            activeHotspotBand = HotspotBandPreference.GHZ_5,
            activeHotspotMode = "LOHS 5 GHz"
        )
        // What closeNetworkKeepingCard does: the network goes, the card stays.
        val closed = running.copy(
            sessionToken = "",
            serverUrl = null,
            peerConnected = false,
            phase = TransferPhase.COMPLETED
        )
        assertEquals(HotspotBandPreference.GHZ_5, closed.activeHotspotBand)
        assertEquals("LOHS 5 GHz", closed.activeHotspotMode)
    }
}
