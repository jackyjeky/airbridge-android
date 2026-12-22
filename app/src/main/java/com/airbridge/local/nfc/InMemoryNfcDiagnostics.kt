package com.airbridge.local.nfc

import java.text.SimpleDateFormat
import java.util.ArrayDeque
import java.util.Date
import java.util.Locale

/**
 * The last NFC events, kept in memory only: a ring buffer of 20 entries that
 * survives no process death and is never written to disk or to release
 * logcat. The hidden self-test panel reads it; the token inside a URL is
 * masked in the copied report.
 */
object InMemoryNfcDiagnostics {

    data class Event(val atMs: Long, val kind: String, val detail: String)

    private const val CAPACITY = 20

    /** The same event twice in a row (a double resume) is one entry. */
    private const val DEDUPE_MS = 1000L

    private val events = ArrayDeque<Event>()

    @Volatile
    private var lastPreferredService: Boolean? = null

    @Volatile
    private var lastHeld: Boolean = false

    /** Whether an AirBridgeNfcService instance exists right now (not the HCE preference). */
    @Volatile
    private var serviceAlive: Boolean = false

    @Synchronized
    fun record(kind: String, detail: String) {
        val now = System.currentTimeMillis()
        val last = events.lastOrNull()
        if (last != null && last.kind == kind && last.detail == detail &&
            now - last.atMs < DEDUPE_MS
        ) {
            return
        }
        events.addLast(Event(now, kind, detail))
        while (events.size > CAPACITY) events.removeFirst()
    }

    fun recordPreferredService(result: Boolean) {
        lastPreferredService = result
        lastHeld = result
        record("setPreferredService", "hasil=$result • nfcHeld=$result")
    }

    fun recordReleased(reason: String) {
        lastHeld = false
        record("unsetPreferredService", reason)
    }

    /** The service instance came or went. The preference is a separate flag. */
    fun recordServiceAlive(alive: Boolean, detail: String) {
        serviceAlive = alive
        record("NFC service", detail)
    }

    fun isServiceAlive(): Boolean = serviceAlive

    fun recordApdu(apdu: ByteArray, response: ByteArray) {
        val cla = apdu.getOrNull(0)?.toInt()?.and(0xFF) ?: 0
        val ins = apdu.getOrNull(1)?.toInt()?.and(0xFF) ?: 0
        val p1 = apdu.getOrNull(2)?.toInt()?.and(0xFF) ?: 0
        val p2 = apdu.getOrNull(3)?.toInt()?.and(0xFF) ?: 0
        val sw = response.takeLast(2).joinToString("") { "%02X".format(it.toInt() and 0xFF) }
        record(
            "APDU",
            "CLA=%02X INS=%02X P1=%02X P2=%02X • len=%d • SW=%s"
                .format(cla, ins, p1, p2, apdu.size, sw)
        )
    }

    fun lastPreferredServiceResult(): Boolean? = lastPreferredService

    fun isHeld(): Boolean = lastHeld

    @Synchronized
    fun snapshot(): List<Event> = events.toList()

    @Synchronized
    fun clear() {
        events.clear()
        lastPreferredService = null
        lastHeld = false
        serviceAlive = false
    }

    /** A short text report; session tokens and PINs are masked. */
    fun report(): String {
        val time = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)
        val lines = ArrayList<String>()
        lines += "AirBridge NFC diagnostics"
        lines += "setPreferredService terakhir: ${lastPreferredService?.toString() ?: "-"}"
        lines += "nfcHeld: $lastHeld • serviceAlive: $serviceAlive"
        lines += snapshot().map { event ->
            "${time.format(Date(event.atMs))}  ${event.kind}: ${sanitize(event.detail)}"
        }
        return lines.joinToString("\n")
    }

    /** Masks the session token in a URL path and drops a PIN query value. */
    fun sanitize(text: String): String = text
        .replace(Regex("/s/[A-Za-z0-9_-]+"), "/s/****")
        .replace(Regex("([?&]pin=)[^&\\s]+"), "$1****")
}
