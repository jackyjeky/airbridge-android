package com.airbridge.local.model

/** What a share intent carries, decided without Android. */
enum class SharePayloadMode { FILES, TEXT, EMPTY }

object SharePayload {

    /** Files win over a caption: a gallery share with text still sends the files. */
    fun modeFor(fileCount: Int, hasText: Boolean): SharePayloadMode = when {
        fileCount > 0 -> SharePayloadMode.FILES
        hasText -> SharePayloadMode.TEXT
        else -> SharePayloadMode.EMPTY
    }

    /** The same entries once, in their first order. */
    fun <T> dedupe(items: List<T>): List<T> = items.distinct()
}
