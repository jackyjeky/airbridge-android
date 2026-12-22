package com.airbridge.local.nfc

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InMemoryNfcDiagnosticsTest {

    @Test
    fun the_ring_buffer_keeps_only_the_last_events() {
        InMemoryNfcDiagnostics.clear()
        for (i in 1..25) {
            InMemoryNfcDiagnostics.record("EV$i", "detail $i")
        }
        val events = InMemoryNfcDiagnostics.snapshot()
        assertEquals(20, events.size)
        assertEquals("EV25", events.last().kind)
        assertEquals("EV6", events.first().kind)
        InMemoryNfcDiagnostics.clear()
        assertTrue(InMemoryNfcDiagnostics.snapshot().isEmpty())
    }

    @Test
    fun the_report_masks_the_session_token_and_the_pin() {
        val text = InMemoryNfcDiagnostics.sanitize(
            "buka http://192.168.43.1:8080/s/abcDEF123?pin=1234 lalu selesai"
        )
        assertTrue(text, text.contains("/s/****"))
        assertFalse(text, text.contains("abcDEF123"))
        assertFalse(text, text.contains("1234"))
        assertTrue(text, text.contains("pin=****"))
        // The address itself is not a secret.
        assertTrue(text, text.contains("192.168.43.1:8080"))
    }

    @Test
    fun the_preferred_service_result_is_remembered() {
        InMemoryNfcDiagnostics.clear()
        assertEquals(null, InMemoryNfcDiagnostics.lastPreferredServiceResult())
        InMemoryNfcDiagnostics.recordPreferredService(true)
        assertEquals(true, InMemoryNfcDiagnostics.lastPreferredServiceResult())
        assertTrue(InMemoryNfcDiagnostics.isHeld())
        InMemoryNfcDiagnostics.recordReleased("URL sesi dikosongkan")
        assertFalse(InMemoryNfcDiagnostics.isHeld())
        val last = InMemoryNfcDiagnostics.snapshot().last()
        assertEquals("unsetPreferredService", last.kind)
        assertEquals("URL sesi dikosongkan", last.detail)
        InMemoryNfcDiagnostics.clear()
    }

    @Test
    fun a_hotspot_signal_keeps_only_the_last_octet() {        InMemoryNfcDiagnostics.clear()
        InMemoryNfcDiagnostics.record("Hotspot", "mDNS dari ...57")
        val report = InMemoryNfcDiagnostics.report()
        assertTrue(report.contains("...57"))
        assertFalse(report.contains("192.168.232.57"))
        InMemoryNfcDiagnostics.clear()
    }

    @Test
    fun the_service_lifecycle_is_separate_from_the_preference() {
        InMemoryNfcDiagnostics.clear()
        assertFalse(InMemoryNfcDiagnostics.isServiceAlive())
        InMemoryNfcDiagnostics.recordServiceAlive(true, "onCreate")
        assertTrue(InMemoryNfcDiagnostics.isServiceAlive())
        InMemoryNfcDiagnostics.recordPreferredService(true)
        assertTrue(InMemoryNfcDiagnostics.isHeld())
        // The service instance can go while the HCE preference stays set.
        InMemoryNfcDiagnostics.recordServiceAlive(false, "onDestroy")
        assertFalse(InMemoryNfcDiagnostics.isServiceAlive())
        assertTrue(InMemoryNfcDiagnostics.isHeld())
        InMemoryNfcDiagnostics.clear()
    }

    @Test
    fun identical_events_within_a_second_are_merged() {
        InMemoryNfcDiagnostics.clear()
        InMemoryNfcDiagnostics.recordPreferredService(true)
        InMemoryNfcDiagnostics.recordPreferredService(true)
        assertEquals(1, InMemoryNfcDiagnostics.snapshot().size)
        // A different event is never merged away.
        InMemoryNfcDiagnostics.recordReleased("URL sesi dikosongkan")
        assertEquals(2, InMemoryNfcDiagnostics.snapshot().size)
        InMemoryNfcDiagnostics.clear()
    }
}
