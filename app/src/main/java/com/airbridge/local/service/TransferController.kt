package com.airbridge.local.service

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import com.airbridge.local.R
import com.airbridge.local.model.HotspotInfo
import com.airbridge.local.model.HotspotBandPreference
import com.airbridge.local.model.IncomingTransferRequest
import com.airbridge.local.model.NetworkChoice
import com.airbridge.local.model.ProgressThrottle
import com.airbridge.local.model.ReceiveVisibility
import com.airbridge.local.model.Eta
import com.airbridge.local.model.DeviceName
import com.airbridge.local.model.TransferMetrics
import com.airbridge.local.model.TransferMode
import com.airbridge.local.model.TransferPhase
import com.airbridge.local.model.TransferUiState
import com.airbridge.local.model.formatFileSize
import com.airbridge.local.network.HotspotIncompatibleModeException
import com.airbridge.local.network.HotspotManager
import com.airbridge.local.network.NetworkUtils
import com.airbridge.local.nfc.ActiveNfcSession
import com.airbridge.local.nfc.InMemoryNfcDiagnostics
import com.airbridge.local.server.ActiveDownloadTracker
import com.airbridge.local.server.AirBridgeServer
import com.airbridge.local.server.ApprovalFlow
import com.airbridge.local.server.DownloadLedger
import com.airbridge.local.server.PartialUploads
import com.airbridge.local.server.ServerCallbacks
import com.airbridge.local.server.SessionLifecycle
import com.airbridge.local.server.UploadBatchTracker
import com.airbridge.local.security.SessionSecurity
import com.airbridge.local.network.HotspotPeerWatcher
import com.airbridge.local.network.HotspotSignal
import com.airbridge.local.storage.FileResolver
import com.airbridge.local.storage.TransferHistoryStore
import com.airbridge.local.storage.TransferRecord
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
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
    /** Serializes start/restart/switch/stop so two hotspot starts never overlap. */
    private var bootJob: Job? = null
    /** Pending automatic close after a finished or refused transfer. */
    private var autoCloseJob: Job? = null
    /** The idle countdown of a waiting session. */
    private var idleTimeoutJob: Job? = null

    @Synchronized
    private fun launchBoot(block: suspend () -> Unit) {
        val previous = bootJob
        bootJob = scope.launch {
            previous?.cancelAndJoin()
            block()
        }
    }

    private val approvalMap = ConcurrentHashMap<String, String>()
    /** Tracks expected/completed files per incoming batch to avoid duplicate finishes. */
    private val uploadBatch = UploadBatchTracker()
    private val bytesCounter = AtomicLong(0L)
    private var transferStartMs = 0L
    /** At most one UI update per 500 ms or 2 MB, never per read. */
    private val uiThrottle = ProgressThrottle()
    /** Smoothed speed, so the ETA does not jump on one burst. */
    private var emaSpeed = 0.0

    // One batch of per-file downloads: the ring spans the whole set, not one file.
    private var batchMode = false
    private var batchTotalBytes = 0L
    /** Which files of this run already reached the browser, shared by request threads. */
    private val downloads = DownloadLedger()
    private val activeTracker = ActiveDownloadTracker()
    /** Highest byte mark of each file, across resumed requests. */
    private val fileProgress = mutableMapOf<String, Long>()

    /** Where history goes; set when a session starts. */
    private var appContext: Context? = null
    private var lastSavedUri: Uri? = null
    private var batchRecorded = false
    @Volatile
    private var lastSubsetTag: String? = null

    /** Watches the default network drop or change under a session. */
    private var connectivityManager: ConnectivityManager? = null
    private var networkCallback: ConnectivityManager.NetworkCallback? = null
    /** The wait before closing an idle session; the "everyone" mode asks for longer. */
    private var unscannedTimeoutMs = UNSCANNED_TIMEOUT_MS

    /** A hotspot that is ready, with the IP the other device reaches it on. */
    private data class StartedHotspot(val info: HotspotInfo?, val ip: String)

    /** One UI message from the app context: every session sets it first. */
    private fun text(resId: Int, vararg args: Any): String =
        appContext?.getString(resId, *args).orEmpty()

    /** The estimate as text in the app's language; null while it is unknown. */
    private fun etaText(span: Eta.Span?): String? = when (span) {
        null -> null
        is Eta.Span.Seconds -> text(R.string.eta_seconds, span.seconds)
        is Eta.Span.Minutes -> text(R.string.eta_minutes, span.minutes, span.seconds)
        is Eta.Span.Hours -> text(R.string.eta_hours, span.hours, span.minutes)
    }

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

    /** Selects the default mode used when starting the next session (Same Network or Offline 5 GHz). */
    fun setPreferredNetworkChoice(choice: NetworkChoice) {
        _uiState.update { it.copy(preferredNetworkChoice = choice) }
    }

    fun startSendSession(context: Context, uris: List<Uri>) {
        val appCtx = context.applicationContext
        appContext = appCtx
        launchBoot {
            stopInternal(appCtx, resetToIdle = false)
            val resolved = FileResolver.resolveUris(appCtx, uris)
            if (resolved.isEmpty()) {
                _uiState.update {
                    it.copy(
                        mode = TransferMode.IDLE,
                        phase = TransferPhase.ERROR,
                        errorMessage = text(R.string.no_valid_files)
                    )
                }
                return@launchBoot
            }

            val choice = _uiState.value.preferredNetworkChoice
            val (token, pinRequired, pin) = freshSession(appCtx)
            _uiState.update {
                it.copy(
                    mode = TransferMode.SEND,
                    networkChoice = choice,
                    phase = TransferPhase.STARTING,
                    filesToSend = resolved,
                    totalBytes = resolved.sumOf { f -> f.size },
                    bytesTransferred = 0L,
                    speedBytesPerSec = 0L,
                    etaText = null,
                    fileProgressBytes = emptyMap(),
                    finishedFileIds = emptySet(),
                    transferElapsedMs = 0L,
                    pendingApproval = null,
                    errorMessage = null,
                    peerConnected = false,
                    senderApprovalGranted = false,
                    canReturnToWifi = false,
                    manualHotspotOverride = choice == NetworkChoice.FORCE_HOTSPOT,
                    sessionToken = token,
                    pinRequired = pinRequired,
                    sessionPin = pin,
                    statusMessage = text(R.string.preparing_server)
                )
            }
            bootNetworkAndServer(appCtx, choice)
        }
    }

    fun startReceiveSession(context: Context, visibility: ReceiveVisibility? = null) {
        val appCtx = context.applicationContext
        appContext = appCtx
        launchBoot {
            stopInternal(appCtx, resetToIdle = false)
            unscannedTimeoutMs = visibility?.let { ReceiveVisibility.timeoutMs(it) } ?: UNSCANNED_TIMEOUT_MS
            val choice = _uiState.value.preferredNetworkChoice
            val (token, pinRequired, pin) = freshSession(appCtx, visibility)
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
                    etaText = null,
                    fileProgressBytes = emptyMap(),
                    finishedFileIds = emptySet(),
                    transferElapsedMs = 0L,
                    pendingApproval = null,
                    errorMessage = null,
                    peerConnected = false,
                    senderApprovalGranted = false,
                    canReturnToWifi = false,
                    manualHotspotOverride = choice == NetworkChoice.FORCE_HOTSPOT,
                    sessionToken = token,
                    pinRequired = pinRequired,
                    sessionPin = pin,
                    receiveVisibility = visibility,
                    statusMessage = text(R.string.starting_receive)
                )
            }
            bootNetworkAndServer(appCtx, choice)
        }
    }

    /**
     * Switches the running session between the shared Wi-Fi and the offline
     * hotspot. It restarts only the server and network: `filesToSend` is reused
     * as it is, so the temporary URI permissions from the share sheet stay.
     */
    fun switchSessionNetwork(context: Context, forceHotspot: Boolean) {
        val appCtx = context.applicationContext
        appContext = appCtx
        launchBoot {
            val state = _uiState.value
            if (state.mode == TransferMode.IDLE) return@launchBoot
            probeJob?.cancel()
            probeJob = null
            cancelIdleTimeout()
            autoCloseJob?.cancel()
            autoCloseJob = null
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
                        statusMessage = text(R.string.switching_hotspot)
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
                        statusMessage = text(R.string.switching_wifi)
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

    /** The QR 1 emergency link: restart the hotspot explicitly on 2.4 GHz. */
    fun restartOn24Ghz(context: Context) {
        val appCtx = context.applicationContext
        appContext = appCtx
        launchBoot {
            probeJob?.cancel()
            probeJob = null
            cancelIdleTimeout()
            autoCloseJob?.cancel()
            autoCloseJob = null
            server?.stop()
            server = null
            hotspotManager?.stopHotspot()
            _uiState.update {
                it.copy(
                    phase = TransferPhase.STARTING,
                    hotspotInfo = null,
                    peerConnected = false,
                    serverUrl = null,
                    errorMessage = null,
                    statusMessage = text(R.string.switching_24ghz)
                )
            }
            bootNetworkAndServer(appCtx, NetworkChoice.FORCE_HOTSPOT, force24Ghz = true)
        }
    }

    /** Reads the device name once the app has a context (startup and resume). */
    fun refreshDeviceName(context: Context) {
        val appCtx = context.applicationContext
        _uiState.update { it.copy(deviceName = DeviceName.display(appCtx)) }
    }

    /** Saves a new name (or clears it back to the system default) and shows it at once. */
    fun renameDevice(context: Context, raw: String) {
        val appCtx = context.applicationContext
        DeviceName.saveCustom(appCtx, raw)
        _uiState.update { it.copy(deviceName = DeviceName.display(appCtx)) }
        syncTile()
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
                    if (SessionLifecycle.shouldFlagNetworkLost(it.phase, it.isUsingHotspot, it.networkChoice)) {
                        it.copy(
                            statusMessage = text(R.string.network_changed),
                            errorMessage = text(R.string.network_lost)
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

    private suspend fun bootNetworkAndServer(
        appCtx: Context,
        choice: NetworkChoice,
        force24Ghz: Boolean = false
    ) {
        try {
            TransferForegroundService.start(appCtx, _uiState.value.filesToSend.map { it.uri })
            watchNetwork(appCtx)

            var hotspotInfo: HotspotInfo? = null
            var ip: String? = null

            if (choice == NetworkChoice.FORCE_HOTSPOT) {
                val started = startHotspotWithFallback(appCtx, force24Ghz)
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
                    val started = startHotspotWithFallback(appCtx, force24Ghz)
                    hotspotInfo = started.info
                    ip = started.ip
                }
            }

            val resolvedIp = ip ?: throw IllegalStateException(
                appCtx.getString(R.string.local_ip_failed)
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
                    activeHotspotBand = hotspotManager?.lastBand ?: hotspotInfo?.band ?: HotspotBandPreference.AUTO,
                    activeHotspotMode = hotspotManager?.lastMode ?: "-",
                    serverUrl = url,
                    peerConnected = false,
                    isSharedWifiNetwork = sharedWifi,
                    errorMessage = null,
                    statusMessage = if (isUsingHotspot) {
                        if (hotspotManager?.lastFallback != null) {
                            text(R.string.status_hotspot_fallback)
                        } else {
                            text(R.string.status_hotspot_qr)
                        }
                    } else {
                        text(R.string.status_shared_wifi)
                    }
                )
            }
            TransferForegroundService.updateNotification(appCtx, text(R.string.notification_active))
            // Nothing scanned yet: the hotspot is not left on for ever.
            scheduleIdleTimeout(unscannedTimeoutMs)
            syncTile()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            hotspotManager?.stopHotspot()
            server?.stop()
            server = null
            TransferForegroundService.stop(appCtx)
            _uiState.update {
                it.copy(
                    phase = TransferPhase.ERROR,
                    statusMessage = text(R.string.hotspot_start_failed),
                    errorMessage = e.message ?: text(R.string.session_start_failed)
                )
            }
        }
    }

    /**
     * Starts our LocalOnlyHotspot; when the system refuses because a Personal
     * Hotspot is on, waits a moment and uses that hotspot's address instead.
     */
    private suspend fun startHotspotWithFallback(
        appCtx: Context,
        force24Ghz: Boolean = false
    ): StartedHotspot {
        try {
            return startHotspotAndFindIp(appCtx, force24Ghz)
        } catch (_: HotspotIncompatibleModeException) {
            delay(200)
            val ip = NetworkUtils.findActivePersonalHotspotIp()
                ?: throw IllegalStateException(
                    appCtx.getString(R.string.personal_hotspot_ip_unreadable)
                )
            _uiState.update { it.copy(statusMessage = text(R.string.using_existing_personal_hotspot)) }
            return StartedHotspot(null, ip)
        }
    }

    private suspend fun startHotspotAndFindIp(
        appCtx: Context,
        force24Ghz: Boolean = false
    ): StartedHotspot {
        _uiState.update { it.copy(statusMessage = text(R.string.starting_local_hotspot)) }
        val hm = hotspotManager ?: HotspotManager(appCtx).also { hotspotManager = it }
        val info = hm.startHotspot(if (force24Ghz) HotspotBandPreference.GHZ_2_4 else HotspotBandPreference.AUTO)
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
            appCtx.getString(R.string.hotspot_ip_unreadable)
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
        server?.stop()
        server = null
        hotspotManager?.stopHotspot()
        stopWatchingNetwork()
        appContext?.let { TransferForegroundService.stop(it) }
        val message = when (reason) {
            SessionCloseReason.COMPLETED -> text(R.string.session_closed_done)
            SessionCloseReason.DECLINED -> text(R.string.session_closed_declined)
            SessionCloseReason.CANCELLED -> text(R.string.session_closed_cancelled)
            SessionCloseReason.ERROR -> text(R.string.session_closed_error)
            SessionCloseReason.TIMEOUT -> text(R.string.session_closed_timeout)
        }
        _uiState.update {
            it.copy(
                sessionToken = "",
                serverUrl = null,
                peerConnected = false,
                idleTimeoutAtElapsedMs = null,
                phase = when (reason) {
                    SessionCloseReason.COMPLETED -> it.phase
                    SessionCloseReason.DECLINED -> TransferPhase.DECLINED
                    SessionCloseReason.CANCELLED -> TransferPhase.CANCELLED
                    SessionCloseReason.ERROR -> TransferPhase.ERROR
                    SessionCloseReason.TIMEOUT -> TransferPhase.TIMEOUT
                },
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
            val awaitingMore = activeTracker.totalActive == 0 && downloads.hasFinished()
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
                    statusMessage = text(R.string.sender_access_granted)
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
                pendingApproval = null,
                statusMessage = text(R.string.request_declined)
            )
        }
        scheduleSessionAutoClose(SessionCloseReason.DECLINED, delayMs = 1200L)
    }

    fun respondToIncomingApproval(transferId: String, approved: Boolean) {
        if (!ApprovalFlow.mayAnswerIncoming(_uiState.value.phase)) {
            // A closed session keeps its answer: a late or repeated reply never reopens it.
            approvalMap[transferId] = "DECLINED"
            _uiState.update { it.copy(pendingApproval = null) }
            return
        }
        approvalMap[transferId] = if (approved) "APPROVED" else "DECLINED"
        if (approved) {
            val req = _uiState.value.pendingApproval
            bytesCounter.set(0L)
            transferStartMs = System.currentTimeMillis()
            TransferMetrics.reset()
            emaSpeed = 0.0
            uiThrottle.reset()
            _uiState.update {
                it.copy(
                    phase = TransferPhase.TRANSFERRING,
                    totalBytes = req?.totalSize ?: 0L,
                    bytesTransferred = 0L,
                    speedBytesPerSec = 0L,
                    pendingApproval = null,
                    statusMessage = text(
                        R.string.receiving_files_from,
                        req?.senderName ?: text(R.string.device_generic)
                    )
                )
            }
        } else {
            _uiState.update {
                it.copy(
                    phase = TransferPhase.DECLINED,
                    pendingApproval = null,
                    statusMessage = text(R.string.request_declined)
                )
            }
            // The browser gets a moment to poll the refusal before the server goes.
            scheduleSessionAutoClose(SessionCloseReason.DECLINED, delayMs = 1200L)
        }
    }

    fun stopSession(context: Context) {
        val appCtx = context.applicationContext
        appContext = appCtx
        launchBoot {
            val phase = _uiState.value.phase
            val running = phase == TransferPhase.STARTING ||
                phase == TransferPhase.WAITING_CONNECTION ||
                phase == TransferPhase.WAITING_APPROVAL ||
                phase == TransferPhase.TRANSFERRING
            if (running && server != null) {
                // The browser gets a moment to poll the cancellation before the socket goes.
                _uiState.update {
                    it.copy(
                        phase = TransferPhase.CANCELLED,
                        pendingApproval = null,
                        statusMessage = text(R.string.session_closed_cancelled)
                    )
                }
                delay(CANCEL_GRACE_MS)
            }
            stopInternal(appCtx, resetToIdle = true)
        }
    }

    /** The browser asked to end the session in the middle of a transfer. */
    override fun onPeerCancelled() {
        _uiState.update {
            it.copy(
                phase = TransferPhase.CANCELLED,
                pendingApproval = null,
                errorMessage = null,
                statusMessage = text(R.string.session_cancelled_by_peer)
            )
        }
        scheduleSessionAutoClose(SessionCloseReason.CANCELLED, delayMs = CANCEL_GRACE_MS)
    }

    private fun stopInternal(appCtx: Context, resetToIdle: Boolean) {
        ActiveNfcSession.clear()
        cancelIdleTimeout()
        unscannedTimeoutMs = UNSCANNED_TIMEOUT_MS
        autoCloseJob?.cancel()
        autoCloseJob = null
        probeJob?.cancel()
        probeJob = null
        stopWatchingNetwork()
        resetBatch()
        lastSavedUri = null
        server?.stop()
        server = null
        hotspotManager?.stopHotspot()
        approvalMap.clear()
        bytesCounter.set(0L)
        TransferForegroundService.stop(appCtx)

        if (resetToIdle) {
            // Every partial upload goes when the user ends the session.
            appContext?.let { PartialUploads.clear(it) }
            // Everything goes back to the defaults while preserving the user's mode choice.
            _uiState.update {
                TransferUiState(
                    deviceName = it.deviceName,
                    preferredNetworkChoice = it.preferredNetworkChoice
                )
            }
        }
        syncTile()
    }

    @Synchronized
    private fun resetBatch() {
        batchMode = false
        batchTotalBytes = 0L
        batchRecorded = false
        lastSubsetTag = null
        emaSpeed = 0.0
        downloads.reset()
        uploadBatch.reset()
        activeTracker.reset()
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
            text(R.string.sent_to, state.peerDeviceName),
            text(R.string.files_count, itemCount)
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
                else text(R.string.peer_connected_waiting, peerName)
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
        syncTile()
        val activeNow = activeTracker.start(id)
        if (activeNow == 1 && !downloads.hasFinished() && !downloads.knows(id)) {
            // A new run: one batch over all files, or just this one. A later
            // file of the same run must not wipe what already finished.
            batchMode = batch
            batchTotalBytes = if (batch) _uiState.value.filesToSend.sumOf { it.size } else size
            downloads.reset()
            TransferMetrics.reset()
            emaSpeed = 0.0
            fileProgress.clear()
            bytesCounter.set(0L)
            transferStartMs = System.currentTimeMillis()
            uiThrottle.reset()
        }
        // Keep the highest known mark so a parallel Range request never resets progress.
        fileProgress[id] = maxOf(fileProgress[id] ?: 0L, downloads.coveredBytes(id, size), startOffset)
        val elapsed = (System.currentTimeMillis() - transferStartMs).coerceAtLeast(0L)
        _uiState.update {
            it.copy(
                phase = TransferPhase.TRANSFERRING,
                totalBytes = batchTotalBytes,
                bytesTransferred = fileProgress.values.sum(),
                speedBytesPerSec = 0L,
                etaText = null,
                fileProgressBytes = fileProgress.toMap(),
                finishedFileIds = downloads.finishedIds(),
                transferElapsedMs = elapsed,
                currentFileName = fileName,
                statusMessage = if (startOffset > 0L) {
                    text(
                        R.string.resume_from,
                        fileName,
                        formatFileSize(startOffset),
                        it.peerDeviceName
                    )
                } else {
                    text(R.string.sending_file, fileName, it.peerDeviceName)
                }
            )
        }
    }

    @Synchronized
    override fun onFileDownloadProgress(id: String, deltaBytes: Long) {
        val next = (fileProgress[id] ?: 0L) + deltaBytes
        val fileSize = _uiState.value.filesToSend.firstOrNull { it.id == id }?.size
        fileProgress[id] = if (fileSize != null && fileSize > 0L) next.coerceAtMost(fileSize) else next
        val sent = fileProgress.values.sum()
        bytesCounter.set(sent)
        val now = System.currentTimeMillis()
        if (uiThrottle.shouldEmit(now, deltaBytes)) {
            val elapsedMs = (now - transferStartMs).coerceAtLeast(0L)
            val elapsedSec = (elapsedMs.coerceAtLeast(100L)) / 1000.0
            val speed = (sent / elapsedSec).toLong()
            TransferMetrics.sample(speed, elapsedMs, sent)
            emaSpeed = Eta.smooth(emaSpeed, speed.toDouble())
            val total = if (batchMode) batchTotalBytes else _uiState.value.totalBytes
            val eta = if (elapsedMs >= 2000L) {
                etaText(Eta.estimate((total - sent).coerceAtLeast(0L), emaSpeed))
            } else {
                null
            }
            _uiState.update {
                it.copy(
                    bytesTransferred = if (it.totalBytes > 0L) sent.coerceAtMost(it.totalBytes) else sent,
                    totalBytes = if (batchMode) batchTotalBytes else it.totalBytes,
                    speedBytesPerSec = speed,
                    etaText = eta,
                    fileProgressBytes = fileProgress.toMap(),
                    finishedFileIds = downloads.finishedIds(),
                    transferElapsedMs = elapsedMs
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
        val activeRemaining = activeTracker.finish(id)
        // Every delivered interval counts, even from a connection that closed:
        // three parallel ranges can cover the file together. Completion is
        // still decided only by the union covering [0, fileSize).
        val complete = totalSize == 0L || downloads.markRange(id, start, written, totalSize)
        val coveredBytes = downloads.coveredBytes(id, totalSize)
        fileProgress[id] = coveredBytes
        bytesCounter.set(fileProgress.values.sum())
        val progressSnapshot = fileProgress.toMap()
        val finishedSnapshot = downloads.finishedIds()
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
            if (activeRemaining == 0) {
                _uiState.update {
                    it.copy(
                        phase = TransferPhase.TRANSFERRING,
                        fileProgressBytes = progressSnapshot,
                        finishedFileIds = finishedSnapshot,
                        statusMessage = if (coveredBytes < totalSize) {
                            text(
                                R.string.transfer_stalled,
                                formatFileSize(coveredBytes),
                                formatFileSize(totalSize)
                            )
                        } else {
                            text(R.string.nearly_done)
                        }
                    )
                }
                scheduleIdleTimeout(connectedTimeoutMs())
            }
            return
        }
        if (!batchMode && activeRemaining == 0) {
            _uiState.update {
                it.copy(
                    phase = TransferPhase.COMPLETED,
                    totalBytes = totalSize,
                    bytesTransferred = maxOf(bytesCounter.get(), totalSize),
                    fileProgressBytes = progressSnapshot,
                    finishedFileIds = finishedSnapshot,
                    statusMessage = text(R.string.sent_success, it.peerDeviceName)
                )
            }
            val item = _uiState.value.filesToSend.firstOrNull { it.id == id }
            recordSentFiles(1, totalSize, item?.name ?: text(R.string.file_generic), item?.uri?.toString())
            val elapsedSec = ((System.currentTimeMillis() - transferStartMs).coerceAtLeast(100L)) / 1000.0
            TransferMetrics.complete((bytesCounter.get() / elapsedSec).toLong())
            // A resume request may still come: the countdown can be cancelled.
            scheduleSessionAutoClose(SessionCloseReason.COMPLETED, delayMs = COMPLETION_GRACE_MS)
            return
        }
        finishBatchIfDone()
        // Some files may still follow: keep the session, but not forever.
        if (_uiState.value.phase == TransferPhase.TRANSFERRING && activeRemaining == 0) {
            val remaining = _uiState.value.filesToSend.size - downloads.finishedCount()
            _uiState.update {
                it.copy(
                    fileProgressBytes = progressSnapshot,
                    finishedFileIds = finishedSnapshot,
                    statusMessage = text(
                        R.string.batch_progress,
                        downloads.finishedCount(),
                        remaining
                    )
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
        if (activeTracker.totalActive > 0) return
        if (batchMode) {
            finishBatchIfDone()
            return
        }
        // Nothing was downloaded: the browser only wants the session closed.
        cancelIdleTimeout()
        _uiState.update {
            it.copy(
                phase = TransferPhase.COMPLETED,
                statusMessage = text(R.string.session_closed_done)
            )
        }
        scheduleSessionAutoClose(SessionCloseReason.COMPLETED, delayMs = 1200L)
    }

    override fun getFinishedFileIds(): List<String> = downloads.finishedIds().toList()

    override fun onSenderApprovalRequested(peerName: String) {
        val state = _uiState.value
        if (!ApprovalFlow.mayPromptSender(state.phase, state.senderApprovalGranted)) return
        cancelIdleTimeout()
        _uiState.update {
            it.copy(
                phase = TransferPhase.WAITING_APPROVAL,
                peerConnected = true,
                peerDeviceName = peerName,
                statusMessage = text(R.string.sender_requests_access, peerName)
            )
        }
        appContext?.let {
            TransferForegroundService.updateNotification(it, text(R.string.notification_waiting_sender))
        }
    }

    override fun onPinLocked() {
        _uiState.update {
            it.copy(
                phase = TransferPhase.ERROR,
                errorMessage = text(R.string.pin_locked),
                statusMessage = text(R.string.pin_locked)
            )
        }
        scheduleSessionAutoClose(SessionCloseReason.ERROR, delayMs = 800L)
    }

    override fun onSourceMissing(fileName: String) {
        _uiState.update {
            it.copy(
                phase = TransferPhase.ERROR,
                errorMessage = text(R.string.source_missing),
                statusMessage = text(R.string.source_missing_file, fileName)
            )
        }
        scheduleSessionAutoClose(SessionCloseReason.ERROR, delayMs = 1000L)
    }

    /** Ends the batch once every file went, or the browser said it triggered them all. */
    @Synchronized
    private fun finishBatchIfDone() {
        if (!batchMode) return
        if (activeTracker.totalActive > 0) return
        val all = _uiState.value.filesToSend.map { it.id }.toSet()
        val everyFile = all.isNotEmpty() && downloads.containsAll(all)
        if (!everyFile && !downloads.isBatchComplete()) return
        val sent = bytesCounter.get()
        val elapsedSec = ((System.currentTimeMillis() - transferStartMs).coerceAtLeast(100L)) / 1000.0
        _uiState.update {
            it.copy(
                phase = TransferPhase.COMPLETED,
                bytesTransferred = maxOf(sent, batchTotalBytes),
                speedBytesPerSec = (sent / elapsedSec).toLong(),
                statusMessage = text(R.string.sent_success, it.peerDeviceName)
            )
        }
        if (!batchRecorded) {
            batchRecorded = true
            recordSentFiles(
                downloads.finishedCount(),
                sent,
                text(R.string.files_count, downloads.finishedCount()),
                null
            )
        }
        // A short pause so the browser can paint its final state first.
        TransferMetrics.complete((sent / elapsedSec).toLong())
        scheduleSessionAutoClose(SessionCloseReason.COMPLETED, delayMs = COMPLETION_GRACE_MS)
    }

    override fun onDownloadStarted(totalBytes: Long, fileName: String) {
        ActiveNfcSession.clear()
        cancelIdleTimeout()
        cancelAutoClose("ZIP mulai")
        syncTile()
        bytesCounter.set(0L)
        transferStartMs = System.currentTimeMillis()
        TransferMetrics.reset()
        emaSpeed = 0.0
        uiThrottle.reset()
        _uiState.update {
            it.copy(
                phase = TransferPhase.TRANSFERRING,
                totalBytes = totalBytes,
                bytesTransferred = 0L,
                speedBytesPerSec = 0L,
                currentFileName = fileName,
                statusMessage = text(R.string.sending_to_device, it.peerDeviceName)
            )
        }
    }

    override fun onProgressDelta(deltaBytes: Long, fileName: String?) {
        val totalSent = bytesCounter.addAndGet(deltaBytes)
        val now = System.currentTimeMillis()
        if (uiThrottle.shouldEmit(now, deltaBytes)) {
            val elapsedMs = (now - transferStartMs).coerceAtLeast(0L)
            val elapsedSec = (elapsedMs.coerceAtLeast(100L)) / 1000.0
            val speed = (totalSent / elapsedSec).toLong()
            TransferMetrics.sample(speed, elapsedMs, totalSent)
            emaSpeed = Eta.smooth(emaSpeed, speed.toDouble())
            val total = Eta.activeTotalBytes(batchMode, batchTotalBytes, _uiState.value.totalBytes)
            val eta = if (elapsedMs >= 2000L) {
                etaText(Eta.estimate((total - totalSent).coerceAtLeast(0L), emaSpeed))
            } else {
                null
            }
            _uiState.update {
                it.copy(
                    bytesTransferred = if (it.totalBytes > 0L) totalSent.coerceAtMost(it.totalBytes) else totalSent,
                    totalBytes = if (batchMode) batchTotalBytes else it.totalBytes,
                    speedBytesPerSec = speed,
                    etaText = eta,
                    transferElapsedMs = elapsedMs,
                    currentFileName = fileName ?: it.currentFileName
                )
            }
        }
    }

    override fun getLastSubsetTag(): String? = lastSubsetTag

    override fun onDownloadCompleted(subset: Boolean, subsetTag: String?) {
        val sent = bytesCounter.get()
        val elapsedSec = ((System.currentTimeMillis() - transferStartMs).coerceAtLeast(100L)) / 1000.0
        val avgSpeed = (sent / elapsedSec).toLong()
        if (subset) {
            lastSubsetTag = subsetTag
            TransferMetrics.complete(avgSpeed)
            _uiState.update {
                it.copy(
                    phase = TransferPhase.WAITING_CONNECTION,
                    bytesTransferred = 0L,
                    speedBytesPerSec = 0L,
                    etaText = null,
                    currentFileName = "",
                    statusMessage = text(R.string.peer_connected_waiting, it.peerDeviceName)
                )
            }
            scheduleIdleTimeout(connectedTimeoutMs())
            return
        }
        _uiState.update {
            it.copy(
                phase = TransferPhase.COMPLETED,
                bytesTransferred = maxOf(sent, it.totalBytes),
                speedBytesPerSec = avgSpeed,
                statusMessage = text(R.string.sent_success, it.peerDeviceName)
            )
        }
        val files = _uiState.value.filesToSend
        recordSentFiles(
            files.size,
            sent,
            if (files.size == 1) files.first().name else text(R.string.zip_files_title, files.size),
            null
        )
        TransferMetrics.complete(avgSpeed)
        scheduleSessionAutoClose(SessionCloseReason.COMPLETED, delayMs = COMPLETION_GRACE_MS)
    }

    override fun onDownloadAborted(failure: String?) {
        InMemoryNfcDiagnostics.record("Transfer", "ZIP batal/putus ($failure)")
        if (_uiState.value.phase == TransferPhase.TRANSFERRING) {
            _uiState.update {
                it.copy(
                    phase = TransferPhase.WAITING_CONNECTION,
                    speedBytesPerSec = 0L,
                    etaText = null,
                    statusMessage = text(R.string.peer_connected_waiting, it.peerDeviceName)
                )
            }
            scheduleIdleTimeout(connectedTimeoutMs())
        }
    }

    override fun onTransferDeclinedByPeer() {
        ActiveNfcSession.clear()
        cancelIdleTimeout()
        _uiState.update {
            it.copy(
                phase = TransferPhase.DECLINED,
                statusMessage = text(R.string.declined_by, it.peerDeviceName)
            )
        }
        scheduleSessionAutoClose(SessionCloseReason.DECLINED, delayMs = 1000L)
    }

    override fun onIncomingUploadRequest(request: IncomingTransferRequest) {
        if (ApprovalFlow.isClosed(_uiState.value.phase)) {
            // The session is over: a late request is refused, never shown again.
            approvalMap[request.transferId] = "DECLINED"
            return
        }
        ActiveNfcSession.clear()
        cancelIdleTimeout()
        syncTile()
        approvalMap[request.transferId] = "PENDING"
        uploadBatch.register(request.transferId, request.files.size)
        _uiState.update {
            it.copy(
                phase = TransferPhase.WAITING_APPROVAL,
                pendingApproval = request,
                peerDeviceName = request.senderName.ifBlank { it.peerDeviceName },
                statusMessage = text(
                    R.string.incoming_upload_request,
                    request.senderName,
                    request.files.size
                )
            )
        }
    }

    override fun getApprovalStatus(transferId: String): String {
        return approvalMap[transferId] ?: "DECLINED"
    }

    override fun onIncomingUploadStarted(fileName: String) {
        cancelAutoClose("upload mulai")
        uiThrottle.reset()
        _uiState.update {
            it.copy(
                phase = TransferPhase.TRANSFERRING,
                currentFileName = fileName,
                statusMessage = text(R.string.saving_file, fileName)
            )
        }
    }

    override fun onIncomingFileSaved(uri: Uri?) {
        lastSavedUri = uri ?: lastSavedUri
        _uiState.update { it.copy(receivedCount = it.receivedCount + 1) }
    }

    override fun onIncomingSingleFileCompleted(transferId: String) {
        when (val progress = uploadBatch.onSingleFileSaved(transferId)) {
            is UploadBatchTracker.ChunkProgress.InProgress -> {
                _uiState.update {
                    it.copy(statusMessage = text(R.string.files_saved_progress, progress.completed, progress.expected))
                }
            }
            else -> Unit
        }
    }

    /** One chunked file is saved: the batch ends only after the last one. */
    override fun onIncomingBatchFileCompleted(transferId: String) {
        when (val progress = uploadBatch.onChunkFileCompleted(transferId)) {
            is UploadBatchTracker.ChunkProgress.BatchFinished -> finalizeIncomingUpload()
            is UploadBatchTracker.ChunkProgress.InProgress -> {
                _uiState.update {
                    it.copy(statusMessage = text(R.string.files_saved_progress, progress.completed, progress.expected))
                }
            }
            UploadBatchTracker.ChunkProgress.AlreadyFinished -> Unit
        }
    }

    override fun onIncomingUploadCompleted(transferId: String) {
        if (!uploadBatch.onExplicitComplete(transferId)) return
        finalizeIncomingUpload()
    }

    private fun finalizeIncomingUpload() {
        val received = bytesCounter.get()
        val elapsedSec = ((System.currentTimeMillis() - transferStartMs).coerceAtLeast(100L)) / 1000.0
        val avgSpeed = (received / elapsedSec).toLong()
        _uiState.update {
            it.copy(
                phase = TransferPhase.COMPLETED,
                bytesTransferred = maxOf(received, it.totalBytes),
                speedBytesPerSec = avgSpeed,
                statusMessage = text(R.string.files_saved, it.receivedCount)
            )
        }
        val state = _uiState.value
        val duration = (System.currentTimeMillis() - transferStartMs).coerceAtLeast(1L)
        remember(
            TransferRecord(
                id = UUID.randomUUID().toString(),
                direction = TransferRecord.RECEIVED,
                type = TransferRecord.FILE,
                title = text(R.string.files_count, state.receivedCount),
                itemCount = state.receivedCount,
                totalBytes = state.totalBytes,
                durationMs = duration,
                avgSpeedBytesPerSec = avgSpeed,
                peerDeviceName = state.peerDeviceName,
                timestampMs = System.currentTimeMillis(),
                contentUri = lastSavedUri?.toString()
            ),
            text(R.string.received_from, state.peerDeviceName),
            text(R.string.files_count, state.receivedCount)
        )
        lastSavedUri = null
        TransferMetrics.complete(avgSpeed)
        scheduleSessionAutoClose(SessionCloseReason.COMPLETED, delayMs = COMPLETION_GRACE_MS)
    }
}

/** Why a one-shot session is being closed automatically. */
enum class SessionCloseReason { COMPLETED, DECLINED, CANCELLED, ERROR, TIMEOUT }

/** The browser gets this long to notice a cancellation before the server stops. */
internal const val CANCEL_GRACE_MS = 600L

/** The browser gets this long to send a new request before the session closes. */
internal const val COMPLETION_GRACE_MS = 15_000L
/** Idle countdowns: before the peer shows up, and while it only looks around. */
internal const val UNSCANNED_TIMEOUT_MS = 3 * 60_000L
internal const val CONNECTED_IDLE_TIMEOUT_MS = 5 * 60_000L
