package com.airbridge.local.network

import android.annotation.SuppressLint
import android.content.Context
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import com.airbridge.local.R
import com.airbridge.local.model.BandStrategy
import com.airbridge.local.model.HotspotBandPreference
import com.airbridge.local.model.HotspotCodes
import com.airbridge.local.model.HotspotEngine
import com.airbridge.local.model.HotspotFailure
import com.airbridge.local.model.HotspotInfo
import com.airbridge.local.model.HotspotInterface
import com.airbridge.local.model.HotspotProbe
import com.airbridge.local.model.HotspotSubnet
import com.airbridge.local.model.Ipv4Binding
import com.airbridge.local.model.ProbeStage
import com.airbridge.local.model.SoftApPoller
import com.airbridge.local.nfc.InMemoryNfcDiagnostics
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Let the radio settle before LocalOnlyHotspot starts after the probe. */
private const val HOTSPOT_SETTLE_MS = 500L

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
        request: HotspotBandPreference = HotspotBandPreference.AUTO
    ): HotspotInfo {
        stopHotspot()
        lastFallback = null
        val wifiManager = context.applicationContext
            .getSystemService(Context.WIFI_SERVICE) as WifiManager
        fiveGhzSupported = wifiManager.is5GHzBandSupported
        val plan = BandStrategy.plan(
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q,
            fiveGhzSupported
        )
        InMemoryNfcDiagnostics.record(
            "Hotspot",
            "start • request=${request.name} fiveGhzSupported=$fiveGhzSupported " +
                "plan=${plan.engine}/${if (plan.fiveGhz) "5GHz" else "2.4GHz"}"
        )
        // The interface diff is taken before anything is started.
        val before = NetworkUtils.ipv4Bindings()

        // The emergency link on QR 1 asks explicitly for 2.4 GHz.
        if (request == HotspotBandPreference.GHZ_2_4 &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
        ) {
            val probe = Lohs5GhzProbe.start(context.applicationContext, wifiManager, "BAND_2GHZ")
            if (probe != null) {
                lastMode = "LOHS 2.4 GHz"
                lastBand = HotspotBandPreference.GHZ_2_4
                return finishStarted(probe.reservation, lastBand, before)
            }
            InMemoryNfcDiagnostics.record("Hotspot", "2.4 GHz exp gagal • fallback LocalOnlyHotspot")
            stopHotspot()
            delay(HOTSPOT_SETTLE_MS)
        }

        // The automatic path walks Dual → 5 GHz → standard, never looping.
        if (request == HotspotBandPreference.AUTO &&
            plan.engine == HotspotEngine.LOCAL_ONLY_5GHZ_PROBE &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
        ) {
            var stage: ProbeStage? = ProbeStage.DUAL
            while (stage != null && stage != ProbeStage.STANDARD) {
                val probe = when (stage) {
                    ProbeStage.DUAL -> Lohs5GhzProbe.startDual(context.applicationContext, wifiManager)
                    ProbeStage.FIVE -> Lohs5GhzProbe.start(context.applicationContext, wifiManager)
                    ProbeStage.STANDARD -> null
                }
                if (probe != null) {
                    lastMode = probe.mode
                    lastBand = when {
                        probe.band.contains("+") || probe.band.startsWith("5") ->
                            HotspotBandPreference.GHZ_5
                        probe.band.startsWith("2.4") -> HotspotBandPreference.GHZ_2_4
                        else -> HotspotBandPreference.AUTO
                    }
                    return finishStarted(probe.reservation, lastBand, before)
                }
                val next = HotspotProbe.nextStage(stage)
                InMemoryNfcDiagnostics.record(
                    "Hotspot",
                    "probe ${stage.name} gagal • next=${next ?: ProbeStage.STANDARD} • " +
                        "cleanup + jeda ${HOTSPOT_SETTLE_MS}ms"
                )
                stopHotspot()
                delay(HOTSPOT_SETTLE_MS)
                stage = next
            }
            lastFallback = "LOHS 5GHz_exp → LocalOnlyHotspot"
        }

        lastMode = "LOHS Standard"
        lastBand = HotspotBandPreference.AUTO
        InMemoryNfcDiagnostics.record(
            "Hotspot",
            "startLocalOnlyHotspot • wifiEnabled=${wifiManager.isWifiEnabled}"
        )
        val started = awaitLocalOnly(wifiManager)
        return finishStarted(started, HotspotBandPreference.AUTO, before)
    }

    /** The public 2-argument start, guarded and resumable. */
    private suspend fun awaitLocalOnly(
        wifiManager: WifiManager
    ): WifiManager.LocalOnlyHotspotReservation = suspendCancellableCoroutine { cont ->
        try {
            wifiManager.startLocalOnlyHotspot(
                object : WifiManager.LocalOnlyHotspotCallback() {
                    override fun onStarted(res: WifiManager.LocalOnlyHotspotReservation) {
                        if (cont.isActive) cont.resume(res) else runCatching { res.close() }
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
                        if (reason == WifiManager.LocalOnlyHotspotCallback.ERROR_INCOMPATIBLE_MODE) {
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
            stopHotspot()
        }
    }

    /** Shared tail: credentials, the SoftAP interface poll and the info object. */
    private fun finishStarted(
        res: WifiManager.LocalOnlyHotspotReservation,
        band: HotspotBandPreference,
        before: List<Ipv4Binding>
    ): HotspotInfo {
        reservation = res
        val (ssid, pass) = extractCredentials(res)
        val info = HotspotInfo(
            ssid = ssid,
            password = pass,
            wifiQrPayload = NetworkUtils.buildWifiQrPayload(ssid, pass),
            band = band
        )
        InMemoryNfcDiagnostics.record("Hotspot", "start OK • SSID=$ssid • band=${band.name}")
        val result = SoftApPoller.poll(
            before = before,
            snapshot = { NetworkUtils.ipv4Bindings() }
        )
        softApIp = result.binding?.address
        softApInterface = result.binding?.name
        detectionMode = HotspotInterface.modeOf(result.binding)
        val subnet = result.binding?.let { HotspotSubnet.prefix(it.address) }
        InMemoryNfcDiagnostics.record(
            "Hotspot",
            "before=${brief(before)} after=${brief(result.after)} " +
                "polls=${result.polls} elapsed=${result.elapsedMs}ms mode=$detectionMode" +
                (subnet?.let { " • subnet=$it.0/24" } ?: "")
        )
        return info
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

    /** `wlan0=192.168.1.44/24` style, one line for the diagnostics. */
    private fun brief(bindings: List<Ipv4Binding>): String =
        bindings.joinToString(prefix = "[", postfix = "]") {
            "${it.name}=${it.address}/${it.prefixLength}"
        }
}
