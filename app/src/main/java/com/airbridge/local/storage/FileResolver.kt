package com.airbridge.local.storage

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import com.airbridge.local.model.SharedFileItem
import java.io.ByteArrayOutputStream
import java.util.UUID

object FileResolver {

    fun resolveUris(context: Context, uris: List<Uri>): List<SharedFileItem> {
        val resolver = context.contentResolver
        return uris.mapIndexedNotNull { idx, uri ->
            try {
                var name = "file_${idx + 1}"
                var size = 0L
                resolver.query(uri, null, null, null, null)?.use { cursor ->
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (cursor.moveToFirst()) {
                        if (nameIdx >= 0) {
                            cursor.getString(nameIdx)?.takeIf { it.isNotBlank() }?.let { name = it }
                        }
                        if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                            size = cursor.getLong(sizeIdx)
                        }
                    }
                }
                if (size <= 0L) {
                    resolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                        if (afd.length > 0) size = afd.length
                    }
                }
                val mime = resolver.getType(uri) ?: guessMimeFromName(name)
                val hasThumb = mime.startsWith("image/") || mime.startsWith("video/")
                val motion = if (size > MotionPhotoParser.MIN_IMAGE_BYTES && MotionPhotoParser.isJpegCandidate(name, mime)) {
                    MotionPhotoParser.parse(context, uri, size)
                } else {
                    MotionPhotoMetadata.NONE
                }

                SharedFileItem(
                    id = UUID.randomUUID().toString().take(8),
                    uri = uri,
                    name = name,
                    size = size,
                    mimeType = mime,
                    hasThumb = hasThumb,
                    isMotionPhoto = motion.isMotionPhoto,
                    imageByteLength = motion.imageByteLength,
                    videoOffset = motion.videoOffset,
                    videoByteLength = motion.videoByteLength
                )
            } catch (_: Exception) {
                null
            }
        }
    }

    /**
     * Membuat thumbnail ringan HANYA untuk pratinjau kartu AirDrop di browser.
     * File asli saat unduh tetap dikirim 100% mentah (bit-for-bit) tanpa decode!
     */
    fun generatePreviewThumbnail(context: Context, item: SharedFileItem): ByteArray? {
        return try {
            val bitmap: Bitmap? = when {
                item.mimeType.startsWith("image/") -> decodeSampledImage(context, item.uri, 420)
                item.mimeType.startsWith("video/") -> decodeVideoFrame(context, item.uri)
                else -> null
            }
            if (bitmap == null) return null
            val out = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, 78, out)
            bitmap.recycle()
            out.toByteArray()
        } catch (_: Exception) {
            null
        }
    }

    private fun decodeSampledImage(context: Context, uri: Uri, maxDim: Int): Bitmap? {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sampleSize = 1
        while (bounds.outWidth / sampleSize > maxDim * 2 || bounds.outHeight / sampleSize > maxDim * 2) {
            sampleSize *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val bitmap = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
            ?: return null
        val orientation = runCatching {
            resolver.openInputStream(uri)?.use {
                ExifInterface(it).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
            }
        }.getOrNull() ?: ExifInterface.ORIENTATION_NORMAL
        val transform = ImageOrientation.fromExifTag(orientation)
        if (transform.isIdentity) return bitmap
        val matrix = Matrix().apply {
            if (transform.flipHorizontal) postScale(-1f, 1f)
            if (transform.degrees != 0f) postRotate(transform.degrees)
        }
        val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (rotated != bitmap) bitmap.recycle()
        return rotated
    }

    private fun decodeVideoFrame(context: Context, uri: Uri): Bitmap? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val raw = retriever.getFrameAtTime(0, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            raw?.let {
                val scale = 420f / maxOf(it.width, it.height).coerceAtLeast(1)
                if (scale < 1f) {
                    val scaled = Bitmap.createScaledBitmap(
                        it,
                        (it.width * scale).toInt().coerceAtLeast(1),
                        (it.height * scale).toInt().coerceAtLeast(1),
                        true
                    )
                    if (scaled != it) it.recycle()
                    scaled
                } else {
                    it
                }
            }
        } catch (_: Exception) {
            null
        } finally {
            try { retriever.release() } catch (_: Exception) {
                // Releasing cannot fail usefully: the thumbnail result is already decided.
            }
        }
    }

    private fun guessMimeFromName(name: String): String {
        val ext = name.substringAfterLast('.', "").lowercase()
        return when (ext) {
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "webp" -> "image/webp"
            "heic", "heif" -> "image/heic"
            "mp4", "m4v" -> "video/mp4"
            "mov" -> "video/quicktime"
            "mkv" -> "video/x-matroska"
            "pdf" -> "application/pdf"
            "zip" -> "application/zip"
            else -> "application/octet-stream"
        }
    }
}
