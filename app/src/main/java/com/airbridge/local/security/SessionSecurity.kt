package com.airbridge.local.security

import java.security.SecureRandom
import java.util.Locale

/** Random session token and optional PIN, compared without early exit. */
object SessionSecurity {
    const val TOKEN_LENGTH = 10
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

    /**
     * Compares two strings over all their bytes, so a wrong PIN takes as long
     * wherever it differs.
     */
    fun constantTimeEquals(a: String?, b: String?): Boolean {
        if (a == null || b == null) return false
        val x = a.toByteArray(Charsets.UTF_8)
        val y = b.toByteArray(Charsets.UTF_8)
        if (x.size != y.size) return false
        var diff = 0
        for (index in x.indices) diff = diff or (x[index].toInt() xor y[index].toInt())
        return diff == 0
    }
}
