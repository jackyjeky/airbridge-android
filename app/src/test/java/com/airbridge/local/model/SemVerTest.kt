package com.airbridge.local.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SemVerTest {

    @Test
    fun a_stable_release_beats_its_pre_release() {
        assertTrue(SemVer.isNewer("2.0.8", "2.0.8-exp.1"))
        assertFalse(SemVer.isNewer("2.0.8-exp.1", "2.0.8"))
    }

    @Test
    fun pre_release_numbers_are_compared_numerically() {
        assertTrue(SemVer.isNewer("2.0.8-exp.10", "2.0.8-exp.2"))
        assertFalse(SemVer.isNewer("2.0.8-exp.2", "2.0.8-exp.10"))
    }

    @Test
    fun equal_versions_are_not_newer() {
        assertEquals(0, SemVer.compare("2.0.9", "2.0.9"))
        assertFalse(SemVer.isNewer("2.0.9", "2.0.9"))
    }

    @Test
    fun the_core_numbers_still_decide_first() {
        assertTrue(SemVer.isNewer("2.0.9", "2.0.8-exp.1"))
        assertTrue(SemVer.isNewer("2.1.0", "2.0.99"))
        assertTrue(SemVer.isNewer("v2.0.8", "2.0.7"))
    }

    @Test
    fun a_longer_pre_release_wins_its_prefix() {
        assertTrue(SemVer.isNewer("2.0.8-exp.1.1", "2.0.8-exp.1"))
        assertTrue(SemVer.isNewer("2.0.8-beta", "2.0.8-alpha.9"))
    }
}
