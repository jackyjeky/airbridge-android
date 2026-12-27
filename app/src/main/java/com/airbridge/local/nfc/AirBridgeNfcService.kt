package com.airbridge.local.nfc

import android.nfc.cardemulation.HostApduService
import android.os.Bundle
import android.util.Log
import com.airbridge.local.BuildConfig

/**
 * Answers an NFC reader with the current session URL as a Type 4 Tag.
 * Registered for the NDEF AID only, and only preferred while a session waits
 * for its peer (see MainActivity / ShareActivity).
 *
 * Every lifecycle call is recorded in the in-memory diagnostics, so a tap that
 * never arrives can be told apart from one the framework never routed here.
 */
class AirBridgeNfcService : HostApduService() {

    private val session = Type4TagSession(
        onNdefReadComplete = {
            ActiveNfcSession.notifyTagRead()
            ActiveNfcSession.current()?.let { url ->
                val file = NdefUrlEncoder.buildNdefFile(url)
                val nlen = ((file[0].toInt() and 0xFF) shl 8) or (file[1].toInt() and 0xFF)
                InMemoryNfcDiagnostics.record("NDEF", "E104=${file.size} B • NLEN=$nlen")
            }
        },
        onNdefTapStarted = {
            ActiveNfcSession.notifyTapStarted()
        }
    )

    override fun onCreate() {
        super.onCreate()
        InMemoryNfcDiagnostics.recordServiceAlive(
            true,
            "onCreate • nfcHeld=${InMemoryNfcDiagnostics.isHeld()}"
        )
    }

    override fun processCommandApdu(commandApdu: ByteArray?, extras: Bundle?): ByteArray? {
        // First line, before any check: prove that an APDU reached us at all.
        val url = ActiveNfcSession.current()
        if (url == null) {
            InMemoryNfcDiagnostics.record(
                "APDU masuk tapi URL kosong",
                "len=${commandApdu?.size ?: 0} • CLA/INS/P1/P2=${
                    commandApdu?.take(4)?.joinToString(" ") { "%02X".format(it.toInt() and 0xFF) } ?: "-"
                }"
            )
        }
        if (commandApdu == null) return Type4TagSession.SW_UNKNOWN
        val response = session.process(commandApdu, url)
        InMemoryNfcDiagnostics.recordApdu(commandApdu, response)
        val ins = commandApdu.getOrNull(1)?.toInt()?.and(0xFF)
        val p1 = commandApdu.getOrNull(2)?.toInt()?.and(0xFF)
        if (ins == 0xA4 && p1 == 0x04) {
            session.aidVersion?.let {
                InMemoryNfcDiagnostics.record("SELECT AID", "versi=${it.label}")
            }
        }
        if (BuildConfig.DEBUG) {
            logExchange(commandApdu, response, url)
        }
        return response
    }

    /** The APDU in, its status word out, and the NDEF sizes: never the URL itself. */
    private fun logExchange(commandApdu: ByteArray, response: ByteArray, url: String?) {
        val hex = commandApdu.take(16).joinToString(" ") { "%02X".format(it.toInt() and 0xFF) }
        val cla = commandApdu.getOrNull(0)?.toInt()?.and(0xFF) ?: 0
        val ins = commandApdu.getOrNull(1)?.toInt()?.and(0xFF) ?: 0
        val p1 = commandApdu.getOrNull(2)?.toInt()?.and(0xFF) ?: 0
        val p2 = commandApdu.getOrNull(3)?.toInt()?.and(0xFF) ?: 0
        val lc = commandApdu.getOrNull(4)?.toInt()?.and(0xFF) ?: 0
        val sw = response.takeLast(2).joinToString("") { "%02X".format(it.toInt() and 0xFF) }
        Log.d(
            TAG,
            "APDU cla=%02X ins=%02X p1=%02X p2=%02X lc/le=%d [%s] -> SW=%s urlLen=%d"
                .format(cla, ins, p1, p2, lc, hex, sw, url?.length ?: 0)
        )
        if (ins == 0xB0 && session.selected == Type4TagSession.Selected.NDEF && url != null) {
            val file = NdefUrlEncoder.buildNdefFile(url)
            val nlen = ((file[0].toInt() and 0xFF) shl 8) or (file[1].toInt() and 0xFF)
            Log.d(TAG, "NDEF file: NLEN=$nlen size=${file.size}")
        }
    }

    override fun onDeactivated(reason: Int) {
        InMemoryNfcDiagnostics.record("onDeactivated", "reason=$reason")
        session.reset()
    }

    override fun onDestroy() {
        InMemoryNfcDiagnostics.recordServiceAlive(
            false,
            "onDestroy • nfcHeld=${InMemoryNfcDiagnostics.isHeld()}"
        )
        super.onDestroy()
    }

    private companion object {
        const val TAG = "AirBridgeNFC"
    }
}
