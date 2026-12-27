package com.airbridge.local

import android.Manifest
import android.app.StatusBarManager
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.Icon
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.airbridge.local.model.AppUpdateInfo
import com.airbridge.local.model.Onboarding
import com.airbridge.local.model.ReceiveVisibility
import com.airbridge.local.model.StabilityTip
import com.airbridge.local.model.TransferPhase
import com.airbridge.local.model.UpdateCheckResult
import com.airbridge.local.nfc.ActiveNfcSession
import com.airbridge.local.nfc.InMemoryNfcDiagnostics
import com.airbridge.local.nfc.NfcSupport
import com.airbridge.local.service.AirBridgeTileService
import com.airbridge.local.service.TransferController
import com.airbridge.local.storage.TransferHistoryStore
import com.airbridge.local.storage.TransferRecord
import com.airbridge.local.ui.components.FeatureTour
import com.airbridge.local.ui.screens.MainScreen
import com.airbridge.local.ui.theme.AirBridgeTheme
import com.airbridge.local.update.UpdateChecker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {

    companion object {
        /** Set by the Quick Settings tile: open and start receiving at once. */
        const val EXTRA_AUTO_START_RECEIVE = "auto_start_receive"
        /** Set by a launcher shortcut: "send" or "receive". */
        const val EXTRA_SHORTCUT_ACTION = "shortcut_action"
        /** The receive mode the tile or its sheet starts. */
        const val EXTRA_RECEIVE_VISIBILITY = "receive_visibility"
        const val PREFS = "airbridge_prefs"
        const val REQUIRE_PIN = "require_pin"
        const val ONBOARDING_SEEN = "onboarding_seen"
        const val REDUCE_TRANSPARENCY = "reduce_transparency"
        const val REDUCE_MOTION = "reduce_motion"
    }

    private var pendingAction: (() -> Unit)? = null
    /** Whether this window holds the NFC HCE preference right now. */
    private var nfcHeld = false
    /** The real foreground state, set directly in onResume / onPause. */
    private var resumed = false
    /** A needed permission was refused: the screen says so and links to Settings. */
    private val permissionsDenied = mutableStateOf(false)

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        val granted = requiredPermissionsGranted(result)
        permissionsDenied.value = !granted
        // Never start a transfer that cannot work.
        if (granted) pendingAction?.invoke()
        pendingAction = null
    }

    /** Notifications are optional; the Wi-Fi / location grant is not. */
    private fun requiredPermissionsGranted(result: Map<String, Boolean>): Boolean {
        val required = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.NEARBY_WIFI_DEVICES
        } else {
            Manifest.permission.ACCESS_FINE_LOCATION
        }
        return result[required] != false
    }

    private fun requiredPermissionMissing(): Boolean {
        val required = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.NEARBY_WIFI_DEVICES
        } else {
            Manifest.permission.ACCESS_FINE_LOCATION
        }
        return ContextCompat.checkSelfPermission(this, required) !=
            PackageManager.PERMISSION_GRANTED
    }

    private val pickMediaLauncher = registerForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(maxItems = 50)
    ) { uris ->
        if (uris.isNotEmpty()) {
            TransferController.startSendSession(this, uris)
        }
    }
    private val pickDocumentsLauncher = registerForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            TransferController.startSendSession(this, uris)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.auto(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            )
        )
        TransferController.refreshDeviceName(this)
        val prefs = getSharedPreferences(PREFS, MODE_PRIVATE)
        // The tour only on a normal cold start: never over a share or a shortcut.
        val externalStart = intent.getBooleanExtra(EXTRA_AUTO_START_RECEIVE, false) ||
            intent.getStringExtra(EXTRA_SHORTCUT_ACTION) != null ||
            intent.getStringExtra(EXTRA_RECEIVE_VISIBILITY) != null
        val showTourOnStart = Onboarding.shouldShow(
            seen = prefs.getBoolean(ONBOARDING_SEEN, false),
            hasSavedState = savedInstanceState != null,
            startedFromExternalIntent = externalStart
        )

        setContent {
            var reduceTransparency by remember {
                mutableStateOf(prefs.getBoolean(REDUCE_TRANSPARENCY, false))
            }
            var reduceMotion by remember {
                mutableStateOf(prefs.getBoolean(REDUCE_MOTION, false))
            }
            AirBridgeTheme(
                reduceTransparency = reduceTransparency,
                reduceMotion = reduceMotion
            ) {
                val uiState by TransferController.uiState.collectAsState()
                val scope = rememberCoroutineScope()
                var tourOpen by remember { mutableStateOf(showTourOnStart) }
                val installedVersion = remember { UpdateChecker.installedVersion(this@MainActivity) }
                var updateInfo by remember { mutableStateOf<AppUpdateInfo?>(null) }
                var updateStatus by remember { mutableStateOf<UpdateCheckResult>(UpdateCheckResult.Idle) }
                var requirePin by remember { mutableStateOf(prefs.getBoolean(REQUIRE_PIN, false)) }
                var history by remember { mutableStateOf(emptyList<TransferRecord>()) }
                LaunchedEffect(Unit) {
                    history = withContext(Dispatchers.IO) {
                        TransferHistoryStore.from(this@MainActivity).load()
                    }
                }
                LaunchedEffect(uiState.phase) {
                    if (uiState.phase == TransferPhase.COMPLETED || uiState.phase == TransferPhase.IDLE) {
                        history = withContext(Dispatchers.IO) {
                            TransferHistoryStore.from(this@MainActivity).load()
                        }
                    }
                }
                var historyOpen by remember { mutableStateOf(false) }
                var batteryIgnored by remember {
                    mutableStateOf(isBatteryOptimizationIgnored(this@MainActivity))
                }
                var tipDismissed by remember {
                    mutableStateOf(prefs.getBoolean("stability_tip_dismissed", false))
                }
                val lifecycleOwner = LocalLifecycleOwner.current
                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_RESUME) {
                            batteryIgnored = isBatteryOptimizationIgnored(this@MainActivity)
                            if (permissionsDenied.value) {
                                permissionsDenied.value = requiredPermissionMissing()
                            }
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose {
                        lifecycleOwner.lifecycle.removeObserver(observer)
                        setQrBrightness(false)
                    }
                }

                // Keep screen on during session and boost brightness while QR awaits scan.
                LaunchedEffect(uiState.phase, uiState.serverUrl, uiState.peerConnected) {
                    keepScreenOn(uiState.phase)
                    val boostQr = uiState.phase == TransferPhase.WAITING_CONNECTION &&
                        uiState.serverUrl != null &&
                        !uiState.peerConnected
                    setQrBrightness(boostQr)
                    updateNfcPreference()
                }

                // One silent check per launch, at most once a day, only with real internet.
                LaunchedEffect(Unit) {
                    val result = UpdateChecker.check(this@MainActivity, manual = false)
                    if (result is UpdateCheckResult.UpdateAvailable &&
                        result.info.latestVersion != UpdateChecker.dismissedTag(this@MainActivity)
                    ) {
                        updateInfo = result.info
                    }
                }

                MainScreen(
                    state = uiState,
                    installedVersion = installedVersion,
                    updateInfo = updateInfo,
                    updateStatus = updateStatus,
                    requirePin = requirePin,
                    onPickMedia = {
                        runWithRequiredPermissions {
                            pickMediaLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                            )
                        }
                    },
                    onPickFiles = {
                        runWithRequiredPermissions {
                            pickDocumentsLauncher.launch(arrayOf("*/*"))
                        }
                    },
                    onStartReceive = {
                        runWithRequiredPermissions {
                            TransferController.startReceiveSession(this)
                        }
                    },
                    onStopSession = {
                        TransferController.stopSession(this)
                    },
                    onRespondApproval = { id, approved ->
                        TransferController.respondToIncomingApproval(id, approved)
                    },
                    onSwitchToHotspot = {
                        TransferController.switchSessionNetwork(this, forceHotspot = true)
                    },
                    onSwitchToWifi = {
                        TransferController.switchSessionNetwork(this, forceHotspot = false)
                    },
                    onDownloadUpdate = { info ->
                        // The browser downloads the APK: no install permission in the app.
                        startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(info.downloadUrl)))
                    },
                    onDismissUpdate = {
                        updateInfo?.let { UpdateChecker.dismiss(this, it.latestVersion) }
                        updateInfo = null
                    },
                    onCheckUpdate = {
                        scope.launch {
                            updateStatus = UpdateCheckResult.Checking
                            val result = UpdateChecker.check(this@MainActivity, manual = true)
                            updateStatus = result
                            if (result is UpdateCheckResult.UpdateAvailable) {
                                updateInfo = result.info
                            }
                        }
                    },
                    onToggleRequirePin = { on ->
                        requirePin = on
                        prefs.edit().putBoolean(REQUIRE_PIN, on).apply()
                    },
                    onRestartSession = { TransferController.restartSession(this) },
                    onGrantSenderApproval = { TransferController.grantSenderApproval() },
                    onDenySenderApproval = { TransferController.denySenderApproval() },
                    permissionsDenied = permissionsDenied.value,
                    onOpenAppSettings = {
                        startActivity(
                            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                data = Uri.fromParts("package", packageName, null)
                            }
                        )
                    },
                    onOpenWifiSettings = { openWifiSettings() },
                    history = history,
                    historyOpen = historyOpen,
                    onOpenHistory = {
                        historyOpen = true
                        scope.launch {
                            history = withContext(Dispatchers.IO) {
                                TransferHistoryStore.from(this@MainActivity).load()
                            }
                        }
                    },
                    onCloseHistory = { historyOpen = false },
                    onClearHistory = {
                        scope.launch {
                            history = withContext(Dispatchers.IO) {
                                TransferHistoryStore.from(this@MainActivity).clear()
                            }
                        }
                    },
                    onOpenRecord = { record ->
                        val uri = record.contentUri?.let(Uri::parse)
                        if (uri == null) {
                            Toast.makeText(this, getString(R.string.toast_file_unavailable), Toast.LENGTH_SHORT).show()
                        } else {
                            try {
                                startActivity(
                                    Intent(Intent.ACTION_VIEW).apply {
                                        setDataAndType(uri, "*/*")
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                )
                            } catch (_: ActivityNotFoundException) {
                                Toast.makeText(this, getString(R.string.toast_no_app_for_file), Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    onCopyRecord = { record ->
                        val text = record.textContent ?: record.title
                        val clipboard = getSystemService(CLIPBOARD_SERVICE) as ClipboardManager
                        clipboard.setPrimaryClip(ClipData.newPlainText("AirBridge", text))
                        Toast.makeText(this, getString(R.string.toast_copied), Toast.LENGTH_SHORT).show()
                    },
                    onResendRecord = { record ->
                        when {
                            record.contentUri != null ->
                                TransferController.startSendSession(this, listOf(Uri.parse(record.contentUri)))
                            else ->
                                Toast.makeText(this, getString(R.string.toast_source_unavailable), Toast.LENGTH_SHORT).show()
                        }
                    },
                    onAddTile = { addTileToControlCenter() },
                    showStabilityTip = StabilityTip.shouldShow(batteryIgnored, tipDismissed),
                    onDismissStabilityTip = {
                        tipDismissed = true
                        prefs.edit().putBoolean("stability_tip_dismissed", true).apply()
                    },
                    onOpenBatterySettings = {
                        startActivity(
                            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                data = Uri.fromParts("package", packageName, null)
                            }
                        )
                    },
                    onShowStabilityTipAgain = {
                        tipDismissed = false
                        prefs.edit().putBoolean("stability_tip_dismissed", false).apply()
                    },
                    onOpenTour = { tourOpen = true },
                    onRenameDevice = { TransferController.renameDevice(this, it) },
                    onUse24Ghz = { TransferController.restartOn24Ghz(this) },
                    reduceTransparency = reduceTransparency,
                    onToggleReduceTransparency = { on ->
                        reduceTransparency = on
                        prefs.edit().putBoolean(REDUCE_TRANSPARENCY, on).apply()
                    },
                    reduceMotion = reduceMotion,
                    onToggleReduceMotion = { on ->
                        reduceMotion = on
                        prefs.edit().putBoolean(REDUCE_MOTION, on).apply()
                    },
                    onSelectPreferredNetwork = { choice ->
                        TransferController.setPreferredNetworkChoice(choice)
                    }
                )
                FeatureTour(visible = tourOpen) {
                    tourOpen = false
                    prefs.edit().putBoolean(ONBOARDING_SEEN, true).apply()
                }
            }
        }

        if (savedInstanceState == null) handleStartIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleStartIntent(intent)
    }

    /** Tile, launcher shortcut or the tile sheet: what to open at once. */
    private fun handleStartIntent(intent: Intent?) {
        if (intent == null) return
        if (intent.getBooleanExtra(EXTRA_AUTO_START_RECEIVE, false)) {
            runWithRequiredPermissions { TransferController.startReceiveSession(this) }
            return
        }
        val visibility = intent.getStringExtra(EXTRA_RECEIVE_VISIBILITY)
            ?.let { ReceiveVisibility.fromName(it) }
        when (intent.getStringExtra(EXTRA_SHORTCUT_ACTION)) {
            "receive" -> runWithRequiredPermissions {
                TransferController.startReceiveSession(this, visibility)
            }
            "send" -> runWithRequiredPermissions { pickDocumentsLauncher.launch(arrayOf("*/*")) }
            else -> if (visibility != null) {
                runWithRequiredPermissions { TransferController.startReceiveSession(this, visibility) }
            }
        }
    }

    /** Android 13+: ask the system to offer the tile in the Control Center. */
    private fun addTileToControlCenter() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val manager = getSystemService(StatusBarManager::class.java) ?: return
            manager.requestAddTileService(
                ComponentName(this, AirBridgeTileService::class.java),
                "AirBridge",
                Icon.createWithResource(this, R.drawable.ic_tile_transfer),
                ContextCompat.getMainExecutor(this)
            ) { _ -> }
        }
    }

    /** The Wi-Fi panel when the platform has it, the Wi-Fi list otherwise. */
    private fun openWifiSettings() {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            Intent(Settings.Panel.ACTION_WIFI)
        } else {
            Intent(Settings.ACTION_WIFI_SETTINGS)
        }
        runCatching { startActivity(intent) }
    }

    private fun isBatteryOptimizationIgnored(context: android.content.Context): Boolean = try {
        (context.getSystemService(android.content.Context.POWER_SERVICE) as PowerManager)
            .isIgnoringBatteryOptimizations(context.packageName)
    } catch (_: Exception) {
        false
    }

    /** Keeps the display on through the phases where the other device is working. */
    private fun keepScreenOn(phase: TransferPhase) {
        val keep = phase == TransferPhase.WAITING_CONNECTION ||
            phase == TransferPhase.WAITING_APPROVAL ||
            phase == TransferPhase.TRANSFERRING
        if (keep) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    /** Boosts screen brightness to 100% while the QR awaits scanning; restores system default afterwards. */
    private fun setQrBrightness(boost: Boolean) {
        window.attributes = window.attributes.apply {
            screenBrightness = if (boost) 1f else WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
        }
    }

    override fun onResume() {
        super.onResume()
        resumed = true
        InMemoryNfcDiagnostics.record(
            "Activity",
            "onResume • URL=${if (ActiveNfcSession.current() == null) "kosong" else "ada"} • nfcHeld=$nfcHeld"
        )
        // The OS does not persist the preferred service: claim it on every resume.
        updateNfcPreference()
    }

    override fun onPause() {
        resumed = false
        super.onPause()
        setQrBrightness(false)
        InMemoryNfcDiagnostics.record("Activity", "onPause • nfcHeld=$nfcHeld")
        if (nfcHeld) {
            NfcSupport.release(this, "onPause")
            nfcHeld = false
        }
    }

    /** Holds NFC exactly while a session URL is offered, and only while visible. */
    private fun updateNfcPreference() {
        if (!resumed) return
        if (ActiveNfcSession.current() != null) {
            nfcHeld = NfcSupport.hold(this)
        } else if (nfcHeld) {
            NfcSupport.release(this, "URL sesi dikosongkan")
            nfcHeld = false
        }
    }

    private fun runWithRequiredPermissions(action: () -> Unit) {
        val needed = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.NEARBY_WIFI_DEVICES)
                add(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                add(Manifest.permission.ACCESS_FINE_LOCATION)
            }
            if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.P) {
                add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            }
        }.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }

        if (needed.isEmpty()) {
            action()
        } else {
            pendingAction = action
            permissionLauncher.launch(needed.toTypedArray())
        }
    }
}
