package com.airbridge.local.security

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Locale

/** Random session token and optional PIN, compared without early exit. */
object SessionSecurity {
    /** 16 URL-safe characters: about 95 bits from the 62-symbol alphabet. */
    const val TOKEN_LENGTH = 16
    private const val ALPHABET = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789"
    private val random = SecureRandom()

    /** A URL-safe alphanumeric token (62 symbols per character). */
    fun newToken(length: Int = TOKEN_LENGTH): String = buildString {
        repeat(length) { append(ALPHABET[random.nextInt(ALPHABET.length)]) }
    }

    /** A token is URL-safe alphanumerics of the expected length. */
    fun validToken(token: String, length: Int = TOKEN_LENGTH): Boolean =
        token.length == length && token.all { it in ALPHABET }

    /** A 4-digit PIN, leading zeros kept ("0427"). */
    fun newPin(): String = String.format(Locale.US, "%04d", random.nextInt(10_000))

    /** Exactly four digits. */
    fun validPinFormat(pin: String): Boolean = Regex("\\d{4}").matches(pin)

    /** A fresh CSP nonce: 16 random bytes, Base64 without padding. */
    fun newNonce(): String {
        val bytes = ByteArray(16)
        random.nextBytes(bytes)
        return java.util.Base64.getEncoder().withoutPadding().encodeToString(bytes)
    }

    /**
     * Compares two strings in constant time (for equal lengths), so a wrong
     * PIN or token takes as long wherever it differs.
     */
    fun constantTimeEquals(a: String?, b: String?): Boolean {
        if (a == null || b == null) return false
        return MessageDigest.isEqual(a.toByteArray(Charsets.UTF_8), b.toByteArray(Charsets.UTF_8))
    }
}
