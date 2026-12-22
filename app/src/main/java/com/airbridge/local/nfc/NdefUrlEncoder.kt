package com.airbridge.local.nfc

/** NDEF encoding for the tap-to-open URL, in plain Kotlin so it is unit tested. */
object NdefUrlEncoder {

    private const val TNF_WELL_KNOWN = 0x01
    private const val TYPE_URI = 0x55 // 'U'

    /** The URI prefix byte of the NFC Forum URI record, and the text it stands for. */
    private val PREFIXES = listOf(
        0x00 to "",
        0x01 to "http://www.",
        0x02 to "https://www.",
        0x03 to "http://",
        0x04 to "https://"
    )

    /** One NDEF Well-Known URI record, short when it fits in 255 bytes. */
    fun buildUriNdefMessage(url: String): ByteArray {
        val (code, prefix) = PREFIXES
            .filter { url.startsWith(it.second, ignoreCase = true) }
            .maxByOrNull { it.second.length } ?: PREFIXES.first()
        val rest = url.substring(prefix.length)
        val payload = byteArrayOf(code.toByte()) + rest.toByteArray(Charsets.UTF_8)
        val short = payload.size <= 255
        val header = if (short) 0xD1 else 0xC1 // MB | ME | (SR) | TNF=well-known
        val out = java.io.ByteArrayOutputStream()
        out.write(header)
        out.write(1) // type length
        if (short) {
            out.write(payload.size)
        } else {
            out.write((payload.size ushr 24) and 0xFF)
            out.write((payload.size ushr 16) and 0xFF)
            out.write((payload.size ushr 8) and 0xFF)
            out.write(payload.size and 0xFF)
        }
        out.write(TYPE_URI)
        out.write(payload)
        return out.toByteArray()
    }

    /** The NDEF file of a Type 4 Tag: a 2-byte big-endian NLEN, then the message. */
    fun buildNdefFile(url: String): ByteArray {
        val message = buildUriNdefMessage(url)
        // NFC Forum Type 4 Tag 2.0: the NDEF file holds at most 0x80FE bytes.
        require(message.size <= 0x80FE) { "NDEF message too large for a Type 4 Tag" }
        val out = java.io.ByteArrayOutputStream()
        out.write((message.size ushr 8) and 0xFF)
        out.write(message.size and 0xFF)
        out.write(message)
        return out.toByteArray()
    }

    /**
     * The 15-byte Capability Container, announcing a 4-byte NDEF file (E104).
     * [mappingVersion] is 0x20 for the v2.0 AID and 0x10 for the v1.0 AID.
     */
    fun buildCapabilityContainer(
        maxNdefBytes: Int = 1024,
        mappingVersion: Int = 0x20
    ): ByteArray = byteArrayOf(
        0x00, 0x0F, // CC length
        mappingVersion.toByte(), // mapping version 1.0 or 2.0
        0x00, 0x3B, // maximum R-APDU data size
        0x00, 0x34, // maximum C-APDU data size
        0x04, // TLVs: NDEF file control TLV
        0x06, // length
        0xE1.toByte(), 0x04, // NDEF file id
        ((maxNdefBytes ushr 8) and 0xFF).toByte(),
        (maxNdefBytes and 0xFF).toByte(),
        0x00, // read access
        0xFF.toByte() // write access: read-only
    )
}
