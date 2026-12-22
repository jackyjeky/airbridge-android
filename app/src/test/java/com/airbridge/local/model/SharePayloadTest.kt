package com.airbridge.local.model

import org.junit.Assert.assertEquals
import org.junit.Test

class SharePayloadTest {

    @Test
    fun any_file_is_a_file_session() {
        assertEquals(SharePayloadMode.FILES, SharePayload.modeFor(3))
        assertEquals(SharePayloadMode.FILES, SharePayload.modeFor(1))
    }

    @Test
    fun nothing_is_nothing() {
        assertEquals(SharePayloadMode.EMPTY, SharePayload.modeFor(0))
    }

    @Test
    fun duplicates_keep_their_first_place() {
        assertEquals(listOf("a", "b", "c"), SharePayload.dedupe(listOf("a", "b", "a", "c", "b")))
        assertEquals(emptyList<String>(), SharePayload.dedupe(emptyList<String>()))
    }
}
