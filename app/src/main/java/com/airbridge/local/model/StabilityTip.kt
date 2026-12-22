package com.airbridge.local.model

/** Small decisions about the stability tip, kept out of Android for tests. */
object StabilityTip {

    /** Only while the app is still at the battery mercy of the system, and not dismissed. */
    fun shouldShow(isIgnoringBatteryOptimizations: Boolean, isDismissed: Boolean): Boolean =
        !isIgnoringBatteryOptimizations && !isDismissed
}

/** Which addresses on a hotspot subnet are worth probing. */
object PeerFilter {

    /** True for another host in the same /24: not us, not the network or broadcast address. */
    fun isCandidate(candidateIp: String, selfIp: String): Boolean =
        HotspotSubnet.sameSubnet(candidateIp, selfIp)
}
