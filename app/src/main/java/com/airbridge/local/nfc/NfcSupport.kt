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

    /** The NFC Forum NDEF Tag Application AIDs: v2.0 and the v1.0 fallback. */
    const val NDEF_AID = "D2760000850101"
    const val NDEF_AID_V1 = "D2760000850100"
    val NDEF_AIDS = listOf(NDEF_AID, NDEF_AID_V1)

    @Suppress("DEPRECATION")
    fun adapter(context: Context): NfcAdapter? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.getSystemService(NfcManager::class.java)?.defaultAdapter
        } else {
            NfcAdapter.getDefaultAdapter(context)
        }

    /** The exact service component the manifest declares and HCE routes to. */
    fun hceComponent(context: Context): ComponentName =
        ComponentName(context, AirBridgeNfcService::class.java)

    /**
     * Makes AirBridge's HCE service the preferred one while a session waits: a
     * tap then opens the session URL. Without NFC this does nothing.
     * Returns what `setPreferredService` answered (false on refusal).
     */
    fun hold(activity: Activity): Boolean {
        val adapter = adapter(activity) ?: return false
        val cardEmulation = runCatching { CardEmulation.getInstance(adapter) }.getOrNull()
            ?: return false
        val component = hceComponent(activity)
        InMemoryNfcDiagnostics.record("HCE", "component=${component.flattenToShortString()}")
        ensureAidRegistered(cardEmulation, component)
        val result = runCatching {
            cardEmulation.setPreferredService(activity, component)
        }.getOrDefault(false)
        InMemoryNfcDiagnostics.recordPreferredService(result)
        if (BuildConfig.DEBUG) {
            Log.d(TAG, "setPreferredService -> $result")
        }
        return result
    }

    /**
     * The runtime fallback for a phone whose manifest aid-group was not read:
     * only when the AID list is empty or misses the NDEF AID. A group that is
     * already correct is never touched.
     */
    private fun ensureAidRegistered(cardEmulation: CardEmulation, component: ComponentName) {
        val aids = runCatching {
            cardEmulation.getAidsForService(component, CardEmulation.CATEGORY_OTHER)
        }.getOrNull()
        val missing = NDEF_AIDS.filter { it !in (aids ?: emptyList()) }
        if (missing.isEmpty()) return
        val merged = ((aids ?: emptyList()) + NDEF_AIDS).distinct()
        val outcome = runCatching {
            cardEmulation.registerAidsForService(
                component,
                CardEmulation.CATEGORY_OTHER,
                merged
            )
        }
        InMemoryNfcDiagnostics.record(
            "HCE",
            "AID belum terdaftar ($aids) • registerAidsForService($merged) -> " +
                (outcome.getOrNull()?.toString()
                    ?: "gagal:${outcome.exceptionOrNull()?.javaClass?.simpleName}")
        )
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
