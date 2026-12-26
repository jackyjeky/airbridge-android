package com.airbridge.local.server

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LivePhotoRouteTest {

    @Test
    fun pin_is_required_for_live_api_and_finish_paths_only() {
        assertTrue(SessionPaths.requiresPin("/live/abc123/still.jpg"))
        assertTrue(SessionPaths.requiresPin("/live/abc123/motion.mp4"))
        assertTrue(SessionPaths.requiresPin("/api/info"))
        assertTrue(SessionPaths.requiresPin("/finish"))

        assertFalse(SessionPaths.requiresPin(""))
        assertFalse(SessionPaths.requiresPin("/"))
    }

    @Test
    fun slices_return_exact_bounds_for_valid_motion_photo() {
        val totalSize = 5_000L
        val imageLen = 3_000L
        val videoOffset = 3_016L // e.g., after 16-byte MotionPhoto_Data marker
        val videoLen = 1_984L

        assertEquals(
            ByteSlice(offset = 0L, length = imageLen),
            LivePhotoSlices.stillSlice(true, imageLen, videoOffset, videoLen, totalSize)
        )
        assertEquals(
            ByteSlice(offset = videoOffset, length = videoLen),
            LivePhotoSlices.motionSlice(true, imageLen, videoOffset, videoLen, totalSize)
        )
    }

    @Test
    fun slices_reject_non_motion_and_corrupted_bounds() {
        assertNull(LivePhotoSlices.stillSlice(false, 2000L, 2000L, 1000L, 3000L))
        assertNull(LivePhotoSlices.motionSlice(false, 2000L, 2000L, 1000L, 3000L))

        // imageByteLength <= 1024
        assertNull(LivePhotoSlices.stillSlice(true, 1024L, 1024L, 1000L, 2024L))
        assertNull(LivePhotoSlices.motionSlice(true, 1024L, 1024L, 1000L, 2024L))

        // videoByteLength <= 0
        assertNull(LivePhotoSlices.stillSlice(true, 2000L, 2000L, 0L, 2000L))
        assertNull(LivePhotoSlices.motionSlice(true, 2000L, 2000L, -5L, 2000L))

        // videoOffset overlaps still image
        assertNull(LivePhotoSlices.motionSlice(true, 2000L, 1999L, 500L, 3000L))

        // video exceeds file size
        assertNull(LivePhotoSlices.stillSlice(true, 2000L, 2000L, 1001L, 3000L))
        assertNull(LivePhotoSlices.motionSlice(true, 2000L, 2000L, 1001L, 3000L))
    }
}
