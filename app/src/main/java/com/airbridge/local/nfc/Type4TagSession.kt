package com.airbridge.local.nfc

/**
 * The APDU side of a Type 4 Tag: SELECT the NDEF application / the Capability
 * Container / the NDEF file, then READ BINARY. Both the v1.0 AID
 * (D2760000850100) and the v2.0 AID (D2760000850101) are answered; the chosen
 * one decides the mapping version of the Capability Container. Pure Kotlin, so
 * a full reader sequence is a unit test.
 */
class Type4TagSession(
    /** Called once when a reader has read the whole NDEF file. */
    private val onNdefReadComplete: () -> Unit = {},
    /** Called once per tap when a reader selects our NDEF AID (v1.0 or v2.0). */
    private val onNdefTapStarted: () -> Unit = {}
) {

    enum class Selected { NONE, CC, NDEF }

    /** The NDEF Tag Application the reader chose: v1.0 or v2.0 of the spec. */
    enum class AidVersion(val mappingVersion: Int, val label: String) {
        V1(0x10, "v1.0"),
        V2(0x20, "v2.0")
    }

    var selected: Selected = Selected.NONE
        private set

    /** Null until a SELECT AID succeeded in this tap. */
    var aidVersion: AidVersion? = null
        private set

    /** The whole NDEF file was read since the last reset. */
    private var ndefReadCompleted = false

    /** SELECT AID succeeded since the last reset. */
    private var tapStartedReported = false

    fun reset() {
        selected = Selected.NONE
        aidVersion = null
        ndefReadCompleted = false
        tapStartedReported = false
    }

    /**
     * One command APDU in, one response APDU out: data plus `90 00`, or a
     * two-byte ISO 7816-4 status. A null or empty URL is refused, so an old
     * address is never emitted.
     */
    fun process(apdu: ByteArray, url: String?): ByteArray {
        if (apdu.size < 4) return SW_UNKNOWN
        val ins = apdu[1].toInt() and 0xFF
        val p1 = apdu[2].toInt() and 0xFF
        val p2 = apdu[3].toInt() and 0xFF
        val le = if (apdu.size > 4) apdu[4].toInt() and 0xFF else 0
        return when (ins) {
            0xA4 -> select(apdu, p1, p2)
            0xB0 -> readBinary(p1, p2, le, url)
            else -> SW_UNKNOWN
        }
    }

    /**
     * SELECT by AID or by file id. The trailing Le byte, P2 = 00 or 0C and the
     * two file ids E103 / E104 are all accepted; an unknown target keeps the
     * current selection and answers 6A82, as the spec asks.
     */
    private fun select(apdu: ByteArray, p1: Int, p2: Int): ByteArray {
        if (apdu.size < 5) return SW_NOT_FOUND
        val length = apdu[4].toInt() and 0xFF
        if (length == 0 || apdu.size < 5 + length) return SW_NOT_FOUND
        val data = apdu.copyOfRange(5, 5 + length)
        if (p1 == 0x04) {
            // Select by application identifier: the NDEF Tag Application.
            if (p2 != 0x00 && p2 != 0x0C) return SW_NOT_FOUND
            val version = when {
                data.contentEquals(AID_V2) -> AidVersion.V2
                data.contentEquals(AID_V1) -> AidVersion.V1
                else -> null
            } ?: return SW_NOT_FOUND
            selected = Selected.NONE
            aidVersion = version
            if (!tapStartedReported) {
                tapStartedReported = true
                onNdefTapStarted()
            }
            return SW_OK
        }
        if (p1 == 0x00 && (p2 == 0x0C || p2 == 0x00) && data.size == 2 && data[0] == 0xE1.toByte()) {
            when (data[1].toInt() and 0xFF) {
                0x03 -> {
                    selected = Selected.CC
                    return SW_OK
                }
                0x04 -> {
                    selected = Selected.NDEF
                    return SW_OK
                }
            }
        }
        return SW_NOT_FOUND
    }

    private fun readBinary(p1: Int, p2: Int, le: Int, url: String?): ByteArray {
        val file = when (selected) {
            Selected.NONE -> return SW_NOT_FOUND
            Selected.CC -> NdefUrlEncoder.buildCapabilityContainer(
                mappingVersion = (aidVersion ?: AidVersion.V2).mappingVersion
            )
            Selected.NDEF -> {
                if (url.isNullOrBlank()) return SW_NOT_FOUND
                NdefUrlEncoder.buildNdefFile(url)
            }
        }
        val offset = (p1 shl 8) or p2
        // Past the end is a bad offset (6B00), not a missing file.
        if (offset >= file.size) return SW_WRONG_P1P2
        // Le = 0 means 256 bytes in short APDUs, cut to what is left.
        val wanted = if (le == 0) 256 else le
        val end = minOf(offset + wanted, file.size)
        val slice = file.copyOfRange(offset, end)
        if (selected == Selected.NDEF && end >= file.size && !ndefReadCompleted) {
            // The reader has NLEN + the whole message now.
            ndefReadCompleted = true
            onNdefReadComplete()
        }
        return slice + SW_OK
    }

    companion object {
        /** The v2.0 NDEF Tag Application AID. */
        val AID = byteArrayOf(0xD2.toByte(), 0x76, 0x00, 0x00, 0x85.toByte(), 0x01, 0x01)
        val AID_V2: ByteArray = AID
        /** The v1.0 NDEF Tag Application AID the OEM hook lets through. */
        val AID_V1 = byteArrayOf(0xD2.toByte(), 0x76, 0x00, 0x00, 0x85.toByte(), 0x01, 0x00)
        val SW_OK = byteArrayOf(0x90.toByte(), 0x00)
        val SW_NOT_FOUND = byteArrayOf(0x6A, 0x82.toByte())
        val SW_WRONG_P1P2 = byteArrayOf(0x6B, 0x00)
        val SW_UNKNOWN = byteArrayOf(0x6D, 0x00)
    }
}
