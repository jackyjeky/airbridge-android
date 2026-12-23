package com.airbridge.local.model

/**
 * The band a hotspot actually reported. [AUTO] means the system did not say
 * (the public LocalOnlyHotspot API has no band getter).
 */
enum class HotspotBandPreference { AUTO, GHZ_5, GHZ_2_4 }

/** Which hotspot engine starts first. */
enum class HotspotEngine { LOCAL_ONLY, LOCAL_ONLY_5GHZ_PROBE }

/** One attempt: the engine, the band it asks for, and whether a fallback is allowed. */
data class BandPlan(val engine: HotspotEngine, val fiveGhz: Boolean, val mayFallback: Boolean)

/**
 * Pure band policy: the 5 GHz probe is tried when the device supports it, and
 * a failure falls back to the standard LocalOnlyHotspot exactly once.
 */
object BandStrategy {

    fun plan(androidQPlus: Boolean, supports5Ghz: Boolean): BandPlan =
        if (androidQPlus && supports5Ghz) {
            BandPlan(HotspotEngine.LOCAL_ONLY_5GHZ_PROBE, fiveGhz = true, mayFallback = true)
        } else {
            BandPlan(HotspotEngine.LOCAL_ONLY, fiveGhz = false, mayFallback = false)
        }

    /** After a failed probe: one safe fallback, then no more. */
    fun afterFailure(plan: BandPlan): BandPlan? =
        if (plan.mayFallback) {
            BandPlan(HotspotEngine.LOCAL_ONLY, fiveGhz = false, mayFallback = false)
        } else {
            null
        }

    /** The emergency 2.4 GHz link only makes sense on a real 5 GHz hotspot. */
    fun shows24GhzLink(band: HotspotBandPreference): Boolean =
        band == HotspotBandPreference.GHZ_5
}
