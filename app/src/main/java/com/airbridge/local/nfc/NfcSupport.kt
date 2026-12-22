package com.airbridge.local.nfc

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.nfc.NfcAdapter
import android.nfc.NfcManager
import android.nfc.cardemulation.CardEmulation
import android.os.Build

/** NFC hardware and the HCE preference, safely absent on phones without NFC. */
object NfcSupport {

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
     */
    fun hold(activity: Activity) {
        val adapter = adapter(activity) ?: return
        runCatching {
            CardEmulation.getInstance(adapter).setPreferredService(
                activity,
                ComponentName(activity, AirBridgeNfcService::class.java)
            )
        }
    }

    /** Gives NFC back to its normal behaviour. */
    fun release(activity: Activity) {
        val adapter = adapter(activity) ?: return
        runCatching { CardEmulation.getInstance(adapter).unsetPreferredService(activity) }
    }
}
