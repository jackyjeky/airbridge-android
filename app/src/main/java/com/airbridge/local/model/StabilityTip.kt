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
    fun isCandidate(candidateIp: String, selfIp: String): Boolean {
        val candidate = candidateIp.split('.')
        val self = selfIp.split('.')
        if (candidate.size != 4 || self.size != 4) return false
        if (candidate.take(3) != self.take(3)) return false
        val last = candidate[3].toIntOrNull() ?: return false
        return last in 1..254 && candidateIp != selfIp
    }
}
