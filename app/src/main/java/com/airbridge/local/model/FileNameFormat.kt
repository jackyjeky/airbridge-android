package com.airbridge.local.model

/**
 * Truncates long filenames in the middle so the trailing extension stays readable
 * (e.g., `IMG_20261226_123456.jpg` -> `IMG_2026…56.jpg`).
 */
object FileNameFormat {
    fun abbreviateMiddle(name: String, maxChars: Int = 26): String {
        if (name.length <= maxChars || maxChars < 6) return name
        val dot = name.lastIndexOf('.')
        val hasExt = dot > 0 && dot >= name.length - 8 && dot < name.length - 1
        return if (hasExt) {
            val ext = name.substring(dot) // includes '.'
            val tailLen = ext.length + 2 // keep last 2 chars before extension
            val budget = maxChars - 1 - tailLen
            if (budget < 3) {
                val keepStart = ((maxChars - 1) * 2 / 3).coerceAtLeast(1)
                val keepEnd = (maxChars - 1 - keepStart).coerceAtLeast(1)
                "${name.take(keepStart)}…${name.takeLast(keepEnd)}"
            } else {
                val stem = name.substring(0, dot)
                "${stem.take(budget)}…${stem.takeLast(2)}$ext"
            }
        } else {
            val keepStart = ((maxChars - 1) + 1) / 2
            val keepEnd = (maxChars - 1) - keepStart
            "${name.take(keepStart)}…${name.takeLast(keepEnd)}"
        }
    }
}
