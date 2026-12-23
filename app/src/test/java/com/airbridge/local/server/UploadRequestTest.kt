package com.airbridge.local.server

import org.junit.Assert.assertEquals
import org.junit.Test

class UploadRequestTest {

    @Test
    fun the_header_name_wins_over_the_query() {
        assertEquals("IMG_2048.heic", UploadRequest.fileName("IMG_2048.heic", "old.jpg", 1L))
        assertEquals("holiday photo.jpg", UploadRequest.fileName("holiday%20photo.jpg", null, 1L))
    }

    @Test
    fun the_old_query_is_the_fallback() {
        assertEquals("old.jpg", UploadRequest.fileName(null, "old.jpg", 1L))
        assertEquals("airbridge_42", UploadRequest.fileName(null, null, 42L))
    }

    @Test
    fun the_mime_keeps_the_query_detail_then_the_content_type() {
        assertEquals(
            "image/heic",
            UploadRequest.mimeType("application/octet-stream", "image/heic")
        )
        assertEquals("video/mp4", UploadRequest.mimeType("video/mp4", null))
        assertEquals("application/octet-stream", UploadRequest.mimeType(null, null))
    }

    @Test
    fun the_declared_size_is_read_safely() {
        assertEquals(1024L, UploadRequest.declaredSize("1024"))
        assertEquals(-1L, UploadRequest.declaredSize(null))
        assertEquals(-1L, UploadRequest.declaredSize("abc"))
        assertEquals(-1L, UploadRequest.declaredSize("-5"))
    }
}
