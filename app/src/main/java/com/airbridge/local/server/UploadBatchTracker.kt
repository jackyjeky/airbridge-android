package com.airbridge.local.server

/**
 * Tracks incoming upload batch progress and prevents duplicate completion when
 * chunked uploads finalize per file before the browser sends `/api/upload/complete`.
 */
class UploadBatchTracker {

    sealed interface ChunkProgress {
        data class InProgress(val completed: Int, val expected: Int) : ChunkProgress
        data class BatchFinished(val completed: Int, val expected: Int) : ChunkProgress
        data object AlreadyFinished : ChunkProgress
    }

    private data class Entry(
        val expected: Int,
        var completed: Int = 0,
        var finished: Boolean = false
    )

    private val entries = mutableMapOf<String, Entry>()

    @Synchronized
    fun register(transferId: String, expectedFiles: Int) {
        entries[transferId] = Entry(expected = expectedFiles.coerceAtLeast(1))
    }

    @Synchronized
    fun onChunkFileCompleted(transferId: String): ChunkProgress {
        val entry = entries.getOrPut(transferId) { Entry(expected = 1) }
        if (entry.finished) return ChunkProgress.AlreadyFinished
        entry.completed += 1
        return if (entry.completed >= entry.expected) {
            entry.finished = true
            ChunkProgress.BatchFinished(entry.completed, entry.expected)
        } else {
            ChunkProgress.InProgress(entry.completed, entry.expected)
        }
    }

    /** Counts a non-chunked file saved as part of a batch; explicit complete still closes it. */
    @Synchronized
    fun onSingleFileSaved(transferId: String): ChunkProgress {
        val entry = entries.getOrPut(transferId) { Entry(expected = 1) }
        if (entry.finished) return ChunkProgress.AlreadyFinished
        entry.completed += 1
        return ChunkProgress.InProgress(entry.completed, entry.expected)
    }

    @Synchronized
    fun onExplicitComplete(transferId: String): Boolean {
        if (transferId.isBlank()) {
            val hasFinished = entries.values.any { it.finished }
            val hasUnfinished = entries.values.any { !it.finished }
            if (hasFinished && !hasUnfinished) return false
            entries.values.forEach { it.finished = true }
            return true
        }
        val entry = entries[transferId]
        if (entry != null && entry.finished) return false
        if (entry != null) {
            entry.finished = true
        } else {
            entries[transferId] = Entry(expected = 1, completed = 1, finished = true)
        }
        return true
    }

    @Synchronized
    fun reset() {
        entries.clear()
    }
}
