package com.airbridge.local.model

import android.net.wifi.WifiManager
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HotspotFailureTest {

    @Test
    fun every_code_has_a_distinct_human_message() {
        val reasons = listOf(
            WifiManager.LocalOnlyHotspotCallback.ERROR_NO_CHANNEL,
            WifiManager.LocalOnlyHotspotCallback.ERROR_INCOMPATIBLE_MODE,
            WifiManager.LocalOnlyHotspotCallback.ERROR_TETHERING_DISALLOWED,
            WifiManager.LocalOnlyHotspotCallback.ERROR_GENERIC
        )
        val messages = reasons.map { HotspotFailure.message(it) }
        assertTrue(messages.all { it.isNotBlank() })
        assertTrue(messages.toSet().size == reasons.size)
    }

    @Test
    fun the_known_causes_are_named() {
        assertTrue(
            HotspotFailure.message(WifiManager.LocalOnlyHotspotCallback.ERROR_NO_CHANNEL)
                .contains("Kanal", ignoreCase = true)
        )
        assertTrue(
            HotspotFailure.message(WifiManager.LocalOnlyHotspotCallback.ERROR_INCOMPATIBLE_MODE)
                .contains("Hotspot Pribadi", ignoreCase = true)
        )
    }

    @Test
    fun an_unknown_code_still_says_the_number() {
        val message = HotspotFailure.message(99)
        assertTrue(message.contains("99"))
        assertFalse(message.isBlank())
    }
}
