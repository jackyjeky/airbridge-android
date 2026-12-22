package com.airbridge.local.security

import java.util.concurrent.atomic.AtomicInteger

/** Wrong PIN tries for one session; locked at [maxAttempts] until a new session. */
class PinLimiter(private val maxAttempts: Int = MAX_ATTEMPTS) {

    private val failures = AtomicInteger(0)

    /** Records one wrong try; true when that try locked the session. */
    fun onFailure(): Boolean = failures.incrementAndGet() >= maxAttempts

    fun locked(): Boolean = failures.get() >= maxAttempts

    fun attempts(): Int = failures.get()

    fun reset() {
        failures.set(0)
    }

    companion object {
        const val MAX_ATTEMPTS = 5
    }
}
