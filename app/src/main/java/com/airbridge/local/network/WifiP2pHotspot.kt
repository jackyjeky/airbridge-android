package com.airbridge.local.network

import android.annotation.SuppressLint
import android.content.Context
import android.net.wifi.p2p.WifiP2pConfig
import android.net.wifi.p2p.WifiP2pGroup
import android.net.wifi.p2p.WifiP2pManager
import android.os.Build
import android.os.Looper
import androidx.annotation.RequiresApi
import com.airbridge.local.model.HotspotBandPreference
import com.airbridge.local.model.HotspotCodes
import com.airbridge.local.model.HotspotInfo
import com.airbridge.local.nfc.InMemoryNfcDiagnostics
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import kotlin.random.Random

/** What the Wi-Fi Direct group gives back: the credentials and the owner IP. */
data class P2pHotspotResult(val info: HotspotInfo, val ip: String)

/**
 * A Wi-Fi Direct group owner used as the offline hotspot on API 29+. It asks
 * for a band, reads the real SSID / passphrase / IP back from the system and
 * always removes its group on stop. No hidden API is touched.
 */
@RequiresApi(Build.VERSION_CODES.Q)
class WifiP2pHotspot(private val context: Context) {

    private val manager: WifiP2pManager? =
        context.applicationContext.getSystemService(Context.WIFI_P2P_SERVICE) as? WifiP2pManager
    private var channel: WifiP2pManager.Channel? = null
    private var active = false

    private fun channel(): WifiP2pManager.Channel? {
        val mgr = manager ?: return null
        channel?.let { return it }
        val made = try {
            mgr.initialize(context.applicationContext, Looper.getMainLooper(), null)
        } catch (_: Exception) {
            null
        }
        channel = made
        return made
    }

    /** A WPA2 passphrase: 12 characters from an unambiguous alphabet. */
    private fun passphrase(): String {
        val alphabet = "abcdefghjkmnpqrstuvwxyzABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return (1..12).map { alphabet[Random.nextInt(alphabet.length)] }.joinToString("")
    }

    /**
     * Starts the group and waits (bounded) for its info and the owner address.
     * Null means "could not", never a stuck coroutine: the caller falls back.
     */
    @SuppressLint("MissingPermission")
    suspend fun start(fiveGhz: Boolean, timeoutMs: Long = 6_000L): P2pHotspotResult? {
        val mgr = manager ?: return null
        val ch = channel() ?: return null
        stop()
        val wantedName = "DIRECT-AirBridge-${Random.nextInt(1000, 9999)}"
        val wantedPass = passphrase()
        val config = try {
            WifiP2pConfig.Builder()
                .setNetworkName(wantedName)
                .setPassphrase(wantedPass)
                .setGroupOperatingBand(
                    if (fiveGhz) WifiP2pConfig.GROUP_OWNER_BAND_5GHZ
                    else WifiP2pConfig.GROUP_OWNER_BAND_2GHZ
                )
                .build()
        } catch (_: Exception) {
            return null
        }

        val created = withTimeoutOrNull(timeoutMs) {
            suspendCancellableCoroutine { cont ->
                try {
                    mgr.createGroup(ch, config, object : WifiP2pManager.ActionListener {
                        override fun onSuccess() {
                            if (cont.isActive) cont.resume(true)
                        }

                        override fun onFailure(reason: Int) {
                            InMemoryNfcDiagnostics.record(
                                "Hotspot",
                                "WifiP2p createGroup gagal: reason=$reason (${HotspotCodes.p2pLabel(reason)})"
                            )
                            if (cont.isActive) cont.resume(false)
                        }
                    })
                } catch (e: Exception) {
                    InMemoryNfcDiagnostics.record("Hotspot", "WifiP2p createGroup: ${e.javaClass.simpleName}")
                    if (cont.isActive) cont.resume(false)
                }
            }
        } ?: false
        if (!created) {
            stop()
            return null
        }
        active = true

        val group = withTimeoutOrNull(3_000L) {
            suspendCancellableCoroutine { cont ->
                try {
                    mgr.requestGroupInfo(ch) { g -> if (cont.isActive) cont.resume(g) }
                } catch (_: Exception) {
                    if (cont.isActive) cont.resume(null)
                }
            }
        } as? WifiP2pGroup
        val ip = withTimeoutOrNull(3_000L) {
            suspendCancellableCoroutine { cont ->
                try {
                    mgr.requestConnectionInfo(ch) { info ->
                        if (cont.isActive) cont.resume(info?.groupOwnerAddress?.hostAddress)
                    }
                } catch (_: Exception) {
                    if (cont.isActive) cont.resume(null)
                }
            }
        } as? String

        if (group == null || ip.isNullOrBlank()) {
            InMemoryNfcDiagnostics.record(
                "Hotspot",
                "WifiP2p tidak lengkap: group=${group != null} ip=${ip != null}"
            )
            stop()
            return null
        }

        val ssid = group.networkName ?: wantedName
        val pass = group.passphrase ?: wantedPass
        val band = if (group.frequency >= 4_900) {
            HotspotBandPreference.GHZ_5
        } else {
            HotspotBandPreference.GHZ_2_4
        }
        InMemoryNfcDiagnostics.record(
            "Hotspot",
            "WifiP2p group owner • SSID=$ssid • freq=${group.frequency}MHz • ip=$ip"
        )
        return P2pHotspotResult(
            HotspotInfo(
                ssid = ssid,
                password = pass,
                wifiQrPayload = NetworkUtils.buildWifiQrPayload(ssid, pass),
                band = band
            ),
            ip
        )
    }

    /** Removes the DIRECT- group: the caller keeps no group behind. */
    fun stop() {
        val mgr = manager
        val ch = channel
        if (mgr != null && ch != null) {
            try {
                mgr.cancelConnect(ch, null)
            } catch (_: Exception) {
            }
            if (active) {
                try {
                    mgr.removeGroup(ch, null)
                } catch (_: Exception) {
                }
            }
        }
        active = false
    }
}
