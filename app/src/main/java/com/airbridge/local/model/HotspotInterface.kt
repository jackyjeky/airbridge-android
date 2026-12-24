package com.airbridge.local.model

/** One IPv4 address of one network interface, as the OS reports it. */
data class Ipv4Binding(val name: String, val address: String, val prefixLength: Int)

/** What the polling for the SoftAP address found. */
data class SoftApPollResult(
    val binding: Ipv4Binding?,
    val polls: Int,
    val elapsedMs: Long,
    val after: List<Ipv4Binding>
)

/**
 * Finds the SoftAP interface that appeared when the LocalOnlyHotspot started,
 * instead of trusting the station `wlan0` address that was already there.
 */
object HotspotInterface {

    private val AP_HINTS =
        listOf("ap", "swlan", "softap", "tether", "wlan1", "wlan2", "wlan3", "wifi-ap", "ap_br")

    private val NON_HOTSPOT_PREFIXES = listOf(
        "rmnet", "r_rmnet", "ccmni", "tun", "tap", "ppp", "v4-", "clat",
        "dummy", "lo", "epdg", "iwlan", "sit", "ip6tnl", "eth", "usb", "rndis", "bt-pan"
    )

    /** A name that looks like the Access Point side, never the plain station `wlan0`. */
    fun isApName(name: String): Boolean {
        val n = name.lowercase()
        return AP_HINTS.any { n.contains(it) }
    }

    /** Cellular, VPN, tunnel, loopback, and USB/BT interfaces that never host our SoftAP. */
    fun isNonHotspotName(name: String): Boolean {
        val n = name.lowercase()
        return NON_HOTSPOT_PREFIXES.any { n == it || n.startsWith(it) }
    }

    private fun isRfc1918(ip: String): Boolean {
        val parts = ip.split('.')
        if (parts.size != 4) return false
        val octets = parts.map { it.toIntOrNull() ?: return false }
        if (octets.any { it !in 0..255 }) return false
        val (a, b) = octets
        return a == 10 || (a == 192 && b == 168) || (a == 172 && b in 16..31)
    }

    /** An address that could be a local AP: RFC 1918 private IPv4 on a plausible interface. */
    fun isUsable(binding: Ipv4Binding): Boolean =
        isRfc1918(binding.address) && !isNonHotspotName(binding.name)

    /**
     * The first `(name, address)` pair that was not there before the hotspot
     * started, preferring an AP-like name and otherwise accepting any usable
     * new pair when [allowAnyFallback] is true. Pre-existing station addresses
     * and same-`/24` renewals on non-AP interfaces are ignored.
     */
    fun softApFrom(
        before: List<Ipv4Binding>,
        after: List<Ipv4Binding>,
        allowAnyFallback: Boolean = true
    ): Ipv4Binding? {
        val fresh = after.filter { candidate ->
            if (!isUsable(candidate)) return@filter false
            if (before.any { it.name == candidate.name && it.address == candidate.address }) {
                return@filter false
            }
            if (!isApName(candidate.name)) {
                val candPrefix = HotspotSubnet.prefix(candidate.address)
                val sameSubnetRenewal = candPrefix != null && before.any { prev ->
                    prev.name == candidate.name && HotspotSubnet.prefix(prev.address) == candPrefix
                }
                if (sameSubnetRenewal) return@filter false
            }
            true
        }
        return fresh.firstOrNull { isApName(it.name) }
            ?: if (allowAnyFallback) fresh.firstOrNull() else null
    }

    /** How the winner was chosen, for the diagnostics panel. */
    fun modeOf(binding: Ipv4Binding?): String = when {
        binding == null -> "timeout"
        isApName(binding.name) -> "diff_named"
        else -> "diff_any"
    }

    /**
     * True when another interface already sits on the same `/24` as [selfIp],
     * making passive multicast or TCP probing ambiguous.
     */
    fun sharesSubnetWithOtherInterface(
        selfIp: String,
        selfInterface: String?,
        bindings: List<Ipv4Binding>
    ): Boolean {
        val prefix = HotspotSubnet.prefix(selfIp) ?: return false
        return bindings.any { b ->
            HotspotSubnet.prefix(b.address) == prefix &&
                if (selfInterface != null) !b.name.equals(selfInterface, ignoreCase = true)
                else b.address != selfIp
        }
    }

