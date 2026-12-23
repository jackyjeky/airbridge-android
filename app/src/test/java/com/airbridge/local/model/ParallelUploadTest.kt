package com.airbridge.local.model

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.file.Files
import kotlin.random.Random

class ParallelUploadTest {

    @Test
    fun small_files_stay_on_the_single_stream() {
        assertFalse(ParallelUpload.usesParallel(1L))
        assertFalse(ParallelUpload.usesParallel(ParallelUpload.MIN_PARALLEL_BYTES - 1))
        assertTrue(ParallelUpload.usesParallel(ParallelUpload.MIN_PARALLEL_BYTES))
        assertTrue(ParallelUpload.usesParallel(300L * 1024 * 1024))
    }

    @Test
    fun the_chunks_cover_the_file_exactly_once() {
        val total = 20L * 1024 * 1024
        assertEquals(3, ParallelUpload.chunkCount(total))
        assertEquals(0L until 8L * 1024 * 1024, ParallelUpload.chunkRange(0, total).let { it.first until (it.last + 1) })
        assertEquals(16L * 1024 * 1024, ParallelUpload.chunkRange(2, total).first)
        assertEquals(total - 1, ParallelUpload.chunkRange(2, total).last)
    }

    @Test
    fun out_of_bounds_offsets_are_rejected() {
        val total = 100L
        assertTrue(ParallelUpload.offsetAccepted(0, 100, total))
        assertFalse(ParallelUpload.offsetAccepted(1, 100, total))
        assertFalse(ParallelUpload.offsetAccepted(-1, 10, total))
        assertFalse(ParallelUpload.offsetAccepted(0, 0, total))
        assertFalse(ParallelUpload.offsetAccepted(101, 1, total))
    }

    @Test
    fun ranges_are_accepted_in_any_order_but_never_twice() {
        val ranges = ChunkRanges(300)
        assertTrue(ranges.accept(200, 100))
        assertTrue(ranges.accept(0, 100))
        assertTrue(ranges.accept(100, 100))
        assertEquals(300, ranges.coveredBytes())
        assertTrue(ranges.complete())

        val overlap = ChunkRanges(300)
        assertTrue(overlap.accept(0, 100))
        assertFalse(overlap.accept(50, 100))
        assertFalse(overlap.accept(0, 100))
        assertFalse(overlap.accept(250, 100))
        assertFalse(overlap.complete())

        // A failed write gives its claim back and can be retried.
        overlap.discard(0, 100)
        assertTrue(overlap.accept(0, 100))
    }

    @Test
    fun random_order_writes_produce_a_byte_identical_file() {
        val source = Random(42).nextBytes(1024 * 1024 + 333)
        val target = Files.createTempFile("airbridge-parallel", ".part").toFile()
        try {
            val chunk = 64 * 1024
            val ranges = ChunkRanges(source.size.toLong())
            val order = (0 until ParallelUpload.chunkCount(source.size.toLong(), chunk)).shuffled(Random(7))
            RandomAccessFile(target, "rw").use { raf ->
                val channel = raf.channel
                order.forEach { index ->
                    val range = ParallelUpload.chunkRange(index, source.size.toLong(), chunk)
                    val offset = range.first
                    val length = (range.last + 1 - range.first).toInt()
                    assertTrue(ranges.accept(offset, length.toLong()))
                    val slice = source.copyOfRange(offset.toInt(), offset.toInt() + length)
                    val buffer = ByteBuffer.wrap(slice)
                    var position = offset
                    while (buffer.hasRemaining()) {
                        position += channel.write(buffer, position)
                    }
                }
            }
            assertTrue(ranges.complete())
            assertArrayEquals(source, target.readBytes())
        } finally {
            target.delete()
        }
    }
}
