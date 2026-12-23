package com.airbridge.local.model

/**
 * Which band the offline hotspot should use. [AUTO] tries 5 GHz first when the
 * device supports it and falls back to the stable 2.4 GHz hotspot; this build
 * has no API to force a band on LocalOnlyHotspot (see HotspotManager).
 */
enum class HotspotBandPreference { AUTO, GHZ_5, GHZ_2_4 }

/** Which hotspot engine a band choice tries first. */
enum class HotspotEngine { WIFI_P2P, LOCAL_ONLY }

/** One attempt: the engine, the band it asks for, and whether a fallback is allowed. */
data class BandPlan(val engine: HotspotEngine, val fiveGhz: Boolean, val mayFallback: Boolean)

/**
 * Pure band policy: two engines never run at once, and a failed Wi-Fi Direct
 * attempt falls back to LocalOnlyHotspot exactly once.
 */
object BandStrategy {

    fun plan(
        preference: HotspotBandPreference,
        androidQPlus: Boolean,
        supports5Ghz: Boolean
    ): BandPlan = when {
        preference == HotspotBandPreference.GHZ_2_4 ->
            BandPlan(HotspotEngine.LOCAL_ONLY, fiveGhz = false, mayFallback = false)
        androidQPlus && supports5Ghz ->
            BandPlan(HotspotEngine.WIFI_P2P, fiveGhz = true, mayFallback = true)
        else ->
            BandPlan(HotspotEngine.LOCAL_ONLY, fiveGhz = false, mayFallback = false)
    }

    /** After a failed first attempt: one safe fallback, then no more. */
    fun afterFailure(plan: BandPlan): BandPlan? =
        if (plan.engine == HotspotEngine.WIFI_P2P && plan.mayFallback) {
            BandPlan(HotspotEngine.LOCAL_ONLY, fiveGhz = false, mayFallback = false)
        } else {
            null
        }
}
