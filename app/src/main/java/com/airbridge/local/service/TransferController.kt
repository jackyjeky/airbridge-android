package com.airbridge.local.service

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import com.airbridge.local.model.HotspotInfo
import com.airbridge.local.model.HotspotBandPreference
import com.airbridge.local.model.IncomingTransferRequest
import com.airbridge.local.model.NetworkChoice
import com.airbridge.local.model.ProgressThrottle
import com.airbridge.local.model.ReceiveVisibility
import com.airbridge.local.model.Eta
import com.airbridge.local.model.TransferMetrics
import com.airbridge.local.model.TransferMode
import com.airbridge.local.model.TransferPhase
import com.airbridge.local.model.TransferUiState
import com.airbridge.local.model.TextNote
import com.airbridge.local.model.formatFileSize
import com.airbridge.local.network.HotspotIncompatibleModeException
import com.airbridge.local.network.HotspotManager
import com.airbridge.local.network.NetworkUtils
import com.airbridge.local.nfc.ActiveNfcSession
import com.airbridge.local.nfc.InMemoryNfcDiagnostics
import com.airbridge.local.security.PinLimiter
import com.airbridge.local.server.AirBridgeServer
import com.airbridge.local.server.DownloadLedger
import com.airbridge.local.server.PartialUploads
import com.airbridge.local.server.ServerCallbacks
import com.airbridge.local.server.SessionLifecycle
import com.airbridge.local.security.SessionSecurity
import com.airbridge.local.network.HotspotPeerWatcher
import com.airbridge.local.network.HotspotSignal
import com.airbridge.local.storage.FileResolver
import com.airbridge.local.storage.TransferHistoryStore
import com.airbridge.local.storage.TransferRecord
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import kotlin.coroutines.coroutineContext

object TransferController : ServerCallbacks {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _uiState = MutableStateFlow(TransferUiState())
    val uiState: StateFlow<TransferUiState> = _uiState.asStateFlow()

    private var server: AirBridgeServer? = null
    private var hotspotManager: HotspotManager? = null

    /** The QR auto-continue probe, so stopping the session also stops it. */
    private var probeJob: Job? = null
    /** Pending automatic close after a finished or refused transfer. */
    private var autoCloseJob: Job? = null
    /** The idle countdown of a waiting session. */
    private var idleTimeoutJob: Job? = null

    private val approvalMap = ConcurrentHashMap<String, String>()
    private val bytesCounter = AtomicLong(0L)
    private var transferStartMs = 0L
    /** At most one UI update per 500 ms or 2 MB, never per read. */
    private val uiThrottle = ProgressThrottle()
    /** Smoothed speed, so the ETA does not jump on one burst. */
    private var emaSpeed = 0.0
    /** CPU and Wi-Fi stay awake only while a stream is really running. */
    private var wakeLock: PowerManager.WakeLock? = null
    private var wifiLock: WifiManager.WifiLock? = null

    // One batch of per-file downloads: the ring spans the whole set, not one file.
    private var batchMode = false
    private var batchTotalBytes = 0L
    private var completedBatchBytes = 0L
    /** Which files of this run already reached the browser, shared by request threads. */
    private val downloads = DownloadLedger()
    private val activeIds = mutableSetOf<String>()
    private var activeDownloads = 0
    /** Highest byte mark of each file, across resumed requests. */
    private val fileProgress = mutableMapOf<String, Long>()

    /** Where history goes; set when a session starts. */
    private var appContext: Context? = null
    private var lastSavedUri: Uri? = null
    private var batchRecorded = false

    /** Watches the default network drop or change under a session. */
    private var connectivityManager: ConnectivityManager? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null
    /** The wait before closing an idle session; the "everyone" mode asks for longer. */
    private var unscannedTimeoutMs = UNSCANNED_TIMEOUT_MS

    /** A hotspot that is ready, with the IP the other device reaches it on. */
    private data class StartedHotspot(val info: HotspotInfo?, val ip: String)

    /** A new session's token, and the optional PIN read from the setting or the mode. */
    private fun freshSession(
        appCtx: Context,
        visibility: ReceiveVisibility? = null
    ): Triple<String, Boolean, String> {
        val required = when (visibility) {
            ReceiveVisibility.PROTECTED_PIN -> true
            ReceiveVisibility.EVERYONE_10_MIN -> false
            else -> appCtx
                .getSharedPreferences("airbridge_prefs", Context.MODE_PRIVATE)
                .getBoolean("require_pin", false)
        }
        return Triple(
            SessionSecurity.newToken(),
            required,
            if (required) SessionSecurity.newPin() else ""
        )
    }

