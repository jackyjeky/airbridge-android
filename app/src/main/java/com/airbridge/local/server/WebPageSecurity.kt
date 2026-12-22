package com.airbridge.local.server

/**
 * The security headers of the web page, in plain Kotlin so a JVM test can
 * check the exact policy the server sends (the server itself needs Android).
 */
object WebPageSecurity {

    /** One policy per page: only our nonce'd script may run, nothing is framed. */
    fun contentSecurityPolicy(nonce: String): String =
        "default-src 'self'; script-src 'self' 'nonce-$nonce'; " +
            "style-src 'self' 'nonce-$nonce' 'unsafe-inline'; " +
            "img-src 'self' data: blob:; connect-src 'self'; " +
            "object-src 'none'; base-uri 'none'; " +
            "frame-ancestors 'none'; form-action 'self'"
}
