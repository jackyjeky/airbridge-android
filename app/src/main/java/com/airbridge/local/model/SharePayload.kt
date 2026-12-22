package com.airbridge.local.model

/** What a share intent carries, decided without Android. */
enum class SharePayloadMode { FILES, EMPTY }

object SharePayload {

    fun modeFor(fileCount: Int): SharePayloadMode =
        if (fileCount > 0) SharePayloadMode.FILES else SharePayloadMode.EMPTY

    /** The same entries once, in their first order. */
    fun <T> dedupe(items: List<T>): List<T> = items.distinct()
}
