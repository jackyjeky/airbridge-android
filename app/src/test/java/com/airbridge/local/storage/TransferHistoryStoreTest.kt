package com.airbridge.local.storage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class TransferHistoryStoreTest {

    @get:Rule
    val temp = TemporaryFolder()

    private fun store() = TransferHistoryStore(temp.newFile("history.json"))

    private fun record(index: Int, at: Long = index.toLong()) = TransferRecord(
        id = "id-$index",
        direction = if (index % 2 == 0) TransferRecord.SENT else TransferRecord.RECEIVED,
        type = TransferRecord.FILE,
        title = "file-$index.jpg",
        itemCount = 1,
        totalBytes = 1_000L * index,
        durationMs = 500,
        avgSpeedBytesPerSec = 2_000,
        peerDeviceName = "iPhone",
        timestampMs = at
    )

    @Test
    fun keeps_the_newest_fifty_in_order() {
        val store = store()
        for (index in 1..60) store.add(record(index))
        val kept = store.load()
        assertEquals(TransferHistoryStore.MAX, kept.size)
        assertEquals("id-60", kept.first().id)
        assertEquals("id-11", kept.last().id)
        assertTrue(kept.zipWithNext().all { (a, b) -> a.timestampMs >= b.timestampMs })
    }

    @Test
    fun writes_and_reads_every_field() {
        val store = store()
        val sent = record(3).copy(
            type = TransferRecord.TEXT,
            contentUri = "content://media/1",
            textContent = "https://example.org"
        )
        store.add(sent)
        val back = store.load().single()
        assertEquals(sent, back)
        assertEquals("https://example.org", back.textContent)
        assertEquals("content://media/1", back.contentUri)
    }

    @Test
    fun the_same_id_is_not_stored_twice() {
        val store = store()
        store.add(record(1))
        store.add(record(1, at = 99))
        val kept = store.load()
        assertEquals(1, kept.size)
        // The newer copy wins.
        assertEquals(99, kept.single().timestampMs)
    }

    @Test
    fun removes_one_and_clears_all() {
        val store = store()
        store.add(record(1))
        store.add(record(2))
        assertEquals(listOf("id-2"), store.remove("id-1").map { it.id })
        assertTrue(store.clear().isEmpty())
        assertTrue(store.load().isEmpty())
    }

    @Test
    fun a_damaged_file_reads_as_empty() {
        val file = temp.newFile("broken.json")
        file.writeText("{not json")
        assertTrue(TransferHistoryStore(file).load().isEmpty())
    }

    @Test
    fun atomic_save_leaves_no_temp_file_behind() {
        val file = temp.newFile("atomic.json")
        val historyStore = TransferHistoryStore(file)
        historyStore.add(record(1))
        assertTrue(file.exists())
        assertTrue(
            "leftover temp file found",
            file.parentFile?.listFiles()?.none { it.name == "${file.name}.tmp" } == true
        )
        historyStore.clear()
        assertTrue(
            "leftover temp file found after clear",
            file.parentFile?.listFiles()?.none { it.name == "${file.name}.tmp" } == true
        )
    }
}
