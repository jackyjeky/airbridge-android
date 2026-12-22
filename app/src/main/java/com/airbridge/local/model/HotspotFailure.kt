package com.airbridge.local.model

import android.net.wifi.WifiManager
import com.airbridge.local.R

/** Message resources for the LocalOnlyHotspot failure codes, testable on the JVM. */
object HotspotFailure {

    /** A string resource and the arguments that fill it. */
    data class Message(val resId: Int, val args: List<Any> = emptyList())

    fun message(reason: Int): Message = when (reason) {
        WifiManager.LocalOnlyHotspotCallback.ERROR_NO_CHANNEL ->
            Message(R.string.hotspot_no_channel)
        WifiManager.LocalOnlyHotspotCallback.ERROR_INCOMPATIBLE_MODE ->
            Message(R.string.hotspot_incompatible)
        WifiManager.LocalOnlyHotspotCallback.ERROR_TETHERING_DISALLOWED ->
            Message(R.string.hotspot_disallowed)
        WifiManager.LocalOnlyHotspotCallback.ERROR_GENERIC ->
            Message(R.string.hotspot_generic)
        else -> Message(R.string.hotspot_failed_code, listOf(reason))
    }
}