    /**
     * Whether automatic peer watching is safe on [selfIp]/[selfInterface].
     * Disabled when the interface is missing, shares a subnet with another
     * interface, or is `wlan0` while Wi-Fi STA is connected.
     */
    fun shouldRunPeerWatcher(
        selfIp: String,
        selfInterface: String?,
        wifiStaConnected: Boolean,
        bindings: List<Ipv4Binding>
    ): Boolean {
        if (HotspotSubnet.prefix(selfIp) == null) return false
        if (selfInterface.isNullOrBlank()) return false
        if (wifiStaConnected && selfInterface.equals("wlan0", ignoreCase = true)) return false
        if (sharesSubnetWithOtherInterface(selfIp, selfInterface, bindings)) return false
        return true
    }

    /**
     * A host of the hotspot subnet worth probing: same /24, not us, not .0/.255,
     * and not the `.1` gateway/router unless we are `.1` ourselves.
     */
    fun isProbeable(ip: String, selfIp: String): Boolean =
        HotspotSubnet.sameSubnet(ip, selfIp) &&
            !(ip.endsWith(".1") && !selfIp.endsWith(".1"))

    /** True while a previously owned SoftAP binding is still visible in [bindings]. */
    fun isBindingPresent(target: Ipv4Binding?, bindings: List<Ipv4Binding>): Boolean =
        target != null && bindings.any { it.name == target.name && it.address == target.address }

    /** A multicast source worth trusting, with the same gateway rule. */
    fun isPeerSource(ip: String, selfIp: String): Boolean = isProbeable(ip, selfIp)
}

/**
 * Repeats the interface diff for a while: HyperOS raises the SoftAP interface
 * a moment after onStarted, so one snapshot at millisecond 0 is not enough.
 * The sleep and clock are parameters, so the retry logic is a unit test.
 */
object SoftApPoller {

    fun poll(
        before: List<Ipv4Binding>,
        timeoutMs: Long = DEFAULT_TIMEOUT_MS,
        intervalMs: Long = DEFAULT_INTERVAL_MS,
        namedGraceMs: Long = DEFAULT_NAMED_GRACE_MS,
        reusableAp: Ipv4Binding? = null,
        snapshot: () -> List<Ipv4Binding>,
        sleep: (Long) -> Unit = { Thread.sleep(it) },
        clock: () -> Long = { System.currentTimeMillis() }
    ): SoftApPollResult {
        val start = clock()
        val grace = minOf(namedGraceMs, timeoutMs / 2)
        var polls = 0
        var after: List<Ipv4Binding> = emptyList()
        while (true) {
            polls++
            after = snapshot()
            val elapsed = clock() - start
            val foundNamed = HotspotInterface.softApFrom(before, after, allowAnyFallback = false)
            if (foundNamed != null) return SoftApPollResult(foundNamed, polls, elapsed, after)
            if (elapsed >= grace || elapsed >= timeoutMs) {
                if (reusableAp != null &&
                    HotspotInterface.isUsable(reusableAp) &&
                    HotspotInterface.isApName(reusableAp.name)
                ) {
                    val reused = after.firstOrNull {
                        it.name == reusableAp.name && it.address == reusableAp.address
                    }
                    if (reused != null) return SoftApPollResult(reused, polls, elapsed, after)
                }
                val foundAny = HotspotInterface.softApFrom(before, after, allowAnyFallback = true)
                if (foundAny != null) return SoftApPollResult(foundAny, polls, elapsed, after)
            }
            if (elapsed >= timeoutMs) return SoftApPollResult(null, polls, elapsed, after)
            sleep(intervalMs)
        }
    }

    const val DEFAULT_TIMEOUT_MS = 6_000L
    const val DEFAULT_INTERVAL_MS = 200L
    const val DEFAULT_NAMED_GRACE_MS = 2_000L
}
