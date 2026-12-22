package com.airbridge.local.server

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DownloadNamesTest {

    @Test
    fun plain_ascii_stays_readable() {
        assertEquals(
            "attachment; filename=\"report.pdf\"; filename*=UTF-8''report.pdf",
            DownloadNames.contentDisposition("report.pdf")
        )
    }

    @Test
    fun spaces_are_percent_twenty() {
        val header = DownloadNames.contentDisposition("holiday photo.jpg")
        assertTrue(header, header.contains("filename=\"holiday photo.jpg\""))
        assertTrue(header, header.contains("filename*=UTF-8''holiday%20photo.jpg"))
    }

    @Test
    fun emoji_and_accents_are_utf8() {
        val header = DownloadNames.contentDisposition("foto 📷 café.png")
        // The ASCII fallback drops what it cannot write.
        assertTrue(header, header.contains("filename=\"foto __ caf_.png\""))
        // 📷 is F0 9F 93 B7, é is C3 A9.
        assertTrue(header, header.contains("%F0%9F%93%B7"))
        assertTrue(header, header.contains("caf%C3%A9"))
    }

    @Test
    fun quotes_backslashes_and_line_breaks_cannot_break_the_header() {
        val header = DownloadNames.contentDisposition("a\"b\\c\r\nd.txt")
        assertTrue(header, header.contains("filename=\"a_bcd.txt\""))
        assertTrue(header, !header.contains("\r") && !header.contains("\n"))
        assertEquals(1, header.count { it == '"' } / 2)
    }

    @Test
    fun a_name_of_nothing_still_has_a_fallback() {
        assertTrue(DownloadNames.contentDisposition("").contains("filename=\"file\""))
    }

    @Test
    fun a_live_photo_keeps_its_prefix_and_extension() {
        // Motion Photo / Live Photo names must survive the header untouched.
        listOf(
            "MVIMG_20240101_120000.heic",
            "MVIMG_20240101_120000.jpg",
            "IMG_0001.mov",
            "PXL_20240101_120000.MP.jpg"
        ).forEach { name ->
            val header = DownloadNames.contentDisposition(name)
            assertTrue(name, header.contains("filename=\"$name\""))
            assertTrue(name, header.contains("filename*=UTF-8''$name"))
        }
    }
}
