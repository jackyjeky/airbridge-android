package com.airbridge.local.model

import org.junit.Assert.assertEquals
import org.junit.Test

class WifiBandTest {

    @Test
    fun common_frequencies_map_to_their_band() {
        assertEquals("2.4 GHz", WifiBand.label(2412))
        assertEquals("2.4 GHz", WifiBand.label(2437))
        assertEquals("5 GHz", WifiBand.label(5180))
        assertEquals("5 GHz", WifiBand.label(5745))
    }

    @Test
    fun anything_else_is_unknown() {
        assertEquals(WifiBand.UNKNOWN, WifiBand.label(0))
        assertEquals(WifiBand.UNKNOWN, WifiBand.label(-1))
        assertEquals(WifiBand.UNKNOWN, WifiBand.label(1000))
    }
}
