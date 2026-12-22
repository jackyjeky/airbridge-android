package com.airbridge.local.model

/** When the first-launch tour may appear, kept out of Android for tests. */
object Onboarding {

    /**
     * Only on a normal cold launch, once: never from a share sheet, a shortcut
     * or a config change that already restored the screen.
     */
    fun shouldShow(
        seen: Boolean,
        hasSavedState: Boolean,
        startedFromExternalIntent: Boolean
    ): Boolean = !seen && !hasSavedState && !startedFromExternalIntent
}
