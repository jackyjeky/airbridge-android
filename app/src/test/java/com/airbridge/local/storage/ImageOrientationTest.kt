package com.airbridge.local.storage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ImageOrientationTest {

    @Test
    fun unknown_zero_and_normal_tags_are_identity() {
        for (tag in listOf(-1, 0, 1, 9)) {
            val transform = ImageOrientation.fromExifTag(tag)
            assertEquals(ImageOrientation.Transform(0f, false), transform)
            assertTrue(transform.isIdentity)
        }
    }

    @Test
    fun maps_all_rotated_and_flipped_exif_tags() {
        assertEquals(ImageOrientation.Transform(0f, true), ImageOrientation.fromExifTag(2))
        assertEquals(ImageOrientation.Transform(180f, false), ImageOrientation.fromExifTag(3))
        assertEquals(ImageOrientation.Transform(180f, true), ImageOrientation.fromExifTag(4))
        assertEquals(ImageOrientation.Transform(90f, true), ImageOrientation.fromExifTag(5))
        assertEquals(ImageOrientation.Transform(90f, false), ImageOrientation.fromExifTag(6))
        assertEquals(ImageOrientation.Transform(270f, true), ImageOrientation.fromExifTag(7))
        assertEquals(ImageOrientation.Transform(270f, false), ImageOrientation.fromExifTag(8))

        for (tag in 2..8) {
            assertFalse(ImageOrientation.fromExifTag(tag).isIdentity)
        }
    }
}
