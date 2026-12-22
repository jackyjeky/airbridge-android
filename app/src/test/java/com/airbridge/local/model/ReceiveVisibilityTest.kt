package com.airbridge.local.model

import com.airbridge.local.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReceiveVisibilityTest {

    @Test
    fun the_everyone_mode_gets_ten_minutes_and_the_others_the_default() {
        assertEquals(600_000L, ReceiveVisibility.timeoutMs(ReceiveVisibility.EVERYONE_10_MIN))
        assertEquals(
            ReceiveVisibility.DEFAULT_TIMEOUT_MS,
            ReceiveVisibility.timeoutMs(ReceiveVisibility.PROTECTED_PIN)
        )
        assertEquals(
            ReceiveVisibility.DEFAULT_TIMEOUT_MS,
            ReceiveVisibility.timeoutMs(ReceiveVisibility.OFF)
        )
    }

    @Test
    fun the_tile_says_what_is_happening() {
        assertEquals(TileStatus(false, R.string.tile_off), ReceiveVisibility.tileStatus(false, false, false, ReceiveVisibility.OFF))
        assertEquals(TileStatus(true, R.string.tile_sending), ReceiveVisibility.tileStatus(true, false, true, ReceiveVisibility.OFF))
        assertEquals(TileStatus(true, R.string.tile_10_min), ReceiveVisibility.tileStatus(true, true, false, ReceiveVisibility.EVERYONE_10_MIN))
        assertEquals(TileStatus(true, R.string.tile_private), ReceiveVisibility.tileStatus(true, true, false, ReceiveVisibility.PROTECTED_PIN))
    }

    @Test
    fun a_private_session_gets_a_valid_random_pin() {
        val pin = ReceiveVisibility.pinFor(ReceiveVisibility.PROTECTED_PIN)
        assertTrue(pin != null && Regex("\\d{4}").matches(pin))
        assertNull(ReceiveVisibility.pinFor(ReceiveVisibility.EVERYONE_10_MIN))
        assertNull(ReceiveVisibility.pinFor(ReceiveVisibility.OFF))
        // A fresh PIN each time, not a constant.
        val many = (1..50).map { ReceiveVisibility.pinFor(ReceiveVisibility.PROTECTED_PIN) }.toSet()
        assertTrue(many.size > 1)
    }

    @Test
    fun a_saved_name_reads_back_and_unknown_falls_to_the_default() {
        assertEquals(ReceiveVisibility.PROTECTED_PIN, ReceiveVisibility.fromName("PROTECTED_PIN"))
        assertEquals(ReceiveVisibility.EVERYONE_10_MIN, ReceiveVisibility.fromName(null))
        assertEquals(ReceiveVisibility.EVERYONE_10_MIN, ReceiveVisibility.fromName("nonsense"))
    }
}
