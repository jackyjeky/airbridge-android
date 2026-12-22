package com.airbridge.local.server

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ByteLruCacheTest {

    @Test
    fun the_oldest_unused_entry_is_evicted() {
        val cache = ByteLruCache(maxBytes = 8)
        cache.put("a", ByteArray(4) { 1 })
        cache.put("b", ByteArray(4) { 2 })
        assertEquals(8, cache.sizeBytes())
        cache.put("c", ByteArray(4) { 3 })
        // "a" was the oldest and is gone.
        assertNull(cache.get("a"))
        assertArrayEquals(ByteArray(4) { 2 }, cache.get("b"))
        assertArrayEquals(ByteArray(4) { 3 }, cache.get("c"))
        assertEquals(8, cache.sizeBytes())
    }

    @Test
    fun a_read_refreshes_the_order() {
        val cache = ByteLruCache(maxBytes = 8)
        cache.put("a", ByteArray(4) { 1 })
        cache.put("b", ByteArray(4) { 2 })
        cache.get("a") // "a" is now the most recent
        cache.put("c", ByteArray(4) { 3 })
        assertArrayEquals(ByteArray(4) { 1 }, cache.get("a"))
        assertNull(cache.get("b"))
    }

    @Test
    fun an_oversized_entry_does_not_poison_the_cache() {
        val cache = ByteLruCache(maxBytes = 4)
        cache.put("big", ByteArray(10))
        assertEquals(0, cache.size())
        assertEquals(0, cache.sizeBytes())
    }
}
