package com.airbridge.local.nfc

import java.io.ByteArrayOutputStream

/** One checked step of the simulated iPhone reading sequence. */
data class SimulationStep(val label: String, val passed: Boolean, val detail: String)

/** What the self-test found: per-step verdicts and the URL read back. */
data class SimulationResult(
    val url: String,
    val steps: List<SimulationStep>,
    val decodedUrl: String?,
    val nlen: Int
) {
    val passed: Boolean get() = steps.all { it.passed }
    val passedCount: Int get() = steps.count { it.passed }
}

/**
 * A full iPhone-like Core NFC read against [Type4TagSession] and
 * [NdefUrlEncoder], in pure Kotlin: SELECT AID (P2 00/0C, with and without
 * Le), SELECT FILE E103 / E104 (P2 00/0C), READ BINARY with Le = 00 and in
 * small chunks, a read past the end, an unknown AID, and a decode of the NDEF
 * message back to the URL. The same code backs the unit tests and the hidden
 * self-test panel, so both check exactly one protocol.
 */
object IosCoreNfcSimulator {

    private const val SW_OK = "9000"

    private val PREFIXES = listOf("", "http://www.", "https://www.", "http://", "https://")

    /** The NDEF Tag Application version to simulate. */
    enum class T4tVersion(val label: String, val mappingVersion: Int, val aid: IntArray) {
        V1("v1.0", 0x10, intArrayOf(0xD2, 0x76, 0x00, 0x00, 0x85, 0x01, 0x00)),
        V2("v2.0", 0x20, intArrayOf(0xD2, 0x76, 0x00, 0x00, 0x85, 0x01, 0x01))
    }

    fun run(url: String, version: T4tVersion = T4tVersion.V2): SimulationResult {
        val session = Type4TagSession()
        val steps = mutableListOf<SimulationStep>()

        fun exchange(label: String, apdu: ByteArray, expectedSw: String = SW_OK): ByteArray {
            val response = session.process(apdu, url)
            val sw = swOf(response)
            steps += SimulationStep(
                label = label,
                passed = sw == expectedSw,
                detail = "SW=$sw (expected $expectedSw) • data ${(response.size - 2).coerceAtLeast(0)} B"
            )
            return response
        }

        val aid = version.aid

        // 1. SELECT AID, the shapes iOS and Android readers use.
        exchange("SELECT AID ${version.label} P2=00 + Le", apdu(0x00, 0xA4, 0x04, 0x00, 0x07, *aid, 0x00))
        exchange("SELECT AID ${version.label} P2=0C + Le", apdu(0x00, 0xA4, 0x04, 0x0C, 0x07, *aid, 0x00))
        exchange("SELECT AID ${version.label} P2=00 without Le", apdu(0x00, 0xA4, 0x04, 0x00, 0x07, *aid))

        // 2. The Capability Container, both P2 values.
        exchange("SELECT FILE E103 P2=0C", apdu(0x00, 0xA4, 0x00, 0x0C, 0x02, 0xE1, 0x03))
        exchange("SELECT FILE E103 P2=00", apdu(0x00, 0xA4, 0x00, 0x00, 0x02, 0xE1, 0x03))

        // 3. READ BINARY with Le = 00: 256 wanted, the 15 CC bytes returned.
        val cc = exchange("READ BINARY E103 Le=00", apdu(0x00, 0xB0, 0x00, 0x00, 0x00))
        val ccData = cc.copyOfRange(0, cc.size - 2)
        steps += SimulationStep("CC is 15 bytes", ccData.size == 15, "len=${ccData.size}")
        steps += SimulationStep(
            "CC mapping version ${version.label}",
            ccData.getOrNull(2) == version.mappingVersion.toByte(),
            "byte=${hex(ccData.getOrNull(2))} • expected ${"%02X".format(version.mappingVersion)}"
        )
        steps += SimulationStep(
            "CC file id E104",
            ccData.getOrNull(9) == 0xE1.toByte() && ccData.getOrNull(10) == 0x04.toByte(),
            "id=${hex(ccData.getOrNull(9))}${hex(ccData.getOrNull(10))}"
        )
        val maxFile = (((ccData.getOrNull(11)?.toInt() ?: 0) and 0xFF) shl 8) or
            ((ccData.getOrNull(12)?.toInt() ?: 0) and 0xFF)
        steps += SimulationStep("CC MaxFileSize >= E104", maxFile >= NdefUrlEncoder.buildNdefFile(url).size, "max=$maxFile")
        steps += SimulationStep("CC read access 00", ccData.getOrNull(13) == 0x00.toByte(), "byte=${hex(ccData.getOrNull(13))}")
        steps += SimulationStep(
            "CC write access FF (read-only)",
            ccData.getOrNull(14) == 0xFF.toByte(),
            "byte=${hex(ccData.getOrNull(14))}"
        )

        // 4. The NDEF file, both P2 values.
        exchange("SELECT FILE E104 P2=0C", apdu(0x00, 0xA4, 0x00, 0x0C, 0x02, 0xE1, 0x04))
        exchange("SELECT FILE E104 P2=00", apdu(0x00, 0xA4, 0x00, 0x00, 0x02, 0xE1, 0x04))

        // 5. NLEN first, then the message in 59-byte reads (MLe-like chunks).
        val expectedFile = NdefUrlEncoder.buildNdefFile(url)
        val nlenAnswer = exchange("READ BINARY NLEN", apdu(0x00, 0xB0, 0x00, 0x00, 0x02))
        val nlen = if (nlenAnswer.size >= 4) {
            ((nlenAnswer[0].toInt() and 0xFF) shl 8) or (nlenAnswer[1].toInt() and 0xFF)
        } else {
            -1
        }
        steps += SimulationStep(
            "NLEN matches the NDEF length",
            nlen == expectedFile.size - 2,
            "NLEN=$nlen • file=${expectedFile.size}"
        )
        val collected = ByteArrayOutputStream()
        if (nlenAnswer.size >= 4) collected.write(nlenAnswer, 0, 2)
        var offset = 2
        while (offset < expectedFile.size) {
            val part = exchange(
                "READ BINARY @$offset 59 B",
                apdu(0x00, 0xB0, (offset shr 8) and 0xFF, offset and 0xFF, 59)
            )
            val data = part.copyOfRange(0, part.size - 2)
            if (data.isEmpty()) break
            collected.write(data, 0, data.size)
            offset += data.size
        }
        val last = expectedFile.size - 1
        val tail = exchange(
            "READ BINARY @$last Le=00",
            apdu(0x00, 0xB0, (last shr 8) and 0xFF, last and 0xFF, 0x00)
        )
        steps += SimulationStep("Le=00 clamp 1 byte", tail.size == 1 + 2, "data ${tail.size - 2} B")

        // 6. Past the end is a bad offset, not a missing file.
        exchange("READ BINARY past EOF", apdu(0x00, 0xB0, 0xFF, 0xFF, 0x10), expectedSw = "6B00")

        // 7. An unknown AID, and the previous selection is kept.
        exchange(
            "Unknown AID",
            apdu(0x00, 0xA4, 0x04, 0x00, 0x07, 0xD2, 0x76, 0x00, 0x00, 0x85, 0x01, 0x02, 0x00),
            expectedSw = "6A82"
        )

        // 8. Decode the message back: prefix byte plus text must be the URL.
        val read = collected.toByteArray()
        val message = if (read.size >= 2 && nlen > 0) {
            read.copyOfRange(2, minOf(read.size, 2 + nlen))
        } else {
            ByteArray(0)
        }
        val decoded = decodeUri(message)
        steps += SimulationStep("Decoded URL matches", decoded == url, decoded ?: "null")
        val sr = message.firstOrNull()?.let { (it.toInt() and 0x10) != 0 } ?: false
        val payloadLength = payloadLengthOf(message)
        steps += SimulationStep(
            "SR bit matches the payload length",
            payloadLength >= 0 && sr == (payloadLength <= 255),
            "SR=$sr • payload=$payloadLength"
        )

        return SimulationResult(url, steps, decoded, nlen)
    }

