package com.airbridge.local.nfc

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.ByteArrayOutputStream

class Type4TagSessionTest {

    private val session = Type4TagSession()
    private val url = "http://192.168.43.1:8080/s/abc123"

    private fun apdu(vararg bytes: Int): ByteArray =
        ByteArray(bytes.size) { bytes[it].toByte() }

    private fun selectAid(): ByteArray = session.process(
        apdu(0x00, 0xA4, 0x04, 0x00, 0x07, 0xD2, 0x76, 0x00, 0x00, 0x85, 0x01, 0x01, 0x00),
        url
    )

    private fun selectFile(hi: Int, lo: Int, p2: Int = 0x0C): ByteArray =
        session.process(apdu(0x00, 0xA4, 0x00, p2, 0x02, hi, lo), url)

    private fun read(offset: Int, le: Int): ByteArray =
        session.process(apdu(0x00, 0xB0, (offset shr 8) and 0xFF, offset and 0xFF, le), url)

    @Test
    fun the_full_reader_sequence_gives_the_url_back() {
        assertArrayEquals(Type4TagSession.SW_OK, selectAid())

        assertArrayEquals(Type4TagSession.SW_OK, selectFile(0xE1, 0x03))
        val cc = read(0, 0) // Le 0 = 256, cut to the 15 bytes of the file
        assertEquals(15 + 2, cc.size)
        assertArrayEquals(
            NdefUrlEncoder.buildCapabilityContainer() + Type4TagSession.SW_OK,
            cc
        )

        assertArrayEquals(Type4TagSession.SW_OK, selectFile(0xE1, 0x04))
        val file = NdefUrlEncoder.buildNdefFile(url)
        val collected = ByteArrayOutputStream()
        var offset = 0
        while (offset < file.size) {
            val part = read(offset, 10)
            val data = part.copyOfRange(0, part.size - 2)
            collected.write(data)
            offset += data.size
        }
        val all = collected.toByteArray()
        val nlen = ((all[0].toInt() and 0xFF) shl 8) or (all[1].toInt() and 0xFF)
        val message = all.copyOfRange(2, 2 + nlen)
        assertEquals(0x03, message[4].toInt())
        assertEquals(url.removePrefix("http://"), String(message.copyOfRange(5, message.size)))
    }

    @Test
    fun no_session_url_is_refused() {
        selectAid()
        selectFile(0xE1, 0x04)
        val answer = session.process(apdu(0x00, 0xB0, 0x00, 0x00, 0x10), null)
        assertArrayEquals(Type4TagSession.SW_NOT_FOUND, answer)
        // An empty string is no URL either.
        assertArrayEquals(
            Type4TagSession.SW_NOT_FOUND,
            session.process(apdu(0x00, 0xB0, 0x00, 0x00, 0x10), "")
        )
    }

    @Test
    fun unknown_commands_and_unselected_files_are_refused() {
        assertArrayEquals(
            Type4TagSession.SW_UNKNOWN,
            session.process(apdu(0x00, 0xCA, 0x00, 0x00, 0x00), url)
        )
        assertArrayEquals(Type4TagSession.SW_NOT_FOUND, read(0, 10))
        // Past the end of the file.
        selectAid()
        selectFile(0xE1, 0x04)
        assertArrayEquals(Type4TagSession.SW_NOT_FOUND, read(9_999, 10))
    }

    @Test
    fun select_accepts_both_p2_values() {
        selectAid()
        assertArrayEquals(Type4TagSession.SW_OK, selectFile(0xE1, 0x03, p2 = 0x00))
        assertArrayEquals(Type4TagSession.SW_OK, selectFile(0xE1, 0x03, p2 = 0x0C))
        assertArrayEquals(Type4TagSession.SW_NOT_FOUND, selectFile(0xE1, 0x05))
    }

    @Test
    fun the_active_session_holds_the_latest_url() {
        ActiveNfcSession.clear()
        assertEquals(null, ActiveNfcSession.current())
        ActiveNfcSession.setUrl(url)
        assertEquals(url, ActiveNfcSession.current())
        ActiveNfcSession.setUrl("  ")
        assertEquals(null, ActiveNfcSession.current())
        ActiveNfcSession.setUrl(url)
        ActiveNfcSession.clear()
        assertEquals(null, ActiveNfcSession.current())
    }

    @Test
    fun the_reader_is_told_once_when_the_whole_ndef_file_was_read() {
        var calls = 0
        val session = Type4TagSession(onNdefReadComplete = { calls++ })
        // Nothing on SELECT AID or on the capability container.
        session.process(apdu(0x00, 0xA4, 0x04, 0x00, 0x07, 0xD2, 0x76, 0x00, 0x00, 0x85, 0x01, 0x01, 0x00), url)
        session.process(apdu(0x00, 0xA4, 0x00, 0x0C, 0x02, 0xE1, 0x03), url)
        session.process(apdu(0x00, 0xB0, 0x00, 0x00, 0x0F), url)
        assertEquals(0, calls)

        session.process(apdu(0x00, 0xA4, 0x00, 0x0C, 0x02, 0xE1, 0x04), url)
        val file = NdefUrlEncoder.buildNdefFile(url)
        var offset = 0
        while (offset + 10 < file.size) {
            session.process(apdu(0x00, 0xB0, (offset shr 8) and 0xFF, offset and 0xFF, 10), url)
            offset += 10
            assertEquals("half read is not complete", 0, calls)
        }
        session.process(apdu(0x00, 0xB0, (offset shr 8) and 0xFF, offset and 0xFF, 0), url)
        assertEquals(1, calls)
        // Reading again in the same tap does not fire a second time.
        session.process(apdu(0x00, 0xB0, 0x00, 0x00, 0x00), url)
        assertEquals(1, calls)
        // A new tap starts over.
        session.reset()
        session.process(apdu(0x00, 0xA4, 0x00, 0x0C, 0x02, 0xE1, 0x04), url)
        session.process(apdu(0x00, 0xB0, 0x00, 0x00, 0x00), url)
        assertEquals(2, calls)
    }
}
