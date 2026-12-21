package com.airbridge.local.server

import android.content.Context
import android.net.Uri
import com.airbridge.local.storage.StorageSpace
import io.ktor.utils.io.ByteReadChannel
import org.json.JSONObject
import java.io.File
import java.io.RandomAccessFile
import java.util.UUID

/** What one chunk write did. */
sealed interface ChunkOutcome {
    data class Written(val uploadedBytes: Long) : ChunkOutcome
    data class Conflict(val message: String) : ChunkOutcome
    data object NotFound : ChunkOutcome
}

/**
 * Partly uploaded files, kept in `cacheDir/partial_uploads/<uploadId>/` so a
 * dropped connection continues where it stopped instead of starting over.
 * One `data.part` grows in order; a small `meta.json` says what it is.
 */
object PartialUploads {
    const val CHUNK_SIZE = 8 * 1024 * 1024
    private const val MAX_AGE_MS = 24L * 60 * 60 * 1000
    private const val META = "meta.json"
    private const val DATA = "data.part"
    private const val BUFFER = 256 * 1024

    private fun root(context: Context) = File(context.cacheDir, "partial_uploads")
    private fun dir(context: Context, id: String) = File(root(context), id)
    private fun data(context: Context, id: String) = File(dir(context, id), DATA)

    /**
     * Starts an upload, or resumes one with the same fingerprint (or the
     * given id). Answers `{ uploadId, uploadedBytes, nextChunkIndex, accepted }`.
     */
    fun init(
        context: Context,
        uploadId: String?,
        fingerprint: String,
        fileName: String,
        mimeType: String,
        totalBytes: Long,
        chunkSize: Int
    ): JSONObject {
        cleanup(context)
        val existing = find(context, uploadId, fingerprint)
        if (existing != null) {
            val uploaded = data(context, existing).length()
            return JSONObject()
                .put("uploadId", existing)
                .put("uploadedBytes", uploaded)
                .put("nextChunkIndex", Resumable.nextChunkIndex(uploaded, chunkSize))
                .put("accepted", true)
        }
        val id = UUID.randomUUID().toString()
        val folder = dir(context, id).apply { mkdirs() }
        JSONObject()
            .put("fingerprint", fingerprint)
            .put("fileName", fileName)
            .put("mimeType", mimeType)
            .put("totalBytes", totalBytes)
            .put("chunkSize", chunkSize)
            .put("createdAt", System.currentTimeMillis())
            .also { File(folder, META).writeText(it.toString()) }
        data(context, id).createNewFile()
        return JSONObject()
            .put("uploadId", id)
            .put("uploadedBytes", 0)
            .put("nextChunkIndex", 0)
            .put("accepted", false)
    }

    private fun find(context: Context, uploadId: String?, fingerprint: String): String? {
        if (!uploadId.isNullOrEmpty()) {
            val meta = meta(context, uploadId)
            if (meta != null && meta.optString("fingerprint") == fingerprint && fresh(meta)) {
                return uploadId
            }
        }
        return root(context).listFiles()?.firstOrNull { folder ->
            val meta = meta(context, folder.name)
            meta != null && meta.optString("fingerprint") == fingerprint && fresh(meta)
        }?.name
    }

    private fun meta(context: Context, id: String): JSONObject? =
        runCatching { JSONObject(File(dir(context, id), META).readText()) }.getOrNull()

    private fun fresh(meta: JSONObject): Boolean =
        System.currentTimeMillis() - meta.optLong("createdAt") < MAX_AGE_MS

    /** Appends chunk [index] at [offset]; only the exact end of the file is taken. */
    suspend fun writeChunk(
        context: Context,
        id: String,
        index: Int,
        offset: Long,
        channel: ByteReadChannel
    ): ChunkOutcome {
        val meta = meta(context, id) ?: return ChunkOutcome.NotFound
        if (!fresh(meta)) {
            dir(context, id).deleteRecursively()
            return ChunkOutcome.NotFound
        }
        val chunkSize = meta.optInt("chunkSize", CHUNK_SIZE)
        val total = meta.optLong("totalBytes")
        val file = data(context, id)
        val expected = file.length()
        if (!Resumable.chunkOffsetAccepted(expected, offset)) {
            return ChunkOutcome.Conflict("Offset $offset, seharusnya $expected")
        }
        if (index != Resumable.nextChunkIndex(expected, chunkSize)) {
            return ChunkOutcome.Conflict("Index $index, seharusnya ${Resumable.nextChunkIndex(expected, chunkSize)}")
        }
        if (expected >= total) return ChunkOutcome.Written(expected)
        try {
            StorageSpace.requireSpace(context.cacheDir, chunkSize.toLong())
        } catch (error: IllegalStateException) {
            return ChunkOutcome.Conflict(error.message ?: "Ruang penyimpanan tidak cukup")
        }
        RandomAccessFile(file, "rw").use { out ->
            out.seek(expected)
            val buffer = ByteArray(BUFFER)
            var room = minOf(chunkSize.toLong(), total - expected)
            while (room > 0L) {
                val read = channel.readAvailable(buffer, 0, minOf(buffer.size.toLong(), room).toInt())
                if (read == -1) break
                if (read > 0) {
                    out.write(buffer, 0, read)
                    room -= read
                }
            }
        }
        return ChunkOutcome.Written(file.length())
    }

    /**
     * Hands the complete file to [save], then removes it. Null when the upload
     * is unknown or shorter than it promised.
     */
    suspend fun complete(
        context: Context,
        id: String,
        save: suspend (File, String, String) -> Uri?
    ): Uri? {
        val meta = meta(context, id) ?: return null
        val file = data(context, id)
        if (file.length() != meta.optLong("totalBytes")) return null
        try {
            StorageSpace.requireSpace(android.os.Environment.getExternalStorageDirectory(), file.length())
        } catch (error: IllegalStateException) {
            return null
        }
        val uri = save(file, meta.optString("fileName"), meta.optString("mimeType"))
        dir(context, id).deleteRecursively()
        return uri
    }

    /** Drops uploads older than a day (also at server start). */
    fun cleanup(context: Context) {
        val now = System.currentTimeMillis()
        root(context).listFiles()?.forEach { folder ->
            val meta = runCatching { JSONObject(File(folder, META).readText()) }.getOrNull()
            if (meta == null || now - meta.optLong("createdAt") > MAX_AGE_MS) folder.deleteRecursively()
        }
    }

    /** Drops every partial upload, when the user ends the session. */
    fun clear(context: Context) {
        root(context).deleteRecursively()
    }
}
