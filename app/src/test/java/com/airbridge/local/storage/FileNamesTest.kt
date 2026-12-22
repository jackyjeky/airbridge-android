package com.airbridge.local.storage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FileNamesTest {

    @Test
    fun control_characters_and_separators_go() {
        assertEquals("abcdd.txt", FileNames.sanitize("a\r\nb\u0000c/d\\d.txt"))
        val clean = FileNames.sanitize("evil\r\nInjected: x\u0000/../\\name.jpg")
        assertTrue(clean, !clean.contains('\r') && !clean.contains('\n') && !clean.contains('\u0000'))
        assertTrue(clean, !clean.contains('/') && !clean.contains('\\'))
    }

    @Test
    fun empty_and_dot_only_names_become_file() {
        assertEquals("file", FileNames.sanitize(""))
        assertEquals("file", FileNames.sanitize("   "))
        assertEquals("file", FileNames.sanitize("."))
        assertEquals("file", FileNames.sanitize(".."))
    }

    @Test
    fun spaces_accents_and_emoji_stay() {
        assertEquals("foto liburan 📷 café.jpg", FileNames.sanitize("foto liburan 📷 café.jpg"))
    }

    @Test
    fun long_names_keep_their_extension() {
        val long = "x".repeat(300) + ".mp4"
        val kept = FileNames.sanitize(long, maxLength = 40)
        assertEquals(40, kept.length)
        assertTrue(kept.endsWith(".mp4"))
    }
}
