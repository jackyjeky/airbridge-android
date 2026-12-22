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
        val used = mutableSetOf<String>()
        assertEquals("_.._etc_passwd", ZipEntryNames.unique("../../etc/passwd", used))
        assertEquals("_.._evil.txt", ZipEntryNames.unique("..\\..\\evil.txt", used))
        assertEquals("file", ZipEntryNames.unique("..", used))
        assertEquals("file", ZipEntryNames.unique("   ", used))
        for (name in used) {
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
