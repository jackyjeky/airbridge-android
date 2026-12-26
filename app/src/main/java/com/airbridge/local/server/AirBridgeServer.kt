package com.airbridge.local.server

import android.content.Context
import android.net.Uri
import com.airbridge.local.R
import com.airbridge.local.model.IncomingFileMeta
import com.airbridge.local.model.IncomingTransferRequest
import com.airbridge.local.model.SharedFileItem
import com.airbridge.local.model.StreamBuffers
import com.airbridge.local.model.TransferMode
import com.airbridge.local.model.TransferPhase
import com.airbridge.local.model.TransferUiState
import com.airbridge.local.network.DeviceDetector
import com.airbridge.local.nfc.InMemoryNfcDiagnostics
import com.airbridge.local.security.PinLimiter
import com.airbridge.local.security.SessionSecurity
import com.airbridge.local.storage.FileResolver
import com.airbridge.local.storage.InsufficientStorageException
import com.airbridge.local.storage.MediaSaver
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.ApplicationCallPipeline
import io.ktor.server.application.call
import io.ktor.server.cio.CIO
import io.ktor.server.cio.CIOApplicationEngine
import io.ktor.server.engine.embeddedServer
import io.ktor.server.request.receiveChannel
import io.ktor.server.request.receiveText
import io.ktor.server.request.httpMethod
import io.ktor.server.request.path
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.response.respondBytes
import io.ktor.server.response.respondOutputStream
import io.ktor.server.response.respondRedirect
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.head
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import io.ktor.server.routing.route
import io.ktor.server.routing.routing
import io.ktor.utils.io.ByteWriteChannel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedOutputStream
import java.io.FileInputStream
import java.security.MessageDigest
import java.util.UUID
import java.util.zip.ZipOutputStream

interface ServerCallbacks {
    fun getCurrentState(): TransferUiState
    fun onDownloadStarted(totalBytes: Long, fileName: String)
    fun onProgressDelta(deltaBytes: Long, fileName: String?)
    fun onDownloadCompleted(subset: Boolean = false, subsetTag: String? = null)
    fun onDownloadAborted(failure: String?)
    fun getLastSubsetTag(): String? = null
    fun onTransferDeclinedByPeer()
    fun onPeerCancelled()
    fun onIncomingUploadRequest(request: IncomingTransferRequest)
    fun getApprovalStatus(transferId: String): String
    fun onIncomingUploadStarted(fileName: String)
    fun onIncomingFileSaved(uri: Uri?)
    fun onIncomingSingleFileCompleted(transferId: String)
    fun onIncomingBatchFileCompleted(transferId: String)
    fun onIncomingUploadCompleted(transferId: String = "")
    fun onPeerConnected(peerName: String)
    fun onFileDownloadStarted(id: String, fileName: String, size: Long, batch: Boolean, startOffset: Long)
    fun onFileDownloadProgress(id: String, deltaBytes: Long)
    fun onFileDownloadFinished(
        id: String,
        start: Long,
        written: Long,
        expected: Long,
        totalSize: Long,
        failure: String?
    )
    fun getFinishedFileIds(): List<String>
    fun onBatchCompleteRequested()
    fun onPeerFinishedRequested()
    fun onSenderApprovalRequested(peerName: String)
    fun onPinLocked()
    fun onSourceMissing(fileName: String)
}

