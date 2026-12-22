package com.airbridge.local.nfc

import android.nfc.cardemulation.HostApduService
import android.os.Bundle

/**
 * Answers an NFC reader with the current session URL as a Type 4 Tag.
 * Registered for the NDEF AID only, and only preferred while a session waits
 * for its peer (see MainActivity / ShareActivity).
 */
class AirBridgeNfcService : HostApduService() {

    private val session = Type4TagSession(onNdefReadComplete = { ActiveNfcSession.notifyTagRead() })

    override fun processCommandApdu(commandApdu: ByteArray?, extras: Bundle?): ByteArray? {
        if (commandApdu == null) return Type4TagSession.SW_UNKNOWN
        return session.process(commandApdu, ActiveNfcSession.current())
    }

    override fun onDeactivated(reason: Int) {
        session.reset()
    }
}
