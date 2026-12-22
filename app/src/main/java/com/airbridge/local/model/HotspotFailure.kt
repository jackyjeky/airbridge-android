package com.airbridge.local.model

import android.net.wifi.WifiManager

/** Human messages for the LocalOnlyHotspot failure codes, testable on the JVM. */
object HotspotFailure {

    fun message(reason: Int): String = when (reason) {
        WifiManager.LocalOnlyHotspotCallback.ERROR_NO_CHANNEL ->
            "Kanal Wi-Fi sibuk. Matikan Hotspot Pribadi atau Wi-Fi lain, lalu coba lagi."
        WifiManager.LocalOnlyHotspotCallback.ERROR_INCOMPATIBLE_MODE ->
            "Hotspot Pribadi sedang aktif. AirBridge akan mencoba memakainya."
        WifiManager.LocalOnlyHotspotCallback.ERROR_TETHERING_DISALLOWED ->
            "Sistem melarang hotspot lokal. Cek setelan Hotspot atau kebijakan operator."
        WifiManager.LocalOnlyHotspotCallback.ERROR_GENERIC ->
            "Gagal menyalakan hotspot lokal. Coba lagi."
        else -> "Gagal menyalakan hotspot lokal (kode $reason)."
    }
}
