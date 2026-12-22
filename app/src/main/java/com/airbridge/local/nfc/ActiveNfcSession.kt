package com.airbridge.local.nfc

import android.os.SystemClock
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import java.util.concurrent.atomic.AtomicReference

/**
 * The session URL offered over NFC, plus a stream of "a reader finished
 * reading it" events for the NameDrop-style animation. Cleared when the
 * session leaves waiting.
 */
object ActiveNfcSession {
    private val url = AtomicReference<String?>(null)

    // A tag may be read several times in one tap: one animation is enough.
    private const val DEBOUNCE_MS = 1500L
    private val _tapEvents = MutableSharedFlow<Long>(extraBufferCapacity = 4)
    val tapEvents: SharedFlow<Long> = _tapEvents.asSharedFlow()
    private var lastTapElapsedMs = 0L

    fun setUrl(value: String?) {
        url.set(value?.takeIf { it.isNotBlank() })
    }

    fun current(): String? = url.get()

    fun clear() {
        url.set(null)
    }

    /** Emits at most once per tap, and only while a session URL is offered. */
    fun notifyTagRead() {
        if (url.get() == null) return
        val now = SystemClock.elapsedRealtime()
        if (now - lastTapElapsedMs < DEBOUNCE_MS) return
        lastTapElapsedMs = now
        _tapEvents.tryEmit(now)
    }
}
