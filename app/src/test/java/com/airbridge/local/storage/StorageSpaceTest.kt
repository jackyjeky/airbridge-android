package com.airbridge.local.storage

import org.junit.Assert.assertTrue
import org.junit.Test

class StorageSpaceTest {

    private val margin = 64L * 1024 * 1024

    @Test
    fun check_space_allows_exact_and_surplus_capacity() {
        StorageSpace.checkSpace(freeBytes = margin + 10_000L, expectedBytes = 10_000L)
        StorageSpace.checkSpace(freeBytes = margin + 1_000_000L, expectedBytes = 10_000L)
    }

    @Test
    fun check_space_throws_insufficient_storage_when_below_needed() {
        var caught: Throwable? = null
        try {
            StorageSpace.checkSpace(freeBytes = margin + 9_999L, expectedBytes = 10_000L)
        } catch (e: Throwable) {
            caught = e
        }
        assertTrue(caught is InsufficientStorageException)
        assertTrue(caught is IllegalStateException)
    }

    @Test
    fun check_space_clamps_negative_expected_bytes_to_zero() {
        StorageSpace.checkSpace(freeBytes = margin, expectedBytes = -500L)

        var caught: Throwable? = null
        try {
            StorageSpace.checkSpace(freeBytes = margin - 1L, expectedBytes = -500L)
        } catch (e: Throwable) {
            caught = e
        }
        assertTrue(caught is InsufficientStorageException)
    }
}
