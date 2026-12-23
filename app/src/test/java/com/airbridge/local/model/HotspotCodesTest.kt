package com.airbridge.local.model

import android.net.wifi.WifiManager
import org.junit.Assert.assertEquals
import org.junit.Test

class HotspotCodesTest {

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
