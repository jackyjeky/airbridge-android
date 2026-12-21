package com.airbridge.local.storage

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import io.ktor.utils.io.ByteReadChannel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

object MediaSaver {

    private const val STREAM_BUFFER_SIZE = 256 * 1024 // 256 KB buffer untuk kecepatan 5 GHz

    suspend fun saveIncomingStream(
        context: Context,
        fileName: String,
        mimeType: String,
        channel: ByteReadChannel,
        onBytesWritten: (Long) -> Unit
    ): Uri? = withContext(Dispatchers.IO) {
        val safeName = sanitizeFileName(fileName)
        val safeMime = mimeType.ifBlank { "application/octet-stream" }
        // A full disk must fail before a single byte reaches MediaStore.
        StorageSpace.requireSpace(Environment.getExternalStorageDirectory())

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            saveWithMediaStoreApi29Plus(context, safeName, safeMime, channel, onBytesWritten)
        } else {
            saveLegacyFile(context, safeName, safeMime, channel, onBytesWritten)
        }
    }

    @androidx.annotation.RequiresApi(Build.VERSION_CODES.Q)
    private suspend fun saveWithMediaStoreApi29Plus(
        context: Context,
        fileName: String,
        mimeType: String,
        channel: ByteReadChannel,
        onBytesWritten: (Long) -> Unit
    ): Uri {
        val resolver = context.contentResolver
        val (collection, relativePath) = when {
            mimeType.startsWith("image/") ->
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI to "${Environment.DIRECTORY_PICTURES}/AirBridge"
            mimeType.startsWith("video/") ->
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI to "${Environment.DIRECTORY_MOVIES}/AirBridge"
            else ->
                MediaStore.Downloads.EXTERNAL_CONTENT_URI to "${Environment.DIRECTORY_DOWNLOADS}/AirBridge"
        }

        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
            put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
            put(MediaStore.MediaColumns.RELATIVE_PATH, relativePath)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }

        val uri = resolver.insert(collection, values)
            ?: throw IllegalStateException("Gagal membuat entri MediaStore untuk $fileName")

        try {
            resolver.openOutputStream(uri)?.use { out ->
                val buffer = ByteArray(STREAM_BUFFER_SIZE)
                while (true) {
                    val read = channel.readAvailable(buffer, 0, buffer.size)
                    if (read == -1) break
                    if (read > 0) {
                        out.write(buffer, 0, read)
                        onBytesWritten(read.toLong())
                    }
                }
                out.flush()
            } ?: throw IllegalStateException("Tidak dapat membuka OutputStream untuk $fileName")

            val doneValues = ContentValues().apply {
                put(MediaStore.MediaColumns.IS_PENDING, 0)
            }
            resolver.update(uri, doneValues, null, null)
            return uri
        } catch (e: Exception) {
            try { resolver.delete(uri, null, null) } catch (_: Exception) {
                // Best effort: the original error is what the caller gets.
            }
            throw e
        }
    }

    @Suppress("DEPRECATION")
    private suspend fun saveLegacyFile(
        context: Context,
        fileName: String,
        mimeType: String,
        channel: ByteReadChannel,
        onBytesWritten: (Long) -> Unit
    ): Uri {
        val baseDir = when {
            mimeType.startsWith("image/") -> Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
            mimeType.startsWith("video/") -> Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES)
            else -> Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
        }
        val targetDir = File(baseDir, "AirBridge").apply { mkdirs() }
        var targetFile = File(targetDir, fileName)
        var counter = 1
        val base = fileName.substringBeforeLast('.', fileName)
        val ext = fileName.substringAfterLast('.', "")
        while (targetFile.exists()) {
            val candidate = if (ext.isNotEmpty()) "$base ($counter).$ext" else "$base ($counter)"
            targetFile = File(targetDir, candidate)
            counter++
        }

        FileOutputStream(targetFile).use { out ->
            val buffer = ByteArray(STREAM_BUFFER_SIZE)
            while (true) {
                val read = channel.readAvailable(buffer, 0, buffer.size)
                if (read == -1) break
                if (read > 0) {
                    out.write(buffer, 0, read)
                    onBytesWritten(read.toLong())
                }
            }
            out.flush()
        }

        MediaScannerConnection.scanFile(
            context,
            arrayOf(targetFile.absolutePath),
            arrayOf(mimeType),
            null
        )
        return Uri.fromFile(targetFile)
    }

    private fun sanitizeFileName(raw: String): String {
        val cleaned = raw.replace(Regex("[\\\\/:*?\"<>|]"), "_").trim()
        return cleaned.ifBlank { "airbridge_${System.currentTimeMillis()}" }
    }
}
