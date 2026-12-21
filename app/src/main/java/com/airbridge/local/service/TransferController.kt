package com.airbridge.local.service

import android.content.Context
import android.net.Uri
import com.airbridge.local.model.HotspotInfo
import com.airbridge.local.model.IncomingTransferRequest
import com.airbridge.local.model.NetworkChoice
import com.airbridge.local.model.TransferMode
import com.airbridge.local.model.TransferPhase
import com.airbridge.local.model.TransferUiState
import com.airbridge.local.network.HotspotManager
import com.airbridge.local.network.NetworkUtils
import com.airbridge.local.server.AirBridgeServer
import com.airbridge.local.server.ServerCallbacks
import com.airbridge.local.storage.FileResolver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

object TransferController : ServerCallbacks {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _uiState = MutableStateFlow(TransferUiState())
    val uiState: StateFlow<TransferUiState> = _uiState.asStateFlow()

    private var server: AirBridgeServer? = null
    private var hotspotManager: HotspotManager? = null

    private val approvalMap = ConcurrentHashMap<String, String>()
    private val bytesCounter = AtomicLong(0L)
    private var transferStartMs = 0L
    private var lastUiEmitMs = 0L

    fun setNetworkChoice(context: Context, choice: NetworkChoice) {
        val prev = _uiState.value
        _uiState.update { it.copy(networkChoice = choice) }
        // Jika sesi sedang berjalan, restart otomatis dengan mode jaringan baru
        if (prev.phase == TransferPhase.WAITING_CONNECTION || prev.phase == TransferPhase.ERROR) {
            when (prev.mode) {
                TransferMode.SEND -> startSendSession(context, prev.filesToSend.map { it.uri }, choice)
                TransferMode.RECEIVE -> startReceiveSession(context, choice)
                TransferMode.IDLE -> Unit
            }
        }
    }

    fun startSendSession(
        context: Context,
        uris: List<Uri>,
        choice: NetworkChoice = _uiState.value.networkChoice
    ) {
        val appCtx = context.applicationContext
        scope.launch {
            stopInternal(appCtx, resetToIdle = false)
            val resolved = FileResolver.resolveUris(appCtx, uris)
            if (resolved.isEmpty()) {
                _uiState.update {
                    it.copy(
                        mode = TransferMode.IDLE,
                        phase = TransferPhase.ERROR,
                        errorMessage = "Tidak ada file valid yang dipilih."
                    )
                }
                return@launch
            }

            _uiState.update {
                it.copy(
                    mode = TransferMode.SEND,
                    networkChoice = choice,
                    phase = TransferPhase.STARTING,
                    filesToSend = resolved,
                    totalBytes = resolved.sumOf { f -> f.size },
                    bytesTransferred = 0L,
                    speedBytesPerSec = 0L,
                    pendingApproval = null,
                    errorMessage = null,
                    statusMessage = "Menyiapkan server lokal..."
                )
            }
            bootNetworkAndServer(appCtx, choice)
        }
    }

    fun startReceiveSession(
        context: Context,
        choice: NetworkChoice = _uiState.value.networkChoice
    ) {
        val appCtx = context.applicationContext
        scope.launch {
            stopInternal(appCtx, resetToIdle = false)
            _uiState.update {
                it.copy(
                    mode = TransferMode.RECEIVE,
                    networkChoice = choice,
                    phase = TransferPhase.STARTING,
                    filesToSend = emptyList(),
                    receivedCount = 0,
                    totalBytes = 0L,
                    bytesTransferred = 0L,
                    speedBytesPerSec = 0L,
                    pendingApproval = null,
                    errorMessage = null,
                    statusMessage = "Menyalakan mode Terima..."
                )
            }
            bootNetworkAndServer(appCtx, choice)
        }
    }

    private suspend fun bootNetworkAndServer(appCtx: Context, choice: NetworkChoice) {
        try {
            TransferForegroundService.start(appCtx)

            val shouldUseHotspot = choice == NetworkChoice.FORCE_HOTSPOT ||
                !NetworkUtils.isConnectedToWifi(appCtx)

            var hotspotInfo: HotspotInfo? = null
            if (shouldUseHotspot) {
                _uiState.update { it.copy(statusMessage = "Menyalakan Hotspot Lokal (0% Kuota)...") }
                val hm = hotspotManager ?: HotspotManager(appCtx).also { hotspotManager = it }
                hotspotInfo = hm.startHotspot()
                // Beri jeda singkat agar interface ap0/swlan0 mendapat IPv4
                delay(650)
            }

            var ip: String? = null
            repeat(6) {
                ip = NetworkUtils.findBestLocalIp(preferHotspot = shouldUseHotspot)
                if (ip != null) return@repeat
                delay(350)
            }

            val resolvedIp = ip ?: throw IllegalStateException(
                "Gagal mendeteksi IP lokal. Pastikan Wi-Fi aktif atau coba mode Hotspot Offline."
            )

            val srv = AirBridgeServer(appCtx, this)
            val port = srv.start()
            server = srv

            val url = "http://$resolvedIp:$port"
            _uiState.update {
                it.copy(
                    phase = TransferPhase.WAITING_CONNECTION,
                    isUsingHotspot = shouldUseHotspot,
                    hotspotInfo = hotspotInfo,
                    serverUrl = url,
                    errorMessage = null,
                    statusMessage = if (shouldUseHotspot) {
                        "Scan QR 1 (Wi-Fi) lalu QR 2 (Safari) di iPhone"
                    } else {
                        "Satu Wi-Fi terdeteksi • Cukup scan 1 QR di iPhone"
                    }
                )
            }
            TransferForegroundService.updateNotification(appCtx, "AirBridge Aktif • Siap Transfer")
        } catch (e: Exception) {
            hotspotManager?.stopHotspot()
            server?.stop()
            TransferForegroundService.stop(appCtx)
            _uiState.update {
                it.copy(
                    phase = TransferPhase.ERROR,
                    errorMessage = e.message ?: "Terjadi kesalahan saat memulai sesi."
                )
            }
        }
    }

