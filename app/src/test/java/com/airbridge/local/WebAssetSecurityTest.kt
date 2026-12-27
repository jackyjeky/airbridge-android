package com.airbridge.local

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Reads the real web page: its security promises must hold in the file we ship. */
class WebAssetSecurityTest {

    private val html = File("src/main/assets/web/index.html").readText()

    /** The bilingual text block the page script reads at startup. */
    private val dictionaryBlock =
        Regex("""<script type="application/json" id="i18n">(.*?)</script>""", RegexOption.DOT_MATCHES_ALL)
            .find(html)?.groupValues?.get(1)
            ?: error("no i18n dictionary in index.html")

    private val dictionary = JSONObject(dictionaryBlock)

    private fun keys(section: String): Set<String> =
        dictionary.getJSONObject(section).keys().asSequence().toSet()

    @Test
    fun the_dictionary_has_english_and_indonesian_with_the_same_keys() {
        assertEquals(keys("en"), keys("id"))
        assertTrue(keys("en").size > 50)
    }

    @Test
    fun every_translated_element_and_script_string_has_its_key() {
        val known = keys("en")
        val fromAttributes = Regex("""data-i18n(?:-alt)?="([A-Za-z0-9]+)"""")
            .findAll(html).map { it.groupValues[1] }
        val fromScript = Regex("""(?<![A-Za-z0-9_])t\('([A-Za-z0-9]+)'""")
            .findAll(html).map { it.groupValues[1] }
        val missing = (fromAttributes + fromScript).filterNot { it in known }.toSet()
        assertTrue("keys missing from the dictionary: $missing", missing.isEmpty())
    }

    @Test
    fun no_indonesian_text_is_left_outside_the_dictionary() {
        val outside = html.replace(dictionaryBlock, "")
        val leftovers = listOf(
            "Unduh", "Mengunduh", "Menunggu", "Kirim", "Terima", "Koneksi",
            "Perangkat", "Selesai", "Pilih", "Tutup", "Buka Sesi", "tidak", "belum", "gagal"
        ).filter { outside.contains(it) }
        assertTrue("Indonesian text left outside the dictionary: $leftovers", leftovers.isEmpty())
    }

    @Test
    fun the_decimal_separator_follows_the_language() {
        assertTrue(html.contains("const DECIMAL_SEP = LANG === 'id' ? ',' : '.';"))
        assertTrue(html.contains("val.toFixed(1).replace('.', DECIMAL_SEP)"))
    }

    @Test
    fun the_send_queue_appends_and_skips_duplicates() {
        // Append, never replace, and a duplicate is skipped by name+size+date.
        assertTrue(html.contains("selectedFiles.push(f)"))
        assertTrue(html.contains("const known = new Set(selectedFiles.map(fingerprintOf));"))
        assertTrue(html.contains("if (skipped > 0) toast(t('filesSkipped', { n: skipped }))"))
        // The input is cleared so a removed file can be picked again.
        assertTrue(html.contains("e.target.value = '';"))
        // Drag and drop fills the same queue instead of starting a second run.
        assertTrue(html.contains("if (files.length > 0) addPickedFiles(files);"))
        // Every queued file can be removed again.
        assertTrue(html.contains("remove.className = 'file-remove'"))
        assertTrue(html.contains("selectedFiles = selectedFiles.filter("))
    }

    @Test
    fun the_queue_and_device_name_follow_the_card_style() {
        // One 16 px rhythm between the Receive form blocks.
        assertTrue(html.contains("#selectedFileList { margin: 0 0 16px; }"))
        assertTrue(html.contains("#deviceNameRow { display: flex; align-items: center; gap: 10px; margin: 0 0 16px; }"))
        assertTrue(html.contains("#btnPickFiles { margin: 0 0 16px; }"))
        assertTrue(html.contains("#iosTip, #generalTip { margin-top: 16px; }"))
        assertTrue(
            Regex("\\.dropzone\\s*\\{[^}]*margin-bottom: 16px;", RegexOption.DOT_MATCHES_ALL)
                .containsMatchIn(html)
        )
        // No inline margin may fight the stylesheet.
        assertTrue(!html.contains("""id="btnPickFiles" style="""))
        assertTrue(html.contains("#deviceNameInput {"))
        assertTrue(html.contains("#deviceNameInput:focus { border-color: var(--accent); }"))
        assertTrue(
            html.contains(
                """<input id="deviceNameInput" type="text" maxlength="32" autocomplete="off" />"""
            )
        )
    }

    @Test
    fun the_queue_rows_keep_the_size_and_button_aligned() {
        assertTrue(
            Regex(
                "#selectedFileList \\.file-name \\{[^}]*flex: 1;[^}]*min-width: 0;[^}]*text-overflow: ellipsis;",
                RegexOption.DOT_MATCHES_ALL
            ).containsMatchIn(html)
        )
        assertTrue(
            Regex(
                "#selectedFileList \\.file-size \\{[^}]*margin-left: auto;[^}]*text-align: right;[^}]*font-variant-numeric: tabular-nums;",
                RegexOption.DOT_MATCHES_ALL
            ).containsMatchIn(html)
        )
        assertTrue(html.contains("#selectedFileList .file-remove { flex-shrink: 0; }"))
        // The Send/download rows already show tabular size numbers.
        assertTrue(
            Regex("\\.file-meta\\s*\\{[^}]*font-variant-numeric: tabular-nums;", RegexOption.DOT_MATCHES_ALL)
                .containsMatchIn(html)
        )
    }

    @Test
    fun the_upload_sends_raw_bytes_with_named_headers() {
        assertTrue(html.contains("xhr.setRequestHeader('Content-Type', 'application/octet-stream');"))
        assertTrue(html.contains("xhr.setRequestHeader('X-File-Name', encodeURIComponent(file.name));"))
        assertTrue(html.contains("xhr.setRequestHeader('X-File-Size', String(file.size));"))
        assertTrue(html.contains("xhr.send(file);"))
    }

    @Test
    fun receive_keeps_watching_the_session_and_survives_a_dead_host() {
        // One watcher runs in both modes, before any file is picked.
        assertTrue(html.contains("function startSessionWatch()"))
        assertTrue(html.contains("startSessionWatch();"))
        assertTrue(html.contains("['CANCELLED', 'TIMEOUT', 'ERROR'].includes(st.phase)"))
        assertTrue(html.contains("if ([404, 410].includes(r.status)) { sessionEnded(); return; }"))
        // Three network misses in a row mean the host is gone, not an endless spinner.
        assertTrue(html.contains("sessionWatchFailures += 1;"))
        assertTrue(html.contains("if (sessionWatchFailures >= 3) sessionEnded();"))
        assertTrue(html.contains("function sessionEnded(message)"))
        // The progress view and the done card take over the polling.
        assertTrue(
            Regex("startProgressPolling\\(doneMessage\\) \\{\\s*stopSessionWatch\\(\\);")
                .containsMatchIn(html)
        )
        assertTrue(
            Regex("function showDone\\(icon, title, subtitle, isError\\) \\{\\s*stopSessionWatch\\(\\);")
                .containsMatchIn(html)
        )
        // A cached page or a backgrounded tab is still not a cancel.
        assertTrue(html.contains("if (!event.persisted && transferActive && !(IS_IOS && activeDirection === 'download')) postCancel();"))
    }

    @Test
    fun a_cancelled_session_stops_the_page_cleanly() {
        // Both directions: the server says CANCELLED, or the browser says it.
        assertTrue(html.contains("if (phase === 'CANCELLED') return 'cancelled';"))
        assertTrue(html.contains("if (st.phase === 'CANCELLED')"))
        assertTrue(html.contains("function cancelTransfer(message)"))
        assertTrue(html.contains("function abortActiveTransfer()"))
        assertTrue(html.contains("activeXhr = xhr;"))
        assertTrue(html.contains("activeFetch = new AbortController();"))
        assertTrue(html.contains("post(\"/api/cancel\")") || html.contains("'/api/cancel'"))
        assertTrue(html.contains("navigator.sendBeacon"))
        assertTrue(html.contains("window.addEventListener('pagehide'"))
        // A cached page or a backgrounded tab is not a cancel.
        assertTrue(html.contains("if (!event.persisted && transferActive && !(IS_IOS && activeDirection === 'download')) postCancel();"))
        // A normal stream error stays a network error; only an abort or an
        // explicit /api/cancel marks the session cancelled.
        assertTrue(html.contains("xhr.onerror = () => { activeXhr = null; reject(new Error(t('localWifiLost'))); };"))
        assertTrue(html.contains("xhr.onabort = () => { activeXhr = null; reject(new Error(t('sessionCancelled'))); };"))
        listOf("sessionCancelled", "sessionCancelledByPeer", "cancelTransfer", "filesFinishedPartial")
            .forEach { key ->
                assertTrue(key, dictionary.getJSONObject("en").has(key))
                assertTrue(key, dictionary.getJSONObject("id").has(key))
            }
    }

    @Test
    fun a_finished_multi_file_offer_moves_to_the_done_state() {
        // One pure decision, with the three outcomes.
        assertTrue(html.contains("function offerOutcome(rowsDone, rowsTotal, statusOk, phase)"))
        assertTrue(html.contains("if (rowsTotal > 0 && rowsDone >= rowsTotal) return 'done';"))
        assertTrue(html.contains("return rowsDone > 0 ? 'partial' : 'closed';"))
        assertTrue(html.contains("return 'waiting';"))
        // A 410 / dropped connection is read from r.ok, never parsed as JSON.
        assertTrue(html.contains("statusOk = r.ok;"))
        assertTrue(html.contains("if (!statusOk || ['COMPLETED', 'TIMEOUT', 'ERROR'].includes(phase))"))
        // The finished page hides every download action and shows the done card.
        assertTrue(html.contains("function finishOffer(kind)"))
        assertTrue(html.contains("if (offerStatusTimer || offerComplete) return;"))
        assertTrue(html.contains("finishOffer('done')"))
        assertTrue(html.contains("el.classList.add('hidden');"))
        assertTrue(html.contains("if ('disabled' in el) el.disabled = true;"))
        listOf("allFilesDownloaded", "sessionClosedPartial").forEach { key ->
            assertTrue(key, dictionary.getJSONObject("en").has(key))
            assertTrue(key, dictionary.getJSONObject("id").has(key))
        }
    }

    @Test
    fun the_new_queue_texts_exist_in_both_languages() {
        listOf("filesSkipped", "removeFile").forEach { key ->
            assertTrue(key, dictionary.getJSONObject("en").has(key))
            assertTrue(key, dictionary.getJSONObject("id").has(key))
        }
    }

    @Test
    fun there_are_no_inline_event_handlers() {
        val handlers = Regex("""\son[a-z]+\s*=""").findAll(html).map { it.value }.toList()
        assertTrue("inline handlers left: $handlers", handlers.isEmpty())
    }

    @Test
    fun there_are_no_inline_style_attributes() {
        val styles = Regex("""\sstyle\s*=""").findAll(html).map { it.value }.toList()
        assertTrue("inline style attributes left: $styles", styles.isEmpty())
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
        val en = dictionary.getJSONObject("en")
        val id = dictionary.getJSONObject("id")
        assertTrue(en.has("downloadAll"))
        assertTrue(id.getString("downloadAll") == "Unduh Semua")
        assertTrue(id.getString("downloadAsZip").contains("ZIP"))
        // The split button becomes "Done" for several files.
        assertTrue(html.contains("files.length <= 1 ? t('download') : t('done')"))
        // The finish route of the server.
        assertTrue(html.contains("API + '/finish'"))
    }

    @Test
    fun ios_gets_the_zip_as_the_primary_action() {
        assertTrue(html.contains("id=\"btnIosZipPrimary\""))
        listOf(
            "downloadAllZip",
            "iosZipNote",
            "sequentialSummary",
            "safariDownloadNote",
            "downloadSequential"
        ).forEach { key ->
            assertTrue("missing key $key in en", dictionary.getJSONObject("en").has(key))
            assertTrue("missing key $key in id", dictionary.getJSONObject("id").has(key))
        }
        assertTrue(dictionary.getJSONObject("id").getString("iosZipNote").contains("Safari"))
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

    @Test
    fun ios_safari_transfer_guards_are_present() {
        assertTrue(
            Regex("async function startUpload\\(files\\) \\{[\\s\\S]{0,160}stopSessionWatch\\(\\);")
                .containsMatchIn(html)
        )
        assertTrue(html.contains("function putChunkWithXhr("))
        assertTrue(html.contains("await putChunkWithXhr("))
        assertTrue(html.contains("xhr.upload.onprogress"))
        assertTrue(
            Regex("function startZipDownload\\(selectedIds\\) \\{[\\s\\S]*?triggerDownload\\(href\\);\\s*acquireWakeLock\\(\\);")
                .containsMatchIn(html)
        )
        assertTrue(
            Regex("document\\.getElementById\\('btnAccept'\\)\\.addEventListener[\\s\\S]*?triggerDownload\\(href\\);\\s*acquireWakeLock\\(\\);")
                .containsMatchIn(html)
        )
        assertTrue(html.contains("id=\"btnRetryDownload\""))
        assertTrue(html.contains("id=\"iosDoneTip\""))
        listOf(
            "iosTapDownloadHint",
            "downloadAgain",
            "iosDoneFileHint",
            "iosDoneZipHint",
            "downloadSelectedZipCount",
            "downloadNextFile",
            "confirmFinishNone",
            "savingToAndroid",
            "uploadRequestFailed",
            "subsetZipDone"
        ).forEach { key ->
            assertTrue("missing key $key in en", dictionary.getJSONObject("en").has(key))
            assertTrue("missing key $key in id", dictionary.getJSONObject("id").has(key))
        }
    }

    @Test
    fun ui_polish_elements_and_stats_are_present() {
        assertTrue(html.contains("id=\"offerMediaGrid\""))
        assertTrue(html.contains("id=\"doneStats\""))
        assertTrue(html.contains("function revokeQueueThumbs()"))
        assertTrue(html.contains("statsText: formatStats(totalSize, performance.now() - startTime)"))
        listOf("doneStatsSummary", "durationSeconds", "durationMinutes").forEach { key ->
            assertTrue("missing key $key in en", dictionary.getJSONObject("en").has(key))
            assertTrue("missing key $key in id", dictionary.getJSONObject("id").has(key))
        }
    }

    @Test
    fun live_photo_shortcut_bridge_and_keys_are_present() {
        listOf(
            "AIRBRIDGE_SHORTCUT_URL",
            "https://www.icloud.com/shortcuts/ef6c93d19e8247d5b",
            "ab_sc_ready",
            "AirBridgeLivePhoto",
            "LIVE_BATCH_SIZE = 100",
            "/live/",
            "/still.jpg",
            "/motion.mp4",
            "id=\"shortcutModal\"",
            "id=\"liveBatchModal\"",
            "id=\"btnPreviewLive\"",
            "300",
            "1500"
        ).forEach { token ->
            assertTrue("missing token $token in index.html", html.contains(token))
        }
        listOf(
            "saveLive",
            "saveAllLive",
            "saveAllMixed",
            "iosLiveNote",
            "iosMixedNote",
            "downloadSelectedLiveCount",
            "downloadSelectedMixedCount",
            "shortcutModalTitle",
            "shortcutModalSub",
            "shortcutInstallBtn",
            "shortcutRunNowBtn",
            "shortcutOpening",
            "shortcutBatchTitle",
            "shortcutBatchSub",
            "shortcutBatchNext",
            "livePreviewToggle"
        ).forEach { key ->
            assertTrue("missing key $key in en", dictionary.getJSONObject("en").has(key))
            assertTrue("missing key $key in id", dictionary.getJSONObject("id").has(key))
        }
    }

    @Test
    fun apple_linear_redesign_structure_and_tokens_are_present() {
        listOf(
            "id=\"stickyOfferBar\"",
            "id=\"abStickyHeader\"",
            "id=\"heroLightbox\"",
            "id=\"btnToggleSelect\"",
            "class=\"ab-sheet-handle\"",
            "@keyframes sheetSlideUp",
            "#000000",
            "#1C1C1E",
            "#F2F2F7",
            "#FFFFFF",
            "#007A55",
            "#3DDC97",
            "has-sticky-bar",
            "playing-video",
            "addEventListener('touchstart'",
            "prefers-reduced-transparency"
        ).forEach { token ->
            assertTrue("missing v1.3 token $token in index.html", html.contains(token))
        }
        assertTrue(
            Regex("\\.ring-pct\\s*\\{[^}]*font-variant-numeric: tabular-nums;", RegexOption.DOT_MATCHES_ALL)
                .containsMatchIn(html)
        )
        assertTrue(
            Regex("\\.ring-speed\\s*\\{[^}]*font-variant-numeric: tabular-nums;", RegexOption.DOT_MATCHES_ALL)
                .containsMatchIn(html)
        )
    }
}
