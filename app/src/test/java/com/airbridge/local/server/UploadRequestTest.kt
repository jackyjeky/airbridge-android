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

    @Test
    fun ios_extensions_infer_media_mime_when_generic_or_missing() {
        assertEquals("image/heic", UploadRequest.resolveMimeType("application/octet-stream", null, "IMG_1024.HEIC"))
        assertEquals("image/heif", UploadRequest.resolveMimeType(null, "application/octet-stream", "photo.heif"))
        assertEquals("video/quicktime", UploadRequest.resolveMimeType("application/octet-stream", null, "IMG_2048.MOV"))
        assertEquals("image/x-adobe-dng", UploadRequest.resolveMimeType(null, null, "RAW_0001.DNG"))
        assertEquals("video/mp4", UploadRequest.resolveMimeType("*/*", null, "clip.mp4"))
        assertEquals("application/octet-stream", UploadRequest.resolveMimeType("application/octet-stream", null, "archive.bin"))
        assertEquals("application/octet-stream", UploadRequest.resolveMimeType(null, null, "document.pdf"))
        assertEquals("image/jpeg", UploadRequest.resolveMimeType("image/jpeg", null, "weird.mov"))
    }
}
