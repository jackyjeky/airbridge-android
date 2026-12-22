package com.airbridge.local.server

import java.io.InputStream
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

import com.airbridge.local.model.StreamBuffers

/** Writes ZIP entries with the Store method (0% compression), byte for byte. */
object StoredZip {

    /**
     * Adds `name` as a STORED entry. `open` is called twice, so a big file is
     * never held in memory: once to measure its size and CRC, once to write it.
     * A single pass would need a data descriptor, which iOS Files does not
     * reliably accept for STORED entries, so the known-good double read stays.
     * `onChunk` hears every written length, for progress.
     */
    fun putEntry(
        zip: ZipOutputStream,
        name: String,
        open: () -> InputStream?,
        onChunk: (Int) -> Unit = {}
    ) {
        val buffer = StreamBuffers.newBuffer()
        var size = 0L
        val crc = CRC32()
        open()?.use { input ->
            while (true) {
                val read = input.read(buffer)
                if (read == -1) break
                crc.update(buffer, 0, read)
                size += read
            }
        }
        val entry = ZipEntry(name)
        // STORED says so in the header (Store (0%) in 7-Zip and macOS), where
        // Deflater.NO_COMPRESSION would still write DEFLATE with stored blocks.
        entry.method = ZipEntry.STORED
        entry.size = size
        entry.compressedSize = size
        entry.crc = crc.value
        zip.putNextEntry(entry)
        open()?.use { input ->
            while (true) {
                val read = input.read(buffer)
                if (read == -1) break
                if (read > 0) {
                    zip.write(buffer, 0, read)
                    onChunk(read)
                }
            }
        }
        zip.closeEntry()
    }
}
