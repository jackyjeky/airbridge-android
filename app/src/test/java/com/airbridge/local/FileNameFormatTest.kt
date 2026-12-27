package com.airbridge.local

import com.airbridge.local.model.FileNameFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FileNameFormatTest {

    @Test
    fun short_names_are_returned_untouched() {
        assertEquals("photo.jpg", FileNameFormat.abbreviateMiddle("photo.jpg", maxChars = 26))
        assertEquals("a.mp4", FileNameFormat.abbreviateMiddle("a.mp4", maxChars = 26))
    }

    @Test
    fun long_filename_preserves_extension_and_ellipsizes_middle() {
        val input = "IMG_20261226_194306_HDR_PORTRAIT_4021.jpg"
        val out = FileNameFormat.abbreviateMiddle(input, maxChars = 24)
        assertTrue("expected length <= 24, got ${out.length}: $out", out.length <= 24)
        assertTrue("expected middle ellipsis: $out", out.contains("…"))
        assertTrue("expected .jpg extension preserved: $out", out.endsWith(".jpg"))
        assertTrue("expected prefix preserved: $out", out.startsWith("IMG_"))
    }

    @Test
    fun multi_dot_filename_preserves_final_extension() {
        val input = "vacation.final.edited.cut.2026.mp4"
        val out = FileNameFormat.abbreviateMiddle(input, maxChars = 22)
        assertTrue(out.length <= 22)
        assertTrue(out.contains("…"))
        assertTrue(out.endsWith(".mp4"))
    }

    @Test
    fun extensionless_long_name_truncates_middle_cleanly() {
        val input = "ABCDEFGHIJKLMNOPQRSTUVWXYZ1234567890"
        val out = FileNameFormat.abbreviateMiddle(input, maxChars = 15)
        assertEquals(15, out.length)
        assertTrue(out.startsWith("ABCDEFG"))
        assertTrue(out.contains("…"))
        assertTrue(out.endsWith("4567890"))
    }

    @Test
    fun very_small_limit_returns_input_safely() {
        assertEquals("abcdef.jpg", FileNameFormat.abbreviateMiddle("abcdef.jpg", maxChars = 4))
    }
}
