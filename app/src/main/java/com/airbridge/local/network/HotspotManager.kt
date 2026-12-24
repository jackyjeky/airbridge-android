package com.airbridge.local.network

import android.annotation.SuppressLint
import android.content.Context
import android.net.wifi.WifiManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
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
import com.airbridge.local.model.SoftApPoller
import com.airbridge.local.nfc.InMemoryNfcDiagnostics
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Let the radio settle before LocalOnlyHotspot starts after the probe or stop. */
private const val HOTSPOT_SETTLE_MS = 650L
private const val SOFTAP_TEARDOWN_TIMEOUT_MS = 2_000L
private const val SOFTAP_TEARDOWN_POLL_MS = 100L

/** The system refused a local-only hotspot because a Personal Hotspot is already on. */
class HotspotIncompatibleModeException(message: String) : IllegalStateException(message)

class HotspotManager(private val context: Context) {

    private var reservation: WifiManager.LocalOnlyHotspotReservation? = null
    private var lastStoppedAtMs: Long = 0L
    private var lastSoftApBinding: Ipv4Binding? = null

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

    private suspend fun awaitPreviousTeardown(): Ipv4Binding? {
        val stoppedAt = lastStoppedAtMs
        val previousAp = lastSoftApBinding
        if (stoppedAt == 0L && previousAp == null) return null

        val sinceStop = if (stoppedAt > 0L) SystemClock.elapsedRealtime() - stoppedAt else HOTSPOT_SETTLE_MS
        if (sinceStop < HOTSPOT_SETTLE_MS) {
            delay(HOTSPOT_SETTLE_MS - sinceStop)
        }

        var reusable: Ipv4Binding? = null
        if (previousAp != null) {
            val pollStart = SystemClock.elapsedRealtime()
            var gone = !HotspotInterface.isBindingPresent(previousAp, NetworkUtils.ipv4Bindings())
            while (!gone && SystemClock.elapsedRealtime() - pollStart < SOFTAP_TEARDOWN_TIMEOUT_MS) {
                delay(SOFTAP_TEARDOWN_POLL_MS)
                gone = !HotspotInterface.isBindingPresent(previousAp, NetworkUtils.ipv4Bindings())
            }
            val elapsed = SystemClock.elapsedRealtime() - pollStart
            InMemoryNfcDiagnostics.record(
                "Hotspot",
                "teardown ${previousAp.name}=${previousAp.address} • ${if (gone) "hilang" else "masih ada"} dalam ${elapsed}ms"
            )
            if (!gone) reusable = previousAp
        }

        lastStoppedAtMs = 0L
        lastSoftApBinding = null
        return reusable
    }

    @SuppressLint("MissingPermission")
    suspend fun startHotspot(
        request: HotspotBandPreference = HotspotBandPreference.AUTO
    ): HotspotInfo {
        stopHotspot()
        val reusableAp = awaitPreviousTeardown()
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
        // The interface diff is taken after any prior SoftAP teardown wait.
        var before = NetworkUtils.ipv4Bindings()

        // The emergency link on QR 1 asks explicitly for 2.4 GHz (up to 2 attempts).
        if (request == HotspotBandPreference.GHZ_2_4 &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
        ) {
            for (attempt in 1..2) {
                val probe = Lohs5GhzProbe.start(context.applicationContext, wifiManager, "BAND_2GHZ")
                if (probe != null) {
                    lastBand = when {
                        probe.band.startsWith("2.4") -> HotspotBandPreference.GHZ_2_4
                        probe.band.startsWith("5") -> HotspotBandPreference.GHZ_5
                        else -> HotspotBandPreference.GHZ_2_4
                    }
                    lastMode = if (lastBand == HotspotBandPreference.GHZ_5) "LOHS 5 GHz" else "LOHS 2.4 GHz"
                    return finishStarted(probe.reservation, lastBand, before, reusableAp)
                }
                if (attempt == 1) {
                    InMemoryNfcDiagnostics.record("Hotspot", "2.4 GHz exp gagal (percobaan 1) • retry setelah jeda")
                    stopHotspot()
                    delay(HOTSPOT_SETTLE_MS)
                    before = NetworkUtils.ipv4Bindings()
                }
            }
            InMemoryNfcDiagnostics.record("Hotspot", "2.4 GHz exp gagal • fallback LocalOnlyHotspot")
            stopHotspot()
            delay(HOTSPOT_SETTLE_MS)
        }

        // Experimental 5 GHz LOHS probe: only the automatic path reaches it.
        if (request == HotspotBandPreference.AUTO &&
            plan.engine == HotspotEngine.LOCAL_ONLY_5GHZ_PROBE &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
        ) {
            val probe = Lohs5GhzProbe.start(context.applicationContext, wifiManager)
            if (probe != null) {
                lastMode = "LOHS 5 GHz"
                lastBand = when {
                    probe.band.startsWith("5") -> HotspotBandPreference.GHZ_5
                    probe.band.startsWith("2.4") -> HotspotBandPreference.GHZ_2_4
                    else -> HotspotBandPreference.AUTO
                }
                return finishStarted(probe.reservation, lastBand, before, reusableAp)
            }
            // Exactly one fallback to the public path, after the radio settles.
            val decision = HotspotProbe.afterFailure(fallbackUsed = false)
            lastFallback = "LOHS_5GHz_exp → LocalOnlyHotspot"
            InMemoryNfcDiagnostics.record(
                "Hotspot",
                "probe gagal • fallback=${decision.name} • cleanup + jeda ${HOTSPOT_SETTLE_MS}ms"
            )
            stopHotspot()
            delay(HOTSPOT_SETTLE_MS)
        }

        lastMode = "LOHS Standard"
        lastBand = HotspotBandPreference.AUTO
        InMemoryNfcDiagnostics.record(
            "Hotspot",
            "startLocalOnlyHotspot • wifiEnabled=${wifiManager.isWifiEnabled}"
        )
        val fallbackBefore = NetworkUtils.ipv4Bindings()
        val started = awaitLocalOnly(wifiManager)
        return finishStarted(started, HotspotBandPreference.AUTO, fallbackBefore, reusableAp)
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
        before: List<Ipv4Binding>,
        reusableAp: Ipv4Binding? = null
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
            reusableAp = reusableAp,
            snapshot = { NetworkUtils.ipv4Bindings() }
        )
        softApIp = result.binding?.address
        softApInterface = result.binding?.name
        val reused = result.binding != null &&
            reusableAp != null &&
            result.binding.name == reusableAp.name &&
            result.binding.address == reusableAp.address &&
            HotspotInterface.isBindingPresent(result.binding, before)
        detectionMode = if (reused) "reused_ap" else HotspotInterface.modeOf(result.binding)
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
        val wasActive = reservation != null
        val previousBinding = if (softApInterface != null && softApIp != null) {
            Ipv4Binding(softApInterface!!, softApIp!!, 24)
        } else {
            null
        }
        try {
            reservation?.close()
        } catch (_: Exception) {
        } finally {
            reservation = null
            softApIp = null
            softApInterface = null
            detectionMode = "-"
            if (wasActive) {
                lastStoppedAtMs = SystemClock.elapsedRealtime()
                if (previousBinding != null && HotspotInterface.isApName(previousBinding.name)) {
                    lastSoftApBinding = previousBinding
                }
            }
        }
    }

    /** `wlan0=192.168.1.44/24` style, one line for the diagnostics. */
    private fun brief(bindings: List<Ipv4Binding>): String =
        bindings.joinToString(prefix = "[", postfix = "]") {
            "${it.name}=${it.address}/${it.prefixLength}"
        }
}
