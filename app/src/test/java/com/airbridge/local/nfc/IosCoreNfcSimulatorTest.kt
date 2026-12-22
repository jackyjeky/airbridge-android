package com.airbridge.local.nfc

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The strict iPhone-like read sequence, run as one unit test. */
class IosCoreNfcSimulatorTest {

    @Test
    fun the_whole_iphone_sequence_passes_for_a_short_url() {
        val url = "http://192.168.43.1:8080/s/abc123"
        val result = IosCoreNfcSimulator.run(url)
        val failed = result.steps.filterNot { it.passed }
        assertTrue("langkah gagal: $failed", result.passed)
        assertEquals(url, result.decodedUrl)
        assertEquals(NdefUrlEncoder.buildNdefFile(url).size - 2, result.nlen)
        assertNotNull(result.decodedUrl)
    }

    @Test
    fun a_url_longer_than_255_bytes_uses_the_long_record_and_still_decodes() {
        val url = "http://10.0.0.2:8080/s/" + "a".repeat(280)
        val result = IosCoreNfcSimulator.run(url)
        val failed = result.steps.filterNot { it.passed }
        assertTrue("langkah gagal: $failed", result.passed)
        assertEquals(url, result.decodedUrl)
        // The SR step inside the run proves the bit matches the payload length.
        val srStep = result.steps.first { it.label == "SR bit matches the payload length" }
        assertTrue(srStep.detail, srStep.detail.contains("SR=false"))
    }

    @Test
    fun the_v1_fallback_reads_the_same_url() {
        // The OEM hook swallows 0101, so the reader falls back to 0100.
        val url = "http://192.168.232.1:8080/s/fallback01"
        val result = IosCoreNfcSimulator.run(url, IosCoreNfcSimulator.T4tVersion.V1)
        val failed = result.steps.filterNot { it.passed }
        assertTrue("langkah gagal: $failed", result.passed)
        assertEquals(url, result.decodedUrl)
        val mapping = result.steps.first { it.label.startsWith("CC mapping") }
        assertTrue(mapping.detail, mapping.detail.contains("byte=10"))
    }

    @Test
    fun the_uri_prefix_is_never_doubled_when_decoded() {
        val url = "http://192.168.1.10:8080/s/SELFTEST01"
        val message = NdefUrlEncoder.buildUriNdefMessage(url)
        // The prefix byte stands for http:// and the text does not repeat it.
        assertEquals(0x03, message[4].toInt() and 0xFF)
        val decoded = IosCoreNfcSimulator.decodeUri(message)
        assertEquals(url, decoded)
        assertTrue(decoded!!.startsWith("http://192.168."))
        assertTrue(!decoded.startsWith("http://http://"))
    }
}
