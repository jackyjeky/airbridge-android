package com.airbridge.local.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StreamBuffersTest {

    @Test
    fun the_buffer_is_in_the_measured_range() {
        assertTrue(StreamBuffers.IO_BYTES in 64 * 1024..256 * 1024)
        assertEquals(StreamBuffers.IO_BYTES, StreamBuffers.newBuffer().size)
        // One buffer per stream, not per read.
        assertTrue(StreamBuffers.newBuffer() !== StreamBuffers.newBuffer())
    }
}
