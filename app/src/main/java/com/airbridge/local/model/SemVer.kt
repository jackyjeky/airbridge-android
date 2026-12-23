package com.airbridge.local.model

/**
 * SemVer comparison for the update check: a stable release always beats its
 * pre-releases, and numeric pre-release identifiers compare as numbers
 * (`exp.2` < `exp.10`).
 */
object SemVer {

    fun isNewer(latest: String, installed: String): Boolean = compare(latest, installed) > 0

    fun compare(a: String, b: String): Int {
        val left = parse(a)
        val right = parse(b)
        val coreCount = maxOf(left.core.size, right.core.size)
        for (index in 0 until coreCount) {
            val x = left.core.getOrElse(index) { 0 }
            val y = right.core.getOrElse(index) { 0 }
            if (x != y) return x.compareTo(y)
        }
        // Same core: no pre-release (stable) is newer than any pre-release.
        if (left.pre.isEmpty() && right.pre.isEmpty()) return 0
        if (left.pre.isEmpty()) return 1
        if (right.pre.isEmpty()) return -1
        val shared = minOf(left.pre.size, right.pre.size)
        for (index in 0 until shared) {
            val x = left.pre[index]
            val y = right.pre[index]
            val xn = x.toIntOrNull()
            val yn = y.toIntOrNull()
            val order = when {
                xn != null && yn != null -> xn.compareTo(yn)
                // A numeric identifier sorts before an alphanumeric one.
                xn != null -> -1
                yn != null -> 1
                else -> x.compareTo(y)
            }
            if (order != 0) return order
        }
        return left.pre.size.compareTo(right.pre.size)
    }

    private data class Parsed(val core: List<Int>, val pre: List<String>)

    private fun parse(raw: String): Parsed {
        val clean = raw.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore('+')
        val core = clean.substringBefore('-')
        val pre = clean.substringAfter('-', "")
            .split('.')
            .filter { it.isNotEmpty() }
        return Parsed(core.split('.').mapNotNull { it.toIntOrNull() }, pre)
    }
}