    fun respondToIncomingApproval(transferId: String, approved: Boolean) {
        approvalMap[transferId] = if (approved) "APPROVED" else "DECLINED"
        if (approved) {
            val req = _uiState.value.pendingApproval
            bytesCounter.set(0L)
            transferStartMs = System.currentTimeMillis()
            lastUiEmitMs = 0L
            _uiState.update {
                it.copy(
                    phase = TransferPhase.TRANSFERRING,
                    totalBytes = req?.totalSize ?: 0L,
                    bytesTransferred = 0L,
                    speedBytesPerSec = 0L,
                    pendingApproval = null,
                    statusMessage = "Menerima file dari ${req?.senderName ?: "iPhone"}..."
                )
            }
        } else {
            _uiState.update {
                it.copy(
                    phase = TransferPhase.WAITING_CONNECTION,
                    pendingApproval = null,
                    statusMessage = "Permintaan ditolak • Menunggu koneksi lain"
                )
            }
        }
    }

    fun stopSession(context: Context) {
        val appCtx = context.applicationContext
        scope.launch {
            stopInternal(appCtx, resetToIdle = true)
        }
    }

    private fun stopInternal(appCtx: Context, resetToIdle: Boolean) {
        server?.stop()
        server = null
        hotspotManager?.stopHotspot()
        approvalMap.clear()
        bytesCounter.set(0L)
        TransferForegroundService.stop(appCtx)

        if (resetToIdle) {
            _uiState.update {
                TransferUiState(
                    deviceName = it.deviceName,
                    networkChoice = it.networkChoice
                )
            }
        }
    }

    // --- ServerCallbacks Implementation ---

    override fun getCurrentState(): TransferUiState = _uiState.value

    override fun onDownloadStarted(totalBytes: Long, fileName: String) {
        bytesCounter.set(0L)
        transferStartMs = System.currentTimeMillis()
        lastUiEmitMs = 0L
        _uiState.update {
            it.copy(
                phase = TransferPhase.TRANSFERRING,
                totalBytes = totalBytes,
                bytesTransferred = 0L,
                speedBytesPerSec = 0L,
                currentFileName = fileName,
                statusMessage = "Mengirim ke iPhone..."
            )
        }
    }

    override fun onProgressDelta(deltaBytes: Long, fileName: String?) {
        val totalSent = bytesCounter.addAndGet(deltaBytes)
        val now = System.currentTimeMillis()
        if (now - lastUiEmitMs >= 120L) {
            lastUiEmitMs = now
            val elapsedSec = ((now - transferStartMs).coerceAtLeast(100L)) / 1000.0
            val speed = (totalSent / elapsedSec).toLong()
            _uiState.update {
                it.copy(
                    bytesTransferred = totalSent,
                    speedBytesPerSec = speed,
                    currentFileName = fileName ?: it.currentFileName
                )
            }
        }
    }

    override fun onDownloadCompleted() {
        val sent = bytesCounter.get()
        val elapsedSec = ((System.currentTimeMillis() - transferStartMs).coerceAtLeast(100L)) / 1000.0
        val avgSpeed = (sent / elapsedSec).toLong()
        _uiState.update {
            it.copy(
                phase = TransferPhase.COMPLETED,
                bytesTransferred = maxOf(sent, it.totalBytes),
                speedBytesPerSec = avgSpeed,
                statusMessage = "Berhasil dikirim ke iPhone (100% Asli)"
            )
        }
    }

    override fun onTransferDeclinedByPeer() {
        _uiState.update {
            it.copy(
                phase = TransferPhase.DECLINED,
                statusMessage = "Ditolak oleh penerima di iPhone"
            )
        }
    }

    override fun onIncomingUploadRequest(request: IncomingTransferRequest) {
        approvalMap[request.transferId] = "PENDING"
        _uiState.update {
            it.copy(
                phase = TransferPhase.WAITING_APPROVAL,
                pendingApproval = request,
                statusMessage = "${request.senderName} ingin mengirim ${request.files.size} file"
            )
        }
    }

    override fun getApprovalStatus(transferId: String): String {
        return approvalMap[transferId] ?: "DECLINED"
    }

    override fun onIncomingUploadStarted(fileName: String) {
        _uiState.update {
            it.copy(
                phase = TransferPhase.TRANSFERRING,
                currentFileName = fileName,
                statusMessage = "Menyimpan $fileName ke Galeri..."
            )
        }
    }

    override fun onIncomingFileSaved() {
        _uiState.update { it.copy(receivedCount = it.receivedCount + 1) }
    }

    override fun onIncomingUploadCompleted() {
        val received = bytesCounter.get()
        val elapsedSec = ((System.currentTimeMillis() - transferStartMs).coerceAtLeast(100L)) / 1000.0
        val avgSpeed = (received / elapsedSec).toLong()
        _uiState.update {
            it.copy(
                phase = TransferPhase.COMPLETED,
                bytesTransferred = maxOf(received, it.totalBytes),
                speedBytesPerSec = avgSpeed,
                statusMessage = "${it.receivedCount} file tersimpan di Galeri / AirBridge"
            )
        }
    }
}
