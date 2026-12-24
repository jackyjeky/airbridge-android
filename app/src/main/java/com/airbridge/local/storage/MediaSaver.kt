package com.airbridge.local.storage

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.airbridge.local.model.StreamBuffers
import com.airbridge.local.server.UploadRequest
import io.ktor.utils.io.ByteReadChannel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream

/** What one upload cost: bytes, disk time and network time. */
data class SaveStats(
    val bytes: Long,
    val diskWriteMs: Long,
    val networkReadMs: Long,
    val bufferBytes: Int
)

object MediaSaver {

    /** 512 KB keeps the scoped-storage / FUSE overhead down on uploads. */
    private const val STREAM_BUFFER_SIZE = StreamBuffers.UPLOAD_BYTES

    suspend fun saveIncomingStream(
        context: Context,
        fileName: String,
        mimeType: String,
        channel: ByteReadChannel,
        onBytesWritten: (Long) -> Unit,
        onStats: (SaveStats) -> Unit = {},
        expectedBytes: Long = 0L
    ): Uri? = withContext(Dispatchers.IO) {
        val safeName = sanitizeFileName(fileName)
        val safeMime = UploadRequest.resolveMimeType(null, mimeType.ifBlank { null }, safeName)
        // A full disk must fail before a single byte reaches MediaStore.
        StorageSpace.requireSpace(
            Environment.getExternalStorageDirectory(),
            expectedBytes.coerceAtLeast(0L)
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            saveWithMediaStoreApi29Plus(context, safeName, safeMime) { out ->
                copyWithStats(channel, out, onBytesWritten, onStats)
            }
        } else {
            saveLegacyFile(context, safeName, safeMime) { out ->
                copyWithStats(channel, out, onBytesWritten, onStats)
            }
        }
    }

    /** Saves an already-complete partial upload file directly without a coroutine channel bridge. */
    suspend fun saveIncomingFile(
        context: Context,
        sourceFile: File,
        fileName: String,
        mimeType: String
    ): Uri? = withContext(Dispatchers.IO) {
        val safeName = sanitizeFileName(fileName)
        val safeMime = UploadRequest.resolveMimeType(null, mimeType.ifBlank { null }, safeName)
        StorageSpace.requireSpace(
            Environment.getExternalStorageDirectory(),
            sourceFile.length().coerceAtLeast(0L)
        )

        val copyBlock: suspend (OutputStream) -> Unit = { out ->
            BufferedInputStream(FileInputStream(sourceFile), STREAM_BUFFER_SIZE).use { input ->
                copyStream(input, out)
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            saveWithMediaStoreApi29Plus(context, safeName, safeMime, copyBlock)
        } else {
            saveLegacyFile(context, safeName, safeMime, copyBlock)
        }
    }

    @androidx.annotation.RequiresApi(Build.VERSION_CODES.Q)
    private suspend fun saveWithMediaStoreApi29Plus(
        context: Context,
        fileName: String,
        mimeType: String,
        writer: suspend (OutputStream) -> Unit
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

        val uri = if (collection != MediaStore.Downloads.EXTERNAL_CONTENT_URI) {
            runCatching { resolver.insert(collection, values) }.getOrNull() ?: run {
                val fallbackValues = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                    put(MediaStore.MediaColumns.MIME_TYPE, "application/octet-stream")
                    put(MediaStore.MediaColumns.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/AirBridge")
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
                resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, fallbackValues)
            }
        } else {
            resolver.insert(collection, values)
        } ?: throw IllegalStateException("Gagal membuat entri MediaStore untuk $fileName")

        try {
            resolver.openOutputStream(uri)?.let { raw ->
                BufferedOutputStream(raw, STREAM_BUFFER_SIZE).use { out ->
                    writer(out)
                }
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
        writer: suspend (OutputStream) -> Unit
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

        try {
            FileOutputStream(targetFile).use { raw ->
                BufferedOutputStream(raw, STREAM_BUFFER_SIZE).use { out ->
                    writer(out)
                }
            }
        } catch (e: Exception) {
            runCatching { targetFile.delete() }
            throw e
        }

        MediaScannerConnection.scanFile(
            context,
            arrayOf(targetFile.absolutePath),
            arrayOf(mimeType),
            null
        )
        return Uri.fromFile(targetFile)
    }

    private fun copyStream(input: InputStream, out: OutputStream) {
        val buffer = ByteArray(STREAM_BUFFER_SIZE)
        while (true) {
            val read = input.read(buffer)
            if (read == -1) break
            if (read > 0) out.write(buffer, 0, read)
        }
        out.flush()
    }

    /** Copies the channel while timing the network read and the disk write apart. */
    private suspend fun copyWithStats(
        channel: ByteReadChannel,
        out: OutputStream,
        onBytesWritten: (Long) -> Unit,
        onStats: (SaveStats) -> Unit
    ) {
        val buffer = ByteArray(STREAM_BUFFER_SIZE)
        var bytes = 0L
        var diskWriteMs = 0L
        var networkReadMs = 0L
        while (true) {
            val readStart = System.nanoTime()
            val read = channel.readAvailable(buffer, 0, buffer.size)
            networkReadMs += (System.nanoTime() - readStart) / 1_000_000
            if (read == -1) break
            if (read > 0) {
                val writeStart = System.nanoTime()
                out.write(buffer, 0, read)
                diskWriteMs += (System.nanoTime() - writeStart) / 1_000_000
                bytes += read
                onBytesWritten(read.toLong())
            }
        }
        out.flush()
        onStats(SaveStats(bytes, diskWriteMs, networkReadMs, buffer.size))
    }

    private fun sanitizeFileName(raw: String): String = FileNames.sanitize(raw)
}
