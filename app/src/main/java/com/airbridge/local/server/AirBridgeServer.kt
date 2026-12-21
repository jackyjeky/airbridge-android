package com.airbridge.local.server

import android.content.Context
import com.airbridge.local.model.IncomingFileMeta
import com.airbridge.local.model.IncomingTransferRequest
import com.airbridge.local.model.TransferMode
import com.airbridge.local.model.TransferPhase
import com.airbridge.local.model.TransferUiState
import com.airbridge.local.storage.FileResolver
import com.airbridge.local.storage.MediaSaver
import io.ktor.http.ContentDisposition
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.OutgoingContent
import io.ktor.server.application.call
import io.ktor.server.application.install
import io.ktor.server.cio.CIO
import io.ktor.server.cio.CIOApplicationEngine
import io.ktor.server.engine.embeddedServer
import io.ktor.server.plugins.cors.routing.CORS
import io.ktor.server.request.receiveChannel
import io.ktor.server.request.receiveText
import io.ktor.server.response.header
import io.ktor.server.response.respond
import io.ktor.server.response.respondBytes
import io.ktor.server.response.respondOutputStream
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.post
import io.ktor.server.routing.put
import io.ktor.server.routing.routing
import com.airbridge.local.network.DeviceDetector
import io.ktor.server.application.ApplicationCall
import io.ktor.utils.io.ByteWriteChannel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedOutputStream
import java.security.MessageDigest
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.ZipOutputStream

interface ServerCallbacks {
    fun getCurrentState(): TransferUiState
    fun onDownloadStarted(totalBytes: Long, fileName: String)
    fun onProgressDelta(deltaBytes: Long, fileName: String?)
    fun onDownloadCompleted()
    fun onTransferDeclinedByPeer()
    fun onIncomingUploadRequest(request: IncomingTransferRequest)
    fun getApprovalStatus(transferId: String): String
    fun onIncomingUploadStarted(fileName: String)
    fun onIncomingFileSaved()
    fun onIncomingUploadCompleted()
    fun onPeerConnected(peerName: String)
    fun onFileDownloadStarted(id: String, fileName: String, size: Long, batch: Boolean)
    fun onFileDownloadFinished(id: String, size: Long)
    fun onBatchCompleteRequested()
}

