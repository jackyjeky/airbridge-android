package com.airbridge.local.nfc

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class NdefUrlEncoderTest {

    private fun payloadLength(message: ByteArray): Int {
        val short = (message[0].toInt() and 0x10) != 0
        return if (short) {
            message[2].toInt() and 0xFF
        } else {
            ((message[2].toInt() and 0xFF) shl 24) or
                ((message[3].toInt() and 0xFF) shl 16) or
                ((message[4].toInt() and 0xFF) shl 8) or
                (message[5].toInt() and 0xFF)
        }
    }

    @Test
    fun http_uses_prefix_three() {
        val message = NdefUrlEncoder.buildUriNdefMessage("http://192.168.1.5:8080/s/abc")
        assertEquals(0xD1, message[0].toInt() and 0xFF) // short record
        assertEquals(1, message[1].toInt())
        assertEquals(0x55, message[3].toInt()) // 'U'
        assertEquals(0x03, message[4].toInt()) // http://
        assertEquals("192.168.1.5:8080/s/abc", String(message.copyOfRange(5, message.size)))
    }

    @Test
    fun the_http_prefix_is_removed_and_never_doubled() {
        val url = "http://192.168.43.1:8080/s/abc123"
        val message = NdefUrlEncoder.buildUriNdefMessage(url)
        assertEquals(0x03, message[4].toInt() and 0xFF)
        val text = String(message.copyOfRange(5, message.size))
        assertFalse(text.startsWith("http://"))
        assertEquals(url.removePrefix("http://"), text)
        // Prefix byte plus text rebuilds exactly the original URL.
        assertEquals(url, "http://" + text)
    }

    @Test
    fun https_uses_prefix_four() {
        val message = NdefUrlEncoder.buildUriNdefMessage("https://example.org/s/t")
        assertEquals(0x04, message[4].toInt())
        assertEquals("example.org/s/t", String(message.copyOfRange(5, message.size)))
    }

    @Test
    fun the_ndef_file_starts_with_nlen() {
        val url = "http://10.0.0.2:8080/s/token"
        val file = NdefUrlEncoder.buildNdefFile(url)
        val nlen = ((file[0].toInt() and 0xFF) shl 8) or (file[1].toInt() and 0xFF)
        assertEquals(file.size - 2, nlen)
        assertArrayEquals(NdefUrlEncoder.buildUriNdefMessage(url), file.copyOfRange(2, file.size))
    }

    @Test
    fun short_records_fit_255_bytes_and_longer_go_long() {
        // payload = 1 prefix byte + the rest
        val short = NdefUrlEncoder.buildUriNdefMessage("http://" + "a".repeat(253)) // 254
        assertEquals(0xD1, short[0].toInt() and 0xFF)
        assertEquals(254, payloadLength(short))

        val long = NdefUrlEncoder.buildUriNdefMessage("http://" + "a".repeat(255)) // 256
        assertEquals(0xC1, long[0].toInt() and 0xFF)
        assertEquals(256, payloadLength(long))
    }

    @Test
    fun the_capability_container_is_the_15_byte_template() {        val cc = NdefUrlEncoder.buildCapabilityContainer()
        assertEquals(15, cc.size)
        assertArrayEquals(
            byteArrayOf(
                0x00, 0x0F, 0x20, 0x00, 0x3B, 0x00, 0x34, 0x04, 0x06,
                0xE1.toByte(), 0x04, 0x04, 0x00, 0x00, 0xFF.toByte()
            ),
            cc
        )
        // The NDEF file size is what the caller asked for, big-endian.
        val smaller = NdefUrlEncoder.buildCapabilityContainer(512)
        assertEquals(0x02, smaller[11].toInt())
        assertEquals(0x00, smaller[12].toInt())
    }

    @Test(expected = IllegalArgumentException::class)
    fun a_message_over_the_type4_limit_is_refused() {
        // 0x80FE (33,022) is the NDEF file limit of a Type 4 Tag 2.0.
        NdefUrlEncoder.buildNdefFile("http://" + "a".repeat(34_000))
    }
}
