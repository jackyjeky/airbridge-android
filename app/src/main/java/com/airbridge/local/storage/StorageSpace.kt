package com.airbridge.local.storage

import android.os.StatFs
import java.io.File

/** Thrown when the target directory cannot fit an incoming file plus the safety margin. */
class InsufficientStorageException(message: String) : IllegalStateException(message)

/** Free-space checks before writing, with a small safety margin. */
object StorageSpace {
    private const val MARGIN = 64L * 1024 * 1024

    fun availableBytes(dir: File): Long =
        runCatching { StatFs(dir.absolutePath).availableBytes }.getOrDefault(Long.MAX_VALUE)

    /**
     * Pure free-space check: throws [InsufficientStorageException] when
     * [freeBytes] cannot hold [expectedBytes] plus the margin.
     */
    fun checkSpace(freeBytes: Long, expectedBytes: Long = 0L) {
        val needed = expectedBytes.coerceAtLeast(0L) + MARGIN
        if (freeBytes < needed) {
            val freeMb = freeBytes / (1024 * 1024)
            val neededMb = needed / (1024 * 1024)
            throw InsufficientStorageException(
                "Ruang penyimpanan tidak cukup: tersedia $freeMb MB, butuh $neededMb MB."
            )
        }
    }

    /**
     * Throws a clear message when [dir] cannot hold [expectedBytes] plus the
     * margin. A failed query is treated as enough room, not as a refusal.
     */
    fun requireSpace(dir: File, expectedBytes: Long = 0L) {
        checkSpace(availableBytes(dir), expectedBytes)
    }
}
