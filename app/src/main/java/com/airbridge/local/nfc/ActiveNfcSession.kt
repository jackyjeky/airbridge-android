package com.airbridge.local.nfc

import android.os.SystemClock
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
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

    private val _nfcConfirmed = MutableStateFlow(false)
    val nfcConfirmed: StateFlow<Boolean> = _nfcConfirmed.asStateFlow()

    private val lastTapStartedElapsedMs = AtomicLong(0L)
    private val lastTapElapsedMs = AtomicLong(0L)

    private fun nowMs(): Long = runCatching {
        SystemClock.elapsedRealtime()
    }.getOrElse {
        System.nanoTime() / 1_000_000L
    }

    fun setUrl(value: String?) {
        url.set(value?.takeIf { it.isNotBlank() })
        _nfcConfirmed.value = false
    }

    fun current(): String? = url.get()

    fun clear() {
        url.set(null)
        _nfcConfirmed.value = false
    }

    fun markConfirmed() {
        _nfcConfirmed.value = true
    }

    fun resetConfirmation() {
        _nfcConfirmed.value = false
    }

    /** Emits once per tap when a reader selects our NDEF AID while a session URL is active. */
    fun notifyTapStarted() {
        if (url.get() == null) return
        val now = nowMs()
        val prev = lastTapStartedElapsedMs.get()
        if (now - prev < DEBOUNCE_MS) return
        if (!lastTapStartedElapsedMs.compareAndSet(prev, now)) return
        _nfcConfirmed.value = false
        _feedbackEvents.tryEmit(NfcFeedbackEvent.TapStarted(atMs = now, isTest = false))
    }

    /** Emits at most once per tap when the full NDEF file is served, while a session URL is offered. */
    fun notifyTagRead() {
        if (url.get() == null) return
        val now = nowMs()
        val prev = lastTapElapsedMs.get()
        if (now - prev < DEBOUNCE_MS) return
        if (!lastTapElapsedMs.compareAndSet(prev, now)) return
        _nfcConfirmed.value = true
        _tapEvents.tryEmit(now)
        _feedbackEvents.tryEmit(NfcFeedbackEvent.PayloadServed(atMs = now, isTest = false))
    }

    /** Triggers the NameDrop-style eruption animation without needing an active NFC URL. */
    fun triggerTestAnimation() {
        val now = nowMs()
        _nfcConfirmed.value = false
        _feedbackEvents.tryEmit(NfcFeedbackEvent.TapStarted(atMs = now, isTest = true))
    }
}
