package com.airbridge.local.server

import java.net.URLDecoder

/**
 * The metadata of one raw upload: the new headers first, the old query
 * parameters second, so older browser tabs keep working.
 */
object UploadRequest {

    const val NAME_HEADER = "X-File-Name"
    const val SIZE_HEADER = "X-File-Size"

    fun fileName(header: String?, query: String?, now: Long): String {
        val fromHeader = header?.let { decode(it) }?.takeIf { it.isNotBlank() }
        val fromQuery = query?.takeIf { it.isNotBlank() }
        return fromHeader ?: fromQuery ?: "airbridge_$now"
    }

    fun mimeType(contentType: String?, query: String?): String =
        query?.takeIf { it.isNotBlank() }
            ?: contentType?.substringBefore(';')?.trim()
                ?.takeIf { it.isNotBlank() && it != "*/*" }
            ?: "application/octet-stream"

    /** The size the client promised, or -1 when the header is missing or invalid. */
    fun declaredSize(header: String?): Long =
        header?.trim()?.toLongOrNull()?.takeIf { it >= 0L } ?: -1L

    private fun decode(raw: String): String = try {
        URLDecoder.decode(raw, "UTF-8")
    } catch (_: Exception) {
        raw
    }
}
