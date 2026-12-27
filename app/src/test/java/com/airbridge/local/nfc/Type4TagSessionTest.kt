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
        // Past the end of the file: a bad offset, not a missing file.
        selectAid()
        selectFile(0xE1, 0x04)
        assertArrayEquals(Type4TagSession.SW_WRONG_P1P2, read(9_999, 10))
    }

    @Test
    fun select_aid_accepts_p2_0c_and_a_trailing_le() {
        val aid = intArrayOf(0xD2, 0x76, 0x00, 0x00, 0x85, 0x01, 0x01)
        // With Le = 00 and P2 = 0C, as iOS sends it.
        assertArrayEquals(
            Type4TagSession.SW_OK,
            session.process(apdu(0x00, 0xA4, 0x04, 0x0C, 0x07, *aid, 0x00), url)
        )
        // Without Le and with P2 = 00.
        assertArrayEquals(
            Type4TagSession.SW_OK,
            session.process(apdu(0x00, 0xA4, 0x04, 0x00, 0x07, *aid), url)
        )
    }

    @Test
    fun select_file_accepts_p2_00_and_0c_with_a_trailing_le() {
        selectAid()
        assertArrayEquals(
            Type4TagSession.SW_OK,
            session.process(apdu(0x00, 0xA4, 0x00, 0x00, 0x02, 0xE1, 0x03, 0x00), url)
        )
        assertArrayEquals(
            Type4TagSession.SW_OK,
            session.process(apdu(0x00, 0xA4, 0x00, 0x0C, 0x02, 0xE1, 0x04, 0x00), url)
        )
        assertEquals(Type4TagSession.Selected.NDEF, session.selected)
    }

    @Test
    fun read_binary_with_le_zero_is_256_clamped_to_the_rest() {
        selectAid()
        selectFile(0xE1, 0x04)
        val file = NdefUrlEncoder.buildNdefFile(url)
        val offset = file.size - 5
        val answer = read(offset, 0)
        // Only the 5 bytes left, not 256 and not 0.
        assertEquals(5 + 2, answer.size)
        assertArrayEquals(file.copyOfRange(offset, file.size), answer.copyOfRange(0, 5))
        assertArrayEquals(
            Type4TagSession.SW_OK,
            answer.copyOfRange(answer.size - 2, answer.size)
        )
        // A short file (the 15-byte CC) is cut to its own length.
        selectFile(0xE1, 0x03)
        assertEquals(15 + 2, read(0, 0).size)
    }

    @Test
    fun an_unknown_aid_keeps_the_current_selection() {
        selectAid()
        selectFile(0xE1, 0x04)
        val unknown = apdu(0x00, 0xA4, 0x04, 0x00, 0x07, 0xD2, 0x76, 0x00, 0x00, 0x85, 0x01, 0x02, 0x00)
        assertArrayEquals(Type4TagSession.SW_NOT_FOUND, session.process(unknown, url))
        assertEquals(Type4TagSession.Selected.NDEF, session.selected)
        // The selected NDEF file still answers after the failed SELECT.
        val answer = read(0, 2)
        assertEquals(2 + 2, answer.size)
    }

    @Test
    fun select_accepts_both_p2_values() {
        selectAid()
        assertArrayEquals(Type4TagSession.SW_OK, selectFile(0xE1, 0x03, p2 = 0x00))
        assertArrayEquals(Type4TagSession.SW_OK, selectFile(0xE1, 0x03, p2 = 0x0C))
        assertArrayEquals(Type4TagSession.SW_NOT_FOUND, selectFile(0xE1, 0x05))
    }

    @Test
    fun both_aid_versions_are_accepted_and_set_the_mapping_version() {
        val cases = listOf(
            apdu(0x00, 0xA4, 0x04, 0x00, 0x07, 0xD2, 0x76, 0x00, 0x00, 0x85, 0x01, 0x01, 0x00) to 0x20,
            apdu(0x00, 0xA4, 0x04, 0x00, 0x07, 0xD2, 0x76, 0x00, 0x00, 0x85, 0x01, 0x00) to 0x10
        )
        for ((selectAidApdu, mapping) in cases) {
            session.reset()
            assertArrayEquals(Type4TagSession.SW_OK, session.process(selectAidApdu, url))
            assertArrayEquals(Type4TagSession.SW_OK, selectFile(0xE1, 0x03))
            val cc = read(0, 0)
            assertEquals(mapping, cc[2].toInt() and 0xFF)
        }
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

    @Test
    fun tap_started_fires_once_per_reset_on_valid_select_aid() {
        var started = 0
        var completed = 0
        val session = Type4TagSession(
            onNdefReadComplete = { completed++ },
            onNdefTapStarted = { started++ }
        )
        val unknownAid = apdu(0x00, 0xA4, 0x04, 0x00, 0x07, 0xD2, 0x76, 0x00, 0x00, 0x85, 0x01, 0x02, 0x00)
        assertArrayEquals(Type4TagSession.SW_NOT_FOUND, session.process(unknownAid, url))
        assertEquals(0, started)

        val selectV2 = apdu(0x00, 0xA4, 0x04, 0x00, 0x07, 0xD2, 0x76, 0x00, 0x00, 0x85, 0x01, 0x01, 0x00)
        assertArrayEquals(Type4TagSession.SW_OK, session.process(selectV2, url))
        assertEquals(1, started)
        // Re-selecting AID in the same tap does not double-fire.
        val selectV1 = apdu(0x00, 0xA4, 0x04, 0x00, 0x07, 0xD2, 0x76, 0x00, 0x00, 0x85, 0x01, 0x00)
        assertArrayEquals(Type4TagSession.SW_OK, session.process(selectV1, url))
        assertEquals(1, started)
        assertEquals(0, completed)

        session.process(apdu(0x00, 0xA4, 0x00, 0x0C, 0x02, 0xE1, 0x04), url)
        session.process(apdu(0x00, 0xB0, 0x00, 0x00, 0x00), url)
        assertEquals(1, completed)

        // Reset enables a fresh tap cycle.
        session.reset()
        assertArrayEquals(Type4TagSession.SW_OK, session.process(selectV1, url))
        assertEquals(2, started)
        session.process(apdu(0x00, 0xA4, 0x00, 0x0C, 0x02, 0xE1, 0x04), url)
        session.process(apdu(0x00, 0xB0, 0x00, 0x00, 0x00), url)
        assertEquals(2, completed)
    }

    @Test
    fun nfc_confirmation_resets_across_session_lifecycle() {
        ActiveNfcSession.clear()
        assertEquals(false, ActiveNfcSession.nfcConfirmed.value)

        ActiveNfcSession.markConfirmed()
        assertEquals(true, ActiveNfcSession.nfcConfirmed.value)
        ActiveNfcSession.resetConfirmation()
        assertEquals(false, ActiveNfcSession.nfcConfirmed.value)

        ActiveNfcSession.markConfirmed()
        ActiveNfcSession.setUrl(url)
        assertEquals(false, ActiveNfcSession.nfcConfirmed.value)

        ActiveNfcSession.markConfirmed()
        ActiveNfcSession.clear()
        assertEquals(false, ActiveNfcSession.nfcConfirmed.value)

        ActiveNfcSession.markConfirmed()
        ActiveNfcSession.triggerTestAnimation()
        assertEquals(false, ActiveNfcSession.nfcConfirmed.value)
    }
}