class AirBridgeServer(
    private val appContext: Context,
    private val callbacks: ServerCallbacks,
    /** Every URL of the session carries it: `/s/<token>/...`. */
    private val sessionToken: String,
    /** The address the server bound to, for Host and Origin checks. */
    private val serverIp: String,
    /** The optional 4-digit PIN; null when the setting is off. */
    private val pin: String? = null
) {
    private var engine: CIOApplicationEngine? = null
    /** Bounded thumbnails: at most 24 MB, the oldest unused one goes first. */
    private val thumbCache = ByteLruCache(24 * 1024 * 1024)

    private val streamBufferSize = StreamBuffers.IO_BYTES

    /** Bad PIN tries for this session, shared by every endpoint. */
    private val pinFailures = PinLimiter()

    /** The token in the path, if the path is under one. */
    private fun tokenOf(path: String): String? =
        if (path.startsWith("/s/")) path.removePrefix("/s/").substringBefore('/') else null

    /** Null when the PIN is off, right or unneeded; else the status to answer. */
    private fun pinFailure(call: ApplicationCall): HttpStatusCode? {
        val expected = pin
        if (expected.isNullOrEmpty()) return null
        if (pinFailures.locked()) return HttpStatusCode.TooManyRequests
        val given = call.request.headers["X-AirBridge-Pin"] ?: call.request.queryParameters["pin"]
        if (given != null &&
            SessionSecurity.validPinFormat(given) &&
            SessionSecurity.constantTimeEquals(given, expected)
        ) {
            return null
        }
        return if (pinFailures.onFailure()) HttpStatusCode.TooManyRequests else HttpStatusCode.Unauthorized
    }

    /** True while a shared-Wi-Fi send waits for the sender's OK. */
    private fun senderBlocked(): Boolean {
        val state = callbacks.getCurrentState()
        return SenderGate.requiresApproval(
            state.mode,
            state.isSharedWifiNetwork,
            state.senderApprovalGranted
        )
    }

    /** Asks the Android side to show its approval card, once per pending request. */
    private fun maybeRequestSenderApproval(call: ApplicationCall) {
        if (senderBlocked()) callbacks.onSenderApprovalRequested(peerLabel(call))
    }

    /** Whether the shared file is still readable and the same size. */
    private fun sourceState(item: SharedFileItem): SourceState {
        val actual = runCatching {
            appContext.contentResolver.openAssetFileDescriptor(item.uri, "r")?.use { it.length }
        }.getOrNull()
        val exists = actual != null || runCatching {
            appContext.contentResolver.openInputStream(item.uri)?.use { } != null
        }.getOrDefault(false)
        return SourceCheck.state(exists, item.size, actual ?: -1L)
    }

    /** Reads a small JSON/text body; null past [maxBytes] (the route answers 413). */
    private suspend fun ApplicationCall.readSmallBody(maxBytes: Int = MAX_JSON_BYTES): String? {
        val declared = request.headers[HttpHeaders.ContentLength]?.toLongOrNull()
        if (declared != null && declared > maxBytes) return null
        val text = receiveText()
        return text.takeIf { it.toByteArray(Charsets.UTF_8).size <= maxBytes }
    }

    /** The device name from the request's User-Agent or the page's hint. */
    private fun peerLabel(call: ApplicationCall): String =
        DeviceDetector.parsePeerLabel(
            call.request.headers["User-Agent"],
            call.request.queryParameters["device"]
        )

    /** The browser's language for this request. */
    private fun lang(call: ApplicationCall): String =
        WebLanguage.fromAcceptLanguage(call.request.headers[HttpHeaders.AcceptLanguage])

    /** One user-facing message in the browser's language. */
    private fun msg(call: ApplicationCall, en: String, id: String): String =
        WebLanguage.text(lang(call), en, id)

    /** The upload gate's 403/409, with a body in the browser's language. */
    private suspend fun ApplicationCall.refuseUpload(refusal: UploadGate.Refusal) {
        val text = when (refusal) {
            UploadGate.Refusal.MODE -> msg(this, "Receive mode is not active", "Mode Terima tidak aktif")
            UploadGate.Refusal.APPROVAL -> msg(this, "Upload not approved yet", "Belum disetujui")
        }
        respond(HttpStatusCode(refusal.status, refusal.message), text)
    }

    /**
     * Copies [length] bytes of [item] from [start] into [channel]. The file
     * descriptor seeks straight there when the provider allows it; otherwise
     * the stream skips (or reads and drops) to the offset.
     */
    private suspend fun streamFrom(
        item: SharedFileItem,
        start: Long,
        length: Long,
        channel: ByteWriteChannel,
        onRead: (Int) -> Unit
    ) {
        val buffer = ByteArray(streamBufferSize)
        var remaining = length
        val descriptor = runCatching {
            appContext.contentResolver.openFileDescriptor(item.uri, "r")
        }.getOrNull()
        if (descriptor != null) {
            try {
                FileInputStream(descriptor.fileDescriptor).use { input ->
                    if (start > 0L) input.channel.position(start)
                    while (remaining > 0L) {
                        val want = minOf(buffer.size.toLong(), remaining).toInt()
                        val read = input.read(buffer, 0, want)
                        if (read <= 0) break
                        channel.writeFully(buffer, 0, read)
                        remaining -= read
                        onRead(read)
                    }
                }
                return
            } catch (_: Exception) {
                // Not seekable: the stream path below starts over.
            } finally {
                runCatching { descriptor.close() }
            }
        }
        appContext.contentResolver.openInputStream(item.uri)?.use { input ->
            var toSkip = start
            while (toSkip > 0L) {
                val skipped = input.skip(toSkip)
                if (skipped <= 0L) {
                    if (input.read() == -1) return@use
                    toSkip -= 1
                } else {
                    toSkip -= skipped
                }
            }
            while (remaining > 0L) {
                val want = minOf(buffer.size.toLong(), remaining).toInt()
                val read = input.read(buffer, 0, want)
                if (read <= 0) break
                channel.writeFully(buffer, 0, read)
                remaining -= read
                onRead(read)
            }
        }
    }

    /**
     * Streams one shared file to the browser: the missing-source guard first,
     * then Range support, then the per-file lifecycle callbacks.
     */
    private suspend fun streamFile(call: ApplicationCall, item: SharedFileItem) {
        // A cloud-only or deleted file cannot be streamed: say so before the
        // headers go out, and end the session cleanly.
        if (sourceState(item) != SourceState.OK) {
            callbacks.onSourceMissing(item.name)
            return call.respond(
                HttpStatusCode.Gone,
                sourceGone(call)
            )
        }
        val totalSize = item.size
        call.response.header(HttpHeaders.AcceptRanges, "bytes")
        call.response.header(HttpHeaders.ETag, "\"${item.id}-$totalSize\"")
        call.response.header(
            HttpHeaders.ContentDisposition,
            DownloadNames.contentDisposition(item.name)
        )
        call.response.header("X-AirBridge-Bytes", totalSize.toString())

        val range = when (
            val asked = Resumable.parseRange(
                call.request.headers[HttpHeaders.Range],
                totalSize
            )
        ) {
            is RangeRequest.Partial -> asked.range
            RangeRequest.Unsatisfiable -> {
                call.response.header(HttpHeaders.ContentRange, "bytes */$totalSize")
                return call.respond(HttpStatusCode.RequestedRangeNotSatisfiable)
            }
            RangeRequest.None -> null
        }
        val start = range?.start ?: 0L
        val length = range?.length ?: totalSize
        if (range != null) {
            call.response.header(
                HttpHeaders.ContentRange,
                "bytes ${range.start}-${range.end}/$totalSize"
            )
        }
        callbacks.onFileDownloadStarted(
            item.id,
            item.name,
            totalSize,
            call.request.queryParameters["batch"] == "1",
            start
        )
        val parsedType = try {
            ContentType.parse(item.mimeType)
        } catch (_: Exception) {
            ContentType.Application.OctetStream
        }
        call.respond(object : OutgoingContent.WriteChannelContent() {
            override val status: HttpStatusCode? =
                if (range != null) HttpStatusCode.PartialContent else null
            override val contentType: ContentType = parsedType
            override val contentLength: Long? = length

            override suspend fun writeTo(channel: ByteWriteChannel) {
                var written = 0L
                var failure: String? = null
                try {
                    withContext(Dispatchers.IO) {
                        streamFrom(item, start, length, channel) { read ->
                            written += read
                            callbacks.onFileDownloadProgress(item.id, read.toLong())
                        }
                    }
                } catch (e: CancellationException) {
                    failure = "CLIENT_CLOSED"
                    throw e
                } catch (e: Exception) {
                    failure = "ERROR:${e.javaClass.simpleName}"
                    throw e
                } finally {
                    runCatching { channel.flush() }
                    // A short or aborted stream is never reported as finished.
                    if (failure == null && written != length) failure = "INCOMPLETE"
                    callbacks.onFileDownloadFinished(
                        item.id,
                        start,
                        written,
                        length,
                        totalSize,
                        failure
                    )
                }
            }
        })
    }

    /** HEAD: the same headers as a GET, without a body and without a callback. */
    private suspend fun respondFileHeaders(call: ApplicationCall, item: SharedFileItem) {
        if (sourceState(item) != SourceState.OK) {
            callbacks.onSourceMissing(item.name)
            return call.respond(
                HttpStatusCode.Gone,
                sourceGone(call)
            )
        }
        val totalSize = item.size
        call.response.header(HttpHeaders.AcceptRanges, "bytes")
        call.response.header(HttpHeaders.ETag, "\"${item.id}-$totalSize\"")
        call.response.header(
            HttpHeaders.ContentDisposition,
            DownloadNames.contentDisposition(item.name)
        )
        call.response.header("X-AirBridge-Bytes", totalSize.toString())
        call.respond(object : OutgoingContent.NoContent() {
            override val status: HttpStatusCode = HttpStatusCode.OK
            override val contentLength: Long = totalSize
        })
    }

    /**
     * Streams a validated byte slice of a Motion Photo directly from the source
     * descriptor with exact Content-Length and HTTP Range support (zero-copy).
     */
    private suspend fun streamSlice(
        call: ApplicationCall,
        item: SharedFileItem,
        slice: ByteSlice,
        contentType: ContentType,
        etagSuffix: String
    ) {
        if (sourceState(item) != SourceState.OK) {
            callbacks.onSourceMissing(item.name)
            return call.respond(HttpStatusCode.Gone, sourceGone(call))
        }
        callbacks.onPeerConnected(peerLabel(call))
        val sliceSize = slice.length
        call.response.header(HttpHeaders.AcceptRanges, "bytes")
        call.response.header(HttpHeaders.ETag, "\"${item.id}-$etagSuffix-$sliceSize\"")
        call.response.header("X-AirBridge-Bytes", sliceSize.toString())

        val range = when (
            val asked = Resumable.parseRange(
                call.request.headers[HttpHeaders.Range],
                sliceSize
            )
        ) {
            is RangeRequest.Partial -> asked.range
            RangeRequest.Unsatisfiable -> {
                call.response.header(HttpHeaders.ContentRange, "bytes */$sliceSize")
                return call.respond(HttpStatusCode.RequestedRangeNotSatisfiable)
            }
            RangeRequest.None -> null
        }
        val relStart = range?.start ?: 0L
        val length = range?.length ?: sliceSize
        if (range != null) {
            call.response.header(
                HttpHeaders.ContentRange,
                "bytes ${range.start}-${range.end}/$sliceSize"
            )
        }
        call.respond(object : OutgoingContent.WriteChannelContent() {
            override val status: HttpStatusCode? =
                if (range != null) HttpStatusCode.PartialContent else null
            override val contentType: ContentType = contentType
            override val contentLength: Long? = length

            override suspend fun writeTo(channel: ByteWriteChannel) {
                try {
                    withContext(Dispatchers.IO) {
                        streamFrom(item, slice.offset + relStart, length, channel) {}
                    }
                } finally {
                    runCatching { channel.flush() }
                }
            }
        })
    }

    /** HEAD counterpart for Motion Photo slices: headers only, no side effects. */
    private suspend fun respondSliceHeaders(
        call: ApplicationCall,
        item: SharedFileItem,
        slice: ByteSlice,
        responseContentType: ContentType,
        etagSuffix: String
    ) {
        if (sourceState(item) != SourceState.OK) {
            callbacks.onSourceMissing(item.name)
            return call.respond(HttpStatusCode.Gone, sourceGone(call))
        }
        val sliceSize = slice.length
        call.response.header(HttpHeaders.AcceptRanges, "bytes")
        call.response.header(HttpHeaders.ETag, "\"${item.id}-$etagSuffix-$sliceSize\"")
        call.response.header("X-AirBridge-Bytes", sliceSize.toString())
        call.respond(object : OutgoingContent.NoContent() {
            override val status: HttpStatusCode = HttpStatusCode.OK
            override val contentType: ContentType = responseContentType
            override val contentLength: Long = sliceSize
        })
    }

    fun start(): Int {
        stop()
        // Old, abandoned partial uploads go at every start.
        PartialUploads.cleanup(appContext)
        val htmlContent = appContext.assets.open("web/index.html").bufferedReader().use { it.readText() }

        var lastError: Exception? = null
        for (port in 8080..8090) {
            try {
                val server = embeddedServer(CIO, port = port, host = "0.0.0.0") {
                    // Every request must carry this session's token. The page
                    // and the API live under /s/<token>; anything else gets a
                    // plain 403 page. API calls also pass the optional PIN,
                    // and changing endpoints refuse a foreign Origin.
                    intercept(ApplicationCallPipeline.Call) {
                        // Security headers on every answer: HTML, JSON, errors, files.
                        call.response.header("Referrer-Policy", "no-referrer")
                        call.response.header(HttpHeaders.CacheControl, "no-store, no-cache, must-revalidate")
                        call.response.header("Pragma", "no-cache")
                        call.response.header("X-Content-Type-Options", "nosniff")
                        call.response.header("X-Frame-Options", "DENY")

                        // Only this server's own address may be addressed: no
                        // DNS rebinding, no localhost, no foreign domain.
                        if (!HostGuard.isAllowedHostHeader(
                                call.request.headers[HttpHeaders.Host],
                                serverIp,
                                port
                            )
                        ) {
                            // Ktor 2 has no named 421 constant.
                            call.respond(
                                HttpStatusCode(421, "Misdirected Request"),
                                WebLanguage.text(
                                    WebLanguage.fromAcceptLanguage(
                                        call.request.headers[HttpHeaders.AcceptLanguage]
                                    ),
                                    "Unknown host",
                                    "Host tidak dikenal"
                                )
                            )
                            finish()
                            return@intercept
                        }
                        if (call.request.httpMethod in MUTATING &&
                            !HostGuard.isSameOrigin(
                                call.request.headers[HttpHeaders.Origin],
                                call.request.headers["Sec-Fetch-Site"],
                                serverIp,
                                port
                            )
                        ) {
                            call.respond(
                                HttpStatusCode.Forbidden,
                                msg(call, "Unknown origin", "Origin tidak dikenal")
                            )
                            finish()
                            return@intercept
                        }
                        val path = call.request.path()
                        // Constant-time token comparison.
                        if (!SessionSecurity.constantTimeEquals(tokenOf(path), sessionToken)) {
                            call.respondText(
                                invalidSessionPage(
                                    WebLanguage.fromAcceptLanguage(
                                        call.request.headers[HttpHeaders.AcceptLanguage]
                                    )
                                ),
                                ContentType.Text.Html,
                                HttpStatusCode.Forbidden
                            )
                            finish()
                            return@intercept
                        }
                        val api = SessionPaths.requiresPin(path.removePrefix("/s/$sessionToken"))
                        if (api) {
                            when (pinFailure(call)) {
                                HttpStatusCode.Unauthorized -> {
                                    call.respond(
                                        HttpStatusCode.Unauthorized,
                                        msg(call, "Wrong PIN", "PIN salah")
                                    )
                                    finish()
                                }
                                HttpStatusCode.TooManyRequests -> {
                                    // Five wrong PINs end the session, not just this request.
                                    callbacks.onPinLocked()
                                    call.respond(
                                        HttpStatusCode.TooManyRequests,
                                        msg(
                                            call,
                                            "Session locked: too many wrong PIN attempts",
                                            "Sesi dikunci: terlalu banyak percobaan PIN salah"
                                        )
                                    )
                                    finish()
                                }
                                else -> {}
                            }
                        }
                    }

                    routing {
                        route("/s/{token}") {
                        // 1. Halaman web bergaya AirDrop
                        get {
                            maybeRequestSenderApproval(call)
                            if (callbacks.getCurrentState().phase == TransferPhase.WAITING_CONNECTION) {
                                callbacks.onPeerConnected(peerLabel(call))
                            }
                            // A fresh nonce per page, so only our script can run.
                            val nonce = SessionSecurity.newNonce()
                            val page = WebPage.render(htmlContent, lang(call), nonce)
                            call.response.header(
                                "Content-Security-Policy",
                                WebPageSecurity.contentSecurityPolicy(nonce)
                            )
                            call.respondText(page, ContentType.Text.Html)
                        }

                        // 2. Info sesi aktif (Mode Kirim / Mode Terima)
                        get("/api/info") {
                            maybeRequestSenderApproval(call)
                            if (senderBlocked()) {
                                // Nothing about the files leaks before the sender agrees.
                                val waiting = JSONObject()
                                    .put(
                                        "phase",
                                        if (callbacks.getCurrentState().phase == TransferPhase.DECLINED) {
                                            "declined"
                                        } else {
                                            "waiting_sender_approval"
                                        }
                                    )
                                    .put("peerName", peerLabel(call))
                                return@get call.respondText(
                                    waiting.toString(),
                                    ContentType.Application.Json
                                )
                            }
                            if (callbacks.getCurrentState().phase == TransferPhase.WAITING_CONNECTION) {
                                callbacks.onPeerConnected(peerLabel(call))
                            }
                            val st = callbacks.getCurrentState()
                            val gone = st.filesToSend.firstOrNull { sourceState(it) != SourceState.OK }
                            if (gone != null) {
                                callbacks.onSourceMissing(gone.name)
                                val body = JSONObject()
                                    .put("phase", "source_missing")
                                    .put("message", sourceGone(call))
                                return@get call.respondText(
                                    body.toString(),
                                    ContentType.Application.Json,
                                    HttpStatusCode.Gone
                                )
                            }
                            val json = JSONObject().apply {
                                put("mode", st.mode.name)
                                put("deviceName", st.deviceName)
                                put("peerName", peerLabel(call))
                                put("pinRequired", st.pinRequired)
                                put("phase", st.phase.name)
                                put("totalSize", st.filesToSend.sumOf { it.size })
                                val arr = JSONArray()
                                st.filesToSend.forEach { f ->
                                    arr.put(JSONObject().apply {
                                        put("id", f.id)
                                        put("name", f.name)
                                        put("size", f.size)
                                        put("mime", f.mimeType)
                                        put("hasThumb", f.hasThumb)
                                        put("isMotionPhoto", f.isMotionPhoto)
                                    })
                                }
                                put("files", arr)
                            }
                            call.respondText(json.toString(), ContentType.Application.Json)
                        }

                        // 3. Polling progress real-time untuk sinkronisasi ring browser
                        get("/api/status") {
                            val st = callbacks.getCurrentState()
                            val json = JSONObject().apply {
                                put("phase", st.phase.name)
                                put("bytesTransferred", st.bytesTransferred)
                                put("totalBytes", st.totalBytes)
                                put("speedBytesPerSec", st.speedBytesPerSec)
                                put("currentFileName", st.currentFileName)
                                put("finishedIds", JSONArray(callbacks.getFinishedFileIds()))
                                put("lastSubsetTag", callbacks.getLastSubsetTag() ?: "")
                            }
                            call.respondText(json.toString(), ContentType.Application.Json)
                        }

                        // 4. Thumbnail ringan (tidak pernah mengubah file asli)
                        get("/api/thumb/{id}") {
                            if (senderBlocked()) {
                                return@get call.respond(HttpStatusCode.Forbidden, msg(call, "Waiting for the sender's approval", "Menunggu persetujuan pengirim"))
                            }
                            val id = call.parameters["id"] ?: return@get call.respond(HttpStatusCode.NotFound)
                            val item = callbacks.getCurrentState().filesToSend.firstOrNull { it.id == id }
                                ?: return@get call.respond(HttpStatusCode.NotFound)

                            val bytes = thumbCache.get(id) ?: withContext(Dispatchers.IO) {
                                FileResolver.generatePreviewThumbnail(appContext, item)?.also {
                                    thumbCache.put(id, it)
                                }
                            }
                            if (bytes != null) {
                                call.respondBytes(bytes, ContentType.Image.JPEG)
                            } else {
                                call.respond(HttpStatusCode.NotFound)
                            }
                        }

                        // 5. Download satu file asli per item (default AirDrop-style, tanpa ZIP)
                        get("/api/download/{id}") {
                            if (senderBlocked()) {
                                return@get call.respond(HttpStatusCode.Forbidden, msg(call, "Waiting for the sender's approval", "Menunggu persetujuan pengirim"))
                            }
                            val id = call.parameters["id"]
                                ?: return@get call.respond(HttpStatusCode.NotFound, msg(call, "File not found", "File tidak ditemukan"))
                            val item = callbacks.getCurrentState().filesToSend.firstOrNull { it.id == id }
                                ?: return@get call.respond(HttpStatusCode.NotFound, msg(call, "File not found", "File tidak ditemukan"))
                            streamFile(call, item)
                        }

                        // 5a. The same by position (0..files-1): a negative or
                        // past-the-end index is refused before anything is served.
                        get("/api/file/{index}") {
                            if (senderBlocked()) {
                                return@get call.respond(HttpStatusCode.Forbidden, msg(call, "Waiting for the sender's approval", "Menunggu persetujuan pengirim"))
                            }
                            val index = call.parameters["index"]?.toIntOrNull()
                                ?: return@get call.respond(HttpStatusCode.BadRequest, msg(call, "Invalid file index", "Indeks file tidak valid"))
                            val item = DownloadSelection.fileAt(callbacks.getCurrentState().filesToSend, index)
                                ?: return@get call.respond(HttpStatusCode.BadRequest, msg(call, "File index out of range", "Indeks file di luar jangkauan"))
                            streamFile(call, item)
                        }

                        // 5b. A HEAD probe only answers headers: never a file
                        // completion, never a ledger entry.
                        head("/api/download/{id}") {
                            if (senderBlocked()) {
                                return@head call.respond(HttpStatusCode.Forbidden, msg(call, "Waiting for the sender's approval", "Menunggu persetujuan pengirim"))
                            }
                            val id = call.parameters["id"]
                                ?: return@head call.respond(HttpStatusCode.NotFound, msg(call, "File not found", "File tidak ditemukan"))
                            val item = callbacks.getCurrentState().filesToSend.firstOrNull { it.id == id }
                                ?: return@head call.respond(HttpStatusCode.NotFound, msg(call, "File not found", "File tidak ditemukan"))
                            respondFileHeaders(call, item)
                        }
                        head("/api/file/{index}") {
                            if (senderBlocked()) {
                                return@head call.respond(HttpStatusCode.Forbidden, msg(call, "Waiting for the sender's approval", "Menunggu persetujuan pengirim"))
                            }
                            val index = call.parameters["index"]?.toIntOrNull()
                                ?: return@head call.respond(HttpStatusCode.BadRequest, msg(call, "Invalid file index", "Indeks file tidak valid"))
                            val item = DownloadSelection.fileAt(callbacks.getCurrentState().filesToSend, index)
                                ?: return@head call.respond(HttpStatusCode.BadRequest, msg(call, "File index out of range", "Indeks file di luar jangkauan"))
                            respondFileHeaders(call, item)
                        }

                        // 5c. Motion Photo zero-copy slices (still JPEG + embedded MP4).
                        get("/live/{fileId}/still.jpg") {
                            if (senderBlocked()) {
                                return@get call.respond(HttpStatusCode.Forbidden, msg(call, "Waiting for the sender's approval", "Menunggu persetujuan pengirim"))
                            }
                            val fileId = call.parameters["fileId"]
                                ?: return@get call.respond(HttpStatusCode.NotFound, msg(call, "File not found", "File tidak ditemukan"))
                            val item = callbacks.getCurrentState().filesToSend.firstOrNull { it.id == fileId }
                                ?: return@get call.respond(HttpStatusCode.NotFound, msg(call, "File not found", "File tidak ditemukan"))
                            val slice = LivePhotoSlices.stillSlice(
                                item.isMotionPhoto,
                                item.imageByteLength,
                                item.videoOffset,
                                item.videoByteLength,
                                item.size
                            ) ?: return@get call.respond(HttpStatusCode.NotFound, msg(call, "File is not a Motion Photo", "File bukan Motion Photo"))
                            streamSlice(call, item, slice, ContentType.Image.JPEG, "still")
                        }
                        head("/live/{fileId}/still.jpg") {
                            if (senderBlocked()) {
                                return@head call.respond(HttpStatusCode.Forbidden, msg(call, "Waiting for the sender's approval", "Menunggu persetujuan pengirim"))
                            }
                            val fileId = call.parameters["fileId"]
                                ?: return@head call.respond(HttpStatusCode.NotFound, msg(call, "File not found", "File tidak ditemukan"))
                            val item = callbacks.getCurrentState().filesToSend.firstOrNull { it.id == fileId }
                                ?: return@head call.respond(HttpStatusCode.NotFound, msg(call, "File not found", "File tidak ditemukan"))
                            val slice = LivePhotoSlices.stillSlice(
                                item.isMotionPhoto,
                                item.imageByteLength,
                                item.videoOffset,
                                item.videoByteLength,
                                item.size
                            ) ?: return@head call.respond(HttpStatusCode.NotFound, msg(call, "File is not a Motion Photo", "File bukan Motion Photo"))
                            respondSliceHeaders(call, item, slice, ContentType.Image.JPEG, "still")
                        }
                        get("/live/{fileId}/motion.mp4") {
                            if (senderBlocked()) {
                                return@get call.respond(HttpStatusCode.Forbidden, msg(call, "Waiting for the sender's approval", "Menunggu persetujuan pengirim"))
                            }
                            val fileId = call.parameters["fileId"]
                                ?: return@get call.respond(HttpStatusCode.NotFound, msg(call, "File not found", "File tidak ditemukan"))
                            val item = callbacks.getCurrentState().filesToSend.firstOrNull { it.id == fileId }
                                ?: return@get call.respond(HttpStatusCode.NotFound, msg(call, "File not found", "File tidak ditemukan"))
                            val slice = LivePhotoSlices.motionSlice(
                                item.isMotionPhoto,
                                item.imageByteLength,
                                item.videoOffset,
                                item.videoByteLength,
                                item.size
                            ) ?: return@get call.respond(HttpStatusCode.NotFound, msg(call, "File is not a Motion Photo", "File bukan Motion Photo"))
                            streamSlice(call, item, slice, ContentType.Video.MP4, "motion")
                        }
                        head("/live/{fileId}/motion.mp4") {
                            if (senderBlocked()) {
                                return@head call.respond(HttpStatusCode.Forbidden, msg(call, "Waiting for the sender's approval", "Menunggu persetujuan pengirim"))
                            }
                            val fileId = call.parameters["fileId"]
                                ?: return@head call.respond(HttpStatusCode.NotFound, msg(call, "File not found", "File tidak ditemukan"))
                            val item = callbacks.getCurrentState().filesToSend.firstOrNull { it.id == fileId }
                                ?: return@head call.respond(HttpStatusCode.NotFound, msg(call, "File not found", "File tidak ditemukan"))
                            val slice = LivePhotoSlices.motionSlice(
                                item.isMotionPhoto,
                                item.imageByteLength,
                                item.videoOffset,
                                item.videoByteLength,
                                item.size
                            ) ?: return@head call.respond(HttpStatusCode.NotFound, msg(call, "File is not a Motion Photo", "File bukan Motion Photo"))
                            respondSliceHeaders(call, item, slice, ContentType.Video.MP4, "motion")
                        }

                        // 5b. Opsi ZIP tanpa kompresi: entri STORED (0%), bukan DEFLATE.
                        get("/api/zip") {
                            if (senderBlocked()) {
                                return@get call.respond(HttpStatusCode.Forbidden, msg(call, "Waiting for the sender's approval", "Menunggu persetujuan pengirim"))
                            }
                            val st = callbacks.getCurrentState()
                            val files = st.filesToSend
                            if (st.mode != TransferMode.SEND || files.isEmpty()) {
                                return@get call.respond(HttpStatusCode.NotFound, msg(call, "No files to download", "Tidak ada file untuk diunduh"))
                            }
                            val selected = DownloadSelection.selectByIds(files, call.request.queryParameters["ids"]) { it.id }
                            if (selected.isEmpty()) {
                                return@get call.respond(HttpStatusCode.BadRequest, msg(call, "No matching files selected", "Tidak ada file pilihan yang cocok"))
                            }
                            val isSubset = selected.size < files.size
                            val reqTag = call.request.queryParameters["t"]
                            selected.firstOrNull { sourceState(it) != SourceState.OK }?.let { gone ->
                                callbacks.onSourceMissing(gone.name)
                                return@get call.respond(
                                    HttpStatusCode.Gone,
                                    sourceGone(call)
                                )
                            }
                            val totalSize = selected.sumOf { it.size }
                            val zipName = "AirBridge_${selected.size}_Files.zip"
                            callbacks.onDownloadStarted(totalSize, zipName)
                            call.response.header(
                                HttpHeaders.ContentDisposition,
                                DownloadNames.contentDisposition(zipName)
                            )
                            call.respondOutputStream(ContentType.Application.Zip) {
                                try {
                                    withContext(Dispatchers.IO) {
                                        val usedNames = HashSet<String>()
                                        ZipOutputStream(BufferedOutputStream(this@respondOutputStream, streamBufferSize)).use { zipOut ->
                                            for (item in selected) {
                                                StoredZip.putEntry(
                                                    zipOut,
                                                    ZipEntryNames.unique(item.name, usedNames),
                                                    { appContext.contentResolver.openInputStream(item.uri) }
                                                ) { read ->
                                                    callbacks.onProgressDelta(read.toLong(), item.name)
                                                }
                                            }
                                            zipOut.flush()
                                        }
                                    }
                                    callbacks.onDownloadCompleted(subset = isSubset, subsetTag = reqTag)
                                } catch (e: CancellationException) {
                                    callbacks.onDownloadAborted("CLIENT_CLOSED")
                                    throw e
                                } catch (e: Exception) {
                                    callbacks.onDownloadAborted(e.javaClass.simpleName)
                                    throw e
                                }
                            }
                        }

                        // The old single path stays as an alias of the ZIP.
                        get("/api/download") {
                            if (senderBlocked()) {
                                return@get call.respond(HttpStatusCode.Forbidden, msg(call, "Waiting for the sender's approval", "Menunggu persetujuan pengirim"))
                            }
                            call.respondRedirect("/s/$sessionToken/api/zip")
                        }

                        // 5c. Byte count and SHA-256 of one original file, computed when asked.
                        get("/api/verify/{id}") {
                            if (senderBlocked()) {
                                return@get call.respond(HttpStatusCode.Forbidden, msg(call, "Waiting for the sender's approval", "Menunggu persetujuan pengirim"))
                            }
                            val st = callbacks.getCurrentState()
                            val item = st.filesToSend.firstOrNull { it.id == call.parameters["id"] }
                                ?: return@get call.respond(HttpStatusCode.NotFound, msg(call, "File not found", "File tidak ditemukan"))
                            val (bytes, sha256) = withContext(Dispatchers.IO) {
                                val digest = MessageDigest.getInstance("SHA-256")
                                var count = 0L
                                appContext.contentResolver.openInputStream(item.uri)?.use { input ->
                                    val buffer = ByteArray(streamBufferSize)
                                    while (true) {
                                        val read = input.read(buffer)
                                        if (read == -1) break
                                        digest.update(buffer, 0, read)
                                        count += read
                                    }
                                }
                                count to digest.digest().joinToString("") { "%02x".format(it) }
                            }
                            val json = JSONObject().put("bytes", bytes).put("sha256", sha256)
                            call.respondText(json.toString(), ContentType.Application.Json)
                        }

                        // 5d. The browser finished triggering the batch's downloads.
                        post("/api/download/complete") {
                            callbacks.onBatchCompleteRequested()
                            call.respondText("""{"ok":true}""", ContentType.Application.Json)
                        }

                        // 5e. The browser is done, even if it took only some files.
                        post("/finish") {
                            callbacks.onPeerFinishedRequested()
                            call.respondText("""{"ok":true}""", ContentType.Application.Json)
                        }

                        // 5f. The browser ends the session in the middle of a transfer.
                        post("/api/cancel") {
                            callbacks.onPeerCancelled()
                            call.respondText("""{"ok":true}""", ContentType.Application.Json)
                        }

                        // 6. Tolak transfer dari sisi browser
                        post("/api/decline") {
                            callbacks.onTransferDeclinedByPeer()
                            call.respondText("""{"ok":true}""", ContentType.Application.Json)
                        }

                        // 7. Perangkat lain meminta izin mengirim file ke Android
                        post("/api/upload/request") {
                            val st = callbacks.getCurrentState()
                            if (st.mode != TransferMode.RECEIVE) {
                                return@post call.respond(HttpStatusCode.Conflict, msg(call, "Receive mode is not active", "Mode Terima tidak aktif"))
                            }
                            val body = call.readSmallBody()
                                ?: return@post call.respond(HttpStatusCode.PayloadTooLarge, msg(call, "Metadata too large", "Metadata terlalu besar"))
                            val json = try {
                                JSONObject(body)
                            } catch (_: Exception) {
                                return@post call.respond(HttpStatusCode.BadRequest, msg(call, "Invalid JSON", "JSON tidak valid"))
                            }
                            val typed = json.optString("senderName").trim()
                            val senderName = if (typed.isEmpty() || DeviceDetector.isGeneric(typed)) {
                                peerLabel(call)
                            } else {
                                typed
                            }
                            val filesArr = json.optJSONArray("files") ?: JSONArray()
                            val metas = mutableListOf<IncomingFileMeta>()
                            var totalSize = 0L
                            for (i in 0 until filesArr.length()) {
                                val obj = filesArr.getJSONObject(i)
                                val size = obj.optLong("size", 0L)
                                totalSize += size
                                metas.add(
                                    IncomingFileMeta(
                                        name = obj.optString("name", "file_${i + 1}"),
                                        size = size,
                                        mimeType = obj.optString("mime", "application/octet-stream")
                                    )
                                )
                            }

                            val transferId = UUID.randomUUID().toString().take(10)
                            callbacks.onIncomingUploadRequest(
                                IncomingTransferRequest(
                                    transferId = transferId,
                                    senderName = senderName,
                                    files = metas,
                                    totalSize = totalSize
                                )
                            )
                            call.respondText(
                                JSONObject().put("transferId", transferId).toString(),
                                ContentType.Application.Json
                            )
                        }

                        // 8. Browser cek apakah pengguna Android sudah menekan "Terima"
                        get("/api/upload/approval/{id}") {
                            val id = call.parameters["id"] ?: ""
                            val status = callbacks.getApprovalStatus(id)
                            call.respondText(
                                JSONObject().put("status", status).toString(),
                                ContentType.Application.Json
                            )
                        }

                        // 9. Streaming Raw Binary Upload langsung ke Android MediaStore (Galeri)
                        put("/api/upload/file") {
                            val transferId = call.request.queryParameters["transferId"] ?: ""
                            UploadGate.refusal(
                                callbacks.getCurrentState().mode,
                                callbacks.getApprovalStatus(transferId)
                            )?.let {
                                return@put call.refuseUpload(it)
                            }
                            val fileName = UploadRequest.fileName(
                                call.request.headers[UploadRequest.NAME_HEADER],
                                call.request.queryParameters["name"],
                                System.currentTimeMillis()
                            )
                            val mime = UploadRequest.resolveMimeType(
                                call.request.headers[HttpHeaders.ContentType],
                                call.request.queryParameters["mime"],
                                fileName
                            )
                            val declared = UploadRequest.declaredSize(
                                call.request.headers[UploadRequest.SIZE_HEADER]
                            )
                            val startedAt = System.currentTimeMillis()
                            val contentType = call.request.headers[HttpHeaders.ContentType] ?: "-"

                            callbacks.onIncomingUploadStarted(fileName)
                            val channel = call.receiveChannel()
                            val savedUri = try {
                                MediaSaver.saveIncomingStream(
                                    context = appContext,
                                    fileName = fileName,
                                    mimeType = mime,
                                    channel = channel,
                                    onBytesWritten = { written ->
                                        callbacks.onProgressDelta(written, fileName)
                                    },
                                    onStats = { stats ->
                                        InMemoryNfcDiagnostics.record(
                                            "Upload",
                                            "contentType=${contentType.substringBefore(';')} " +
                                                "bufferBytes=${stats.bufferBytes} bytes=${stats.bytes} " +
                                                "declared=$declared elapsedMs=${System.currentTimeMillis() - startedAt} " +
                                                "diskWriteMs=${stats.diskWriteMs} networkReadMs=${stats.networkReadMs} " +
                                                "socketBuffer=CIO default"
                                        )
                                    },
                                    expectedBytes = declared.coerceAtLeast(0L)
                                )
                            } catch (_: InsufficientStorageException) {
                                return@put call.respond(
                                    HttpStatusCode(507, "Insufficient Storage"),
                                    msg(call, "Not enough storage space", "Ruang penyimpanan tidak cukup")
                                )
                            }
                            callbacks.onIncomingFileSaved(savedUri)
                            callbacks.onIncomingSingleFileCompleted(transferId)
                            call.respondText("""{"ok":true}""", ContentType.Application.Json)
                        }

                        // 10. Upload seluruh batch selesai
                        post("/api/upload/complete") {
                            val transferId = call.request.queryParameters["transferId"].orEmpty()
                            UploadGate.refusal(
                                callbacks.getCurrentState().mode,
                                callbacks.getApprovalStatus(transferId)
                            )?.let {
                                return@post call.refuseUpload(it)
                            }
                            callbacks.onIncomingUploadCompleted(transferId)
                            call.respondText("""{"ok":true}""", ContentType.Application.Json)
                        }

                        // 11. Chunked upload (large files): start, or resume a known one
                        post("/api/upload/chunk/init") {
                            val body = call.readSmallBody()
                                ?: return@post call.respond(HttpStatusCode.PayloadTooLarge, msg(call, "Metadata too large", "Metadata terlalu besar"))
                            val json = try {
                                JSONObject(body)
                            } catch (_: Exception) {
                                return@post call.respond(HttpStatusCode.BadRequest, msg(call, "Invalid JSON", "JSON tidak valid"))
                            }
                            val transferId = json.optString("transferId")
                            UploadGate.refusal(
                                callbacks.getCurrentState().mode,
                                callbacks.getApprovalStatus(transferId)
                            )?.let {
                                return@post call.refuseUpload(it)
                            }
                            val fingerprint = json.optString("fingerprint").take(120)
                            val fileName = json.optString("fileName", "airbridge_${System.currentTimeMillis()}")
                            val mime = UploadRequest.resolveMimeType(
                                null,
                                json.optString("mimeType").ifBlank { null },
                                fileName
                            )
                            val totalBytes = json.optLong("totalBytes", -1L)
                            val chunkSize = json.optInt("chunkSize", PartialUploads.CHUNK_SIZE)
                            if (fingerprint.isEmpty() || totalBytes <= 0L || chunkSize <= 0) {
                                return@post call.respond(HttpStatusCode.BadRequest, msg(call, "Incomplete chunk parameters", "Parameter chunk tidak lengkap"))
                            }
                            callbacks.onIncomingUploadStarted(fileName)
                            val answer = PartialUploads.init(
                                appContext,
                                json.optString("uploadId"),
                                fingerprint,
                                fileName,
                                mime,
                                totalBytes,
                                chunkSize
                            )
                            call.respondText(answer.toString(), ContentType.Application.Json)
                        }

                        // 12b. One chunk, written at the exact end of the partial file
                        put("/api/upload/chunk/{uploadId}") {
                            val id = call.parameters["uploadId"]
                                ?: return@put call.respond(HttpStatusCode.BadRequest)
                            val transferId = call.request.queryParameters["transferId"].orEmpty()
                            UploadGate.refusal(
                                callbacks.getCurrentState().mode,
                                callbacks.getApprovalStatus(transferId)
                            )?.let {
                                return@put call.refuseUpload(it)
                            }
                            val index = call.request.queryParameters["index"]?.toIntOrNull() ?: -1
                            val offset = call.request.queryParameters["offset"]?.toLongOrNull() ?: -1L
                            val declared = call.request.headers[HttpHeaders.ContentLength]?.toLongOrNull()
                            if (declared != null && declared > MAX_CHUNK_BYTES) {
                                return@put call.respond(HttpStatusCode.PayloadTooLarge, msg(call, "Chunk too large", "Chunk terlalu besar"))
                            }
                            when (val outcome = PartialUploads.writeChunk(
                                appContext,
                                id,
                                index,
                                offset,
                                call.receiveChannel(),
                                lang(call)
                            ) { read ->
                                callbacks.onProgressDelta(read.toLong(), null)
                            }) {
                                is ChunkOutcome.Written -> call.respondText(
                                    """{"ok":true,"uploadedBytes":${outcome.uploadedBytes}}""",
                                    ContentType.Application.Json
                                )
                                is ChunkOutcome.Conflict ->
                                    call.respond(HttpStatusCode.Conflict, outcome.message)
                                ChunkOutcome.NotFound ->
                                    call.respond(HttpStatusCode.NotFound, msg(call, "Upload not found", "Upload tidak ditemukan"))
                            }
                        }

                        // 12c. The last chunk is in: save it like any received file
                        post("/api/upload/chunk/{uploadId}/complete") {
                            val id = call.parameters["uploadId"]
                                ?: return@post call.respond(HttpStatusCode.BadRequest)
                            val transferId = call.request.queryParameters["transferId"].orEmpty()
                            UploadGate.refusal(
                                callbacks.getCurrentState().mode,
                                callbacks.getApprovalStatus(transferId)
                            )?.let {
                                return@post call.refuseUpload(it)
                            }
                            val saved = PartialUploads.complete(appContext, id) { file, name, mime ->
                                MediaSaver.saveIncomingFile(
                                    context = appContext,
                                    sourceFile = file,
                                    fileName = name,
                                    mimeType = mime
                                )
                            }
                            if (saved == null) {
                                call.respond(
                                    HttpStatusCode.NotFound,
                                    msg(
                                        call,
                                        "Upload incomplete, not found, or not enough storage space",
                                        "Upload tidak lengkap, tidak ditemukan, atau ruang penyimpanan tidak cukup"
                                    )
                                )
                            } else {
                                callbacks.onIncomingFileSaved(saved)
                                // The batch finishes only after every file, not file #1.
                                callbacks.onIncomingBatchFileCompleted(transferId)
                                call.respondText("""{"ok":true}""", ContentType.Application.Json)
                            }
                        }
                        }
                    }
                }
                server.start(wait = false)
                engine = server
                return port
            } catch (e: Exception) {
                lastError = e
            }
        }
        throw lastError ?: IllegalStateException(appContext.getString(R.string.server_start_failed))
    }

    fun stop() {
        thumbCache.clear()
        try {
            engine?.stop(200, 500)
        } catch (_: Exception) {
        } finally {
            engine = null
        }
    }
}