class AirBridgeServer(
    private val appContext: Context,
    private val callbacks: ServerCallbacks
) {
    private var engine: CIOApplicationEngine? = null
    private val thumbCache = ConcurrentHashMap<String, ByteArray>()
    private var activePort: Int = 8080

    private val streamBufferSize = 256 * 1024 // 256 KB high-speed Wi-Fi buffer

    /** The device name from the request's User-Agent or the page's hint. */
    private fun peerLabel(call: ApplicationCall): String =
        DeviceDetector.parsePeerLabel(
            call.request.headers["User-Agent"],
            call.request.queryParameters["device"]
        )

    fun start(): Int {
        stop()
        val htmlContent = appContext.assets.open("web/index.html").bufferedReader().use { it.readText() }

        var lastError: Exception? = null
        for (port in 8080..8090) {
            try {
                val server = embeddedServer(CIO, port = port, host = "0.0.0.0") {
                    install(CORS) {
                        anyHost()
                        allowMethod(HttpMethod.Get)
                        allowMethod(HttpMethod.Post)
                        allowMethod(HttpMethod.Put)
                        allowMethod(HttpMethod.Options)
                        allowHeader(HttpHeaders.ContentType)
                    }

                    routing {
                        // 1. Halaman web bergaya AirDrop
                        get("/") {
                            if (callbacks.getCurrentState().phase == TransferPhase.WAITING_CONNECTION) {
                                callbacks.onPeerConnected(peerLabel(call))
                            }
                            call.respondText(htmlContent, ContentType.Text.Html)
                        }

                        // 2. Info sesi aktif (Mode Kirim / Mode Terima)
                        get("/api/info") {
                            if (callbacks.getCurrentState().phase == TransferPhase.WAITING_CONNECTION) {
                                callbacks.onPeerConnected(peerLabel(call))
                            }
                            val st = callbacks.getCurrentState()
                            val json = JSONObject().apply {
                                put("mode", st.mode.name)
                                put("deviceName", st.deviceName)
                                put("peerName", peerLabel(call))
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
                            }
                            call.respondText(json.toString(), ContentType.Application.Json)
                        }

                        // 4. Thumbnail ringan (tidak pernah mengubah file asli)
                        get("/api/thumb/{id}") {
                            val id = call.parameters["id"] ?: return@get call.respond(HttpStatusCode.NotFound)
                            val item = callbacks.getCurrentState().filesToSend.firstOrNull { it.id == id }
                                ?: return@get call.respond(HttpStatusCode.NotFound)

                            val bytes = thumbCache[id] ?: withContext(Dispatchers.IO) {
                                FileResolver.generatePreviewThumbnail(appContext, item)?.also {
                                    thumbCache[id] = it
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
                            val st = callbacks.getCurrentState()
                            val item = st.filesToSend.firstOrNull { it.id == call.parameters["id"] }
                                ?: return@get call.respond(HttpStatusCode.NotFound, "File tidak ditemukan")
                            val totalSize = item.size
                            call.response.header(
                                HttpHeaders.ContentDisposition,
                                ContentDisposition.Attachment.withParameter(
                                    ContentDisposition.Parameters.FileName,
                                    item.name
                                ).toString()
                            )
                            call.response.header("X-AirBridge-Bytes", totalSize.toString())
                            call.response.header(HttpHeaders.CacheControl, "no-store")
                            callbacks.onFileDownloadStarted(
                                item.id,
                                item.name,
                                totalSize,
                                call.request.queryParameters["batch"] == "1"
                            )
                            val parsedType = try {
                                ContentType.parse(item.mimeType)
                            } catch (_: Exception) {
                                ContentType.Application.OctetStream
                            }
                            call.respond(object : OutgoingContent.WriteChannelContent() {
                                override val contentType: ContentType = parsedType
                                override val contentLength: Long? = if (totalSize > 0L) totalSize else null

                                override suspend fun writeTo(channel: ByteWriteChannel) {
                                    var written = 0L
                                    try {
                                        withContext(Dispatchers.IO) {
                                            appContext.contentResolver.openInputStream(item.uri)?.use { input ->
                                                val buffer = ByteArray(streamBufferSize)
                                                while (true) {
                                                    val read = input.read(buffer)
                                                    if (read == -1) break
                                                    if (read > 0) {
                                                        channel.writeFully(buffer, 0, read)
                                                        written += read
                                                        callbacks.onProgressDelta(read.toLong(), item.name)
                                                    }
                                                }
                                            }
                                        }
                                    } finally {
                                        callbacks.onFileDownloadFinished(item.id, written)
                                    }
                                }
                            })
                        }

                        // 5b. Opsi ZIP tanpa kompresi: entri STORED (0%), bukan DEFLATE.
                        get("/api/zip") {
                            val st = callbacks.getCurrentState()
                            val files = st.filesToSend
                            if (st.mode != TransferMode.SEND || files.isEmpty()) {
                                return@get call.respond(HttpStatusCode.NotFound, "Tidak ada file untuk diunduh")
                            }
                            val totalSize = files.sumOf { it.size }
                            val zipName = "AirBridge_${files.size}_Files.zip"
                            callbacks.onDownloadStarted(totalSize, zipName)
                            call.response.header(
                                HttpHeaders.ContentDisposition,
                                ContentDisposition.Attachment.withParameter(
                                    ContentDisposition.Parameters.FileName,
                                    zipName
                                ).toString()
                            )
                            call.respondOutputStream(ContentType.Application.Zip) {
                                withContext(Dispatchers.IO) {
                                    val usedNames = HashSet<String>()
                                    ZipOutputStream(BufferedOutputStream(this@respondOutputStream, streamBufferSize)).use { zipOut ->
                                        for (item in files) {
                                            StoredZip.putEntry(
                                                zipOut,
                                                uniqueEntryName(item.name, usedNames),
                                                { appContext.contentResolver.openInputStream(item.uri) }
                                            ) { read ->
                                                callbacks.onProgressDelta(read.toLong(), item.name)
                                            }
                                        }
                                        zipOut.flush()
                                    }
                                }
                                callbacks.onDownloadCompleted()
                            }
                        }

                        // 5c. Byte count and SHA-256 of one original file, computed when asked.
                        get("/api/verify/{id}") {
                            val st = callbacks.getCurrentState()
                            val item = st.filesToSend.firstOrNull { it.id == call.parameters["id"] }
                                ?: return@get call.respond(HttpStatusCode.NotFound, "File tidak ditemukan")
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

                        // 6. Tolak transfer dari sisi browser
                        post("/api/decline") {
                            callbacks.onTransferDeclinedByPeer()
                            call.respondText("""{"ok":true}""", ContentType.Application.Json)
                        }

                        // 7. Perangkat lain meminta izin mengirim file ke Android
                        post("/api/upload/request") {
                            val st = callbacks.getCurrentState()
                            if (st.mode != TransferMode.RECEIVE) {
                                return@post call.respond(HttpStatusCode.Conflict, "Mode Terima tidak aktif")
                            }
                            val body = call.receiveText()
                            val json = JSONObject(body)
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
                            if (callbacks.getApprovalStatus(transferId) != "APPROVED") {
                                return@put call.respond(HttpStatusCode.Forbidden, "Belum disetujui")
                            }
                            val fileName = call.request.queryParameters["name"]
                                ?: "airbridge_${System.currentTimeMillis()}"
                            val mime = call.request.queryParameters["mime"]
                                ?: "application/octet-stream"

                            callbacks.onIncomingUploadStarted(fileName)
                            val channel = call.receiveChannel()
                            MediaSaver.saveIncomingStream(
                                context = appContext,
                                fileName = fileName,
                                mimeType = mime,
                                channel = channel
                            ) { written ->
                                callbacks.onProgressDelta(written, fileName)
                            }
                            callbacks.onIncomingFileSaved()
                            call.respondText("""{"ok":true}""", ContentType.Application.Json)
                        }

                        // 10. Upload seluruh batch selesai
                        post("/api/upload/complete") {
                            callbacks.onIncomingUploadCompleted()
                            call.respondText("""{"ok":true}""", ContentType.Application.Json)
                        }
                    }
                }
                server.start(wait = false)
                engine = server
                activePort = port
                return port
            } catch (e: Exception) {
                lastError = e
            }
        }
        throw lastError ?: IllegalStateException("Gagal menjalankan server HTTP lokal")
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

    private fun uniqueEntryName(name: String, used: MutableSet<String>): String {
        val clean = name.replace(Regex("[\\\\/:*?\"<>|]"), "_").ifBlank { "file" }
        if (used.add(clean)) return clean
        val base = clean.substringBeforeLast('.', clean)
        val ext = clean.substringAfterLast('.', "")
        var i = 1
        while (true) {
            val candidate = if (ext.isNotEmpty() && base != clean) "$base ($i).$ext" else "$base ($i)"
            if (used.add(candidate)) return candidate
            i++
        }
    }
}
