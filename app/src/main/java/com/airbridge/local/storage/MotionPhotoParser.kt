package com.airbridge.local.storage

import android.content.Context
import android.net.Uri
import java.io.EOFException
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.channels.FileChannel

data class MotionPhotoMetadata(
    val isMotionPhoto: Boolean = false,
    val imageByteLength: Long = 0L,
    val videoOffset: Long = 0L,
    val videoByteLength: Long = 0L
) {
    companion object {
        val NONE = MotionPhotoMetadata()
    }
}

internal interface RandomAccessSource {
    val size: Long
    fun readAt(offset: Long, buffer: ByteArray, length: Int): Int
}

/**
 * Detects Android Motion Photos (Google/Xiaomi/Samsung JPEG + appended MP4)
 * without copying or duplicating the source file.
 */
object MotionPhotoParser {

    internal const val MAX_XMP_HEADER_BYTES = 64 * 1024
    internal const val MAX_TAIL_SCAN_BYTES = 15L * 1024 * 1024
    internal const val MIN_IMAGE_BYTES = 1024L
    internal const val SCAN_CHUNK_BYTES = 256 * 1024

    private const val OVERLAP_BYTES = 16
    private const val MIN_FTYP_SIZE = 16L
    private const val MAX_FTYP_SIZE = 512L

    private val FTYP_MAGIC = byteArrayOf('f'.code.toByte(), 't'.code.toByte(), 'y'.code.toByte(), 'p'.code.toByte())
    private val MOTION_PHOTO_DATA_MARKER = "MotionPhoto_Data".toByteArray(Charsets.US_ASCII)

    private val HEIF_STILL_BRANDS = setOf("heic", "heix", "mif1", "msf1")
    private val VALID_NEXT_BOXES = setOf(
        "moov", "mdat", "free", "wide", "skip", "uuid", "meta", "pdin", "styp"
    )