/** Methods that change something: a foreign Origin on them is refused. */
private val MUTATING = setOf(HttpMethod.Post, HttpMethod.Put, HttpMethod.Delete)

/** Bodies of JSON/text metadata are small; anything larger is refused with 413. */
private const val MAX_JSON_BYTES = 64 * 1024
/** One chunk request is 8 MB by design; 16 MB is the hard ceiling. */
private const val MAX_CHUNK_BYTES = 16 * 1024 * 1024

/** The 410 text in the browser's language. */
private fun sourceGone(call: ApplicationCall): String = WebLanguage.text(
    WebLanguage.fromAcceptLanguage(call.request.headers[HttpHeaders.AcceptLanguage]),
    "The source file is no longer available or was deleted",
    "File sumber tidak lagi tersedia atau sudah dihapus"
)

/** What a wrong or missing session token shows, in the browser's language. */
private fun invalidSessionPage(lang: String): String {
    val title = WebLanguage.text(
        lang,
        "Session invalid or already closed",
        "Sesi tidak valid atau sudah berakhir"
    )
    val body = WebLanguage.text(
        lang,
        "Open the QR from the AirBridge app on Android again.",
        "Buka lagi QR dari aplikasi AirBridge di Android."
    )
    return """<!doctype html>
<html lang="$lang"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1">
<title>AirBridge</title>
<style>
  :root { color-scheme: light dark; }
  body { font-family:-apple-system,'Segoe UI',Roboto,sans-serif; background:#0b1220; color:#e6edf7; text-align:center; padding:64px 24px; margin:0; }
  p { color:#9aa7ba; }
  @media (prefers-color-scheme: light) { body { background:#f2f2f7; color:#1c1c1e; } p { color:#6e6e73; } }
</style></head>
<body><h1 style="font-size:22px">$title</h1>
<p>$body</p></body></html>"""
}
