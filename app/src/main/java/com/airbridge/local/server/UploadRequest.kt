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

    /** Infers standard image/video MIME types from the extension when browsers omit them. */
    fun inferMimeFromFileName(fileName: String?): String? {
        val name = fileName?.trim().orEmpty()
        val ext = name.substringAfterLast('.', "").lowercase()
        if (ext.isEmpty() || ext == name.lowercase()) return null
        return when (ext) {
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "webp" -> "image/webp"
            "gif" -> "image/gif"
            "bmp" -> "image/bmp"
            "heic" -> "image/heic"
            "heif" -> "image/heif"
            "dng" -> "image/x-adobe-dng"
            "mp4", "m4v" -> "video/mp4"
            "mov" -> "video/quicktime"
            "mkv" -> "video/x-matroska"
            "webm" -> "video/webm"
            "3gp" -> "video/3gpp"
            else -> null
        }
    }

    /** Uses explicit MIME type first, falling back to extension inference for generic streams. */
    fun resolveMimeType(contentType: String?, query: String?, fileName: String?): String {
        val explicit = mimeType(contentType, query)
        if (explicit != "application/octet-stream") return explicit
        return inferMimeFromFileName(fileName) ?: "application/octet-stream"
    }

    /** The size the client promised, or -1 when the header is missing or invalid. */
    fun declaredSize(header: String?): Long =
        header?.trim()?.toLongOrNull()?.takeIf { it >= 0L } ?: -1L

    private fun decode(raw: String): String = try {
        URLDecoder.decode(raw, "UTF-8")
    } catch (_: Exception) {
        raw
    }
}
