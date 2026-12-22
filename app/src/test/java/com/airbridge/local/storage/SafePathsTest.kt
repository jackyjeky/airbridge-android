package com.airbridge.local.storage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SafePathsTest {

    @get:Rule
    val temp = TemporaryFolder()

    @Test
    fun a_normal_child_stays_inside() {
        val base = temp.newFolder("partial_uploads")
        val file = SafePaths.resolveSafeChildFile(base, "data.part")
        assertEquals(base.canonicalFile, file.parentFile)
        assertEquals("data.part", file.name)
    }

    @Test
    fun a_subfolder_is_allowed_but_traversal_is_not() {
        val base = temp.newFolder("partial_uploads")
        val nested = SafePaths.resolveSafeChildFile(base, "a/b")
        assertEquals(base.canonicalFile, nested.parentFile.parentFile)

        assertThrows(SecurityException::class.java) {
            SafePaths.resolveSafeChildFile(base, "../secret.txt")
        }
        assertThrows(SecurityException::class.java) {
            SafePaths.resolveSafeChildFile(base, "a/../../secret.txt")
        }
    }

    @Test
    fun a_sibling_with_the_same_prefix_is_rejected() {
        val base = temp.newFolder("partial_uploads")
        // /partial_uploads_evil starts with /partial_uploads but is not inside it.
        assertThrows(SecurityException::class.java) {
            SafePaths.resolveSafeChildFile(base, "../partial_uploads_evil/data.part")
        }
    }
}
