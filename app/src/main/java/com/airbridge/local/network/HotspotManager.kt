package com.airbridge.local.network

import android.annotation.SuppressLint
import android.content.Context
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import com.airbridge.local.R
import com.airbridge.local.model.HotspotBandPreference
import com.airbridge.local.model.BandStrategy
import com.airbridge.local.model.HotspotCodes
import com.airbridge.local.model.HotspotEngine
import com.airbridge.local.model.HotspotFailure
import com.airbridge.local.model.HotspotInfo
import com.airbridge.local.model.HotspotInterface
import com.airbridge.local.model.HotspotSubnet
import com.airbridge.local.model.Ipv4Binding
import com.airbridge.local.model.SoftApPoller
import com.airbridge.local.nfc.InMemoryNfcDiagnostics
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Let the P2P stack release the radio before LocalOnlyHotspot starts. */
private const val HOTSPOT_SETTLE_MS = 500L

/** The system refused a local-only hotspot because a Personal Hotspot is already on. */
class HotspotIncompatibleModeException(message: String) : IllegalStateException(message)

class HotspotManager(private val context: Context) {

    private var reservation: WifiManager.LocalOnlyHotspotReservation? = null
    private var p2p: WifiP2pHotspot? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var pollJob: Job? = null

    /** The SoftAP address found right after onStarted, and how it was found. */
    var softApIp: String? = null
        private set
    var softApInterface: String? = null
        private set
    var detectionMode: String = "-"
        private set
    /** The engine and the band of the last start: kept after the hotspot stops. */
    var lastMode: String = "-"
        private set
    var lastBand: HotspotBandPreference = HotspotBandPreference.AUTO
        private set
    var fiveGhzSupported: Boolean = false
        private set
    /** Why the last start fell back, or null when it used the first plan. */
    var lastFallback: String? = null
        private set

    @SuppressLint("MissingPermission")
    suspend fun startHotspot(
        preference: HotspotBandPreference = HotspotBandPreference.AUTO
    ): HotspotInfo {
        stopHotspot()
        lastFallback = null
        val wifiManager = context.applicationContext
            .getSystemService(Context.WIFI_SERVICE) as WifiManager
        fiveGhzSupported = wifiManager.is5GHzBandSupported
        val plan = BandStrategy.plan(
            preference,
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q,
            fiveGhzSupported
        )
        InMemoryNfcDiagnostics.record(
            "Hotspot",
            "start • preference=${preference.name} fiveGhzSupported=$fiveGhzSupported " +
                "plan=${plan.engine}/${if (plan.fiveGhz) "5GHz" else "2.4GHz"}"
        )
        // Wi-Fi Direct can ask for a band on API 29+; a failure falls back once.
        if (plan.engine == HotspotEngine.WIFI_P2P && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val result = WifiP2pHotspot(context.applicationContext)
                .also { p2p = it }
                .start(plan.fiveGhz)
            if (result != null) {
                softApIp = result.ip
                softApInterface = null
                detectionMode = "wifi_p2p"
                lastMode = "WifiP2p"
                lastBand = result.info.band
                return result.info
            }
            val fallback = BandStrategy.afterFailure(plan)
            // Release the radio first: starting LocalOnlyHotspot 1 ms later keeps failing.
            p2p?.stop()
            p2p = null
            lastFallback = "WifiP2p → LocalOnlyHotspot"
            InMemoryNfcDiagnostics.record(
                "Hotspot",
                "WifiP2p gagal • fallback=${fallback?.engine?.name ?: "none"} (maks 1x) • " +
                    "cleanup removeGroup + jeda ${HOTSPOT_SETTLE_MS}ms"
            )
            delay(HOTSPOT_SETTLE_MS)
        }
        lastMode = "LocalOnlyHotspot"
        // LocalOnlyHotspot has no public band request: the system picks it.
        lastBand = HotspotBandPreference.AUTO
        val band = HotspotBandPreference.AUTO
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
                            val info = HotspotInfo(
                                ssid = ssid,
                                password = pass,
                                wifiQrPayload = NetworkUtils.buildWifiQrPayload(ssid, pass),
                                band = band
                            )
                            InMemoryNfcDiagnostics.record("Hotspot", "startLocalOnlyHotspot OK • SSID=$ssid")
                            pollJob?.cancel()
                            pollJob = scope.launch {
                                // HyperOS raises the AP interface a moment later:
                                // poll the diff instead of one snapshot at 0 ms.
                                val result = SoftApPoller.poll(
                                    before = before,
                                    snapshot = { NetworkUtils.ipv4Bindings() }
                                )
                                softApIp = result.binding?.address
                                softApInterface = result.binding?.name
                                detectionMode = HotspotInterface.modeOf(result.binding)
                                val subnet = result.binding?.let {
                                    HotspotSubnet.prefix(it.address)
                                }
                                InMemoryNfcDiagnostics.record(
                                    "Hotspot",
                                    "before=${brief(before)} after=${brief(result.after)} " +
                                        "polls=${result.polls} elapsed=${result.elapsedMs}ms mode=$detectionMode" +
                                        (subnet?.let { " • subnet=$it.0/24" } ?: "")
                                )
                                InMemoryNfcDiagnostics.record(
                                    "Hotspot",
                                    "band SoftAP=tidak tersedia via API publik (compileSdk 34)"
                                )
                                if (cont.isActive) cont.resume(info)
                            }
                        }

                        override fun onStopped() {
                            reservation = null
                            InMemoryNfcDiagnostics.record("Hotspot", "startLocalOnlyHotspot onStopped")
                        }

                        override fun onFailed(reason: Int) {
                            val failure = HotspotFailure.message(reason)
                            val msg = context.getString(failure.resId, *failure.args.toTypedArray())
                            InMemoryNfcDiagnostics.record(
                                "Hotspot",
                                "startLocalOnlyHotspot gagal: kode=$reason (${HotspotCodes.localOnlyLabel(reason)}) • $msg"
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
                        IllegalStateException(context.getString(R.string.hotspot_permission_needed))
                    )
                }
            } catch (e: Exception) {
                InMemoryNfcDiagnostics.record("Hotspot", "startLocalOnlyHotspot: ${e.javaClass.simpleName}")
                if (cont.isActive) cont.resumeWithException(e)
            }

            cont.invokeOnCancellation {
                pollJob?.cancel()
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
        pollJob?.cancel()
        pollJob = null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) p2p?.stop()
        p2p = null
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

    /** `wlan0=192.168.1.44/24` style, one line for the diagnostics. */
    private fun brief(bindings: List<Ipv4Binding>): String =
        bindings.joinToString(prefix = "[", postfix = "]") {
            "${it.name}=${it.address}/${it.prefixLength}"
        }
}
