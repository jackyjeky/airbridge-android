package com.airbridge.local.storage

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

class MotionPhotoParserTest {

    private class ByteArraySource(private val data: ByteArray) : RandomAccessSource {
        override val size: Long = data.size.toLong()
        override fun readAt(offset: Long, buffer: ByteArray, length: Int): Int {
            if (offset < 0L || offset >= data.size || length <= 0) return 0
            val count = minOf(length, data.size - offset.toInt())
            System.arraycopy(data, offset.toInt(), buffer, 0, count)
            return count
        }
    }

    private fun jpegBytes(totalLength: Int, xmp: String? = null, trailer: ByteArray? = null): ByteArray {
        val out = ByteArrayOutputStream()
        // SOI
        out.write(0xFF)
        out.write(0xD8)
        if (xmp != null) {
            val payload = "http://ns.adobe.com/xap/1.0/\u0000$xmp".toByteArray(Charsets.ISO_8859_1)
            val segLen = payload.size + 2
            out.write(0xFF)
            out.write(0xE1)
            out.write((segLen ushr 8) and 0xFF)
            out.write(segLen and 0xFF)
            out.write(payload)
        }
        val reserved = trailer?.size ?: 0
        while (out.size() + reserved < totalLength - 2) {
            out.write(0x11)
        }
        // EOI
        out.write(0xFF)
        out.write(0xD9)
        if (trailer != null) {
            out.write(trailer)
        }
        return out.toByteArray()
    }

    private fun mp4Box(type: String, payload: ByteArray): ByteArray {
        val buf = ByteBuffer.allocate(8 + payload.size).order(ByteOrder.BIG_ENDIAN)
        buf.putInt(8 + payload.size)
        buf.put(type.toByteArray(Charsets.US_ASCII))
        buf.put(payload)
        return buf.array()
    }

    private fun minimalMp4(majorBrand: String = "isom", nextBox: String = "moov", bodySize: Int = 64): ByteArray {
        val ftypPayload = ByteArrayOutputStream().apply {
            write(majorBrand.toByteArray(Charsets.US_ASCII))
            write(byteArrayOf(0, 0, 2, 0))
            write("isom".toByteArray(Charsets.US_ASCII))
            write("mp42".toByteArray(Charsets.US_ASCII))
        }.toByteArray()
        val out = ByteArrayOutputStream()
        out.write(mp4Box("ftyp", ftypPayload))
        out.write(mp4Box(nextBox, ByteArray(bodySize) { 0x42 }))
        return out.toByteArray()
    }

    @Test
    fun parses_xmp_v2_motion_photo_attributes_in_any_order() {
        val video = minimalMp4("mp42", "moov", 120)
        val xmpAttrOrder1 = """<x:xmpmeta><Container:Directory><rdf:Seq><rdf:li><Container:Item Item:Semantic="Primary" Item:Mime="image/jpeg"/></rdf:li><rdf:li><Container:Item Item:Semantic="MotionPhoto" Item:Mime="video/mp4" Item:Length="${video.size}"/></rdf:li></rdf:Seq></Container:Directory></x:xmpmeta>"""
        val jpeg1 = jpegBytes(2048, xmpAttrOrder1)
        val meta1 = MotionPhotoParser.parse(ByteArraySource(jpeg1 + video))
        assertTrue(meta1.isMotionPhoto)
        assertEquals(jpeg1.size.toLong(), meta1.imageByteLength)
        assertEquals(jpeg1.size.toLong(), meta1.videoOffset)
        assertEquals(video.size.toLong(), meta1.videoByteLength)

        val xmpAttrOrder2 = """<x:xmpmeta><Container:Directory><rdf:Seq><rdf:li><Container:Item Item:Length="${video.size}" Item:Semantic='MotionPhoto'/></rdf:li></rdf:Seq></Container:Directory></x:xmpmeta>"""
        val jpeg2 = jpegBytes(2048, xmpAttrOrder2)
        val meta2 = MotionPhotoParser.parse(ByteArraySource(jpeg2 + video))
        assertTrue(meta2.isMotionPhoto)
        assertEquals(jpeg2.size.toLong(), meta2.videoOffset)
        assertEquals(video.size.toLong(), meta2.videoByteLength)
    }

