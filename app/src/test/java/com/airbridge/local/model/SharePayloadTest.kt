package com.airbridge.local.model

import org.junit.Assert.assertEquals
import org.junit.Test

class SharePayloadTest {

    @Test
    fun files_win_over_a_caption() {
        assertEquals(SharePayloadMode.FILES, SharePayload.modeFor(3, true))
        assertEquals(SharePayloadMode.FILES, SharePayload.modeFor(1, false))
    }

    @Test
    fun text_alone_is_a_text_session() {
        assertEquals(SharePayloadMode.TEXT, SharePayload.modeFor(0, true))
    }

    @Test
    fun nothing_is_nothing() {
        assertEquals(SharePayloadMode.EMPTY, SharePayload.modeFor(0, false))
    }

    @Test
    fun duplicates_keep_their_first_place() {
        assertEquals(listOf("a", "b", "c"), SharePayload.dedupe(listOf("a", "b", "a", "c", "b")))
        assertEquals(emptyList<String>(), SharePayload.dedupe(emptyList<String>()))
    }
}
