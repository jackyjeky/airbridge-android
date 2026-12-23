package com.airbridge.local.model

import java.lang.reflect.InvocationTargetException

/** What the experimental 5 GHz probe decided to do next. */
enum class ProbeDecision { USE_STANDARD, GIVE_UP }

/** Pure helpers for the experimental LOHS 5 GHz probe, testable on the JVM. */
object HotspotProbe {

    /** The real cause of a reflective call, as one short Diagnostics line. */
    fun describe(error: Throwable): String {
        val cause = if (error is InvocationTargetException) error.cause ?: error else error
        val message = cause.message?.replace('\n', ' ')?.take(160) ?: "-"
        return "${cause.javaClass.simpleName}: $message"
    }

    /** After a failed probe: the standard hotspot once, never a second time. */
    fun afterFailure(fallbackUsed: Boolean): ProbeDecision =
        if (fallbackUsed) ProbeDecision.GIVE_UP else ProbeDecision.USE_STANDARD
}
