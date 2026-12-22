package com.airbridge.local.server

/**
 * The language of the web page, from the browser's Accept-Language header.
 * `id` / `in` means Indonesian, anything else (or nothing) means English.
 */
object WebLanguage {

    const val EN = "en"
    const val ID = "id"

    /** Parses the header with its q-values, highest priority first. */
    fun fromAcceptLanguage(header: String?): String {
        if (header.isNullOrBlank()) return EN
        val entries = header.split(',')
            .mapNotNull { part ->
                val bits = part.trim().split(';')
                val tag = bits.firstOrNull()?.trim()?.lowercase().orEmpty()
                if (tag.isEmpty()) return@mapNotNull null
                val q = bits.drop(1)
                    .firstOrNull { it.trim().startsWith("q=") }
                    ?.trim()
                    ?.removePrefix("q=")
                    ?.toDoubleOrNull() ?: 1.0
                tag to q
            }
            .sortedByDescending { it.second }
        for ((tag, _) in entries) {
            if (tag.startsWith("id") || tag.startsWith("in")) return ID
            if (tag.startsWith("en")) return EN
        }
        return EN
    }

    /** The text of one message in the chosen language. */
    fun text(lang: String, en: String, id: String): String = if (lang == ID) id else en
}
