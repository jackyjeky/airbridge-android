package com.airbridge.local.server

import android.content.Context
import android.net.Uri
import com.airbridge.local.model.StreamBuffers
import com.airbridge.local.storage.SafePaths
import com.airbridge.local.storage.StorageSpace
import io.ktor.utils.io.ByteReadChannel
import org.json.JSONObject
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger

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
 *
 * The upload id is always made here, never taken from the client as a path:
 * a client id is only honoured when it is a UUID this process registered.
 */
object PartialUploads {
    const val CHUNK_SIZE = 8 * 1024 * 1024
    private const val MAX_AGE_MS = 24L * 60 * 60 * 1000
    private const val MAX_PARALLEL_WRITES = 2
    private const val META = "meta.json"
    private const val DATA = "data.part"
    private const val BUFFER = StreamBuffers.UPLOAD_BYTES
    private val UUID_PATTERN =
        Regex("^[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}$")

    /** Uploads this process knows, by their server-made id. */
    private val live = ConcurrentHashMap<String, File>()
    private val activeWrites = AtomicInteger(0)

    private fun root(context: Context) = File(context.cacheDir, "partial_uploads")
    private fun dir(context: Context, id: String): File = SafePaths.resolveSafeChildFile(root(context), id)
    private fun data(context: Context, id: String): File = SafePaths.resolveSafeChildFile(dir(context, id), DATA)

    /**
     * Starts an upload, or resumes one with the same fingerprint (or the
     * given id, if it is a UUID this server made). Answers
     * `{ uploadId, uploadedBytes, nextChunkIndex, accepted }`.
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
        live[id] = folder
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
        // A client id is only a lookup key: it must be a UUID and already known.
        if (!uploadId.isNullOrEmpty() && UUID_PATTERN.matches(uploadId)) {
            val meta = meta(context, uploadId)
            if (meta != null && meta.optString("fingerprint") == fingerprint && fresh(meta)) {
                live[uploadId] = dir(context, uploadId)
                return uploadId
            }
        }
        val found = root(context).listFiles()?.firstOrNull { folder ->
            if (!UUID_PATTERN.matches(folder.name)) return@firstOrNull false
            val meta = meta(context, folder.name)
            meta != null && meta.optString("fingerprint") == fingerprint && fresh(meta)
        }?.name ?: return null
        live[found] = dir(context, found)
        return found
    }

    private fun meta(context: Context, id: String): JSONObject? {
        if (!UUID_PATTERN.matches(id)) return null
        return runCatching {
            JSONObject(SafePaths.resolveSafeChildFile(dir(context, id), META).readText())
        }.getOrNull()
    }

    private fun fresh(meta: JSONObject): Boolean =
        System.currentTimeMillis() - meta.optLong("createdAt") < MAX_AGE_MS

    /** Appends chunk [index] at [offset]; only the exact end of the file is taken. */
    suspend fun writeChunk(
        context: Context,
        id: String,
        index: Int,
        offset: Long,
        channel: ByteReadChannel,
        lang: String = WebLanguage.EN,
        onProgress: (Int) -> Unit = {}
    ): ChunkOutcome {
        if (!UUID_PATTERN.matches(id)) return ChunkOutcome.NotFound
        val folder = live[id] ?: return ChunkOutcome.NotFound
        val meta = meta(context, id) ?: return ChunkOutcome.NotFound
        if (!fresh(meta)) {
            folder.deleteRecursively()
            live.remove(id)
            return ChunkOutcome.NotFound
        }
        val chunkSize = meta.optInt("chunkSize", CHUNK_SIZE)
        val total = meta.optLong("totalBytes")
        val file = SafePaths.resolveSafeChildFile(folder, DATA)
        val expected = file.length()
        if (offset < 0L || chunkSize <= 0) {
            return ChunkOutcome.Conflict(
                WebLanguage.text(lang, "Invalid chunk offset or size", "Offset atau ukuran chunk tidak valid")
            )
        }
        if (!Resumable.chunkOffsetAccepted(expected, offset)) {
            return ChunkOutcome.Conflict(
                WebLanguage.text(lang, "Offset $offset, expected $expected", "Offset $offset, seharusnya $expected")
            )
        }
        if (index != Resumable.nextChunkIndex(expected, chunkSize)) {
            val next = Resumable.nextChunkIndex(expected, chunkSize)
            return ChunkOutcome.Conflict(
                WebLanguage.text(lang, "Index $index, expected $next", "Index $index, seharusnya $next")
            )
        }
        if (expected >= total) return ChunkOutcome.Written(expected)
        if (activeWrites.incrementAndGet() > MAX_PARALLEL_WRITES) {
            activeWrites.decrementAndGet()
            return ChunkOutcome.Conflict(
                WebLanguage.text(lang, "Too many concurrent uploads", "Terlalu banyak upload bersamaan")
            )
        }
        try {
            StorageSpace.requireSpace(context.cacheDir, chunkSize.toLong())
            BufferedOutputStream(FileOutputStream(file, true), BUFFER).use { out ->
                val buffer = ByteArray(BUFFER)
                var room = minOf(chunkSize.toLong(), total - expected)
                while (room > 0L) {
                    val read = channel.readAvailable(buffer, 0, minOf(buffer.size.toLong(), room).toInt())
                    if (read == -1) break
                    if (read > 0) {
                        out.write(buffer, 0, read)
                        room -= read
                        onProgress(read)
                    }
                }
                out.flush()
            }
        } catch (_: IllegalStateException) {
            return ChunkOutcome.Conflict(
                WebLanguage.text(lang, "Not enough storage space", "Ruang penyimpanan tidak cukup")
            )
        } finally {
            activeWrites.decrementAndGet()
        }
        return ChunkOutcome.Written(file.length())
    }

    /**
     * Hands the complete file to [save], then removes it. Null when the upload
     * is unknown, shorter than it promised, or the disk is full.
     */
    suspend fun complete(
        context: Context,
        id: String,
        save: suspend (File, String, String) -> Uri?
    ): Uri? {
        if (!UUID_PATTERN.matches(id)) return null
        val folder = live[id] ?: return null
        val meta = meta(context, id) ?: return null
        val file = SafePaths.resolveSafeChildFile(folder, DATA)
        if (file.length() != meta.optLong("totalBytes")) return null
        try {
            StorageSpace.requireSpace(android.os.Environment.getExternalStorageDirectory(), file.length())
        } catch (_: IllegalStateException) {
            return null
        }
        val uri = save(file, meta.optString("fileName"), meta.optString("mimeType"))
        folder.deleteRecursively()
        live.remove(id)
        return uri
    }

    /** Drops uploads older than a day (also at server start). */
    fun cleanup(context: Context) {
        val now = System.currentTimeMillis()
        val base = root(context)
        base.listFiles()?.forEach { folder ->
            if (!UUID_PATTERN.matches(folder.name)) {
                runCatching { folder.deleteRecursively() }
                return@forEach
            }
            val meta = runCatching { JSONObject(File(folder, META).readText()) }.getOrNull()
            if (meta == null || now - meta.optLong("createdAt") > MAX_AGE_MS) {
                runCatching { folder.deleteRecursively() }
                live.remove(folder.name)
            }
        }
    }

    /** Drops every partial upload, when the user ends the session. */
    fun clear(context: Context) {
        root(context).deleteRecursively()
        live.clear()
    }
}