    @Test
    fun parses_xmp_v2_element_form_and_trailing_gainmap() {
        val video = minimalMp4("isom", "mdat", 96)
        val gainMap = ByteArray(200) { 0x7F }
        val xmp = """
            <Container:Directory>
              <rdf:Seq>
                <rdf:li>
                  <Container:Item>
                    <Item:Semantic>Primary</Item:Semantic>
                    <Item:Mime>image/jpeg</Item:Mime>
                  </Container:Item>
                </rdf:li>
                <rdf:li>
                  <Container:Item>
                    <Item:Semantic>MotionPhoto</Item:Semantic>
                    <Item:Length>${video.size}</Item:Length>
                  </Container:Item>
                </rdf:li>
                <rdf:li>
                  <Container:Item>
                    <Item:Semantic>GainMap</Item:Semantic>
                    <Item:Length>${gainMap.size}</Item:Length>
                  </Container:Item>
                </rdf:li>
              </rdf:Seq>
            </Container:Directory>
        """.trimIndent()
        val jpeg = jpegBytes(2500, xmp)
        val full = jpeg + video + gainMap
        val meta = MotionPhotoParser.parse(ByteArraySource(full))
        assertTrue(meta.isMotionPhoto)
        assertEquals(jpeg.size.toLong(), meta.imageByteLength)
        assertEquals(jpeg.size.toLong(), meta.videoOffset)
        assertEquals(video.size.toLong(), meta.videoByteLength)
    }

    @Test
    fun parses_xmp_v1_gcamera_micro_video_offset() {
        val video = minimalMp4("isom", "moov", 80)
        val xmp = """<rdf:Description GCamera:MicroVideo="1" GCamera:MicroVideoOffset="${video.size}"/>"""
        val jpeg = jpegBytes(3000, xmp)
        val meta = MotionPhotoParser.parse(ByteArraySource(jpeg + video))
        assertTrue(meta.isMotionPhoto)
        assertEquals(jpeg.size.toLong(), meta.imageByteLength)
        assertEquals(jpeg.size.toLong(), meta.videoOffset)
        assertEquals(video.size.toLong(), meta.videoByteLength)
    }

    @Test
    fun falls_back_to_tail_scan_and_strips_samsung_motion_photo_data_marker() {
        val video = minimalMp4("mp42", "moov", 140)
        val marker = "MotionPhoto_Data".toByteArray(Charsets.US_ASCII)
        val jpeg = jpegBytes(4096, xmp = null, trailer = marker)
        val meta = MotionPhotoParser.parse(ByteArraySource(jpeg + video))
        assertTrue(meta.isMotionPhoto)
        assertEquals((jpeg.size - marker.size).toLong(), meta.imageByteLength)
        assertEquals(jpeg.size.toLong(), meta.videoOffset)
        assertEquals(video.size.toLong(), meta.videoByteLength)
    }

    @Test
    fun tail_scan_finds_ftyp_crossing_256kb_chunk_boundary() {
        val video = minimalMp4("isom", "moov", 200)
        // Place the JPEG end so `ftyp` straddles the 256 KB scan chunk boundary.
        val jpegSize = MotionPhotoParser.SCAN_CHUNK_BYTES + 2048 - 2
        val jpeg = jpegBytes(jpegSize, xmp = null)
        val meta = MotionPhotoParser.parse(ByteArraySource(jpeg + video))
        assertTrue(meta.isMotionPhoto)
        assertEquals(jpeg.size.toLong(), meta.imageByteLength)
        assertEquals(jpeg.size.toLong(), meta.videoOffset)
        assertEquals(video.size.toLong(), meta.videoByteLength)
    }

    @Test
    fun rejects_corrupted_cropped_too_small_and_false_positive_files() {
        val video = minimalMp4("isom", "moov", 64)

        // imageByteLength <= 1024
        val tinyJpeg = jpegBytes(900, """<Container:Item Item:Semantic="MotionPhoto" Item:Length="${video.size}"/>""")
        assertFalse(MotionPhotoParser.parse(ByteArraySource(tinyJpeg + video)).isMotionPhoto)

        // videoByteLength <= 0
        val zeroLenXmp = """<Container:Item Item:Semantic="MotionPhoto" Item:Length="0"/>"""
        assertFalse(MotionPhotoParser.parse(ByteArraySource(jpegBytes(2048, zeroLenXmp))).isMotionPhoto)

        // Cropped JPEG with stale XMP pointing to missing MP4
        val staleXmp = """<rdf:Description GCamera:MicroVideo="1" GCamera:MicroVideoOffset="500"/>"""
        assertFalse(MotionPhotoParser.parse(ByteArraySource(jpegBytes(2048, staleXmp))).isMotionPhoto)

        // Random "ftyp" bytes inside a regular JPEG (invalid box structure)
        val fakeFtyp = byteArrayOf(0x00, 0x00, 0x00, 0x14) + "ftypisomZZZZ".toByteArray(Charsets.US_ASCII) + ByteArray(32) { 0x01 }
        assertFalse(MotionPhotoParser.parse(ByteArraySource(jpegBytes(2048, trailer = fakeFtyp))).isMotionPhoto)

        // Non-JPEG header
        val notJpeg = ByteArray(2048) { 0x20 } + video
        assertFalse(MotionPhotoParser.parse(ByteArraySource(notJpeg)).isMotionPhoto)

        // HEIC still brand must not be treated as Motion Photo video
        val heic = minimalMp4("heic", "meta", 64)
        assertFalse(MotionPhotoParser.parse(ByteArraySource(jpegBytes(2048) + heic)).isMotionPhoto)
    }
}
