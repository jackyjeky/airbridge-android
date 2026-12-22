package com.airbridge.local.server

/** Checks on the HTTP headers a browser sends to the local server. */
object HostGuard {

    private const val FORBIDDEN = " \t@/\\"

    /**
     * The Host header must name exactly this server: `ip:port` (or `ip` on
     * port 80; `[ip]:port` for IPv6). Anything else, including a domain that
     * resolves here (DNS rebinding) or `localhost`, is refused.
     */
    fun isAllowedHostHeader(hostHeader: String?, serverIp: String, port: Int): Boolean {
        if (hostHeader.isNullOrBlank()) return false
        // No trimming: any whitespace in the authority is refused.
        val host = hostHeader
        if (host.isEmpty() || host.any { it in FORBIDDEN || it == '\r' || it == '\n' || it.code < 0x20 }) {
            return false
        }
        val ip = serverIp.trim().trim('[', ']')
        val bare = if (ip.contains(':')) "[$ip]" else ip
        val allowed = buildSet {
            add("$bare:$port")
            if (port == 80) {
                add(bare)
                add(ip)
            }
        }
        return allowed.any { it.equals(host, ignoreCase = true) }
    }

    /** A mutation is same-origin: Origin (when present) is the server, and so is Sec-Fetch-Site. */
    fun isSameOrigin(origin: String?, fetchSite: String?, serverIp: String, port: Int): Boolean {
        val site = fetchSite?.trim()?.lowercase()
        if (site != null && site != "same-origin" && site != "none") return false
        if (origin == null) return true
        val ip = serverIp.trim().trim('[', ']')
        val host = if (ip.contains(':')) "[$ip]:$port" else "$ip:$port"
        val expected = listOf("http://$host")
        return expected.any { it.equals(origin.trim().trimEnd('/'), ignoreCase = true) }
    }
}
