package com.airbridge.local.model

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class FormatFileSizeTest {

    @Test
    fun english_uses_the_dot() {
        assertEquals("0 B", formatFileSize(0, Locale.ENGLISH))
        assertEquals("999 B", formatFileSize(999, Locale.ENGLISH))
        assertEquals("1.0 KB", formatFileSize(1024, Locale.ENGLISH))
        assertEquals("5.2 MB", formatFileSize(5_196_676, Locale.ENGLISH))
        assertEquals("327.5 MB", formatFileSize(327_541_511, Locale.ENGLISH))
        assertEquals("1.0 GB", formatFileSize(1_000_000_000, Locale.ENGLISH))
    }

    @Test
    fun indonesian_uses_the_comma() {
        val id = Locale("in", "ID")
        assertEquals("1,0 KB", formatFileSize(1024, id))
        assertEquals("5,2 MB", formatFileSize(5_196_676, id))
        assertEquals("327,5 MB", formatFileSize(327_541_511, id))
    }
}
