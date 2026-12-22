package com.airbridge.local.nfc

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.nfc.NfcAdapter
import android.nfc.NfcManager
import android.nfc.cardemulation.CardEmulation
import android.os.Build
import android.util.Log
import com.airbridge.local.BuildConfig

/** NFC hardware and the HCE preference, safely absent on phones without NFC. */
object NfcSupport {

    private const val TAG = "AirBridgeNFC"

    @Suppress("DEPRECATION")
    fun adapter(context: Context): NfcAdapter? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.getSystemService(NfcManager::class.java)?.defaultAdapter
        } else {
            NfcAdapter.getDefaultAdapter(context)
        }

    /**
     * Makes AirBridge's HCE service the preferred one while a session waits: a
     * tap then opens the session URL. Without NFC this does nothing.
     * Returns what `setPreferredService` answered (false on refusal).
     */
    fun hold(activity: Activity): Boolean {
        val adapter = adapter(activity) ?: return false
        val result = runCatching {
            CardEmulation.getInstance(adapter).setPreferredService(
                activity,
                ComponentName(activity, AirBridgeNfcService::class.java)
            )
        }.getOrDefault(false)
        InMemoryNfcDiagnostics.recordPreferredService(result)
        if (BuildConfig.DEBUG) {
            Log.d(TAG, "setPreferredService -> $result")
        }
        return result
    }

    /** Gives NFC back to its normal behaviour. */
    fun release(activity: Activity, reason: String = "manual") {
        val adapter = adapter(activity) ?: return
        val result = runCatching {
            CardEmulation.getInstance(adapter).unsetPreferredService(activity)
        }
        InMemoryNfcDiagnostics.recordReleased(reason)
        if (BuildConfig.DEBUG) {
            Log.d(TAG, "unsetPreferredService ($reason) -> ${result.isSuccess}")
        }
    }
}
