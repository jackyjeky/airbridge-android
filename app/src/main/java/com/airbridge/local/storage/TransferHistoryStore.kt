package com.airbridge.local.storage

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

/** One finished transfer, as the history list shows it. */
data class TransferRecord(
    val id: String,
    val direction: String, // SENT or RECEIVED
    val type: String, // FILE or TEXT
    val title: String,
    val itemCount: Int,
    val totalBytes: Long,
    val durationMs: Long,
    val avgSpeedBytesPerSec: Long,
    val peerDeviceName: String,
    val timestampMs: Long,
    val contentUri: String? = null,
    val textContent: String? = null
) {
    companion object {
        const val SENT = "SENT"
        const val RECEIVED = "RECEIVED"
        const val FILE = "FILE"
        const val TEXT = "TEXT"
    }
}

/**
 * The last transfers, at most [MAX], in one small JSON file: no Room, no KSP.
 * Every read and write takes the same lock, so the server and the UI can use
 * it from different threads.
 */
class TransferHistoryStore(private val file: File) {

    companion object {
        const val MAX = 50
        const val NAME = "transfer_history.json"

        fun from(context: Context) = TransferHistoryStore(File(context.filesDir, NAME))
    }

    private val lock = Any()

    /** Newest first. A damaged file reads as empty rather than failing. */
    fun load(): List<TransferRecord> = synchronized(lock) {
        if (!file.exists()) return emptyList()
        runCatching {
            val array = JSONArray(file.readText())
            (0 until array.length()).mapNotNull { parse(array.optJSONObject(it)) }
        }.getOrDefault(emptyList())
    }

    /** Adds one record, keeps the newest [MAX] and returns the new list. */
    fun add(record: TransferRecord): List<TransferRecord> = synchronized(lock) {
        val kept = (listOf(record) + load())
            .distinctBy { it.id }
            .sortedByDescending { it.timestampMs }
            .take(MAX)
        save(kept)
        kept
    }

    fun remove(id: String): List<TransferRecord> = synchronized(lock) {
        val kept = load().filter { it.id != id }
        save(kept)
        kept
    }

    fun clear(): List<TransferRecord> = synchronized(lock) {
        save(emptyList())
        emptyList()
    }

    private fun save(records: List<TransferRecord>) {
        val array = JSONArray()
        records.forEach { array.put(toJson(it)) }
        val tmp = File(file.parentFile, "${file.name}.tmp")
        try {
            tmp.writeText(array.toString())
            try {
                Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
            } catch (_: Exception) {
                tmp.copyTo(file, overwrite = true)
                tmp.delete()
            }
        } catch (e: Exception) {
            runCatching { tmp.delete() }
            throw e
        }
    }

    private fun toJson(record: TransferRecord): JSONObject = JSONObject().apply {
        put("id", record.id)
        put("direction", record.direction)
        put("type", record.type)
        put("title", record.title)
        put("itemCount", record.itemCount)
        put("totalBytes", record.totalBytes)
        put("durationMs", record.durationMs)
        put("avgSpeedBytesPerSec", record.avgSpeedBytesPerSec)
        put("peerDeviceName", record.peerDeviceName)
        put("timestampMs", record.timestampMs)
        record.contentUri?.let { put("contentUri", it) }
        record.textContent?.let { put("textContent", it) }
    }

    private fun parse(json: JSONObject?): TransferRecord? {
        if (json == null) return null
        val id = json.optString("id")
        if (id.isEmpty()) return null
        return TransferRecord(
            id = id,
            direction = json.optString("direction", TransferRecord.SENT),
            type = json.optString("type", TransferRecord.FILE),
            title = json.optString("title"),
            itemCount = json.optInt("itemCount", 1),
            totalBytes = json.optLong("totalBytes"),
            durationMs = json.optLong("durationMs"),
            avgSpeedBytesPerSec = json.optLong("avgSpeedBytesPerSec"),
            peerDeviceName = json.optString("peerDeviceName", "Perangkat"),
            timestampMs = json.optLong("timestampMs"),
            contentUri = json.optString("contentUri").takeIf { it.isNotEmpty() },
            textContent = json.optString("textContent").takeIf { it.isNotEmpty() }
        )
    }
}