    private val CONTAINER_ITEM_ELEMENT_REGEX = Regex(
        """<Container:Item\b([^>]*)>(.*?)</Container:Item>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val CONTAINER_ITEM_SELF_REGEX = Regex(
        """<Container:Item\b([^>]*)/?>""",
        RegexOption.IGNORE_CASE
    )
    private val RDF_LI_BLOCK_REGEX = Regex(
        """<rdf:li\b([^>]*)>(.*?)</rdf:li>""",
        setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )
    private val RDF_LI_SELF_REGEX = Regex(
        """<rdf:li\b([^>]*)/>""",
        RegexOption.IGNORE_CASE
    )
    private val ITEM_SEMANTIC_ATTR_REGEX = Regex(
        """\bItem:Semantic\s*=\s*(["'])(.*?)\1""",
        RegexOption.IGNORE_CASE
    )
    private val ITEM_SEMANTIC_ELEM_REGEX = Regex(
        """<Item:Semantic[^>]*>\s*([^<\s]+)\s*</Item:Semantic>""",
        RegexOption.IGNORE_CASE
    )
    private val ITEM_LENGTH_ATTR_REGEX = Regex(
        """\bItem:Length\s*=\s*(["'])(\d+)\1""",
        RegexOption.IGNORE_CASE
    )
    private val ITEM_LENGTH_ELEM_REGEX = Regex(
        """<Item:Length[^>]*>\s*(\d+)\s*</Item:Length>""",
        RegexOption.IGNORE_CASE
    )
    private val MICRO_VIDEO_FLAG_ATTR_REGEX = Regex(
        """\bGCamera:MicroVideo\s*=\s*(["'])(\d+)\1""",
        RegexOption.IGNORE_CASE
    )
    private val MICRO_VIDEO_FLAG_ELEM_REGEX = Regex(
        """<GCamera:MicroVideo[^>]*>\s*(\d+)\s*</GCamera:MicroVideo>""",
        RegexOption.IGNORE_CASE
    )
    private val MICRO_VIDEO_OFFSET_ATTR_REGEX = Regex(
        """\bGCamera:MicroVideoOffset\s*=\s*(["'])(\d+)\1""",
        RegexOption.IGNORE_CASE
    )
    private val MICRO_VIDEO_OFFSET_ELEM_REGEX = Regex(
        """<GCamera:MicroVideoOffset[^>]*>\s*(\d+)\s*</GCamera:MicroVideoOffset>""",
        RegexOption.IGNORE_CASE
    )

    private data class DirectoryItem(
        val semantic: String?,
        val length: Long?
    )

    fun isJpegCandidate(name: String, mimeType: String): Boolean =
        mimeType.equals("image/jpeg", ignoreCase = true) ||
            name.endsWith(".jpg", ignoreCase = true) ||
            name.endsWith(".jpeg", ignoreCase = true)

    fun parse(context: Context, uri: Uri, declaredSize: Long): MotionPhotoMetadata {
        val resolver = context.contentResolver
        val pfd = runCatching { resolver.openFileDescriptor(uri, "r") }.getOrNull()
        if (pfd != null) {
            try {
                FileInputStream(pfd.fileDescriptor).use { fis ->
                    val channel = fis.channel
                    val totalSize = pfd.statSize.takeIf { it > 0L }
                        ?: runCatching { channel.size() }.getOrDefault(declaredSize)
                    if (totalSize > MIN_IMAGE_BYTES + 16L) {
                        val source = FileChannelSource(channel, totalSize)
                        val probe = runCatching { parse(source) }
                        if (probe.isSuccess) return probe.getOrThrow()
                    } else {
                        return MotionPhotoMetadata.NONE
                    }
                }
            } catch (_: Exception) {
                // Fall back to stream scanning when the provider descriptor is non-seekable.
            } finally {
                runCatching { pfd.close() }
            }
        }
        return runCatching { parseFromStream(resolver.openInputStream(uri), declaredSize) }
            .getOrDefault(MotionPhotoMetadata.NONE)
    }

    fun parse(file: File): MotionPhotoMetadata {
        if (!file.isFile || file.length() <= MIN_IMAGE_BYTES + 16L) return MotionPhotoMetadata.NONE
        return runCatching {
            RandomAccessFile(file, "r").use { raf ->
                parse(RandomAccessFileSource(raf))
            }
        }.getOrDefault(MotionPhotoMetadata.NONE)
    }

    internal fun parse(source: RandomAccessSource): MotionPhotoMetadata {
        val fileSize = source.size
        if (fileSize <= MIN_IMAGE_BYTES + 16L) return MotionPhotoMetadata.NONE

        val headerLen = minOf(fileSize, MAX_XMP_HEADER_BYTES.toLong()).toInt()
        val header = ByteArray(headerLen)
        val headerRead = readFullyAt(source, 0L, header, headerLen)
        if (headerRead < 2 || !isJpegHeader(header)) return MotionPhotoMetadata.NONE

        val xmpText = String(header, 0, headerRead, Charsets.ISO_8859_1)
        parseFromXmp(xmpText, source)?.let { return it }

        return scanTailForIsoBmff(source) ?: MotionPhotoMetadata.NONE
    }

    private fun parseFromStream(input: InputStream?, declaredSize: Long): MotionPhotoMetadata {
        if (input == null || declaredSize <= MIN_IMAGE_BYTES + 16L) return MotionPhotoMetadata.NONE
        input.use { stream ->
            val headerLen = minOf(declaredSize, MAX_XMP_HEADER_BYTES.toLong()).toInt()
            val header = ByteArray(headerLen)
            val headerRead = readUpTo(stream, header, headerLen)
            if (headerRead < 2 || !isJpegHeader(header)) return MotionPhotoMetadata.NONE

            val xmpText = String(header, 0, headerRead, Charsets.ISO_8859_1)
            val scanStart = maxOf(MIN_IMAGE_BYTES + 1L, declaredSize - MAX_TAIL_SCAN_BYTES)
            val effectiveTailStart = scanStart
            // Keep only the bounded tail window when stream seeking is unavailable.
            val tailSize = (declaredSize - effectiveTailStart).toInt()
            if (tailSize <= 0 || effectiveTailStart > declaredSize) return MotionPhotoMetadata.NONE
            if (effectiveTailStart < headerRead.toLong()) {
                val tail = ByteArray(tailSize)
                val fromHeader = headerRead - effectiveTailStart.toInt()
                System.arraycopy(header, effectiveTailStart.toInt(), tail, 0, fromHeader)
                readUpTo(stream, tail, tailSize - fromHeader, fromHeader)
                val memSource = MemoryWindowSource(header, headerRead, effectiveTailStart, tail, declaredSize)
                parseFromXmp(xmpText, memSource)?.let { return it }
                return scanTailForIsoBmff(memSource) ?: MotionPhotoMetadata.NONE
            }

            if (!skipFully(stream, effectiveTailStart - headerRead.toLong())) {
                return MotionPhotoMetadata.NONE
            }
            val tail = ByteArray(tailSize)
            val got = readUpTo(stream, tail, tailSize)
            if (got <= 0) return MotionPhotoMetadata.NONE
            val memSource = MemoryWindowSource(header, headerRead, effectiveTailStart, tail.copyOf(got), declaredSize)
            parseFromXmp(xmpText, memSource)?.let { return it }
            return scanTailForIsoBmff(memSource) ?: MotionPhotoMetadata.NONE
        }
    }

    private fun parseFromXmp(xmpText: String, source: RandomAccessSource): MotionPhotoMetadata? {
        for ((offset, videoLen) in collectXmpCandidates(xmpText, source.size)) {
            validateCandidate(source, offset, videoLen)?.let { return it }
        }
        return null
    }

    private fun collectXmpCandidates(xmpText: String, fileSize: Long): List<Pair<Long, Long>> {
        val candidates = mutableListOf<Pair<Long, Long>>()

        val items = parseDirectoryItems(xmpText)
        val motionIdx = items.indexOfFirst { it.semantic.equals("MotionPhoto", ignoreCase = true) }
        if (motionIdx >= 0) {
            val videoLen = items[motionIdx].length ?: 0L
            if (videoLen > 0L) {
                val trailingLen = items
                    .drop(motionIdx + 1)
                    .mapNotNull { it.length }
                    .filter { it > 0L }
                    .sum()
                if (trailingLen > 0L) {
                    candidates.add((fileSize - videoLen - trailingLen) to videoLen)
                }
                candidates.add((fileSize - videoLen) to videoLen)
            }
        }

        val microVideoFlag = MICRO_VIDEO_FLAG_ATTR_REGEX.find(xmpText)?.groupValues?.get(2)
            ?: MICRO_VIDEO_FLAG_ELEM_REGEX.find(xmpText)?.groupValues?.get(1)
        if (microVideoFlag != "0") {
            val microOffset = MICRO_VIDEO_OFFSET_ATTR_REGEX.find(xmpText)?.groupValues?.get(2)?.toLongOrNull()
                ?: MICRO_VIDEO_OFFSET_ELEM_REGEX.find(xmpText)?.groupValues?.get(1)?.toLongOrNull()
                ?: 0L
            if (microOffset > 0L) {
                candidates.add((fileSize - microOffset) to microOffset)
            }
        }

        return candidates.distinct()
    }

    private fun parseDirectoryItems(xmpText: String): List<DirectoryItem> {
        val elementMatches = CONTAINER_ITEM_ELEMENT_REGEX.findAll(xmpText).toList()
        if (elementMatches.isNotEmpty()) {
            return elementMatches.map { match ->
                parseItemText(match.groupValues[1] + " " + match.groupValues[2])
            }
        }

        val selfMatches = CONTAINER_ITEM_SELF_REGEX.findAll(xmpText).toList()
        if (selfMatches.isNotEmpty()) {
            return selfMatches.map { match -> parseItemText(match.groupValues[1]) }
        }

        val liBlockMatches = RDF_LI_BLOCK_REGEX.findAll(xmpText).toList()
        if (liBlockMatches.isNotEmpty()) {
            return liBlockMatches.map { match ->
                parseItemText(match.groupValues[1] + " " + match.groupValues[2])
            }
        }

        val liSelfMatches = RDF_LI_SELF_REGEX.findAll(xmpText).toList()
        if (liSelfMatches.isNotEmpty()) {
            return liSelfMatches.map { match -> parseItemText(match.groupValues[1]) }
        }

        // Fallback if XMP contains a bare Item:Semantic + Item:Length pair without wrapper tags.
        val semantic = ITEM_SEMANTIC_ATTR_REGEX.find(xmpText)?.groupValues?.get(2)
            ?: ITEM_SEMANTIC_ELEM_REGEX.find(xmpText)?.groupValues?.get(1)
        val length = ITEM_LENGTH_ATTR_REGEX.find(xmpText)?.groupValues?.get(2)?.toLongOrNull()
            ?: ITEM_LENGTH_ELEM_REGEX.find(xmpText)?.groupValues?.get(1)?.toLongOrNull()
        return if (semantic != null && length != null) listOf(DirectoryItem(semantic, length)) else emptyList()
    }

    private fun parseItemText(text: String): DirectoryItem {
        val semantic = ITEM_SEMANTIC_ATTR_REGEX.find(text)?.groupValues?.get(2)
            ?: ITEM_SEMANTIC_ELEM_REGEX.find(text)?.groupValues?.get(1)
        val length = ITEM_LENGTH_ATTR_REGEX.find(text)?.groupValues?.get(2)?.toLongOrNull()
            ?: ITEM_LENGTH_ELEM_REGEX.find(text)?.groupValues?.get(1)?.toLongOrNull()
        return DirectoryItem(semantic, length)
    }

    private fun scanTailForIsoBmff(source: RandomAccessSource): MotionPhotoMetadata? {
        val fileSize = source.size
        val scanStart = maxOf(MIN_IMAGE_BYTES + 1L, fileSize - MAX_TAIL_SCAN_BYTES)
        if (scanStart >= fileSize - MIN_FTYP_SIZE) return null

        val buffer = ByteArray(SCAN_CHUNK_BYTES)
        var chunkBase = scanStart
        while (chunkBase < fileSize) {
            val want = minOf(buffer.size.toLong(), fileSize - chunkBase).toInt()
            val got = readFullyAt(source, chunkBase, buffer, want)
            if (got < 8) break

            val limit = got - 8
            for (i in 0..limit) {
                if (!matchesFtyp(buffer, i)) continue
                val pos = chunkBase + i
                val remaining = fileSize - pos
                if (pos <= MIN_IMAGE_BYTES || remaining < MIN_FTYP_SIZE + 8L) continue

                val boxSize = readUint32BE(buffer, i)
                if (boxSize !in MIN_FTYP_SIZE..MAX_FTYP_SIZE || boxSize % 4L != 0L) continue
                if (boxSize + 8L > remaining) continue

                if (!hasValidIsoBmffVideoHeader(source, pos, remaining)) continue
                val imageLen = adjustImageEnd(source, pos)
                val videoLen = fileSize - pos
                if (imageLen > MIN_IMAGE_BYTES && videoLen > 0L) {
                    return MotionPhotoMetadata(
                        isMotionPhoto = true,
                        imageByteLength = imageLen,
                        videoOffset = pos,
                        videoByteLength = videoLen
                    )
                }
            }

            if (chunkBase + got >= fileSize) break
            val step = got - OVERLAP_BYTES
            if (step <= 0) break
            chunkBase += step
        }
        return null
    }

    private fun validateCandidate(
        source: RandomAccessSource,
        videoOffset: Long,
        videoLen: Long
    ): MotionPhotoMetadata? {
        val fileSize = source.size
        if (videoLen <= 0L || videoOffset <= MIN_IMAGE_BYTES || videoOffset > fileSize - videoLen) {
            return null
        }
        if (!hasValidIsoBmffVideoHeader(source, videoOffset, videoLen)) {
            return null
        }
        val imageLen = adjustImageEnd(source, videoOffset)
        if (imageLen <= MIN_IMAGE_BYTES) return null
        return MotionPhotoMetadata(
            isMotionPhoto = true,
            imageByteLength = imageLen,
            videoOffset = videoOffset,
            videoByteLength = videoLen
        )
    }

    private fun hasValidIsoBmffVideoHeader(
        source: RandomAccessSource,
        offset: Long,
        availableBytes: Long
    ): Boolean {
        if (availableBytes < MIN_FTYP_SIZE + 8L) return false
        val probeLen = minOf(availableBytes, MAX_FTYP_SIZE + 8L).toInt()
        val buf = ByteArray(probeLen)
        val read = readFullyAt(source, offset, buf, probeLen)
        if (read < MIN_FTYP_SIZE.toInt()) return false
        if (!matchesFtyp(buf, 0)) return false

        val boxSize = readUint32BE(buf, 0)
        if (boxSize !in MIN_FTYP_SIZE..MAX_FTYP_SIZE || boxSize % 4L != 0L) return false
        if (boxSize + 8L > availableBytes) return false

        if (!isPrintableAscii(buf, 8, 4)) return false
        val majorBrand = String(buf, 8, 4, Charsets.US_ASCII).lowercase()
        if (majorBrand in HEIF_STILL_BRANDS) return false

        val nextBoxType = if (boxSize + 8L <= read) {
            val start = boxSize.toInt() + 4
            if (!isPrintableAscii(buf, start, 4)) return false
            String(buf, start, 4, Charsets.US_ASCII)
        } else {
            val nextHeader = ByteArray(8)
            val nextRead = readFullyAt(source, offset + boxSize, nextHeader, 8)
            if (nextRead < 8 || !isPrintableAscii(nextHeader, 4, 4)) return false
            String(nextHeader, 4, 4, Charsets.US_ASCII)
        }
        return nextBoxType in VALID_NEXT_BOXES
    }

    private fun adjustImageEnd(source: RandomAccessSource, videoOffset: Long): Long {
        val markerLen = MOTION_PHOTO_DATA_MARKER.size
        if (videoOffset <= markerLen.toLong()) return videoOffset
        val tail = ByteArray(markerLen)
        val read = readFullyAt(source, videoOffset - markerLen, tail, markerLen)
        return if (read == markerLen && tail.contentEquals(MOTION_PHOTO_DATA_MARKER)) {
            videoOffset - markerLen
        } else {
            videoOffset
        }
    }

    private fun isJpegHeader(bytes: ByteArray): Boolean =
        bytes.size >= 2 && bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte()

    private fun matchesFtyp(buf: ByteArray, sizeStart: Int): Boolean =
        buf[sizeStart + 4] == FTYP_MAGIC[0] &&
            buf[sizeStart + 5] == FTYP_MAGIC[1] &&
            buf[sizeStart + 6] == FTYP_MAGIC[2] &&
            buf[sizeStart + 7] == FTYP_MAGIC[3]

    private fun readUint32BE(buf: ByteArray, offset: Int): Long =
        ((buf[offset].toLong() and 0xFFL) shl 24) or
            ((buf[offset + 1].toLong() and 0xFFL) shl 16) or
            ((buf[offset + 2].toLong() and 0xFFL) shl 8) or
            (buf[offset + 3].toLong() and 0xFFL)

    private fun isPrintableAscii(buf: ByteArray, offset: Int, length: Int): Boolean {
        for (i in offset until (offset + length)) {
            val b = buf[i].toInt() and 0xFF
            if (b < 0x20 || b > 0x7E) return false
        }
        return true
    }

    private fun readFullyAt(source: RandomAccessSource, offset: Long, buffer: ByteArray, length: Int): Int {
        if (offset < 0L || length <= 0) return 0
        val got = source.readAt(offset, buffer, length)
        return got.coerceAtLeast(0)
    }

    private fun readUpTo(stream: InputStream, target: ByteArray, maxBytes: Int, startOffset: Int = 0): Int {
        var total = 0
        while (total < maxBytes) {
            val read = stream.read(target, startOffset + total, maxBytes - total)
            if (read <= 0) break
            total += read
        }
        return total
    }

    private fun skipFully(stream: InputStream, bytes: Long): Boolean {
        var remaining = bytes
        while (remaining > 0L) {
            val skipped = stream.skip(remaining)
            if (skipped > 0L) {
                remaining -= skipped
            } else {
                if (stream.read() == -1) return false
                remaining -= 1L
            }
        }
        return true
    }

    private class FileChannelSource(
        private val channel: FileChannel,
        override val size: Long
    ) : RandomAccessSource {
        override fun readAt(offset: Long, buffer: ByteArray, length: Int): Int {
            if (offset >= size || length <= 0) return 0
            val want = minOf(length.toLong(), size - offset).toInt()
            val byteBuffer = ByteBuffer.wrap(buffer, 0, want)
            var pos = offset
            var total = 0
            while (byteBuffer.hasRemaining()) {
                val read = channel.read(byteBuffer, pos)
                if (read <= 0) break
                pos += read
                total += read
            }
            return total
        }
    }

    private class RandomAccessFileSource(
        private val raf: RandomAccessFile
    ) : RandomAccessSource {
        override val size: Long = raf.length()

        override fun readAt(offset: Long, buffer: ByteArray, length: Int): Int {
            if (offset >= size || length <= 0) return 0
            raf.seek(offset)
            val want = minOf(length.toLong(), size - offset).toInt()
            var total = 0
            while (total < want) {
                val read = try {
                    raf.read(buffer, total, want - total)
                } catch (_: EOFException) {
                    -1
                }
                if (read <= 0) break
                total += read
            }
            return total
        }
    }

    private class MemoryWindowSource(
        private val header: ByteArray,
        private val headerLen: Int,
        private val tailStart: Long,
        private val tail: ByteArray,
        override val size: Long
    ) : RandomAccessSource {
        override fun readAt(offset: Long, buffer: ByteArray, length: Int): Int {
            if (offset < 0L || length <= 0) return 0
            return when {
                offset < headerLen.toLong() -> {
                    val count = minOf(length, headerLen - offset.toInt())
                    System.arraycopy(header, offset.toInt(), buffer, 0, count)
                    count
                }
                offset >= tailStart && offset < tailStart + tail.size -> {
                    val rel = (offset - tailStart).toInt()
                    val count = minOf(length, tail.size - rel)
                    System.arraycopy(tail, rel, buffer, 0, count)
                    count
                }
                else -> 0
            }
        }
    }
}
