package com.airbridge.local.model

import org.junit.Assert.assertEquals
import org.junit.Test

class FormatFileSizeTest {

    @Test
    fun binary_units_are_labelled_as_such() {
        assertEquals("0 B", formatFileSize(0))
        assertEquals("1000 B", formatFileSize(1000))
        assertEquals("1.0 KiB", formatFileSize(1024))
        assertEquals("1.0 MiB", formatFileSize(1024 * 1024))
        // The 327,541,511-byte video the log showed as "312 MB".
        assertEquals("312 MiB", formatFileSize(327_541_511))
    }
}
