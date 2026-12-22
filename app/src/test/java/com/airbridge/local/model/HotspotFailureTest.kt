package com.airbridge.local.model

import android.net.wifi.WifiManager
import com.airbridge.local.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HotspotFailureTest {

    @Test
    fun every_code_has_a_distinct_message_resource() {
        val reasons = listOf(
            WifiManager.LocalOnlyHotspotCallback.ERROR_NO_CHANNEL,
            WifiManager.LocalOnlyHotspotCallback.ERROR_INCOMPATIBLE_MODE,
            WifiManager.LocalOnlyHotspotCallback.ERROR_TETHERING_DISALLOWED,
            WifiManager.LocalOnlyHotspotCallback.ERROR_GENERIC
        )
        val messages = reasons.map { HotspotFailure.message(it) }
        assertTrue(messages.toSet().size == reasons.size)
    }

    @Test
    fun the_known_causes_are_named() {
        assertEquals(
            R.string.hotspot_no_channel,
            HotspotFailure.message(WifiManager.LocalOnlyHotspotCallback.ERROR_NO_CHANNEL).resId
        )
        assertEquals(
            R.string.hotspot_incompatible,
            HotspotFailure.message(WifiManager.LocalOnlyHotspotCallback.ERROR_INCOMPATIBLE_MODE).resId
        )
    }

    @Test
    fun an_unknown_code_still_carries_the_number() {
        val message = HotspotFailure.message(99)
        assertEquals(R.string.hotspot_failed_code, message.resId)
        assertEquals(listOf<Any>(99), message.args)
    }
}