    /** The URI record of a message back to its URL, or null for anything else. */
    fun decodeUri(message: ByteArray): String? {
        if (message.size < 5) return null
        val header = message[0].toInt() and 0xFF
        if ((header and 0x07) != 0x01) return null // TNF = well-known
        val short = (header and 0x10) != 0
        val typeLength = message[1].toInt() and 0xFF
        val payloadLength = payloadLengthOf(message)
        if (payloadLength < 1) return null
        val typeStart = if (short) 3 else 6
        if (typeLength != 1 || message.size < typeStart + 1) return null
        if ((message[typeStart].toInt() and 0xFF) != 0x55) return null // 'U'
        val payloadStart = typeStart + 1
        if (message.size < payloadStart + payloadLength) return null
        val code = message[payloadStart].toInt() and 0xFF
        val prefix = PREFIXES.getOrNull(code) ?: return null
        return prefix + String(
            message,
            payloadStart + 1,
            payloadLength - 1,
            Charsets.UTF_8
        )
    }

    /** The record payload length, read from the short or the 4-byte field. */
    fun payloadLengthOf(message: ByteArray): Int {
        if (message.size < 3) return -1
        return if ((message[0].toInt() and 0x10) != 0) {
            message[2].toInt() and 0xFF
        } else {
            if (message.size < 6) return -1
            ((message[2].toInt() and 0xFF) shl 24) or
                ((message[3].toInt() and 0xFF) shl 16) or
                ((message[4].toInt() and 0xFF) shl 8) or
                (message[5].toInt() and 0xFF)
        }
    }

    private fun swOf(response: ByteArray): String =
        response.takeLast(2).joinToString("") { "%02X".format(it.toInt() and 0xFF) }

    private fun hex(value: Byte?): String =
        value?.let { "%02X".format(it.toInt() and 0xFF) } ?: "--"

    private fun apdu(vararg bytes: Int): ByteArray = ByteArray(bytes.size) { bytes[it].toByte() }
}
