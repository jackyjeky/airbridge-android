package com.airbridge.local.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OnboardingTest {

    @Test
    fun a_normal_first_launch_shows_it() {
        assertTrue(Onboarding.shouldShow(seen = false, hasSavedState = false, startedFromExternalIntent = false))
    }

    @Test
    fun it_never_appears_twice() {
        assertFalse(Onboarding.shouldShow(seen = true, hasSavedState = false, startedFromExternalIntent = false))
    }

    @Test
    fun a_rotation_or_restore_does_not_reopen_it() {
        assertFalse(Onboarding.shouldShow(seen = false, hasSavedState = true, startedFromExternalIntent = false))
    }

    @Test
    fun a_share_or_shortcut_intent_is_never_hijacked() {
        assertFalse(Onboarding.shouldShow(seen = false, hasSavedState = false, startedFromExternalIntent = true))
    }
}
