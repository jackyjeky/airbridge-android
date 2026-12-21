package com.airbridge.local.network

/**
 * Names the device on the other end of the browser, from a User-Agent and an
 * optional hint the page sends (`?device=`), so the Android UI can say
 * "iPhone terhubung" or "Windows PC terhubung" instead of assuming iPhone.
 */
object DeviceDetector {

    /** Hints that say nothing about the device, treated as absent. */
    private val GENERIC = setOf("perangkat", "device", "unknown", "web", "browser")

    fun parsePeerLabel(userAgent: String?, clientHint: String? = null): String {
        val hint = clientHint?.trim()?.take(32)
        if (!hint.isNullOrEmpty() && hint.lowercase() !in GENERIC) {
            return hint
        }
        val ua = userAgent.orEmpty()
        return when {
            // Order matters: iPadOS says "Macintosh", Android says "Linux".
            ua.contains("iPhone", ignoreCase = true) -> "iPhone"
            ua.contains("iPad", ignoreCase = true) -> "iPad"
            ua.contains("Android", ignoreCase = true) -> "Android"
            ua.contains("CrOS", ignoreCase = true) -> "ChromeOS"
            ua.contains("Windows", ignoreCase = true) -> "Windows PC"
            ua.contains("Macintosh", ignoreCase = true) || ua.contains("Mac OS", ignoreCase = true) -> "Mac"
            ua.contains("Linux", ignoreCase = true) -> "Linux"
            else -> "Perangkat"
        }
    }

    /** Whether a claimed name says nothing (so the User-Agent should decide). */
    fun isGeneric(label: String): Boolean =
        label.trim().lowercase() in GENERIC
}
