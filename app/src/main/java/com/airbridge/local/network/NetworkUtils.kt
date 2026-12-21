package com.airbridge.local.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import java.net.Inet4Address
import java.net.NetworkInterface

object NetworkUtils {

    fun isConnectedToWifi(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return false
        val activeNetwork = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(activeNetwork) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
    }

    /**
     * Mendeteksi IPv4 lokal secara dinamis tanpa hardcode 192.168.43.1,
     * karena Android modern mengacak subnet LocalOnlyHotspot (misal 192.168.x.1).
     */
    fun findBestLocalIp(preferHotspot: Boolean): String? {
        val candidates = mutableListOf<Pair<String, String>>()
        try {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return null
            while (interfaces.hasMoreElements()) {
                val iface = interfaces.nextElement()
                if (!iface.isUp || iface.isLoopback || iface.isVirtual) continue
                val name = iface.name.lowercase()
                val addrs = iface.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    if (addr is Inet4Address && !addr.isLoopbackAddress && addr.isSiteLocalAddress) {
                        val ip = addr.hostAddress ?: continue
                        candidates.add(name to ip)
                    }
                }
            }
        } catch (_: Exception) {
            return null
        }

        if (candidates.isEmpty()) return null

        val hotspotKeywords = listOf("ap", "swlan", "softap", "wlan1", "wlan2", "tether")
        val wifiKeywords = listOf("wlan0", "wlan", "eth")

        if (preferHotspot) {
            candidates.firstOrNull { (name, _) ->
                hotspotKeywords.any { name.contains(it) }
            }?.let { return it.second }

            // Beberapa perangkat Xiaomi/Qualcomm memakai wlan0 dengan akhiran .1 untuk hotspot
            candidates.firstOrNull { (_, ip) -> ip.endsWith(".1") }?.let { return it.second }
        } else {
            candidates.firstOrNull { (name, ip) ->
                wifiKeywords.any { name.startsWith(it) } && !ip.endsWith(".1")
            }?.let { return it.second }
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
