package com.airbridge.local.server

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

class StoredZipTest {

    private fun sha256(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }

    @Test
    fun a_stored_entry_keeps_the_exact_bytes() {
        // Not a round size, so the buffer boundaries are crossed.
        val data = ByteArray(300_123) { (it % 251).toByte() }
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            StoredZip.putEntry(zip, "original.bin", { ByteArrayInputStream(data) })
        }

        var progress = 0
        ZipInputStream(ByteArrayInputStream(out.toByteArray())).use { input ->
            val entry = input.nextEntry!!
            assertEquals(ZipEntry.STORED, entry.method)
            assertEquals(data.size.toLong(), entry.size)
            assertEquals(data.size.toLong(), entry.compressedSize)
            val read = input.readBytes()
            progress = read.size
            assertArrayEquals(data, read)
            assertEquals(sha256(data), sha256(read))
        }
        assertEquals(data.size, progress)
    }

    @Test
    fun several_entries_and_the_progress_callback() {
        val first = ByteArray(70_000) { 7 }
        val second = ByteArray(5) { 9 }
        val chunks = mutableListOf<Int>()
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            StoredZip.putEntry(zip, "a.bin", { ByteArrayInputStream(first) }) { chunks.add(it) }
            StoredZip.putEntry(zip, "b.bin", { ByteArrayInputStream(second) }) { chunks.add(it) }
        }
        assertEquals(first.size + second.size, chunks.sum())

        val entries = mutableMapOf<String, Int>()
        ZipInputStream(ByteArrayInputStream(out.toByteArray())).use { input ->
            var entry = input.nextEntry
            while (entry != null) {
                entries[entry.name] = input.readBytes().size
                entry = input.nextEntry
            }
        }
        assertEquals(mapOf("a.bin" to first.size, "b.bin" to second.size), entries)
    }
}