    fun startSendSession(context: Context, uris: List<Uri>) {
        val appCtx = context.applicationContext
        appContext = appCtx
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

            val (token, pinRequired, pin) = freshSession(appCtx)
            _uiState.update {
                it.copy(
                    mode = TransferMode.SEND,
                    networkChoice = NetworkChoice.AUTO,
                    phase = TransferPhase.STARTING,
                    filesToSend = resolved,
                    totalBytes = resolved.sumOf { f -> f.size },
                    bytesTransferred = 0L,
                    speedBytesPerSec = 0L,
                    pendingApproval = null,
                    errorMessage = null,
                    peerConnected = false,
                    senderApprovalGranted = false,
                    canReturnToWifi = false,
                    manualHotspotOverride = false,
                    sessionToken = token,
                    pinRequired = pinRequired,
                    sessionPin = pin,
                    outgoingTexts = emptyList(),
                    incomingTexts = emptyList(),
                    statusMessage = "Menyiapkan server lokal..."
                )
            }
            bootNetworkAndServer(appCtx, NetworkChoice.AUTO)
        }
    }

    fun startReceiveSession(context: Context, visibility: ReceiveVisibility? = null) {
        val appCtx = context.applicationContext
        appContext = appCtx
        scope.launch {
            stopInternal(appCtx, resetToIdle = false)
            unscannedTimeoutMs = visibility?.let { ReceiveVisibility.timeoutMs(it) } ?: UNSCANNED_TIMEOUT_MS
            val (token, pinRequired, pin) = freshSession(appCtx, visibility)
            _uiState.update {
                it.copy(
                    mode = TransferMode.RECEIVE,
                    networkChoice = NetworkChoice.AUTO,
                    phase = TransferPhase.STARTING,
                    filesToSend = emptyList(),
                    receivedCount = 0,
                    totalBytes = 0L,
                    bytesTransferred = 0L,
                    speedBytesPerSec = 0L,
                    pendingApproval = null,
                    errorMessage = null,
                    peerConnected = false,
                    senderApprovalGranted = false,
                    canReturnToWifi = false,
                    manualHotspotOverride = false,
                    sessionToken = token,
                    pinRequired = pinRequired,
                    sessionPin = pin,
                    outgoingTexts = emptyList(),
                    incomingTexts = emptyList(),
                    receiveVisibility = visibility,
                    statusMessage = "Menyalakan mode Terima..."
                )
            }
            bootNetworkAndServer(appCtx, NetworkChoice.AUTO)
        }
    }

    /** Starts a session that shares text or a link only (from the share sheet or the app). */
    fun startTextSession(context: Context, text: String) {
        val appCtx = context.applicationContext
        appContext = appCtx
        val note = text.trim()
        if (note.isEmpty()) return
        scope.launch {
            stopInternal(appCtx, resetToIdle = false)
            val (token, pinRequired, pin) = freshSession(appCtx)
            _uiState.update {
                it.copy(
                    mode = TransferMode.SEND,
                    networkChoice = NetworkChoice.AUTO,
                    phase = TransferPhase.STARTING,
                    filesToSend = emptyList(),
                    totalBytes = 0L,
                    bytesTransferred = 0L,
                    speedBytesPerSec = 0L,
                    pendingApproval = null,
                    errorMessage = null,
                    peerConnected = false,
                    senderApprovalGranted = false,
                    canReturnToWifi = false,
                    manualHotspotOverride = false,
                    sessionToken = token,
                    pinRequired = pinRequired,
                    sessionPin = pin,
                    outgoingTexts = listOf(TextNote(note)),
                    incomingTexts = emptyList(),
                    statusMessage = "Menyiapkan server lokal..."
                )
            }
            bootNetworkAndServer(appCtx, NetworkChoice.AUTO)
        }
    }

    /** Shares a text or link as its own one-shot session. */
    fun shareText(context: Context, text: String) {
        val note = text.trim()
        if (note.isEmpty()) return
        startTextSession(context, note)
    }

    /**
     * Switches the running session between the shared Wi-Fi and the offline
     * hotspot. It restarts only the server and network: `filesToSend` is reused
     * as it is, so the temporary URI permissions from the share sheet stay.
     */
    fun switchSessionNetwork(context: Context, forceHotspot: Boolean) {
        val appCtx = context.applicationContext
        appContext = appCtx
        scope.launch {
            val state = _uiState.value
            if (state.mode == TransferMode.IDLE) return@launch
            server?.stop()
            server = null
            hotspotManager?.stopHotspot()
            if (forceHotspot) {
                val canReturn = NetworkUtils.hasReusableWifiOrHotspot(appCtx)
                _uiState.update {
                    it.copy(
                        networkChoice = NetworkChoice.FORCE_HOTSPOT,
                        canReturnToWifi = canReturn,
                        manualHotspotOverride = true,
                        peerConnected = false,
                        phase = TransferPhase.STARTING,
                        isUsingHotspot = false,
                        hotspotInfo = null,
                        serverUrl = null,
                        errorMessage = null,
                        statusMessage = "Beralih ke Hotspot Offline..."
                    )
                }
                bootNetworkAndServer(appCtx, NetworkChoice.FORCE_HOTSPOT)
            } else {
                _uiState.update {
                    it.copy(
                        networkChoice = NetworkChoice.AUTO,
                        canReturnToWifi = false,
                        manualHotspotOverride = false,
                        peerConnected = false,
                        phase = TransferPhase.STARTING,
                        isUsingHotspot = false,
                        hotspotInfo = null,
                        serverUrl = null,
                        errorMessage = null,
                        statusMessage = "Kembali ke Wi-Fi..."
                    )
                }
                bootNetworkAndServer(appCtx, NetworkChoice.AUTO)
            }
        }
    }

    /**
     * The automatic order: a Personal Hotspot already on, then the Wi-Fi the
     * phone is on, then the LocalOnlyHotspot (or the Personal Hotspot the
     * system insists on).
     */
    /** Restarts the running session on the current network, keeping its files. */
    fun restartSession(context: Context) {
        switchSessionNetwork(context, _uiState.value.networkChoice == NetworkChoice.FORCE_HOTSPOT)
    }

    /**
     * Notices the Wi-Fi dropping or changing under a running session: the IP
     * in the QR may no longer be reachable, so the user is told to restart.
     */
    private fun watchNetwork(appCtx: Context) {
        if (networkCallback != null) return
        val manager = appCtx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return
        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onLost(network: Network) {
                _uiState.update {
                    if (it.phase == TransferPhase.STARTING || it.phase == TransferPhase.WAITING_CONNECTION) {
                        it.copy(
                            statusMessage = "Jaringan berubah atau terputus",
                            errorMessage = "Koneksi jaringan hilang. Tekan Mulai Ulang Sesi untuk menyambung lagi."
                        )
                    } else {
                        it
                    }
                }
            }
        }
        runCatching { manager.registerDefaultNetworkCallback(callback) }
        connectivityManager = manager
        networkCallback = callback
    }

    private fun stopWatchingNetwork() {
        networkCallback?.let { callback ->
            runCatching { connectivityManager?.unregisterNetworkCallback(callback) }
        }
        networkCallback = null
        connectivityManager = null
    }

    private suspend fun bootNetworkAndServer(appCtx: Context, choice: NetworkChoice) {
        try {
            TransferForegroundService.start(appCtx, _uiState.value.filesToSend.map { it.uri })
            watchNetwork(appCtx)

            var hotspotInfo: HotspotInfo? = null
            var ip: String? = null

            if (choice == NetworkChoice.FORCE_HOTSPOT) {
                val started = startHotspotWithFallback(appCtx)
                hotspotInfo = started.info
                ip = started.ip
            } else {
                // Layer 1: a Personal Hotspot that is already on.
                ip = NetworkUtils.findActivePersonalHotspotIp()
                // Layer 2: the Wi-Fi network the phone is joined to.
                if (ip == null && NetworkUtils.isConnectedToWifi(appCtx)) {
                    ip = NetworkUtils.findBestLocalIp(preferHotspot = false)
                }
                // Layer 3: turn on the LocalOnlyHotspot.
                if (ip == null) {
                    val started = startHotspotWithFallback(appCtx)
                    hotspotInfo = started.info
                    ip = started.ip
                }
            }

            val resolvedIp = ip ?: throw IllegalStateException(
                "Gagal mendeteksi IP lokal. Pastikan Wi-Fi aktif atau coba Hotspot Offline."
            )
            val isUsingHotspot = hotspotInfo != null

            val session = _uiState.value
            val srv = AirBridgeServer(
                appCtx,
                this,
                session.sessionToken,
                resolvedIp,
                session.sessionPin.takeIf { session.pinRequired }
            )
            val port = srv.start()
            server = srv

            val url = "http://$resolvedIp:$port/s/${session.sessionToken}"
            // A Wi-Fi router shared with others, not our own hotspot: ask before showing files.
            val sharedWifi = !isUsingHotspot && NetworkUtils.findActivePersonalHotspotIp() == null
            // A tap on NFC opens the same URL the QR shows, while the session waits.
            ActiveNfcSession.setUrl(url)
            _uiState.update {
                it.copy(
                    phase = TransferPhase.WAITING_CONNECTION,
                    isUsingHotspot = isUsingHotspot,
                    hotspotInfo = hotspotInfo,
                    activeHotspotBand = hotspotInfo?.band ?: HotspotBandPreference.AUTO,
                    serverUrl = url,
                    peerConnected = false,
                    isSharedWifiNetwork = sharedWifi,
                    errorMessage = null,
                    statusMessage = if (isUsingHotspot) {
                        "Scan QR 1 (Wi-Fi) lalu QR 2 (Browser) di perangkat tujuan"
                    } else {
                        "Satu Wi-Fi terdeteksi • Cukup scan 1 QR atau buka alamat di browser"
                    }
                )
            }
            TransferForegroundService.updateNotification(appCtx, "AirBridge Aktif • Siap Transfer")
            // Nothing scanned yet: the hotspot is not left on for ever.
            scheduleIdleTimeout(unscannedTimeoutMs)
            syncTile()
        } catch (e: Exception) {
            hotspotManager?.stopHotspot()
            server?.stop()
            server = null
            TransferForegroundService.stop(appCtx)
            _uiState.update {
                it.copy(
                    phase = TransferPhase.ERROR,
                    errorMessage = e.message ?: "Terjadi kesalahan saat memulai sesi."
                )
            }
        }
    }

    /**
     * Starts our LocalOnlyHotspot; when the system refuses because a Personal
     * Hotspot is on, waits a moment and uses that hotspot's address instead.
     */
    private suspend fun startHotspotWithFallback(appCtx: Context): StartedHotspot {
        try {
            return startHotspotAndFindIp(appCtx)
        } catch (_: HotspotIncompatibleModeException) {
            delay(200)
            val ip = NetworkUtils.findActivePersonalHotspotIp()
                ?: throw IllegalStateException(
                    "Hotspot Pribadi HP aktif tapi IP-nya tidak terbaca. Matikan Hotspot Pribadi di pengaturan, lalu coba lagi."
                )
            _uiState.update { it.copy(statusMessage = "Memakai Hotspot Pribadi yang sudah aktif...") }
            return StartedHotspot(null, ip)
        }
    }

    private suspend fun startHotspotAndFindIp(appCtx: Context): StartedHotspot {
        _uiState.update { it.copy(statusMessage = "Menyalakan Hotspot Lokal (0% Kuota)...") }
        val hm = hotspotManager ?: HotspotManager(appCtx).also { hotspotManager = it }
        val info = hm.startHotspot()
        // startHotspot already polled for the SoftAP address (up to 6 s).
        var ip: String? = hm.softApIp
        val mode = if (ip != null) {
            hm.detectionMode
        } else {
            // Only a Personal Hotspot that is already on can rescue this.
            ip = NetworkUtils.findActivePersonalHotspotIp()
            if (ip != null) "personal_hotspot" else "timeout"
        }
        val resolved = ip ?: throw IllegalStateException(
            "IP hotspot lokal tidak terbaca. Pastikan Wi-Fi/Lokasi aktif, lalu coba lagi."
        )
        InMemoryNfcDiagnostics.record(
            "Hotspot",
            "server IP=$resolved • interface=${hm.softApInterface ?: "-"} • mode=$mode"
        )
        return StartedHotspot(info, resolved)
    }

    /**
     * Waits for the first device on the hotspot while QR 1 is shown: a passive
     * mDNS packet, a TCP/RST answer or an HTTP request, whichever comes first.
     * Cancelling the caller stops the watcher and releases its multicast lock.
     */
    suspend fun awaitHotspotPeer(
        context: Context,
        serverUrl: String,
        onSignal: (HotspotSignal) -> Unit
    ) {
        val found = CompletableDeferred<HotspotSignal>()
        val watcher = HotspotPeerWatcher(context.applicationContext, serverUrl) { signal ->
            onSignal(signal)
            found.complete(signal)
        }
        val job = coroutineContext[Job]
        probeJob = job
        try {
            withContext(Dispatchers.IO) { watcher.start() }
            found.await()
        } finally {
            watcher.stop()
            if (probeJob === job) probeJob = null
        }
    }

    /**
     * Closes the network a short grace period after a transfer ends, leaving
     * the final card on screen until the user presses Selesai. A newer call
     * replaces an older one, and an explicit stop cancels it.
     */
    fun scheduleSessionAutoClose(reason: SessionCloseReason, delayMs: Long) {
        autoCloseJob?.cancel()
        InMemoryNfcDiagnostics.record("Transfer", "autoClose mulai ${delayMs}ms ($reason)")
        autoCloseJob = scope.launch {
            delay(delayMs)
            closeNetworkKeepingCard(reason)
        }
    }

    /** A new request means the browser is back: the goodbye countdown stops. */
    private fun cancelAutoClose(reason: String) {
        if (autoCloseJob?.isActive == true) {
            autoCloseJob?.cancel()
            autoCloseJob = null
            InMemoryNfcDiagnostics.record("Transfer", "autoClose dibatalkan ($reason)")
        }
    }

    /**
     * Gives the network back (token, server, hotspot, service and locks) but
     * keeps the COMPLETED / DECLINED / ERROR card visible. The token is
     * cleared, so the old /s/<token> URL serves nothing.
     */
    private fun closeNetworkKeepingCard(reason: SessionCloseReason) {
        ActiveNfcSession.clear()
        cancelIdleTimeout()
        releaseTransferLocks()
        server?.stop()
        server = null
        hotspotManager?.stopHotspot()
        stopWatchingNetwork()
        appContext?.let { TransferForegroundService.stop(it) }
        val message = when (reason) {
            SessionCloseReason.COMPLETED -> "Selesai • sesi ditutup"
            SessionCloseReason.DECLINED -> "Transfer ditolak • sesi ditutup"
            SessionCloseReason.ERROR -> "Terjadi kesalahan • sesi ditutup"
            SessionCloseReason.TIMEOUT -> "Sesi berakhir otomatis karena tidak ada aktivitas"
        }
        _uiState.update {
            it.copy(
                sessionToken = "",
                serverUrl = null,
                peerConnected = false,
                idleTimeoutAtElapsedMs = null,
                phase = if (reason == SessionCloseReason.TIMEOUT) TransferPhase.TIMEOUT else it.phase,
                statusMessage = message
            )
        }
        syncTile()
    }

    /**
     * (Re)starts the idle countdown. The deadline uses elapsedRealtime, so a
     * clock change cannot stretch or cut it.
     */
    private fun scheduleIdleTimeout(durationMs: Long) {
        cancelIdleTimeout()
        val deadline = SystemClock.elapsedRealtime() + durationMs
        _uiState.update { it.copy(idleTimeoutAtElapsedMs = deadline) }
        idleTimeoutJob = scope.launch {
            delay(durationMs)
            // The transfer may have started in the very last second: never cut it.
            // A partial multi-file run may still wait for the next download, though.
            val state = _uiState.value
            val awaitingMore = activeDownloads == 0 && downloads.hasFinished()
            if (!SessionLifecycle.idleTimeoutMayClose(state.phase, awaitingMore)) return@launch
            closeNetworkKeepingCard(SessionCloseReason.TIMEOUT)
        }
    }

    private fun cancelIdleTimeout() {
        idleTimeoutJob?.cancel()
        idleTimeoutJob = null
        if (_uiState.value.idleTimeoutAtElapsedMs != null) {
            _uiState.update { it.copy(idleTimeoutAtElapsedMs = null) }
        }
    }

    /**
     * Keeps the CPU and the Wi-Fi radio awake while bytes are really moving:
     * a partial wake lock plus a full-performance Wi-Fi lock, both idempotent.
     * WAKE_LOCK is already in the manifest, so no new permission is touched.
     */
    @Synchronized
    private fun acquireTransferLocks() {
        val ctx = appContext ?: return
        if (wakeLock == null) {
            wakeLock = runCatching {
                (ctx.getSystemService(Context.POWER_SERVICE) as? PowerManager)
                    ?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "AirBridge:transfer")
                    ?.apply {
                        setReferenceCounted(false)
                        acquire()
                    }
            }.getOrNull()
        }
        if (wifiLock == null) {
            val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                WifiManager.WIFI_MODE_FULL_LOW_LATENCY
            } else {
                @Suppress("DEPRECATION")
                WifiManager.WIFI_MODE_FULL_HIGH_PERF
            }
            wifiLock = runCatching {
                (ctx.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager)
                    ?.createWifiLock(mode, "AirBridge:transfer")
                    ?.apply {
                        setReferenceCounted(false)
                        acquire()
                    }
            }.getOrNull()
        }
    }

    @Synchronized
    private fun releaseTransferLocks() {
        runCatching { wakeLock?.release() }
        wakeLock = null
        runCatching { wifiLock?.release() }
        wifiLock = null
    }

    /** Redraws the Quick Settings tile after a phase change. */
    private fun syncTile() {
        appContext?.let { TileSync.sync(it) }
    }

    /** The QR step changed (1 -> 2), so the countdown starts again. */
    fun onQrStepChanged() {
        val state = _uiState.value
        if (state.phase != TransferPhase.WAITING_CONNECTION) return
        scheduleIdleTimeout(
            if (state.peerConnected) connectedTimeoutMs() else unscannedTimeoutMs
        )
    }

    /** The idle window once the browser is open: longer for the "everyone" mode. */
    private fun connectedTimeoutMs(): Long =
        if (_uiState.value.receiveVisibility == ReceiveVisibility.EVERYONE_10_MIN) {
            ReceiveVisibility.EVERYONE_TIMEOUT_MS
        } else {
            CONNECTED_IDLE_TIMEOUT_MS
        }

    fun grantSenderApproval() {
        _uiState.update {
            if (it.phase == TransferPhase.WAITING_APPROVAL && it.mode == TransferMode.SEND) {
                it.copy(
                    senderApprovalGranted = true,
                    phase = TransferPhase.WAITING_CONNECTION,
                    statusMessage = "Akses diizinkan • Menunggu tindakan di browser"
                )
            } else {
                it
            }
        }
        if (_uiState.value.phase == TransferPhase.WAITING_CONNECTION) {
            scheduleIdleTimeout(CONNECTED_IDLE_TIMEOUT_MS)
        }
    }

    fun denySenderApproval() {
        _uiState.update {
            it.copy(
                phase = TransferPhase.DECLINED,
                statusMessage = "Permintaan ditolak • sesi ditutup"
            )
        }
        scheduleSessionAutoClose(SessionCloseReason.DECLINED, delayMs = 1200L)
    }

    fun respondToIncomingApproval(transferId: String, approved: Boolean) {
        approvalMap[transferId] = if (approved) "APPROVED" else "DECLINED"
        if (approved) {
            val req = _uiState.value.pendingApproval
            bytesCounter.set(0L)
            transferStartMs = System.currentTimeMillis()
            uiThrottle.reset()
            _uiState.update {
                it.copy(
                    phase = TransferPhase.TRANSFERRING,
                    totalBytes = req?.totalSize ?: 0L,
                    bytesTransferred = 0L,
                    speedBytesPerSec = 0L,
                    pendingApproval = null,
                    statusMessage = "Menerima file dari ${req?.senderName ?: "perangkat"}..."
                )
            }
        } else {
            _uiState.update {
                it.copy(
                    phase = TransferPhase.DECLINED,
                    pendingApproval = null,
                    statusMessage = "Permintaan ditolak • sesi ditutup"
                )
            }
            // The browser gets a moment to poll the refusal before the server goes.
            scheduleSessionAutoClose(SessionCloseReason.DECLINED, delayMs = 1200L)
        }
    }

    fun stopSession(context: Context) {
        val appCtx = context.applicationContext
        appContext = appCtx
        scope.launch {
            stopInternal(appCtx, resetToIdle = true)
        }
    }

    private fun stopInternal(appCtx: Context, resetToIdle: Boolean) {
        ActiveNfcSession.clear()
        cancelIdleTimeout()
        releaseTransferLocks()
        unscannedTimeoutMs = UNSCANNED_TIMEOUT_MS
        autoCloseJob?.cancel()
        autoCloseJob = null
        probeJob?.cancel()
        probeJob = null
        stopWatchingNetwork()
        resetBatch()
        server?.stop()
        server = null
        hotspotManager?.stopHotspot()
        approvalMap.clear()
        bytesCounter.set(0L)
        TransferForegroundService.stop(appCtx)

        if (resetToIdle) {
            // Every partial upload goes when the user ends the session.
            appContext?.let { PartialUploads.clear(it) }
            // Everything goes back to the defaults: AUTO, no override, no peer.
            _uiState.update { TransferUiState(deviceName = it.deviceName) }
        }
        syncTile()
    }

    @Synchronized
    private fun resetBatch() {
        batchMode = false
        batchTotalBytes = 0L
        completedBatchBytes = 0L
        batchRecorded = false
        emaSpeed = 0.0
        downloads.reset()
        activeIds.clear()
        activeDownloads = 0
        fileProgress.clear()
    }

    /** Adds one record to the local history and shows a short notice. */
    private fun remember(record: TransferRecord, noticeTitle: String, noticeText: String) {
        val context = appContext ?: return
        TransferHistoryStore.from(context).add(record)
        TransferForegroundService.notifyComplete(context, noticeTitle, noticeText)
    }

    private fun recordSentFiles(itemCount: Int, totalBytes: Long, title: String, uri: String?) {
        val state = _uiState.value
        val duration = (System.currentTimeMillis() - transferStartMs).coerceAtLeast(1L)
        remember(
            TransferRecord(
                id = UUID.randomUUID().toString(),
                direction = TransferRecord.SENT,
                type = TransferRecord.FILE,
                title = title,
                itemCount = itemCount,
                totalBytes = totalBytes,
                durationMs = duration,
                avgSpeedBytesPerSec = totalBytes * 1000 / duration,
                peerDeviceName = state.peerDeviceName,
                timestampMs = System.currentTimeMillis(),
                contentUri = uri
            ),
            "Terkirim ke ${state.peerDeviceName}",
            "$itemCount file"
        )
    }

    // --- ServerCallbacks Implementation ---

    override fun getCurrentState(): TransferUiState = _uiState.value

    override fun onPeerConnected(peerName: String) {
        // The page is back: do not close the session under it.
        cancelAutoClose("request HTTP baru")
        _uiState.update {
            val busy = it.phase == TransferPhase.TRANSFERRING ||
                it.phase == TransferPhase.WAITING_APPROVAL ||
                it.phase == TransferPhase.COMPLETED
            it.copy(
                peerConnected = true,
                peerDeviceName = peerName,
                statusMessage = if (busy) it.statusMessage
                else "$peerName terhubung • Menunggu tindakan di browser"
            )
        }
        // A page was opened: the idle window is longer now.
        if (_uiState.value.phase == TransferPhase.WAITING_CONNECTION) {
            scheduleIdleTimeout(connectedTimeoutMs())
        }
    }

    @Synchronized
    override fun onFileDownloadStarted(id: String, fileName: String, size: Long, batch: Boolean, startOffset: Long) {
        ActiveNfcSession.clear()
        cancelIdleTimeout()
        cancelAutoClose("unduhan mulai")
        acquireTransferLocks()
        syncTile()
        if (!activeIds.add(id)) return
        if (activeIds.size == 1 && !downloads.hasFinished() && !downloads.knows(id)) {
            // A new run: one batch over all files, or just this one. A later
            // file of the same run must not wipe what already finished.
            batchMode = batch
            batchTotalBytes = if (batch) _uiState.value.filesToSend.sumOf { it.size } else size
            completedBatchBytes = 0L
            downloads.reset()
            TransferMetrics.reset()
            fileProgress.clear()
            bytesCounter.set(0L)
            transferStartMs = System.currentTimeMillis()
            uiThrottle.reset()
        }
        // The browser resumes at the offset it kept: that is the truth of what it has.
        fileProgress[id] = startOffset
        activeDownloads += 1
        _uiState.update {
            it.copy(
                phase = TransferPhase.TRANSFERRING,
                totalBytes = batchTotalBytes,
                bytesTransferred = fileProgress.values.sum(),
                speedBytesPerSec = 0L,
                currentFileName = fileName,
                statusMessage = if (startOffset > 0L) {
                    "Melanjutkan $fileName dari ${startOffset / 1024} KB ke ${it.peerDeviceName}..."
                } else {
                    "Mengirim $fileName ke ${it.peerDeviceName}..."
                }
            )
        }
    }

    @Synchronized
    override fun onFileDownloadProgress(id: String, deltaBytes: Long) {
        fileProgress[id] = (fileProgress[id] ?: 0L) + deltaBytes
        val sent = fileProgress.values.sum()
        bytesCounter.set(sent)
        val now = System.currentTimeMillis()
        if (uiThrottle.shouldEmit(now, deltaBytes)) {
            val elapsedSec = ((now - transferStartMs).coerceAtLeast(100L)) / 1000.0
            val speed = (sent / elapsedSec).toLong()
            TransferMetrics.sample(speed, now - transferStartMs, sent)
            _uiState.update {
                it.copy(
                    bytesTransferred = if (it.totalBytes > 0L) sent.coerceAtMost(it.totalBytes) else sent,
                    totalBytes = if (batchMode) batchTotalBytes else it.totalBytes,
                    speedBytesPerSec = speed
                )
            }
        }
    }

    @Synchronized
    override fun onFileDownloadFinished(
        id: String,
        start: Long,
        written: Long,
        expected: Long,
        totalSize: Long,
        failure: String?
    ) {
        if (activeIds.remove(id)) activeDownloads = (activeDownloads - 1).coerceAtLeast(0)
        // Every delivered interval counts, even from a connection that closed:
        // three parallel ranges can cover the file together. Completion is
        // still decided only by the union covering [0, fileSize).
        val complete = totalSize == 0L || downloads.markRange(id, start, written, totalSize)
        val coveredBytes = downloads.coveredBytes(id, totalSize)
        fileProgress[id] = coveredBytes
        bytesCounter.set(fileProgress.values.sum())
        val reason = when {
            complete -> "OK"
            failure != null -> failure
            else -> "INCOMPLETE"
        }
        InMemoryNfcDiagnostics.record(
            "Transfer",
            "HTTP ${if (start > 0L) 206 else 200} • range=$start..${start + written - 1} • " +
                "$written/$expected B • unique=$coveredBytes/$totalSize • alasan=$reason • " +
                "autoClose=" + if (complete) "mulai" else "tidak"
        )
        if (!complete) {
            // Keep the server and the hotspot: the browser can resume.
            if (activeDownloads == 0) {
                _uiState.update {
                    it.copy(
                        phase = TransferPhase.TRANSFERRING,
                        statusMessage = if (coveredBytes < totalSize) {
                            "Terhenti di ${formatFileSize(coveredBytes)} / " +
                                "${formatFileSize(totalSize)} — menunggu lanjut"
                        } else {
                            "Hampir selesai • menunggu konfirmasi akhir"
                        }
                    )
                }
                scheduleIdleTimeout(connectedTimeoutMs())
            }
            return
        }
        if (!batchMode && activeDownloads == 0) {
            _uiState.update {
                it.copy(
                    phase = TransferPhase.COMPLETED,
                    totalBytes = totalSize,
                    bytesTransferred = maxOf(bytesCounter.get(), totalSize),
                    statusMessage = "Berhasil dikirim ke ${it.peerDeviceName} (100% Asli)"
                )
            }
            val item = _uiState.value.filesToSend.firstOrNull { it.id == id }
            recordSentFiles(1, totalSize, item?.name ?: "File", item?.uri?.toString())
            releaseTransferLocks()
            val elapsedSec = ((System.currentTimeMillis() - transferStartMs).coerceAtLeast(100L)) / 1000.0
            TransferMetrics.complete((bytesCounter.get() / elapsedSec).toLong())
            // A resume request may still come: the countdown can be cancelled.
            scheduleSessionAutoClose(SessionCloseReason.COMPLETED, delayMs = COMPLETION_GRACE_MS)
            return
        }
        finishBatchIfDone()
        // Some files may still follow: keep the session, but not forever.
        if (_uiState.value.phase == TransferPhase.TRANSFERRING && activeDownloads == 0) {
            val remaining = _uiState.value.filesToSend.size - downloads.finishedCount()
            _uiState.update {
                it.copy(
                    statusMessage = "${downloads.finishedCount()} file terkirim • $remaining lagi menunggu di browser"
                )
            }
            scheduleIdleTimeout(connectedTimeoutMs())
        }
    }

    @Synchronized
    override fun onBatchCompleteRequested() {
        downloads.markBatchComplete()
        finishBatchIfDone()
    }

    @Synchronized
    override fun onPeerFinishedRequested() {
        downloads.markBatchComplete()
        if (activeDownloads > 0) return
        if (batchMode) {
            finishBatchIfDone()
            return
        }
        // Nothing was downloaded: the browser only wants the session closed.
        cancelIdleTimeout()
        releaseTransferLocks()
        _uiState.update {
            it.copy(
                phase = TransferPhase.COMPLETED,
                statusMessage = "Selesai • sesi ditutup"
            )
        }
        scheduleSessionAutoClose(SessionCloseReason.COMPLETED, delayMs = 1200L)
    }

    override fun getFinishedFileIds(): List<String> = downloads.finishedIds().toList()

    override fun onTextReceived(text: String) {
        ActiveNfcSession.clear()
        cancelIdleTimeout()
        _uiState.update {
            it.copy(incomingTexts = (it.incomingTexts + TextNote(text)).takeLast(20))
        }
        val state = _uiState.value
        remember(
            TransferRecord(
                id = UUID.randomUUID().toString(),
                direction = TransferRecord.RECEIVED,
                type = TransferRecord.TEXT,
                title = text.take(60),
                itemCount = 1,
                totalBytes = text.toByteArray().size.toLong(),
                durationMs = 0,
                avgSpeedBytesPerSec = 0,
                peerDeviceName = state.peerDeviceName,
                timestampMs = System.currentTimeMillis(),
                textContent = text
            ),
            "Teks diterima dari ${state.peerDeviceName}",
            text.take(80)
        )
        scheduleSessionAutoClose(SessionCloseReason.COMPLETED, delayMs = 1800L)
    }

    override fun onSenderApprovalRequested(peerName: String) {
        val state = _uiState.value
        if (state.senderApprovalGranted || state.phase == TransferPhase.WAITING_APPROVAL) return
        cancelIdleTimeout()
        _uiState.update {
            it.copy(
                phase = TransferPhase.WAITING_APPROVAL,
                peerConnected = true,
                peerDeviceName = peerName,
                statusMessage = "$peerName meminta akses kiriman"
            )
        }
        appContext?.let {
            TransferForegroundService.updateNotification(it, "Menunggu persetujuan pengirim")
        }
    }

    override fun onPinLocked() {
        _uiState.update {
            it.copy(
                phase = TransferPhase.ERROR,
                errorMessage = "Sesi ditutup: terlalu banyak percobaan PIN salah",
                statusMessage = "Sesi ditutup: terlalu banyak percobaan PIN salah"
            )
        }
        scheduleSessionAutoClose(SessionCloseReason.ERROR, delayMs = 800L)
    }

    override fun onSourceMissing(fileName: String) {
        _uiState.update {
            it.copy(
                phase = TransferPhase.ERROR,
                errorMessage = "File sumber tidak lagi tersedia atau sudah dihapus",
                statusMessage = "File sumber tidak tersedia: $fileName"
            )
        }
        scheduleSessionAutoClose(SessionCloseReason.ERROR, delayMs = 1000L)
    }

    override fun onTextAcknowledged() {
        ActiveNfcSession.clear()
        cancelIdleTimeout()
        _uiState.update {
            it.copy(
                phase = TransferPhase.COMPLETED,
                statusMessage = "Teks disalin di ${it.peerDeviceName}"
            )
        }
        scheduleSessionAutoClose(SessionCloseReason.COMPLETED, delayMs = 1000L)
    }

    /** Ends the batch once every file went, or the browser said it triggered them all. */
    @Synchronized
    private fun finishBatchIfDone() {
        if (!batchMode) return
        if (activeDownloads > 0) return
        val all = _uiState.value.filesToSend.map { it.id }.toSet()
        val everyFile = all.isNotEmpty() && downloads.containsAll(all)
        if (!everyFile && !downloads.isBatchComplete()) return
        val sent = maxOf(bytesCounter.get(), completedBatchBytes)
        val elapsedSec = ((System.currentTimeMillis() - transferStartMs).coerceAtLeast(100L)) / 1000.0
        _uiState.update {
            it.copy(
                phase = TransferPhase.COMPLETED,
                bytesTransferred = maxOf(sent, batchTotalBytes),
                speedBytesPerSec = (sent / elapsedSec).toLong(),
                statusMessage = "Berhasil dikirim ke ${it.peerDeviceName} (100% Asli)"
            )
        }
        if (!batchRecorded) {
            batchRecorded = true
            recordSentFiles(
                downloads.finishedCount(),
                sent,
                "${downloads.finishedCount()} file",
                null
            )
        }
        // A short pause so the browser can paint its final state first.
        TransferMetrics.complete((sent / elapsedSec).toLong())
        releaseTransferLocks()
        scheduleSessionAutoClose(SessionCloseReason.COMPLETED, delayMs = COMPLETION_GRACE_MS)
    }

    override fun onDownloadStarted(totalBytes: Long, fileName: String) {
        ActiveNfcSession.clear()
        cancelIdleTimeout()
        cancelAutoClose("ZIP mulai")
        acquireTransferLocks()
        syncTile()
        bytesCounter.set(0L)
        transferStartMs = System.currentTimeMillis()
        TransferMetrics.reset()
        uiThrottle.reset()
        _uiState.update {
            it.copy(
                phase = TransferPhase.TRANSFERRING,
                totalBytes = totalBytes,
                bytesTransferred = 0L,
                speedBytesPerSec = 0L,
                currentFileName = fileName,
                statusMessage = "Mengirim ke ${it.peerDeviceName}..."
            )
        }
    }

    override fun onProgressDelta(deltaBytes: Long, fileName: String?) {
        val totalSent = bytesCounter.addAndGet(deltaBytes)
        val now = System.currentTimeMillis()
        if (uiThrottle.shouldEmit(now, deltaBytes)) {
            val elapsedSec = ((now - transferStartMs).coerceAtLeast(100L)) / 1000.0
            val speed = (totalSent / elapsedSec).toLong()
            TransferMetrics.sample(speed, now - transferStartMs, totalSent)
            emaSpeed = Eta.smooth(emaSpeed, speed.toDouble())
            val eta = Eta.formatEta((batchTotalBytes - totalSent).coerceAtLeast(0L), emaSpeed)
            _uiState.update {
                it.copy(
                    bytesTransferred = if (it.totalBytes > 0L) totalSent.coerceAtMost(it.totalBytes) else totalSent,
                    totalBytes = if (batchMode) batchTotalBytes else it.totalBytes,
                    speedBytesPerSec = speed,
                    etaText = eta,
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
                statusMessage = "Berhasil dikirim ke ${it.peerDeviceName} (100% Asli)"
            )
        }
        val files = _uiState.value.filesToSend
        recordSentFiles(
            files.size,
            sent,
            if (files.size == 1) files.first().name else "ZIP ${files.size} file",
            null
        )
        TransferMetrics.complete(avgSpeed)
        releaseTransferLocks()
        scheduleSessionAutoClose(SessionCloseReason.COMPLETED, delayMs = COMPLETION_GRACE_MS)
    }

    override fun onTransferDeclinedByPeer() {
        ActiveNfcSession.clear()
        cancelIdleTimeout()
        _uiState.update {
            it.copy(
                phase = TransferPhase.DECLINED,
                statusMessage = "Ditolak oleh ${it.peerDeviceName}"
            )
        }
        scheduleSessionAutoClose(SessionCloseReason.DECLINED, delayMs = 1000L)
    }

    override fun onIncomingUploadRequest(request: IncomingTransferRequest) {
        ActiveNfcSession.clear()
        cancelIdleTimeout()
        syncTile()
        approvalMap[request.transferId] = "PENDING"
        _uiState.update {
            it.copy(
                phase = TransferPhase.WAITING_APPROVAL,
                pendingApproval = request,
                peerDeviceName = request.senderName.ifBlank { it.peerDeviceName },
                statusMessage = "${request.senderName} ingin mengirim ${request.files.size} file"
            )
        }
    }

    override fun getApprovalStatus(transferId: String): String {
        return approvalMap[transferId] ?: "DECLINED"
    }

    override fun onIncomingUploadStarted(fileName: String) {
        cancelAutoClose("upload mulai")
        acquireTransferLocks()
        TransferMetrics.reset()
        uiThrottle.reset()
        _uiState.update {
            it.copy(
                phase = TransferPhase.TRANSFERRING,
                currentFileName = fileName,
                statusMessage = "Menyimpan $fileName ke Galeri..."
            )
        }
    }

    override fun onIncomingFileSaved(uri: Uri?) {
        lastSavedUri = uri ?: lastSavedUri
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
        val state = _uiState.value
        val duration = (System.currentTimeMillis() - transferStartMs).coerceAtLeast(1L)
        remember(
            TransferRecord(
                id = UUID.randomUUID().toString(),
                direction = TransferRecord.RECEIVED,
                type = TransferRecord.FILE,
                title = "${state.receivedCount} file",
                itemCount = state.receivedCount,
                totalBytes = state.totalBytes,
                durationMs = duration,
                avgSpeedBytesPerSec = avgSpeed,
                peerDeviceName = state.peerDeviceName,
                timestampMs = System.currentTimeMillis(),
                contentUri = lastSavedUri?.toString()
            ),
            "Diterima dari ${state.peerDeviceName}",
            "${state.receivedCount} file"
        )
        lastSavedUri = null
        TransferMetrics.complete(avgSpeed)
        releaseTransferLocks()
        scheduleSessionAutoClose(SessionCloseReason.COMPLETED, delayMs = COMPLETION_GRACE_MS)
    }
}

/** Why a one-shot session is being closed automatically. */
enum class SessionCloseReason { COMPLETED, DECLINED, ERROR, TIMEOUT }

/** The browser gets this long to send a new request before the session closes. */
internal const val COMPLETION_GRACE_MS = 15_000L
/** Idle countdowns: before the peer shows up, and while it only looks around. */
internal const val UNSCANNED_TIMEOUT_MS = 3 * 60_000L
internal const val CONNECTED_IDLE_TIMEOUT_MS = 5 * 60_000L
