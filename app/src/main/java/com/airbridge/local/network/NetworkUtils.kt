package com.airbridge.local.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.airbridge.local.model.Ipv4Binding
import java.net.Inet4Address
import java.net.NetworkInterface

object NetworkUtils {

    /** Interface names Android/Xiaomi give a Personal Hotspot or tethering bridge. */
    private val HOTSPOT_KEYWORDS = listOf("ap", "swlan", "softap", "tether", "wlan1", "wlan2")
    private val WIFI_KEYWORDS = listOf("wlan0", "wlan", "eth")

    fun isConnectedToWifi(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val activeNetwork = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(activeNetwork) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
    }

    /** True only when the network really reaches the internet, not just a Wi-Fi icon. */
    fun hasValidatedInternet(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    /**
     * Every non-loopback IPv4 address with its interface name and prefix,
     * the snapshot that tells the SoftAP interface apart from the station one.
     */
    fun ipv4Bindings(): List<Ipv4Binding> {
        val out = mutableListOf<Ipv4Binding>()
        try {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return out
            while (interfaces.hasMoreElements()) {
                val iface = interfaces.nextElement()
                if (!iface.isUp || iface.isLoopback || iface.isVirtual) continue
                for (ia in iface.interfaceAddresses) {
                    val addr = ia.address
                    if (addr is Inet4Address && !addr.isLoopbackAddress && addr.isSiteLocalAddress) {
                        val ip = addr.hostAddress ?: continue
                        out.add(Ipv4Binding(iface.name, ip, ia.networkPrefixLength.toInt()))
                    }
                }
            }
        } catch (_: Exception) {
            // An interface list can fail; an empty snapshot is the same as none.
        }
        return out
    }

    /** Every non-loopback, non-virtual IPv4 interface with a site-local address. */
    private fun localIpv4Candidates(): List<Pair<String, String>> {
        val candidates = mutableListOf<Pair<String, String>>()
        try {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return candidates
            while (interfaces.hasMoreElements()) {
                val iface = interfaces.nextElement()
                if (!iface.isUp || iface.isLoopback || iface.isVirtual) continue
                val name = iface.name.lowercase()
                for (addr in iface.inetAddresses) {
                    if (addr is Inet4Address && !addr.isLoopbackAddress && addr.isSiteLocalAddress) {
                        val ip = addr.hostAddress ?: continue
                        candidates.add(name to ip)
                    }
                }
            }
        } catch (_: Exception) {
            // A network interface list can fail; no candidates is the same as none found.
        }
        return candidates
    }

    /**
     * IP of a Personal Hotspot that is already running, if any. The phone is the
     * gateway of that network, so its address usually ends in .1 on an ap/tether
     * interface. Detects it without turning anything on.
     */
    fun findActivePersonalHotspotIp(): String? {
        val candidates = localIpv4Candidates()
        if (candidates.isEmpty()) return null
        // The strongest sign: a tethering interface whose address is the gateway.
        candidates.firstOrNull { (name, ip) ->
            HOTSPOT_KEYWORDS.any { name.contains(it) } && ip.endsWith(".1")
        }?.let { return it.second }
        // Some Xiaomi/Qualcomm builds share wlan0 between client and hotspot.
        candidates.firstOrNull { (name, ip) ->
            HOTSPOT_KEYWORDS.any { name.contains(it) } && !name.startsWith("wlan0") && ip.endsWith(".1")
        }?.let { return it.second }
        // A gateway address on a Wi-Fi interface is still a usable local network.
        return candidates.firstOrNull { (name, ip) ->
            ip.endsWith(".1") && (name.startsWith("wlan") || name.contains("ap"))
        }?.second
    }

    /** Whether the old Wi-Fi (or a running hotspot) is still there to go back to. */
    fun hasReusableWifiOrHotspot(context: Context): Boolean =
        findActivePersonalHotspotIp() != null || isConnectedToWifi(context)

    /**
     * Mendeteksi IPv4 lokal secara dinamis tanpa hardcode 192.168.43.1,
     * karena Android modern mengacak subnet LocalOnlyHotspot (misal 192.168.x.1).
     */
    fun findBestLocalIp(preferHotspot: Boolean): String? {
        val candidates = localIpv4Candidates()
        if (candidates.isEmpty()) return null

        if (preferHotspot) {
            findActivePersonalHotspotIp()?.let { return it }
            // Beberapa perangkat Xiaomi/Qualcomm memakai wlan0 dengan akhiran .1 untuk hotspot
            candidates.firstOrNull { (_, ip) -> ip.endsWith(".1") }?.let { return it.second }
        } else {
            // The client address first: on Wi-Fi the phone is never the .1 gateway.
            candidates.firstOrNull { (name, ip) ->
                WIFI_KEYWORDS.any { name.startsWith(it) } && !ip.endsWith(".1")
            }?.let { return it.second }
            // With both a hotspot and a Wi-Fi client, the hotspot gateway is better than the router.
            findActivePersonalHotspotIp()?.let { return it }
        }

        return candidates.firstOrNull { (name, _) ->
            name.contains("wlan") || name.contains("ap")
        }?.second ?: candidates.first().second
    }

    fun buildWifiQrPayload(ssid: String, password: String): String {
        fun esc(s: String): String = s
            .replace("\\", "\\\\")
            .replace(";", "\\;")
            .replace(",", "\\,")
            .replace(":", "\\:")
            .replace("\"", "\\\"")

        return "WIFI:T:WPA;S:${esc(ssid)};P:${esc(password)};;"
    }
}
