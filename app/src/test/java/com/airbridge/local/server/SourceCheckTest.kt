package com.airbridge.local.server

import org.junit.Assert.assertEquals
import org.junit.Test

class SourceCheckTest {

    @Test
    fun a_present_file_with_the_same_size_is_ok() {
        assertEquals(SourceState.OK, SourceCheck.state(true, 1_000, 1_000))
        // Unknown actual size is not a change.
        assertEquals(SourceState.OK, SourceCheck.state(true, 1_000, -1))
    }

    @Test
    fun a_gone_file_is_missing() {
        assertEquals(SourceState.MISSING, SourceCheck.state(false, 1_000, -1))
        assertEquals(SourceState.MISSING, SourceCheck.state(false, 1_000, 1_000))
    }

    @Test
    fun a_different_size_is_changed() {
        assertEquals(SourceState.CHANGED, SourceCheck.state(true, 1_000, 999))
        assertEquals(SourceState.CHANGED, SourceCheck.state(true, 1_000, 2_000))
        // A zero declared size is unknown, not a change.
        assertEquals(SourceState.OK, SourceCheck.state(true, 0, 500))
    }
}
