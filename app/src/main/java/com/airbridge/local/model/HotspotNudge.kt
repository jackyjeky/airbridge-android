package com.airbridge.local.model

/** When the small 2.4 GHz escape link on QR 1 should draw attention. */
object HotspotNudge {

    /** Long enough to try the 5 GHz code first, short enough to help. */
    const val NUDGE_AFTER_MS = 15_000L

    /**
     * Only a real 5 GHz hotspot has a 2.4 GHz alternative worth offering, and
     * only while no device has connected yet.
     */
    fun shouldHighlight(
        elapsedMs: Long,
        peerConnected: Boolean,
        band: HotspotBandPreference
    ): Boolean = band == HotspotBandPreference.GHZ_5 &&
        !peerConnected &&
        elapsedMs >= NUDGE_AFTER_MS
}
