package com.airbridge.local.nfc

import android.os.SystemClock
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference

/**
 * The session URL offered over NFC, plus non-blocking streams of reader
 * progress events for the NameDrop-style 3-phase animation. Cleared when the
 * session leaves waiting.
 */
object ActiveNfcSession {
    /** Lightweight lifecycle signal emitted from HCE without blocking APDUs. */
    sealed interface NfcFeedbackEvent {
        val atMs: Long
        val isTest: Boolean

        data class TapStarted(
            override val atMs: Long,
            override val isTest: Boolean = false
        ) : NfcFeedbackEvent

        data class PayloadServed(
            override val atMs: Long,
            override val isTest: Boolean = false
        ) : NfcFeedbackEvent
    }

    private val url = AtomicReference<String?>(null)

    // A tag may be read several times in one tap: one animation is enough.
    private const val DEBOUNCE_MS = 1500L
    private val _tapEvents = MutableSharedFlow<Long>(extraBufferCapacity = 4)
    val tapEvents: SharedFlow<Long> = _tapEvents.asSharedFlow()

    private val _feedbackEvents = MutableSharedFlow<NfcFeedbackEvent>(extraBufferCapacity = 8)
    val feedbackEvents: SharedFlow<NfcFeedbackEvent> = _feedbackEvents.asSharedFlow()

    private val lastTapStartedElapsedMs = AtomicLong(0L)
    private val lastTapElapsedMs = AtomicLong(0L)

    fun setUrl(value: String?) {
        url.set(value?.takeIf { it.isNotBlank() })
    }

    fun current(): String? = url.get()

    fun clear() {
        url.set(null)
    }

    /** Emits once per tap when a reader selects our NDEF AID while a session URL is active. */
    fun notifyTapStarted() {
        if (url.get() == null) return
        val now = SystemClock.elapsedRealtime()
        val prev = lastTapStartedElapsedMs.get()
        if (now - prev < DEBOUNCE_MS) return
        if (!lastTapStartedElapsedMs.compareAndSet(prev, now)) return
        _feedbackEvents.tryEmit(NfcFeedbackEvent.TapStarted(atMs = now, isTest = false))
    }

    /** Emits at most once per tap when the full NDEF file is served, while a session URL is offered. */
    fun notifyTagRead() {
        if (url.get() == null) return
        val now = SystemClock.elapsedRealtime()
        val prev = lastTapElapsedMs.get()
        if (now - prev < DEBOUNCE_MS) return
        if (!lastTapElapsedMs.compareAndSet(prev, now)) return
        _tapEvents.tryEmit(now)
        _feedbackEvents.tryEmit(NfcFeedbackEvent.PayloadServed(atMs = now, isTest = false))
    }

    /** Triggers the NameDrop-style eruption animation without needing an active NFC URL. */
    fun triggerTestAnimation() {
        val now = SystemClock.elapsedRealtime()
        _feedbackEvents.tryEmit(NfcFeedbackEvent.TapStarted(atMs = now, isTest = true))
    }
}
