package com.airbridge.local.model

import java.lang.reflect.InvocationTargetException

/** What the experimental band probe decided to do next. */
enum class ProbeDecision { USE_STANDARD, GIVE_UP }

/** The probe order: dual band first, then 5 GHz, then the standard hotspot. */
enum class ProbeStage { DUAL, FIVE, STANDARD }

/** Pure helpers for the experimental LOHS band probes, testable on the JVM. */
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

    /** The next stage after a failure, or null at the end: no loop is possible. */
    fun nextStage(stage: ProbeStage): ProbeStage? = when (stage) {
        ProbeStage.DUAL -> ProbeStage.FIVE
        ProbeStage.FIVE -> ProbeStage.STANDARD
        ProbeStage.STANDARD -> null
    }

    /** "2.4 GHz + 5 GHz" when both are on, else the single band that is. */
    fun bandListLabel(bands: IntArray?, band24: Int?, band5: Int?): String {
        val values = bands?.toList() ?: emptyList()
        val has24 = band24 != null && values.contains(band24)
        val has5 = band5 != null && values.contains(band5)
        return when {
            has24 && has5 -> "2.4 GHz + 5 GHz"
            has5 -> "5 GHz"
            has24 -> "2.4 GHz"
            values.isEmpty() -> "none"
            else -> "unknown(${values.joinToString(",")})"
        }
    }

    /** "2.4 GHz:6 · 5 GHz:36" from the (band, channel) pairs the OS reports. */
    fun channelListLabel(channels: List<Pair<Int, Int>>, band24: Int?, band5: Int?): String {
        if (channels.isEmpty()) return "none"
        return channels.joinToString(" · ") { (band, channel) ->
            val name = when (band) {
                band24 -> "2.4 GHz"
                band5 -> "5 GHz"
                else -> "band $band"
            }
            "$name:$channel"
        }
    }
}
