package com.airbridge.local.nfc

import java.util.concurrent.atomic.AtomicReference

/** The session URL offered over NFC; cleared when the session leaves waiting. */
object ActiveNfcSession {
    private val url = AtomicReference<String?>(null)

    fun setUrl(value: String?) {
        url.set(value?.takeIf { it.isNotBlank() })
    }

    fun current(): String? = url.get()

    fun clear() {
        url.set(null)
    }
}
