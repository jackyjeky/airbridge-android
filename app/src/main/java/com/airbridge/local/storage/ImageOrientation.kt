package com.airbridge.local.storage

/**
 * Pure EXIF orientation tag mapping so preview thumbnail rotation can be tested
 * on the JVM without an Android context.
 */
object ImageOrientation {

    data class Transform(val degrees: Float, val flipHorizontal: Boolean) {
        val isIdentity: Boolean get() = degrees == 0f && !flipHorizontal
    }

    /** Maps standard EXIF orientation tag values (1..8) to a rotation/flip transform. */
    fun fromExifTag(orientation: Int): Transform = when (orientation) {
        2 -> Transform(0f, flipHorizontal = true)
        3 -> Transform(180f, flipHorizontal = false)
        4 -> Transform(180f, flipHorizontal = true)
        5 -> Transform(90f, flipHorizontal = true)
        6 -> Transform(90f, flipHorizontal = false)
        7 -> Transform(270f, flipHorizontal = true)
        8 -> Transform(270f, flipHorizontal = false)
        else -> Transform(0f, flipHorizontal = false)
    }
}
