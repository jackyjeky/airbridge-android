package com.airbridge.local.model

/**
 * Which band the offline hotspot should use. [AUTO] and [GHZ_2_4] use the
 * proven LocalOnlyHotspot; [GHZ_5] tries a Wi-Fi Direct group owner on 5 GHz
 * and falls back safely when Android refuses.
 */
enum class HotspotBandPreference { AUTO, GHZ_5, GHZ_2_4 }

/** Which hotspot engine a band choice tries first. */
enum class HotspotEngine { WIFI_P2P, LOCAL_ONLY }

/** One attempt: the engine, the band it asks for, and whether a fallback is allowed. */
data class BandPlan(val engine: HotspotEngine, val fiveGhz: Boolean, val mayFallback: Boolean)

/**
 * Pure band policy: two engines never run at once, and a failed Wi-Fi Direct
 * attempt falls back to LocalOnlyHotspot exactly once. Auto always uses the
 * proven LocalOnlyHotspot; Wi-Fi Direct 5 GHz is an explicit opt-in.
 */
object BandStrategy {

    fun plan(
        preference: HotspotBandPreference,
        androidQPlus: Boolean,
        supports5Ghz: Boolean
    ): BandPlan = when {
        preference == HotspotBandPreference.GHZ_5 && androidQPlus && supports5Ghz ->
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
