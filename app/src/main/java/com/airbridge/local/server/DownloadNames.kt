package com.airbridge.local.server

import com.airbridge.local.storage.FileNames

/** Safe response headers for original file names (spaces, emoji, non-ASCII). */
object DownloadNames {

    /**
     * `attachment; filename="<ascii>"; filename*=UTF-8''<encoded>` (RFC 6266
     * with RFC 5987). The plain `filename` is an ASCII fallback for old
     * clients; the `filename*` carries the real name as UTF-8. The name is
     * first cleaned of control characters and path separators.
     */
    fun contentDisposition(fileName: String): String {
        val cleaned = FileNames.sanitize(fileName)
        val fallback = cleaned
            .map { c -> if (c.code in 0x20..0x7E && c != '"' && c != '\\') c else '_' }
            .joinToString("")
            .ifBlank { "file" }
        val encoded = StringBuilder()
        for (byte in cleaned.toByteArray(Charsets.UTF_8)) {
            val value = byte.toInt() and 0xFF
            val c = value.toChar()
            // RFC 5987 attr-char; a space is %20, never +.
            val attrChar = c in 'a'..'z' || c in 'A'..'Z' || c in '0'..'9' ||
                c in "!#$&+-.^_`|~"
            if (attrChar) encoded.append(c) else encoded.append('%').append("%02X".format(value))
        }
        return "attachment; filename=\"$fallback\"; filename*=UTF-8''$encoded"
    }
}
