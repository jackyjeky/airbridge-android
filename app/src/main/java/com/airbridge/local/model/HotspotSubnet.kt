package com.airbridge.local.model

/**
 * IPv4 subnet maths for the hotspot peer probe, in plain Kotlin so the
 * dynamic-subnet behaviour is unit tested without a phone.
 */
object HotspotSubnet {

    /** The first three octets of a valid IPv4 address, or null. */
    fun prefix(selfIp: String): String? {
        val parts = selfIp.split('.')
        if (parts.size != 4) return null
        if (parts.any { part -> part.toIntOrNull()?.let { it in 0..255 } != true }) return null
        return parts.take(3).joinToString(".")
    }

    /** Every other host of the /24 (1..254); the server itself is left out. */
    fun candidates(selfIp: String): List<String> {
        val prefix = prefix(selfIp) ?: return emptyList()
        return (1..254).map { "$prefix.$it" }.filter { it != selfIp }
    }

    /** True for a valid host of the same /24 as [selfIp]: not us, not .0/.255. */
    fun sameSubnet(ip: String, selfIp: String): Boolean {
        val prefix = prefix(selfIp) ?: return false
        val parts = ip.split('.')
        if (parts.size != 4) return false
        val last = parts[3].toIntOrNull() ?: return false
        if (parts.take(3).joinToString(".") != prefix) return false
        return last in 1..254 && ip != selfIp
    }

    /** The last octet only: a log line never needs the whole client address. */
    fun lastOctet(ip: String): String? =
        ip.split('.').getOrNull(3)?.toIntOrNull()?.takeIf { it in 0..255 }?.toString()
}
