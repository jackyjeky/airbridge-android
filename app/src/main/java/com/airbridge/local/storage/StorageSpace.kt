package com.airbridge.local.storage

import android.os.StatFs
import java.io.File

/** Free-space checks before writing, with a small safety margin. */
object StorageSpace {
    private const val MARGIN = 64L * 1024 * 1024

    fun availableBytes(dir: File): Long =
        runCatching { StatFs(dir.absolutePath).availableBytes }.getOrDefault(Long.MAX_VALUE)

    /**
     * Throws a clear message when [dir] cannot hold [expectedBytes] plus the
     * margin. A failed query is treated as enough room, not as a refusal.
     */
    fun requireSpace(dir: File, expectedBytes: Long = 0L) {
        val free = availableBytes(dir)
        val needed = expectedBytes.coerceAtLeast(0L) + MARGIN
        if (free < needed) {
            val freeMb = free / (1024 * 1024)
            val neededMb = needed / (1024 * 1024)
            throw IllegalStateException(
                "Ruang penyimpanan tidak cukup: tersedia $freeMb MB, butuh $neededMb MB."
            )
        }
    }
}
