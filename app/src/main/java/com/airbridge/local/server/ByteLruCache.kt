package com.airbridge.local.server

/**
 * A tiny byte-budget LRU cache for thumbnails, in plain Kotlin so the
 * eviction is unit tested: the oldest unused entry goes first.
 */
class ByteLruCache(private val maxBytes: Int) {

    private val map = LinkedHashMap<String, ByteArray>(16, 0.75f, true)
    private var bytes = 0

    @Synchronized
    fun get(key: String): ByteArray? = map[key]

    @Synchronized
    fun put(key: String, value: ByteArray) {
        map.remove(key)?.let { bytes -= it.size }
        map[key] = value
        bytes += value.size
        val iterator = map.entries.iterator()
        while (bytes > maxBytes && iterator.hasNext()) {
            val entry = iterator.next()
            bytes -= entry.value.size
            iterator.remove()
        }
    }

    @Synchronized
    fun sizeBytes(): Int = bytes

    @Synchronized
    fun size(): Int = map.size

    @Synchronized
    fun clear() {
        map.clear()
        bytes = 0
    }
}
