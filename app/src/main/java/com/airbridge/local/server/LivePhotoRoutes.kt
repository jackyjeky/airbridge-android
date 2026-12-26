package com.airbridge.local.server

import com.airbridge.local.storage.MotionPhotoParser

/** Session sub-paths that must carry the optional 4-digit PIN. */
object SessionPaths {
    fun requiresPin(relativePath: String): Boolean =
        relativePath.startsWith("/api/") ||
            relativePath.startsWith("/live/") ||
            relativePath == "/finish"
}

/** Validated byte range inside a single Motion Photo file. */
data class ByteSlice(
    val offset: Long,
    val length: Long
)

/** Pure bounds checks for `/s/{token}/live/{fileId}/still.jpg` and `/motion.mp4`. */
object LivePhotoSlices {

    fun stillSlice(
        isMotionPhoto: Boolean,
        imageByteLength: Long,
        videoOffset: Long,
        videoByteLength: Long,
        totalSize: Long
    ): ByteSlice? {
        if (!isValidBounds(isMotionPhoto, imageByteLength, videoOffset, videoByteLength, totalSize)) {
            return null
        }
        return ByteSlice(offset = 0L, length = imageByteLength)
    }

    fun motionSlice(
        isMotionPhoto: Boolean,
        imageByteLength: Long,
        videoOffset: Long,
        videoByteLength: Long,
        totalSize: Long
    ): ByteSlice? {
        if (!isValidBounds(isMotionPhoto, imageByteLength, videoOffset, videoByteLength, totalSize)) {
            return null
        }
        return ByteSlice(offset = videoOffset, length = videoByteLength)
    }

    private fun isValidBounds(
        isMotionPhoto: Boolean,
        imageByteLength: Long,
        videoOffset: Long,
        videoByteLength: Long,
        totalSize: Long
    ): Boolean = isMotionPhoto &&
        imageByteLength > MotionPhotoParser.MIN_IMAGE_BYTES &&
        videoByteLength > 0L &&
        videoOffset >= imageByteLength &&
        videoOffset <= totalSize - videoByteLength
}
