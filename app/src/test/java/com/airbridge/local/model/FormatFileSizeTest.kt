package com.airbridge.local.model

import org.junit.Assert.assertEquals
import org.junit.Test

class FormatFileSizeTest {

    @Test
    fun decimal_units_with_the_indonesian_comma() {
        assertEquals("0 B", formatFileSize(0))
        assertEquals("999 B", formatFileSize(999))
        assertEquals("1,0 KB", formatFileSize(1024))
        // The two sizes from the physical test screenshots.
        assertEquals("5,2 MB", formatFileSize(5_196_676))
        assertEquals("327,5 MB", formatFileSize(327_541_511))
        assertEquals("1,0 GB", formatFileSize(1_000_000_000))
    }
}
