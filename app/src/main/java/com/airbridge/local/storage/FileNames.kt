package com.airbridge.local.storage

/** One place for turning a client-supplied name into a safe file name. */
object FileNames {

    /** Control characters (CR, LF, NUL, ...), path separators and the DEL byte go. */
    private val UNSAFE = Regex("[\\x00-\\x1F\\x7F/\\\\]")

    /**
     * A name that is safe both in a header and on disk: no control characters,
     * no path separators, never empty or only dots, and bounded in length with
     * the extension kept. Spaces and emoji stay.
     */
    fun sanitize(raw: String, maxLength: Int = 120): String {
        var name = UNSAFE.replace(raw, "").trim()
        if (name.isEmpty() || name.all { it == '.' }) {
            name = "file"
        }
        if (name.length > maxLength) {
            val ext = name.substringAfterLast('.', "")
            val base = name.substringBeforeLast('.')
            name = if (ext.isNotEmpty() && ext.length < 16) {
                val keep = (maxLength - ext.length - 1).coerceAtLeast(1)
                "${base.take(keep)}.$ext"
            } else {
                name.take(maxLength)
            }
        }
        return name
    }
}
