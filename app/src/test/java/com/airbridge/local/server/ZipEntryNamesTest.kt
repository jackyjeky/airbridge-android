package com.airbridge.local.server

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class ZipEntryNamesTest {

    @Test
    fun duplicate_names_get_distinct_entries() {
        val used = mutableSetOf<String>()
        assertEquals("foto.jpg", ZipEntryNames.unique("foto.jpg", used))
        assertEquals("foto (2).jpg", ZipEntryNames.unique("foto.jpg", used))
        assertEquals("foto (3).jpg", ZipEntryNames.unique("foto.jpg", used))
        assertEquals("tanpa-ext", ZipEntryNames.unique("tanpa-ext", used))
        assertEquals("tanpa-ext (2)", ZipEntryNames.unique("tanpa-ext", used))
    }

    @Test
    fun path_traversal_cannot_survive() {
        val cases = listOf(
            "../../etc/passwd" to "_.._etc_passwd",
            "..\\..\\evil.txt" to "_.._evil.txt",
            ".." to "file",
            "   " to "file",
            "/absolute/path.jpg" to "_absolute_path.jpg"
        )
        for ((raw, expected) in cases) {
            val used = mutableSetOf<String>()
            val name = ZipEntryNames.unique(raw, used)
            assertEquals(raw, expected, name)
            assertFalse(name, name.contains('/'))
            assertFalse(name, name.contains('\\'))
            assertFalse(name, name.startsWith('.'))
        }
    }

    @Test
    fun an_empty_name_still_gets_one() {
        val used = mutableSetOf<String>()
        assertEquals("file", ZipEntryNames.unique("", used))
        assertEquals("file (2)", ZipEntryNames.unique("", used))
    }
}
