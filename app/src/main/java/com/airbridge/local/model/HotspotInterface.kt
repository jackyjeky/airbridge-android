package com.airbridge.local.model

/** One IPv4 address of one network interface, as the OS reports it. */
data class Ipv4Binding(val name: String, val address: String, val prefixLength: Int)

/**
 * Finds the SoftAP interface that appeared when the LocalOnlyHotspot started,
 * instead of trusting the station `wlan0` address that was already there.
 */
object HotspotInterface {

    private val AP_HINTS = listOf("ap", "swlan", "softap", "tether", "wlan1", "wlan2")

    /** A name that looks like the Access Point side, never the plain station `wlan0`. */
    fun isApName(name: String): Boolean {
        val n = name.lowercase()
        return AP_HINTS.any { n.contains(it) }
    }

    /**
     * The address that was not there before the hotspot started, preferring an
     * AP-like interface name. A pre-existing `wlan0` on the router's subnet is
     * never returned: null means "unknown", not "use the station address".
     */
    fun softApFrom(before: List<Ipv4Binding>, after: List<Ipv4Binding>): Ipv4Binding? {
        val fresh = after.filter { candidate ->
            before.none { it.name == candidate.name && it.address == candidate.address }
        }
        return fresh.firstOrNull { isApName(it.name) }
    }

    /**
     * A host of the hotspot subnet worth probing: same /24, not us, not .0/.255,
     * and not the `.1` gateway/router unless we are `.1` ourselves.
     */
    fun isProbeable(ip: String, selfIp: String): Boolean =
        HotspotSubnet.sameSubnet(ip, selfIp) &&
            !(ip.endsWith(".1") && !selfIp.endsWith(".1"))

    /** A multicast source worth trusting, with the same gateway rule. */
    fun isPeerSource(ip: String, selfIp: String): Boolean = isProbeable(ip, selfIp)
}
