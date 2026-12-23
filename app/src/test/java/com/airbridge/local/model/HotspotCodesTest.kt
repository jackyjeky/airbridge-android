package com.airbridge.local.model

import android.net.wifi.WifiManager
import android.net.wifi.p2p.WifiP2pManager
import org.junit.Assert.assertEquals
import org.junit.Test

class HotspotCodesTest {

    @Test
    fun every_wifi_direct_code_has_a_name() {
        assertEquals("P2P_UNSUPPORTED", HotspotCodes.p2pLabel(WifiP2pManager.P2P_UNSUPPORTED))
        assertEquals("ERROR", HotspotCodes.p2pLabel(WifiP2pManager.ERROR))
        assertEquals("BUSY", HotspotCodes.p2pLabel(WifiP2pManager.BUSY))
        assertEquals("UNKNOWN(99)", HotspotCodes.p2pLabel(99))
    }

    @Test
    fun every_local_only_code_has_a_name() {
        assertEquals(
            "ERROR_NO_CHANNEL",
            HotspotCodes.localOnlyLabel(WifiManager.LocalOnlyHotspotCallback.ERROR_NO_CHANNEL)
        )
        assertEquals(
            "ERROR_GENERIC",
            HotspotCodes.localOnlyLabel(WifiManager.LocalOnlyHotspotCallback.ERROR_GENERIC)
        )
        assertEquals(
            "ERROR_INCOMPATIBLE_MODE",
            HotspotCodes.localOnlyLabel(WifiManager.LocalOnlyHotspotCallback.ERROR_INCOMPATIBLE_MODE)
        )
        assertEquals(
            "ERROR_TETHERING_DISALLOWED",
            HotspotCodes.localOnlyLabel(WifiManager.LocalOnlyHotspotCallback.ERROR_TETHERING_DISALLOWED)
        )
        assertEquals("UNKNOWN(99)", HotspotCodes.localOnlyLabel(99))
    }
}
