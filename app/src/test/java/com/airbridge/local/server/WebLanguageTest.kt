package com.airbridge.local.server

import org.junit.Assert.assertEquals
import org.junit.Test

class WebLanguageTest {

    @Test
    fun english_wins_when_it_has_the_higher_priority() {
        assertEquals("en", WebLanguage.fromAcceptLanguage("en-US,en;q=0.9,id;q=0.5"))
        assertEquals("en", WebLanguage.fromAcceptLanguage("en-US,en;q=0.9"))
    }

    @Test
    fun indonesian_wins_when_it_has_the_higher_priority() {
        assertEquals("id", WebLanguage.fromAcceptLanguage("id-ID,id;q=0.9,en;q=0.8"))
        assertEquals("id", WebLanguage.fromAcceptLanguage("in"))
        assertEquals("id", WebLanguage.fromAcceptLanguage("in-ID,in;q=0.8"))
    }

    @Test
    fun an_unrelated_language_falls_through_to_the_next_choice() {
        assertEquals("id", WebLanguage.fromAcceptLanguage("fr-FR;q=1.0,id;q=0.8"))
        assertEquals("en", WebLanguage.fromAcceptLanguage("fr-FR"))
    }

    @Test
    fun a_missing_or_empty_header_is_english() {
        assertEquals("en", WebLanguage.fromAcceptLanguage(null))
        assertEquals("en", WebLanguage.fromAcceptLanguage(""))
        assertEquals("en", WebLanguage.fromAcceptLanguage("   "))
    }

    @Test
    fun the_message_helper_follows_the_language() {
        assertEquals("Unknown host", WebLanguage.text("en", "Unknown host", "Host tidak dikenal"))
        assertEquals("Host tidak dikenal", WebLanguage.text("id", "Unknown host", "Host tidak dikenal"))
    }
}
