package com.airbridge.local.model

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

class DeviceNameTest {

    @Test
    fun the_custom_name_wins_then_the_system_name_then_the_model() {
        assertEquals("My Phone", DeviceName.resolve("My Phone", "System", "2602DPT53G"))
        assertEquals("System", DeviceName.resolve("  ", "System", "2602DPT53G"))
        assertEquals("2602DPT53G", DeviceName.resolve(null, null, "2602DPT53G"))
    }

    @Test
    fun a_blank_choice_falls_back_to_android() {
        assertEquals("Android", DeviceName.resolve(null, " ", ""))
    }

    @Test
    fun whitespace_newlines_and_control_characters_are_cleaned() {
        assertEquals("Poco F3", DeviceName.sanitize("  Poco\n\tF3  "))
        assertEquals("A B", DeviceName.sanitize("A\u0000B"))
        assertEquals("A B", DeviceName.sanitize("A    B"))
    }

    @Test
    fun the_name_is_capped_at_thirty_two_characters() {
        assertEquals(32, DeviceName.sanitize("x".repeat(60)).length)
        // The cap never leaves a trailing space.
        assertEquals("a", DeviceName.sanitize("a" + " ".repeat(40)))
    }

    @Test
    fun html_special_characters_are_escaped() {
        assertEquals(
            "&lt;b&gt;Tom &amp; Jerry&#39;s&quot;&lt;/b&gt;",
            DeviceName.htmlEscape("<b>Tom & Jerry's\"</b>")
        )
    }

    @Test
    fun the_name_survives_a_json_round_trip() {
        val evil = "A\"<script>alert('x')</script>&\\B"
        val json = JSONObject().put("deviceName", evil)
        assertEquals(evil, JSONObject(json.toString()).getString("deviceName"))
    }
}
