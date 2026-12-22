package com.airbridge.local

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Reads the real web page: its security promises must hold in the file we ship. */
class WebAssetSecurityTest {

    private val html = File("src/main/assets/web/index.html").readText()

    @Test
    fun there_are_no_inline_event_handlers() {
        val handlers = Regex("""\son[a-z]+\s*=""").findAll(html).map { it.value }.toList()
        assertTrue("inline handlers left: $handlers", handlers.isEmpty())
    }

    @Test
    fun no_dynamic_inner_html_is_left() {
        // The one exception is the static Apple Pay SVG, which carries no data.
        val lines = html.lines().filter { it.contains("innerHTML") }
        assertTrue(
            "innerHTML lines: $lines",
            lines.all { it.contains("iconEl.innerHTML") }
        )
    }

    @Test
    fun the_multi_file_offer_has_all_its_actions() {
        listOf("offerFileList", "btnDownloadAll", "btnDownloadSelected", "btnZipDownload")
            .forEach { id ->
                assertTrue("missing #$id", html.contains("id=\"$id\""))
            }
        // Each row downloads by position through the validated index route.
        assertTrue(html.contains("'/api/file/' + index"))
        assertTrue(html.contains("?batch=1"))
        // And the page still carries no inline handler.
        assertTrue(!html.contains("onclick="))
    }

    @Test
    fun the_multi_file_list_has_thumbs_with_a_vector_fallback() {
        // A real thumbnail when it loads...
        assertTrue(html.contains("class = 'file-thumb'") || html.contains("className = 'file-thumb'"))
        assertTrue(html.contains("/api/thumb/"))
        // ...and a generated SVG icon on error or when there is no thumb:
        // never an empty white box.
        assertTrue(html.contains("function fileIcon()"))
        assertTrue(html.contains("addEventListener('error'"))
        assertTrue(html.contains("thumb.append(fileIcon())"))
    }

    @Test
    fun the_multi_file_view_is_compact() {
        // The big preview is hidden when there are several files.
        assertTrue(html.contains("document.getElementById('previewBox').classList.add('hidden')"))
        // No repeated "Menunggu" row label and no raw byte count.
        assertTrue(!html.contains("status.textContent = 'Menunggu'"))
        assertTrue(!html.contains("formatBytesExact"))
        assertTrue(!html.contains("' byte')"))
    }

    @Test
    fun the_page_is_ready_for_a_public_release() {
        // No personal device name, no zoom lock, no raw byte count.
        assertTrue(!html.contains("Xiaomi 17T"))
        assertTrue(!html.contains("maximum-scale=1.0"))
        assertTrue(!html.contains("user-scalable=no"))
        // The desktop drag-and-drop tip lives on the upload page only.
        val upload = html.indexOf("id=\"viewSendPicker\"")
        val tip = html.indexOf("id=\"generalTip\"")
        val progress = html.indexOf("id=\"viewProgress\"")
        assertTrue(upload in 0 until tip)
        assertTrue(tip < progress)
        // iOS keeps the ZIP button as its primary action.
        assertTrue(html.contains("id=\"btnIosZipPrimary\""))
    }

    @Test
    fun the_page_offers_the_uncompressed_zip_and_a_finish() {
        assertTrue(html.contains("Unduh Semua"))
        assertTrue(html.contains("Unduh sebagai ZIP (0% kompresi)"))
        // The split button becomes "Selesai" for several files.
        assertTrue(html.contains("files.length <= 1 ? 'Unduh' : 'Selesai'"))
        // The finish route of the server.
        assertTrue(html.contains("API + '/finish'"))
    }

    @Test
    fun ios_gets_the_zip_as_the_primary_action() {
        assertTrue(html.contains("id=\"btnIosZipPrimary\""))
        assertTrue(html.contains("Unduh Semua (ZIP • 0% Kompresi)"))
        assertTrue(html.contains("1× konfirmasi di Safari"))
        assertTrue(html.contains("ketuk file .zip di aplikasi Files untuk ekstrak"))
        assertTrue(html.contains("Unduh satu per satu otomatis"))
        assertTrue(html.contains("Safari meminta izin Unduh untuk tiap file."))
        // The iOS detection the task asked for.
        assertTrue(html.contains("/iPhone|iPad|iPod/i.test(navigator.userAgent)"))
        assertTrue(html.contains("navigator.platform === 'MacIntel' && navigator.maxTouchPoints > 1"))
    }

    @Test
    fun the_non_ios_path_keeps_its_order() {
        assertTrue(html.contains("id=\"btnDownloadAll\""))
        assertTrue(html.contains("id=\"btnZipDownload\""))
        assertTrue(html.contains("id=\"btnDownloadSelected\""))
        assertTrue(html.contains("if (IS_IOS) {"))
        // The sequential option is hidden again outside iOS.
        assertTrue(html.contains("sequentialBox.classList.add('hidden')"))
    }
}
