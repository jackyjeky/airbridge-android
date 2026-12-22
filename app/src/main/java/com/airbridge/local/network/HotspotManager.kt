package com.airbridge.local.network

import android.annotation.SuppressLint
import android.content.Context
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import com.airbridge.local.model.HotspotBandPreference
import com.airbridge.local.model.HotspotFailure
import com.airbridge.local.model.HotspotInfo
import com.airbridge.local.model.HotspotInterface
import com.airbridge.local.model.HotspotSubnet
import com.airbridge.local.nfc.InMemoryNfcDiagnostics
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** The system refused a local-only hotspot because a Personal Hotspot is already on. */
class HotspotIncompatibleModeException(message: String) : IllegalStateException(message)

class HotspotManager(private val context: Context) {

    private var reservation: WifiManager.LocalOnlyHotspotReservation? = null

    /** The SoftAP address found right after onStarted, and how it was found. */
    var softApIp: String? = null
        private set
    var softApInterface: String? = null
        private set
    var detectionMode: String = "-"
        private set

    @SuppressLint("MissingPermission")
    suspend fun startHotspot(
        preference: HotspotBandPreference = HotspotBandPreference.AUTO
    ): HotspotInfo {
        stopHotspot()
        // compileSdk 34 has no LocalOnlyHotspot API that selects a band, so the
        // preference is recorded only and the system default (usually 2.4 GHz)
        // is used. The field is ready for an Android 16+ build.
        val band = HotspotBandPreference.AUTO
        val wifiManager = context.applicationContext
            .getSystemService(Context.WIFI_SERVICE) as WifiManager
        InMemoryNfcDiagnostics.record(
            "Hotspot",
            "startLocalOnlyHotspot • wifiEnabled=${wifiManager.isWifiEnabled}"
        )
        // What the network looks like before the AP appears: the diff is the AP.
        val before = NetworkUtils.ipv4Bindings()

        return suspendCancellableCoroutine { cont ->
            try {
                wifiManager.startLocalOnlyHotspot(
                    object : WifiManager.LocalOnlyHotspotCallback() {
                        override fun onStarted(res: WifiManager.LocalOnlyHotspotReservation) {
                            reservation = res
                            val (ssid, pass) = extractCredentials(res)
                            val after = NetworkUtils.ipv4Bindings()
                            val ap = HotspotInterface.softApFrom(before, after)
                            softApIp = ap?.address
                            softApInterface = ap?.name
                            detectionMode = if (ap != null) "diff" else "fallback"
                            val info = HotspotInfo(
                                ssid = ssid,
                                password = pass,
                                wifiQrPayload = NetworkUtils.buildWifiQrPayload(ssid, pass),
                                band = band
                            )
                            InMemoryNfcDiagnostics.record("Hotspot", "startLocalOnlyHotspot OK • SSID=$ssid")
                            InMemoryNfcDiagnostics.record(
                                "Hotspot",
                                "SoftAP interface=${ap?.name ?: "tidak terdeteksi"} • " +
                                    "subnet=${HotspotSubnet.prefix(ap?.address.orEmpty()) ?: "?"}.0/24 • mode=$detectionMode"
                            )
                            if (cont.isActive) cont.resume(info)
                        }

                        override fun onStopped() {
                            reservation = null
                            InMemoryNfcDiagnostics.record("Hotspot", "startLocalOnlyHotspot onStopped")
                        }

                        override fun onFailed(reason: Int) {
                            val msg = HotspotFailure.message(reason)
                            InMemoryNfcDiagnostics.record(
                                "Hotspot",
                                "startLocalOnlyHotspot gagal: kode=$reason • $msg"
                            )
                            if (!cont.isActive) return
                            if (reason == ERROR_INCOMPATIBLE_MODE) {
                                cont.resumeWithException(HotspotIncompatibleModeException(msg))
                            } else {
                                cont.resumeWithException(IllegalStateException(msg))
                            }
                        }
                    },
                    Handler(Looper.getMainLooper())
                )
            } catch (e: SecurityException) {
                InMemoryNfcDiagnostics.record("Hotspot", "startLocalOnlyHotspot: izin ditolak")
                if (cont.isActive) {
                    cont.resumeWithException(
                        IllegalStateException("Izin Wi-Fi / Lokasi belum diberikan. Mohon izinkan terlebih dahulu.")
                    )
                }
            } catch (e: Exception) {
                InMemoryNfcDiagnostics.record("Hotspot", "startLocalOnlyHotspot: ${e.javaClass.simpleName}")
                if (cont.isActive) cont.resumeWithException(e)
            }

            cont.invokeOnCancellation {
                stopHotspot()
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun extractCredentials(res: WifiManager.LocalOnlyHotspotReservation): Pair<String, String> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val config = res.softApConfiguration
            val ssid = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                config.wifiSsid?.bytes?.toString(Charsets.UTF_8)
                    ?.removeSurrounding("\"")
                    ?: config.ssid
                    ?: "AirBridge"
            } else {
                config.ssid ?: "AirBridge"
            }
            val pass = config.passphrase ?: ""
            ssid to pass
        } else {
            val config = res.wifiConfiguration
            val ssid = config?.SSID?.removeSurrounding("\"") ?: "AirBridge"
            val pass = config?.preSharedKey?.removeSurrounding("\"") ?: ""
            ssid to pass
        }
    }

    fun stopHotspot() {
        try {
            reservation?.close()
        } catch (_: Exception) {
        } finally {
            reservation = null
            softApIp = null
            softApInterface = null
            detectionMode = "-"
        }
    }
}
