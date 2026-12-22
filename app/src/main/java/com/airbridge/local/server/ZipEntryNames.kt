package com.airbridge.local.server

/**
 * Entry names inside the ZIP: a name can never escape the extraction folder
 * and two files with the same name get distinct entries.
 */
object ZipEntryNames {

    private val UNSAFE = Regex("[\\\\/:*?\"<>|]")

    /**
     * A safe, unique entry name. Separators become `_` (so `../x` cannot climb
     * out), leading dots are dropped, and a duplicate becomes `name (2).ext`.
     */
    fun unique(name: String, used: MutableSet<String>): String {
        val clean = name
            .replace(UNSAFE, "_")
            .trim()
            .trimStart('.')
            .ifBlank { "file" }
        if (used.add(clean)) return clean
        val base = clean.substringBeforeLast('.', clean)
        val ext = clean.substringAfterLast('.', "")
        var i = 2
        while (true) {
            val candidate = if (ext.isNotEmpty() && base != clean) "$base ($i).$ext" else "$base ($i)"
            if (used.add(candidate)) return candidate
            i++
        }
    }
}
