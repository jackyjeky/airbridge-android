package com.airbridge.local.ui.screens

import android.content.Intent
import android.content.pm.PackageManager
import android.net.wifi.WifiManager
import android.nfc.cardemulation.CardEmulation
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import android.text.format.DateUtils
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.airbridge.local.BuildConfig
import com.airbridge.local.R
import com.airbridge.local.model.AppUpdateInfo
import com.airbridge.local.model.BackAction
import com.airbridge.local.model.BackNavigator
import com.airbridge.local.model.DeviceName
import com.airbridge.local.model.FileNameFormat
import com.airbridge.local.model.HotspotBandPreference
import com.airbridge.local.model.NetworkChoice
import com.airbridge.local.model.PairingSheetGeometry
import com.airbridge.local.model.TransferMetrics
import com.airbridge.local.model.TransferMode
import com.airbridge.local.model.TransferPhase
import com.airbridge.local.model.TransferUiState
import com.airbridge.local.model.UpdateCheckResult
import com.airbridge.local.model.formatFileSize
import com.airbridge.local.network.NetworkUtils
import com.airbridge.local.network.WifiBandReader
import com.airbridge.local.nfc.ActiveNfcSession
import com.airbridge.local.nfc.InMemoryNfcDiagnostics
import com.airbridge.local.nfc.IosCoreNfcSimulator
import com.airbridge.local.nfc.NfcSupport
import com.airbridge.local.nfc.SimulationResult
import com.airbridge.local.storage.TransferRecord
import com.airbridge.local.ui.components.AbArrowIcon
import com.airbridge.local.ui.components.AbCloseButton
import com.airbridge.local.ui.components.AbGlassAlertDialog
import com.airbridge.local.ui.components.AbGlassCircleIconButton
import com.airbridge.local.ui.components.AbHaptics
import com.airbridge.local.ui.components.AbInsetDivider
import com.airbridge.local.ui.components.AbInsetGroupedCard
import com.airbridge.local.ui.components.AbRadius
import com.airbridge.local.ui.components.AbScrollEdgeFade
import com.airbridge.local.ui.components.AirBridgeMotion
import com.airbridge.local.ui.components.AirDropApprovalCapsule
import com.airbridge.local.ui.components.AirDropDeviceBeacon
import com.airbridge.local.ui.components.DeadCenterDeviceNameRow
import com.airbridge.local.ui.components.MiniTransferCapsule
import com.airbridge.local.ui.components.NameDropOpticalContainer
import com.airbridge.local.ui.components.PairingDetent
import com.airbridge.local.ui.components.PairingInsetSheet
import com.airbridge.local.ui.components.SquircleShape
import com.airbridge.local.ui.components.TransferFullView
import com.airbridge.local.ui.components.abGlassSurface
import com.airbridge.local.ui.components.abTonalSurface
import com.airbridge.local.ui.components.formatApprovalCountLabel
import com.airbridge.local.ui.components.pressScale
import com.airbridge.local.ui.theme.AbTheme
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun MainScreen(
    state: TransferUiState,
    installedVersion: String,
    updateInfo: AppUpdateInfo?,
    updateStatus: UpdateCheckResult,
    requirePin: Boolean,
    onPickMedia: () -> Unit,
    onPickFiles: () -> Unit,
    onStartReceive: () -> Unit,
    onStopSession: () -> Unit,
    onRespondApproval: (String, Boolean) -> Unit,
    onSwitchToHotspot: () -> Unit,
    onSwitchToWifi: () -> Unit,
    onDownloadUpdate: (AppUpdateInfo) -> Unit,
    onDismissUpdate: () -> Unit,
    onCheckUpdate: () -> Unit,
    onToggleRequirePin: (Boolean) -> Unit,
    onAddTile: () -> Unit,
    onOpenTour: () -> Unit,
    onRenameDevice: (String) -> Unit,
    onUse24Ghz: () -> Unit,
    showStabilityTip: Boolean,
    onDismissStabilityTip: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onShowStabilityTipAgain: () -> Unit,
    onRestartSession: () -> Unit,
    onGrantSenderApproval: () -> Unit,
    onDenySenderApproval: () -> Unit,
    permissionsDenied: Boolean,
    onOpenAppSettings: () -> Unit,
    onOpenWifiSettings: () -> Unit,
    history: List<TransferRecord>,
    historyOpen: Boolean,
    onOpenHistory: () -> Unit,
    onCloseHistory: () -> Unit,
    onClearHistory: () -> Unit,
    onOpenRecord: (TransferRecord) -> Unit,
    onCopyRecord: (TransferRecord) -> Unit,
    onResendRecord: (TransferRecord) -> Unit,
    reduceTransparency: Boolean = false,
    onToggleReduceTransparency: (Boolean) -> Unit = {},
    reduceMotion: Boolean = false,
    onToggleReduceMotion: (Boolean) -> Unit = {},
    onSelectPreferredNetwork: (NetworkChoice) -> Unit = {}
) {
    val context = LocalContext.current
    val view = LocalView.current
    val colors = AbTheme.colors
    val scope = rememberCoroutineScope()
    val fiveGhzSupported = remember {
        (context.applicationContext.getSystemService(android.content.Context.WIFI_SERVICE) as? WifiManager)
            ?.is5GHzBandSupported == true
    }

    var diagnosticsOpen by remember { mutableStateOf(false) }
    var settingsOpen by remember { mutableStateOf(false) }
    var sendSheetOpen by remember { mutableStateOf(false) }
    var secretTaps by remember { mutableIntStateOf(0) }
    var lastSecretTapAt by remember { mutableLongStateOf(0L) }
    var wifiWarning by remember { mutableStateOf(false) }
    var stopTransferConfirm by remember { mutableStateOf(false) }
    var closeSessionConfirm by remember { mutableStateOf(false) }
    var renameOpen by remember { mutableStateOf(false) }
    var renameText by remember { mutableStateOf("") }
    var pairingDetent by remember { mutableStateOf(PairingDetent.HALF) }

    var nfcEruptionTrigger by remember { mutableLongStateOf(0L) }
    val nfcConfirmed by ActiveNfcSession.nfcConfirmed.collectAsState()
    var testNfcJob by remember { mutableStateOf<Job?>(null) }
    var transferMinimized by remember { mutableStateOf(false) }

    val isPairingPhase = state.phase == TransferPhase.STARTING ||
        state.phase == TransferPhase.WAITING_CONNECTION ||
        state.phase == TransferPhase.WAITING_APPROVAL
    val isTransferPhase = state.phase == TransferPhase.TRANSFERRING ||
        state.phase == TransferPhase.COMPLETED ||
        state.phase == TransferPhase.ERROR ||
        state.phase == TransferPhase.DECLINED ||
        state.phase == TransferPhase.CANCELLED ||
        state.phase == TransferPhase.TIMEOUT

    val sendApprovalVisible = state.mode == TransferMode.SEND && state.phase == TransferPhase.WAITING_APPROVAL
    val receiveApproval = state.pendingApproval
    val approvalVisible = receiveApproval != null || sendApprovalVisible

    LaunchedEffect(isPairingPhase, state.sessionToken) {
        testNfcJob?.cancel()
        testNfcJob = null
        ActiveNfcSession.resetConfirmation()
        if (isPairingPhase) {
            pairingDetent = PairingDetent.HALF
        }
    }

    LaunchedEffect(state.phase, state.sessionToken) {
        if (state.phase != TransferPhase.TRANSFERRING) {
            transferMinimized = false
        }
    }

    LaunchedEffect(reduceMotion, isPairingPhase) {
        ActiveNfcSession.feedbackEvents.collect { event ->
            when (event) {
                is ActiveNfcSession.NfcFeedbackEvent.TapStarted -> {
                    testNfcJob?.cancel()
                    testNfcJob = null
                    nfcEruptionTrigger = event.atMs
                    ActiveNfcSession.resetConfirmation()
                    AbHaptics.nfcCrescendo(context, view)
                    if (event.isTest && isPairingPhase) {
                        testNfcJob = scope.launch {
                            delay(550)
                            ActiveNfcSession.markConfirmed()
                            delay(700)
                            ActiveNfcSession.resetConfirmation()
                        }
                    }
                }
                is ActiveNfcSession.NfcFeedbackEvent.PayloadServed -> {
                    testNfcJob?.cancel()
                    testNfcJob = null
                    ActiveNfcSession.markConfirmed()
                    if (event.atMs - nfcEruptionTrigger > 1500L) {
                        nfcEruptionTrigger = event.atMs
                        AbHaptics.nfcCrescendo(context, view)
                    }
                }
            }
        }
    }

    var isOnLocalWifi by remember(context) {
        mutableStateOf(
            NetworkUtils.isConnectedToWifi(context) ||
                NetworkUtils.findActivePersonalHotspotIp() != null
        )
    }
    var nfcReady by remember(context) {
        mutableStateOf(NfcSupport.adapter(context)?.isEnabled == true)
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                isOnLocalWifi = NetworkUtils.isConnectedToWifi(context) ||
                    NetworkUtils.findActivePersonalHotspotIp() != null
                nfcReady = NfcSupport.adapter(context)?.isEnabled == true
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val handleSecretTap: () -> Unit = {
        val now = SystemClock.elapsedRealtime()
        secretTaps = if (now - lastSecretTapAt > 1500L) 1 else secretTaps + 1
        lastSecretTapAt = now
        if (secretTaps >= 5) {
            secretTaps = 0
            AbHaptics.confirm(view)
            diagnosticsOpen = true
        }
    }

    val hazeState = remember { HazeState() }
    val scrollState = rememberScrollState()
    val density = LocalDensity.current
    val collapseFraction = with(density) {
        ((scrollState.value / 1.dp.toPx() - 12f) / 34f).coerceIn(0f, 1f)
    }

    val showPairingSheet = isPairingPhase && !approvalVisible
    val homeTargetScale = when {
        reduceMotion || !showPairingSheet -> 1f
        pairingDetent == PairingDetent.FULL -> 0.91f
        else -> 0.93f
    }
    val homeScale by animateFloatAsState(
        targetValue = homeTargetScale,
        animationSpec = if (reduceMotion) snap() else spring(dampingRatio = 0.86f, stiffness = 380f),
        label = "home-bg-scale"
    )
    val rawScrimAlpha by animateFloatAsState(
        targetValue = if (isPairingPhase || approvalVisible) 1f else 0f,
        animationSpec = AirBridgeMotion.smooth(reduceMotion),
        label = "pairing-scrim"
    )
    val scrimAlpha = PairingSheetGeometry.clampAlpha(rawScrimAlpha)
    val safeHomeScale = if (homeScale.isFinite()) homeScale.coerceIn(0.85f, 1.05f) else 1f

    if (historyOpen) {
        HistorySheet(
            records = history,
            onClose = onCloseHistory,
            onClear = onClearHistory,
            onOpen = onOpenRecord,
            onCopy = onCopyRecord,
            onResend = onResendRecord
        )
    }

    if (sendSheetOpen) {
        SendOptionsSheet(
            onPickMedia = {
                sendSheetOpen = false
                onPickMedia()
            },
            onPickFiles = {
                sendSheetOpen = false
                onPickFiles()
            },
            onDismiss = { sendSheetOpen = false }
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        NameDropOpticalContainer(
            eruptionTrigger = nfcEruptionTrigger,
            standbyAurora = isPairingPhase && nfcReady &&
                state.phase == TransferPhase.WAITING_CONNECTION &&
                !state.peerConnected &&
                !approvalVisible,
            modifier = Modifier
                .fillMaxSize()
                .background(colors.bg)
        ) {
            if (isTransferPhase && !transferMinimized) {
                // Active transfer / completed / error: zero blur overhead.
                TransferFullView(
                    state = state,
                    onRequestCancel = { stopTransferConfirm = true },
                    onStop = onStopSession,
                    onRestartSession = onRestartSession,
                    onOpenAppSettings = onOpenAppSettings,
                    onMinimize = if (state.phase == TransferPhase.TRANSFERRING) {
                        { transferMinimized = true }
                    } else {
                        null
                    }
                )
            } else {
                // --- Home layer (scaled behind Pairing half-sheet) ---
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = safeHomeScale
                            scaleY = safeHomeScale
                            if (isPairingPhase) {
                                clip = true
                                shape = SquircleShape(28.dp)
                            }
                        }
                        .background(colors.bg)
                ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .hazeSource(hazeState)
                ) {
                    // Reserve space for pinned collapsing top bar
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 20.dp)
                            .padding(top = 56.dp)
                    ) {
                        Text(
                            text = "AirBridge",
                            style = AbTheme.type.largeTitle,
                            color = colors.label,
                            maxLines = 1,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .alpha((1f - collapseFraction).coerceIn(0f, 1f))
                        )

                        if (updateInfo != null) {
                            Spacer(Modifier.height(10.dp))
                            UpdateBanner(
                                info = updateInfo,
                                onDownload = { onDownloadUpdate(updateInfo) },
                                onDismiss = onDismissUpdate
                            )
                        }

                        if (wifiWarning) {
                            Spacer(Modifier.height(10.dp))
                            WifiOffCard(
                                onOpenSettings = {
                                    wifiWarning = false
                                    onOpenWifiSettings()
                                },
                                onContinue = {
                                    wifiWarning = false
                                    onSwitchToHotspot()
                                },
                                onDismiss = { wifiWarning = false }
                            )
                        }

                        if (permissionsDenied) {
                            Spacer(Modifier.height(10.dp))
                            PermissionCard(onOpenAppSettings)
                        }
                    }

                    // Optical-center AirDrop hero fills all remaining vertical space
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(scrollState)
                                .offset(y = (-16).dp)
                                .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            AirDropDeviceBeacon()

                            Spacer(Modifier.height(4.dp))

                            DeadCenterDeviceNameRow(
                                deviceName = state.deviceName,
                                editContentDescription = stringResource(R.string.edit_device_name_desc),
                                onSecretTap = handleSecretTap,
                                onEditClick = {
                                    renameText = state.deviceName
                                    renameOpen = true
                                }
                            )

                            Spacer(Modifier.height(8.dp))

                            ModeStatusGlassPill(
                                selectedMode = state.preferredNetworkChoice,
                                isOnLocalWifi = isOnLocalWifi,
                                requirePin = requirePin,
                                onSelectMode = { choice ->
                                    AbHaptics.tick(view)
                                    onSelectPreferredNetwork(choice)
                                },
                                onOpenPinSettings = { settingsOpen = true }
                            )

                            AnimatedVisibility(visible = showStabilityTip) {
                                Column {
                                    Spacer(Modifier.height(16.dp))
                                    StabilityTipCard(
                                        onOpen = onOpenBatterySettings,
                                        onDismiss = onDismissStabilityTip
                                    )
                                }
                            }
                        }
                    }

                    // Thumb-zone anchored dock: compact recent transfers + Send / Receive capsules
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .imePadding()
                            .padding(horizontal = 20.dp)
                            .padding(bottom = 20.dp)
                    ) {
                        if (history.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = stringResource(R.string.recent_transfers_header),
                                    style = AbTheme.type.footnote.copy(
                                        fontWeight = FontWeight.Medium,
                                        letterSpacing = 0.4.sp
                                    ),
                                    color = colors.label2
                                )
                                TextButton(
                                    onClick = onOpenHistory,
                                    modifier = Modifier.heightIn(min = 44.dp),
                                    contentPadding = PaddingValues(horizontal = 8.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.see_all),
                                        style = AbTheme.type.subhead,
                                        color = colors.accent
                                    )
                                }
                            }
                            AbInsetGroupedCard {
                                history.take(2).forEachIndexed { index, record ->
                                    HomeHistoryRow(
                                        record = record,
                                        onClick = onOpenHistory
                                    )
                                    if (index < minOf(history.size, 2) - 1) {
                                        AbInsetDivider(startPadding = 64.dp)
                                    }
                                }
                            }
                            Spacer(Modifier.height(16.dp))
                        }

                        // Two 54dp r-full horizontal capsule CTAs anchored in thumb zone (zero glow)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            PrimaryCapsuleButton(
                                label = stringResource(R.string.bento_send_title),
                                isUpArrow = true,
                                containerColor = colors.accent,
                                contentColor = colors.onAccent,
                                withSpecularRim = false,
                                onClick = {
                                    AbHaptics.press(view)
                                    if (transferMinimized && state.phase == TransferPhase.TRANSFERRING) {
                                        transferMinimized = false
                                    } else {
                                        sendSheetOpen = true
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            )
                            PrimaryCapsuleButton(
                                label = stringResource(R.string.bento_receive_title),
                                isUpArrow = false,
                                containerColor = colors.surface,
                                contentColor = colors.label,
                                withSpecularRim = true,
                                onClick = {
                                    AbHaptics.press(view)
                                    if (transferMinimized && state.phase == TransferPhase.TRANSFERRING) {
                                        transferMinimized = false
                                    } else {
                                        onStartReceive()
                                    }
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Scroll Edge Effect + Pinned collapsing top bar
                Column(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (collapseFraction > 0.12f) {
                                    Modifier.abGlassSurface(
                                        hazeState = hazeState,
                                        shape = SquircleShape(0.dp),
                                        showRim = false
                                    )
                                } else {
                                    Modifier
                                }
                            )
                            .statusBarsPadding()
                            .height(52.dp)
                            .padding(horizontal = 12.dp)
                    ) {
                        AbGlassCircleIconButton(
                            hazeState = hazeState,
                            icon = Icons.Outlined.History,
                            contentDescription = stringResource(R.string.history_desc),
                            onClick = onOpenHistory,
                            modifier = Modifier.align(Alignment.CenterStart)
                        )
                        Text(
                            text = "AirBridge",
                            style = AbTheme.type.headline,
                            color = colors.label,
                            maxLines = 1,
                            modifier = Modifier
                                .align(Alignment.Center)
                                .alpha(collapseFraction)
                        )
                        AbGlassCircleIconButton(
                            hazeState = hazeState,
                            icon = Icons.Outlined.Settings,
                            contentDescription = stringResource(R.string.settings_desc),
                            hasBadge = updateInfo != null || showStabilityTip,
                            onClick = { settingsOpen = true },
                            modifier = Modifier.align(Alignment.CenterEnd)
                        )
                    }
                    if (collapseFraction > 0.12f) {
                        HorizontalDivider(thickness = 0.5.dp, color = colors.separator.copy(alpha = collapseFraction))
                        AbScrollEdgeFade(top = true, height = 18.dp, modifier = Modifier.alpha(collapseFraction))
                    }
                }
            }

            // Scrim + 3-Detent Inset Floating Half-Sheet during Pairing
            if (isPairingPhase || approvalVisible) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(colors.scrim.copy(alpha = colors.scrim.alpha * scrimAlpha))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            enabled = !approvalVisible,
                            onClick = { closeSessionConfirm = true }
                        )
                )
            }
            AnimatedVisibility(
                visible = showPairingSheet,
                enter = if (reduceMotion) {
                    fadeIn(tween(120))
                } else {
                    fadeIn(tween(180)) + slideInVertically { it / 3 }
                },
                exit = if (reduceMotion) {
                    fadeOut(tween(100))
                } else {
                    fadeOut(tween(140)) + slideOutVertically { it / 3 }
                }
            ) {
                PairingInsetSheet(
                    state = state,
                    detent = pairingDetent,
                    onDetentChange = { pairingDetent = it },
                    onRequestClose = { closeSessionConfirm = true },
                    onSwitchToHotspot = {
                        val wifi = context.applicationContext
                            .getSystemService(android.content.Context.WIFI_SERVICE) as? WifiManager
                        if (wifi != null && !wifi.isWifiEnabled) {
                            wifiWarning = true
                        } else {
                            onSwitchToHotspot()
                        }
                    },
                    onSwitchToWifi = onSwitchToWifi,
                    onUse24Ghz = onUse24Ghz,
                    onRestartSession = onRestartSession,
                    onGrantSenderApproval = onGrantSenderApproval,
                    onDenySenderApproval = onDenySenderApproval,
                    onOpenAppSettings = onOpenAppSettings,
                    nfcConfirmed = nfcConfirmed
                )
            }
            }
        }

        // Top-edge Dynamic Island overlays above NameDropOpticalContainer
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .align(Alignment.TopCenter)
                .zIndex(80f)
        ) {
            val approvalSubtitle = when {
                receiveApproval != null -> {
                    val countLabel = formatApprovalCountLabel(
                        count = receiveApproval.files.size,
                        mimeTypes = receiveApproval.files.map { it.mimeType }
                    )
                    stringResource(R.string.approval_share_subtitle, receiveApproval.senderName, countLabel)
                }
                sendApprovalVisible -> {
                    val countLabel = formatApprovalCountLabel(
                        count = state.filesToSend.size,
                        mimeTypes = state.filesToSend.map { it.mimeType }
                    )
                    stringResource(R.string.approval_connect_subtitle, state.peerDeviceName, countLabel)
                }
                else -> ""
            }
            AirDropApprovalCapsule(
                visible = approvalVisible,
                subtitle = approvalSubtitle,
                previewFile = if (receiveApproval == null && sendApprovalVisible) {
                    state.filesToSend.firstOrNull()
                } else {
                    null
                },
                fallbackMimeType = receiveApproval?.files?.firstOrNull()?.mimeType
                    ?: state.filesToSend.firstOrNull()?.mimeType,
                onDecline = {
                    if (receiveApproval != null) {
                        onRespondApproval(receiveApproval.transferId, false)
                    } else if (sendApprovalVisible) {
                        onDenySenderApproval()
                    }
                },
                onAccept = {
                    if (receiveApproval != null) {
                        onRespondApproval(receiveApproval.transferId, true)
                    } else if (sendApprovalVisible) {
                        onGrantSenderApproval()
                    }
                },
                modifier = Modifier.zIndex(80f)
            )
            MiniTransferCapsule(
                visible = state.phase == TransferPhase.TRANSFERRING && transferMinimized && !approvalVisible,
                state = state,
                onExpand = { transferMinimized = false },
                onRequestCancel = { stopTransferConfirm = true },
                modifier = Modifier.zIndex(75f)
            )
        }
    }

    val backAction = BackNavigator.resolve(
        phase = state.phase,
        historyOpen = historyOpen,
        diagnosticsOpen = diagnosticsOpen,
        settingsOpen = settingsOpen || sendSheetOpen,
        approvalDialogOpen = state.pendingApproval != null,
        stopDialogOpen = stopTransferConfirm,
        closeDialogOpen = closeSessionConfirm
    )
    BackHandler(enabled = backAction != BackAction.SYSTEM_EXIT) {
        when (backAction) {
            BackAction.DISMISS_OVERLAY -> when {
                stopTransferConfirm -> stopTransferConfirm = false
                closeSessionConfirm -> closeSessionConfirm = false
                diagnosticsOpen -> diagnosticsOpen = false
                sendSheetOpen -> sendSheetOpen = false
                settingsOpen -> settingsOpen = false
                historyOpen -> onCloseHistory()
                else -> state.pendingApproval?.let { onRespondApproval(it.transferId, false) }
            }
            BackAction.RETURN_IDLE -> onStopSession()
            BackAction.CONFIRM_STOP_TRANSFER -> stopTransferConfirm = true
            BackAction.CONFIRM_CLOSE_SESSION -> closeSessionConfirm = true
            BackAction.PREVIOUS_TOUR_SLIDE, BackAction.SYSTEM_EXIT -> Unit
        }
    }

    // L3 Glass Confirmation Alert for mid-transfer cancellation
    if (stopTransferConfirm) {
        AbGlassAlertDialog(
            title = stringResource(R.string.cancel_transfer_title),
            message = stringResource(R.string.cancel_transfer_body),
            confirmLabel = stringResource(R.string.cancel_transfer_confirm),
            dismissLabel = stringResource(R.string.cancel_transfer_continue),
            destructive = true,
            hazeState = null,
            onConfirm = {
                stopTransferConfirm = false
                onStopSession()
            },
            onDismiss = { stopTransferConfirm = false }
        )
    }

    if (closeSessionConfirm) {
        AbGlassAlertDialog(
            title = stringResource(R.string.back_close_title),
            confirmLabel = stringResource(R.string.back_close_session),
            dismissLabel = stringResource(R.string.back_keep_open),
            destructive = true,
            hazeState = hazeState,
            onConfirm = {
                closeSessionConfirm = false
                onStopSession()
            },
            onDismiss = { closeSessionConfirm = false }
        )
    }

    if (renameOpen) {
        AlertDialog(
            onDismissRequest = { renameOpen = false },
            containerColor = colors.surface,
            shape = SquircleShape(AbRadius.lg),
            title = { Text(stringResource(R.string.rename_device_title), style = AbTheme.type.title2, color = colors.label) },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { if (it.length <= DeviceName.MAX_LENGTH) renameText = it },
                    singleLine = true,
                    shape = SquircleShape(AbRadius.md),
                    label = { Text(stringResource(R.string.rename_device_label)) },
                    supportingText = {
                        Text(
                            stringResource(
                                R.string.rename_device_hint,
                                renameText.length,
                                DeviceName.MAX_LENGTH
                            ),
                            style = AbTheme.type.footnote.copy(fontFeatureSettings = "tnum")
                        )
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onRenameDevice(renameText)
                    renameOpen = false
                }) { Text(stringResource(R.string.rename_save), color = colors.accent, fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        onRenameDevice("")
                        renameOpen = false
                    }) { Text(stringResource(R.string.rename_reset), color = colors.label2) }
                    TextButton(onClick = { renameOpen = false }) {
                        Text(stringResource(R.string.rename_cancel), color = colors.label2)
                    }
                }
            }
        )
    }

    if (settingsOpen) {
        SettingsSheet(
            deviceName = state.deviceName,
            onEditDeviceName = {
                settingsOpen = false
                renameText = state.deviceName
                renameOpen = true
            },
            requirePin = requirePin,
            onToggleRequirePin = onToggleRequirePin,
            reduceTransparency = reduceTransparency,
            onToggleReduceTransparency = onToggleReduceTransparency,
            reduceMotion = reduceMotion,
            onToggleReduceMotion = onToggleReduceMotion,
            installedVersion = installedVersion,
            updateStatus = updateStatus,
            onCheckUpdate = onCheckUpdate,
            showStabilityTip = showStabilityTip,
            onShowStabilityTipAgain = onShowStabilityTipAgain,
            onOpenBatterySettings = onOpenBatterySettings,
            onOpenTour = {
                settingsOpen = false
                onOpenTour()
            },
            onAddTile = onAddTile,
            onClose = { settingsOpen = false }
        )
    }

    if (diagnosticsOpen) {
        DiagnosticsSheet(
            installedVersion = installedVersion,
            hotspotBand = state.activeHotspotBand,
            hotspotMode = state.activeHotspotMode,
            fiveGhzSupported = fiveGhzSupported,
            onTestNfcAnimation = {
                diagnosticsOpen = false
                scope.launch {
                    delay(160)
                    ActiveNfcSession.triggerTestAnimation()
                }
            },
            onClose = { diagnosticsOpen = false }
        )
    }
}

/** Filled tonal status pill opening a clean pull-down menu to choose Same Network vs Offline 5 GHz. */
@Composable
private fun ModeStatusGlassPill(
    selectedMode: NetworkChoice,
    isOnLocalWifi: Boolean,
    requirePin: Boolean,
    onSelectMode: (NetworkChoice) -> Unit,
    onOpenPinSettings: () -> Unit
) {
    val colors = AbTheme.colors
    val isDark = AbTheme.isDark
    val reduceMotion = AbTheme.accessibility.reduceMotion
    val density = LocalDensity.current
    var expanded by remember { mutableStateOf(false) }
    var pillWidthPx by remember { mutableIntStateOf(0) }
    val menuWidth = 288.dp
    val pillWidthDp = with(density) { pillWidthPx.toDp() }
    val centerOffsetX = if (pillWidthPx > 0) (pillWidthDp - menuWidth) / 2 else 0.dp
    val statusText = when {
        selectedMode == NetworkChoice.FORCE_HOTSPOT -> stringResource(R.string.pill_ready_offline_5g)
        isOnLocalWifi -> stringResource(R.string.pill_ready_lan)
        else -> stringResource(R.string.pill_ready_offline_5g)
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box {
            Row(
                modifier = Modifier
                    .heightIn(min = 44.dp)
                    .onSizeChanged { pillWidthPx = it.width }
                    .abTonalSurface(shape = CircleShape, fill = colors.surface)
                    .animateContentSize(
                        animationSpec = if (reduceMotion) snap() else spring(dampingRatio = 0.82f, stiffness = 420f)
                    )
                    .clickable(role = Role.DropdownList) { expanded = true }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(colors.accent)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = statusText,
                    style = AbTheme.type.subhead,
                    color = colors.label,
                    maxLines = 1,
                    softWrap = false
                )
                Spacer(Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = null,
                    tint = colors.label2,
                    modifier = Modifier.size(16.dp)
                )
            }

            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                modifier = Modifier.width(menuWidth),
                offset = DpOffset(x = centerOffsetX, y = 8.dp),
                shape = SquircleShape(18.dp),
                containerColor = if (isDark) Color(0xFF1C1C1E) else Color(0xFFFFFFFF),
                tonalElevation = 0.dp,
                shadowElevation = 18.dp,
                border = BorderStroke(
                    width = 0.5.dp,
                    color = if (isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.08f)
                )
            ) {
                ModeMenuOptionRow(
                    title = stringResource(R.string.mode_menu_lan),
                    subtitle = stringResource(R.string.mode_menu_lan_sub),
                    selected = selectedMode == NetworkChoice.AUTO,
                    onClick = {
                        expanded = false
                        onSelectMode(NetworkChoice.AUTO)
                    }
                )
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp),
                    thickness = 0.5.dp,
                    color = colors.separator
                )
                ModeMenuOptionRow(
                    title = stringResource(R.string.mode_menu_offline_5g),
                    subtitle = stringResource(R.string.mode_menu_offline_5g_sub),
                    selected = selectedMode == NetworkChoice.FORCE_HOTSPOT,
                    onClick = {
                        expanded = false
                        onSelectMode(NetworkChoice.FORCE_HOTSPOT)
                    }
                )
            }
        }

        if (requirePin) {
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(colors.accentSoft)
                    .clickable(onClick = onOpenPinSettings)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.Lock,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(12.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.pin_on_chip),
                    style = AbTheme.type.footnote.copy(fontWeight = FontWeight.Medium),
                    color = colors.accent
                )
            }
        }
    }
}

@Composable
private fun ModeMenuOptionRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = AbTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = AbTheme.type.subhead.copy(fontWeight = FontWeight.SemiBold),
                color = colors.label
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = AbTheme.type.footnote.copy(lineHeight = 17.sp),
                color = colors.label2
            )
        }
        Spacer(Modifier.width(12.dp))
        Box(
            modifier = Modifier.size(20.dp),
            contentAlignment = Alignment.Center
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

/** Horizontal 54dp r-full capsule CTA (zero neon glow, optional 0.5dp specular rim). */
@Composable
private fun PrimaryCapsuleButton(
    label: String,
    isUpArrow: Boolean,
    containerColor: Color,
    contentColor: Color,
    withSpecularRim: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interaction = remember { MutableInteractionSource() }
    val surfaceMod = if (withSpecularRim) {
        Modifier.abTonalSurface(shape = CircleShape, fill = containerColor)
    } else {
        Modifier.clip(CircleShape).background(containerColor)
    }
    Row(
        modifier = modifier
            .height(54.dp)
            .pressScale(interaction, pressedScale = 0.96f)
            .then(surfaceMod)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = onClick
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        AbArrowIcon(up = isUpArrow, tint = contentColor)
        Spacer(Modifier.width(8.dp))
        Text(
            text = label,
            style = AbTheme.type.headline,
            color = contentColor,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun HomeHistoryRow(
    record: TransferRecord,
    onClick: () -> Unit
) {
    val colors = AbTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .heightIn(min = 60.dp)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(SquircleShape(AbRadius.xs))
                .background(colors.surface2),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (record.direction == TransferRecord.SENT) {
                    Icons.Rounded.ArrowUpward
                } else {
                    Icons.Rounded.ArrowDownward
                },
                contentDescription = null,
                tint = if (record.direction == TransferRecord.SENT) colors.label else colors.accent,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = FileNameFormat.abbreviateMiddle(record.title, 26),
                style = AbTheme.type.body.copy(fontWeight = FontWeight.Medium),
                color = colors.label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${record.peerDeviceName} · ${formatFileSize(record.avgSpeedBytesPerSec)}/s",
                style = AbTheme.type.footnote.copy(fontFeatureSettings = "tnum"),
                color = colors.label2,
                maxLines = 1
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = DateUtils.getRelativeTimeSpanString(record.timestampMs).toString(),
            style = AbTheme.type.footnote.copy(fontFeatureSettings = "tnum"),
            color = colors.label2,
            maxLines = 1
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SendOptionsSheet(
    onPickMedia: () -> Unit,
    onPickFiles: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = AbTheme.colors
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = SquircleShape(topStart = 28.dp, topEnd = 28.dp, bottomStart = 0.dp, bottomEnd = 0.dp),
        containerColor = colors.bg
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.send_sheet_title),
                    style = AbTheme.type.title2,
                    color = colors.label,
                    modifier = Modifier.weight(1f)
                )
                AbCloseButton(
                    contentDescription = stringResource(R.string.close),
                    onClick = onDismiss
                )
            }

            AbInsetGroupedCard {
                SendOptionRow(
                    icon = Icons.Outlined.PhotoLibrary,
                    iconBg = colors.accent,
                    iconTint = colors.onAccent,
                    title = stringResource(R.string.send_sheet_media_title),
                    subtitle = stringResource(R.string.send_sheet_media_sub),
                    onClick = onPickMedia
                )
                AbInsetDivider(startPadding = 68.dp)
                SendOptionRow(
                    icon = Icons.Outlined.Description,
                    iconBg = colors.accentSoft,
                    iconTint = colors.accent,
                    title = stringResource(R.string.send_sheet_files_title),
                    subtitle = stringResource(R.string.send_sheet_files_sub),
                    onClick = onPickFiles
                )
            }
        }
    }
}

@Composable
private fun SendOptionRow(
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    val colors = AbTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .heightIn(min = 72.dp)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(iconBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = AbTheme.type.headline,
                color = colors.label
            )
            Text(
                text = subtitle,
                style = AbTheme.type.footnote,
                color = colors.label2
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = colors.label2,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun UpdateBanner(
    info: AppUpdateInfo,
    onDownload: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = AbTheme.colors
    AbInsetGroupedCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.update_available, info.latestVersion),
                    style = AbTheme.type.subhead.copy(
                        fontWeight = FontWeight.SemiBold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = colors.accent
                )
                Text(
                    text = stringResource(R.string.apk_from_github),
                    style = AbTheme.type.footnote,
                    color = colors.label2
                )
            }
            Button(
                onClick = onDownload,
                shape = CircleShape,
                elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.accent,
                    contentColor = colors.onAccent
                ),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                modifier = Modifier.heightIn(min = 44.dp)
            ) {
                Text(stringResource(R.string.download), style = AbTheme.type.subhead)
            }
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 44.dp)) {
                Text(stringResource(R.string.later), style = AbTheme.type.footnote, color = colors.label2)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsSheet(
    deviceName: String,
    onEditDeviceName: () -> Unit,
    requirePin: Boolean,
    onToggleRequirePin: (Boolean) -> Unit,
    reduceTransparency: Boolean,
    onToggleReduceTransparency: (Boolean) -> Unit,
    reduceMotion: Boolean,
    onToggleReduceMotion: (Boolean) -> Unit,
    installedVersion: String,
    updateStatus: UpdateCheckResult,
    onCheckUpdate: () -> Unit,
    showStabilityTip: Boolean,
    onShowStabilityTipAgain: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onOpenTour: () -> Unit,
    onAddTile: () -> Unit,
    onClose: () -> Unit
) {
    val colors = AbTheme.colors
    ModalBottomSheet(
        onDismissRequest = onClose,
        shape = SquircleShape(topStart = 28.dp, topEnd = 28.dp, bottomStart = 0.dp, bottomEnd = 0.dp),
        containerColor = colors.bg
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.settings_title),
                    style = AbTheme.type.title2,
                    color = colors.label,
                    modifier = Modifier.weight(1f)
                )
                AbCloseButton(
                    contentDescription = stringResource(R.string.close),
                    onClick = onClose
                )
            }

            // DEVICE
            SettingsSectionLabel(stringResource(R.string.settings_group_device))
            AbInsetGroupedCard {
                SettingsRow(
                    icon = Icons.Outlined.Smartphone,
                    title = stringResource(R.string.rename_device_title),
                    trailingValue = deviceName,
                    onClick = onEditDeviceName
                )
            }

            // SECURITY
            SettingsSectionLabel(stringResource(R.string.settings_group_security))
            AbInsetGroupedCard {
                SettingsSwitchRow(
                    title = stringResource(R.string.require_pin_title),
                    subtitle = stringResource(R.string.require_pin_sub),
                    checked = requirePin,
                    onCheckedChange = onToggleRequirePin
                )
            }

            // ACCESSIBILITY
            SettingsSectionLabel(stringResource(R.string.settings_group_accessibility))
            AbInsetGroupedCard {
                SettingsSwitchRow(
                    title = stringResource(R.string.reduce_transparency_title),
                    subtitle = stringResource(R.string.reduce_transparency_sub),
                    checked = reduceTransparency,
                    onCheckedChange = onToggleReduceTransparency
                )
                AbInsetDivider(startPadding = 16.dp)
                SettingsSwitchRow(
                    title = stringResource(R.string.reduce_motion_title),
                    subtitle = stringResource(R.string.reduce_motion_sub),
                    checked = reduceMotion,
                    onCheckedChange = onToggleReduceMotion
                )
            }

            // APP
            SettingsSectionLabel(stringResource(R.string.settings_group_app))
            AbInsetGroupedCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.version_label, installedVersion),
                            style = AbTheme.type.subhead.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = colors.label
                        )
                        Text(
                            text = when (updateStatus) {
                                is UpdateCheckResult.Checking -> stringResource(R.string.update_checking)
                                is UpdateCheckResult.UpToDate -> stringResource(R.string.update_current)
                                is UpdateCheckResult.UpdateAvailable -> stringResource(
                                    R.string.update_available,
                                    updateStatus.info.latestVersion
                                )
                                is UpdateCheckResult.Error -> updateStatus.message
                                UpdateCheckResult.Idle -> stringResource(R.string.update_idle)
                            },
                            style = AbTheme.type.footnote,
                            color = colors.label2
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    if (updateStatus is UpdateCheckResult.Checking) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = colors.accent
                        )
                    } else {
                        Button(
                            onClick = onCheckUpdate,
                            shape = CircleShape,
                            elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.surface2,
                                contentColor = colors.label
                            ),
                            modifier = Modifier.heightIn(min = 44.dp)
                        ) {
                            Text(
                                stringResource(R.string.check_update),
                                style = AbTheme.type.subhead,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
                AbInsetDivider(startPadding = 48.dp)
                SettingsRow(
                    icon = Icons.Rounded.Bolt,
                    title = stringResource(R.string.battery_tips),
                    onClick = {
                        if (showStabilityTip) onOpenBatterySettings()
                        else {
                            onShowStabilityTipAgain()
                            onClose()
                        }
                    }
                )
                AbInsetDivider(startPadding = 48.dp)
                SettingsRow(
                    icon = Icons.AutoMirrored.Rounded.HelpOutline,
                    title = stringResource(R.string.tour_reopen),
                    onClick = onOpenTour
                )
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    AbInsetDivider(startPadding = 48.dp)
                    SettingsRow(
                        icon = Icons.Rounded.WifiTethering,
                        title = stringResource(R.string.add_quick_tile),
                        onClick = {
                            onAddTile()
                            onClose()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsSectionLabel(text: String) {
    Text(
        text = text,
        style = AbTheme.type.footnote.copy(fontWeight = FontWeight.Medium, letterSpacing = 0.4.sp),
        color = AbTheme.colors.label2,
        modifier = Modifier.padding(start = 6.dp, top = 6.dp)
    )
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    val colors = AbTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = AbTheme.type.body.copy(fontWeight = FontWeight.Medium), color = colors.label)
            Text(subtitle, style = AbTheme.type.footnote, color = colors.label2)
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedTrackColor = colors.accent,
                checkedThumbColor = colors.onAccent
            )
        )
    }
}

@Composable
private fun SettingsRow(
    icon: ImageVector,
    title: String,
    trailingValue: String? = null,
    onClick: () -> Unit
) {
    val colors = AbTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .heightIn(min = 52.dp)
            .padding(horizontal = 16.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.label2,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = title,
            style = AbTheme.type.body.copy(fontWeight = FontWeight.Medium),
            color = colors.label,
            modifier = Modifier.weight(1f)
        )
        if (!trailingValue.isNullOrBlank()) {
            Text(
                text = trailingValue,
                style = AbTheme.type.subhead,
                color = colors.label2,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.width(4.dp))
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = colors.label2,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun PermissionCard(onOpenSettings: () -> Unit) {
    val colors = AbTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(SquircleShape(AbRadius.lg))
            .background(colors.danger.copy(alpha = 0.12f))
            .padding(16.dp)
    ) {
        Text(
            text = stringResource(R.string.permissions_title),
            style = AbTheme.type.headline,
            color = colors.danger
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.permissions_body),
            style = AbTheme.type.footnote,
            color = colors.label2
        )
        Spacer(Modifier.height(10.dp))
        Button(
            onClick = onOpenSettings,
            shape = CircleShape,
            elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.danger,
                contentColor = Color.White
            )
        ) {
            Text(stringResource(R.string.open_app_settings), style = AbTheme.type.subhead)
        }
    }
}

@Composable
private fun StabilityTipCard(onOpen: () -> Unit, onDismiss: () -> Unit) {
    val colors = AbTheme.colors
    AbInsetGroupedCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, top = 14.dp, bottom = 10.dp, end = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(colors.surface2),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Bolt,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.battery_tip_title), style = AbTheme.type.headline, color = colors.label)
                Text(stringResource(R.string.battery_tip_body), style = AbTheme.type.footnote, color = colors.label2)
                TextButton(
                    onClick = onOpen,
                    contentPadding = PaddingValues(0.dp),
                    modifier = Modifier.heightIn(min = 44.dp)
                ) {
                    Text(stringResource(R.string.open_setting), style = AbTheme.type.subhead, color = colors.accent)
                }
            }
            IconButton(onClick = onDismiss, modifier = Modifier.size(48.dp)) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.dismiss_tips),
                    tint = colors.label2,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HistorySheet(
    records: List<TransferRecord>,
    onClose: () -> Unit,
    onClear: () -> Unit,
    onOpen: (TransferRecord) -> Unit,
    onCopy: (TransferRecord) -> Unit,
    onResend: (TransferRecord) -> Unit
) {
    val colors = AbTheme.colors
    ModalBottomSheet(
        onDismissRequest = onClose,
        shape = SquircleShape(topStart = 28.dp, topEnd = 28.dp, bottomStart = 0.dp, bottomEnd = 0.dp),
        containerColor = colors.bg
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 26.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.history_title),
                    style = AbTheme.type.title2,
                    color = colors.label,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onClear, enabled = records.isNotEmpty()) {
                    Text(stringResource(R.string.clear_all), color = if (records.isNotEmpty()) colors.danger else colors.label3)
                }
                AbCloseButton(
                    contentDescription = stringResource(R.string.close),
                    onClick = onClose
                )
            }
            Spacer(Modifier.height(8.dp))
            if (records.isEmpty()) {
                Text(
                    text = stringResource(R.string.history_empty),
                    style = AbTheme.type.footnote,
                    color = colors.label2,
                    modifier = Modifier.padding(vertical = 24.dp)
                )
            } else {
                AbInsetGroupedCard {
                    LazyColumn(modifier = Modifier.heightIn(max = 420.dp)) {
                        itemsIndexed(records, key = { _, r -> r.id }) { index, record ->
                            HistoryRow(record, onOpen, onCopy, onResend)
                            if (index < records.lastIndex) {
                                AbInsetDivider(startPadding = 64.dp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryRow(
    record: TransferRecord,
    onOpen: (TransferRecord) -> Unit,
    onCopy: (TransferRecord) -> Unit,
    onResend: (TransferRecord) -> Unit
) {
    val colors = AbTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(SquircleShape(AbRadius.xs))
                .background(colors.surface2),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (record.direction == TransferRecord.SENT) {
                    Icons.Rounded.ArrowUpward
                } else {
                    Icons.Rounded.ArrowDownward
                },
                contentDescription = null,
                tint = if (record.direction == TransferRecord.SENT) colors.label else colors.accent,
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = FileNameFormat.abbreviateMiddle(record.title, 24),
                style = AbTheme.type.body.copy(fontWeight = FontWeight.Medium),
                color = colors.label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${record.peerDeviceName} · ${formatFileSize(record.totalBytes)} · " +
                    "${formatFileSize(record.avgSpeedBytesPerSec)}/s · " +
                    DateUtils.getRelativeTimeSpanString(record.timestampMs),
                style = AbTheme.type.footnote.copy(fontFeatureSettings = "tnum"),
                color = colors.label2,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        when {
            record.type == TransferRecord.TEXT ->
                TextButton(onClick = { onCopy(record) }) { Text(stringResource(R.string.copy), color = colors.accent) }
            record.direction == TransferRecord.RECEIVED && record.contentUri != null ->
                TextButton(onClick = { onOpen(record) }) { Text(stringResource(R.string.open), color = colors.accent) }
            record.direction == TransferRecord.SENT && record.contentUri != null ->
                TextButton(onClick = { onResend(record) }) { Text(stringResource(R.string.resend), color = colors.accent) }
        }
    }
}

/**
 * Hidden self-test diagnostics sheet opened by tapping the device name line
 * 5 times quickly. Everything stays in memory; copied report masks the token.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DiagnosticsSheet(
    installedVersion: String,
    hotspotBand: HotspotBandPreference,
    hotspotMode: String,
    fiveGhzSupported: Boolean,
    onTestNfcAnimation: () -> Unit,
    onClose: () -> Unit
) {
    val colors = AbTheme.colors
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val adapter = remember(context) { NfcSupport.adapter(context) }
    val batteryIgnored = remember(context) {
        runCatching {
            (context.getSystemService(android.content.Context.POWER_SERVICE) as PowerManager)
                .isIgnoringBatteryOptimizations(context.packageName)
        }.getOrDefault(false)
    }
    val activeUrl = remember { ActiveNfcSession.current() }
    val testUrl = activeUrl ?: "http://192.168.1.10:8080/s/SELFTEST01"
    val component = remember(context) { NfcSupport.hceComponent(context) }
    val cardEmulation = remember(adapter) {
        adapter?.let { runCatching { CardEmulation.getInstance(it) }.getOrNull() }
    }
    val registeredAids = remember(cardEmulation) {
        runCatching {
            cardEmulation?.getAidsForService(component, CardEmulation.CATEGORY_OTHER)
        }.getOrNull()
    }
    val aidsLabel = when {
        registeredAids == null -> "unreadable"
        registeredAids.isEmpty() -> "empty"
        else -> registeredAids.joinToString(", ")
    }
    val defaultForAid = remember(cardEmulation) {
        runCatching {
            cardEmulation?.isDefaultServiceForAid(component, NfcSupport.NDEF_AID)
        }.getOrDefault(false)
    }
    val defaultForAidV1 = remember(cardEmulation) {
        runCatching {
            cardEmulation?.isDefaultServiceForAid(component, NfcSupport.NDEF_AID_V1)
        }.getOrDefault(false)
    }
    val foregroundAllowed = remember(cardEmulation) {
        runCatching {
            cardEmulation?.categoryAllowsForegroundPreference(CardEmulation.CATEGORY_OTHER)
        }.getOrDefault(false)
    }
    val selectionMode: Int = remember(cardEmulation) {
        try {
            cardEmulation?.getSelectionModeForCategory(CardEmulation.CATEGORY_OTHER) ?: -1
        } catch (_: Exception) {
            -1
        }
    }
    val hceHardware = remember(context) {
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_NFC_HOST_CARD_EMULATION)
    }
    val serviceResolved = remember(context) {
        runCatching {
            context.packageManager.resolveService(Intent().setComponent(component), 0) != null
        }.getOrDefault(false)
    }
    var simulation by remember { mutableStateOf<SimulationResult?>(null) }
    var events by remember { mutableStateOf(InMemoryNfcDiagnostics.snapshot()) }
    var copied by remember { mutableStateOf(false) }

    val hotspotRows = listOf(
        "Hotspot band" to bandLabel(hotspotBand),
        "Hotspot mode" to hotspotMode,
        "5 GHz supported" to if (fiveGhzSupported) "yes" else "no"
    )

    ModalBottomSheet(
        onDismissRequest = onClose,
        shape = SquircleShape(topStart = 28.dp, topEnd = 28.dp, bottomStart = 0.dp, bottomEnd = 0.dp),
        containerColor = colors.surface,
        contentColor = colors.label
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 26.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "Self Diagnostics",
                    style = AbTheme.type.title2,
                    color = colors.label,
                    modifier = Modifier.weight(1f)
                )
                AbCloseButton(
                    contentDescription = stringResource(R.string.close),
                    onClick = onClose
                )
            }
            Text(
                text = "Hidden panel: tap the device name on the home screen 5 times quickly to reopen it.",
                style = AbTheme.type.footnote,
                color = colors.label2
            )
            Spacer(Modifier.height(12.dp))

            DiagnosticRow("Version", "$installedVersion (${BuildConfig.VERSION_CODE})")
            DiagnosticRow(
                "NFC",
                when {
                    adapter == null -> "No hardware"
                    adapter.isEnabled -> "Present • on"
                    else -> "Present • off"
                }
            )
            DiagnosticRow("Battery", if (batteryIgnored) "Unrestricted" else "System optimized")
            DiagnosticRow(
                "setPreferredService",
                InMemoryNfcDiagnostics.lastPreferredServiceResult()?.toString() ?: "not called yet"
            )
            DiagnosticRow("nfcHeld", InMemoryNfcDiagnostics.isHeld().toString())
            DiagnosticRow("serviceAlive", InMemoryNfcDiagnostics.isServiceAlive().toString())
            DiagnosticRow("HCE hardware", if (hceHardware) "present" else "absent")
            DiagnosticBlock(
                "Service HCE",
                "${component.flattenToShortString()} • " +
                    if (serviceResolved) "registered" else "NOT found"
            )
            DiagnosticRow("Registered AIDs", aidsLabel)
            DiagnosticRow("Default AID v2.0", defaultForAid.toString())
            DiagnosticRow("Default AID v1.0", defaultForAidV1.toString())
            DiagnosticRow("Foreground pref", foregroundAllowed.toString())
            DiagnosticRow("Selection mode", selectionModeLabel(selectionMode))
            DiagnosticRow("Wi-Fi band (STA)", WifiBandReader.currentLabel(context))
            hotspotRows.forEach { (label, value) -> DiagnosticRow(label, value) }
            DiagnosticRow("Last average", speedLabel(TransferMetrics.lastAverageBytesPerSec))
            DiagnosticRow("Peak", speedLabel(TransferMetrics.peakBytesPerSec))
            DiagnosticRow("Live speed", speedLabel(TransferMetrics.lastSampleBytesPerSec))
            DiagnosticRow(
                "Session URL",
                activeUrl?.let { InMemoryNfcDiagnostics.sanitize(it) } ?: "none (using test URL)"
            )

            Spacer(Modifier.height(12.dp))
            Button(
                onClick = {
                    simulation = IosCoreNfcSimulator.run(testUrl)
                    events = InMemoryNfcDiagnostics.snapshot()
                },
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = CircleShape,
                elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)
            ) {
                Text("Simulate iPhone Tap (Self-Test)", style = AbTheme.type.subhead)
            }
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = onTestNfcAnimation,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = CircleShape,
                elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                colors = ButtonDefaults.buttonColors(containerColor = colors.surface2, contentColor = colors.label)
            ) {
                Text(stringResource(R.string.test_nfc_animation), style = AbTheme.type.subhead)
            }

            simulation?.let { result ->
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "${if (result.passed) "Passed" else "Failed"} • ${result.passedCount}/${result.steps.size} steps",
                    style = AbTheme.type.subhead.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"),
                    color = if (result.passed) colors.accent else colors.danger
                )
                Text(
                    text = "URL decode: ${result.decodedUrl ?: "-"}",
                    style = AbTheme.type.footnote,
                    color = colors.label2
                )
                Text(
                    text = "NLEN: ${result.nlen}",
                    style = AbTheme.type.footnote.copy(fontFeatureSettings = "tnum"),
                    color = colors.label2
                )
                Spacer(Modifier.height(6.dp))
                result.steps.forEach { step ->
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = if (step.passed) Icons.Rounded.Check else Icons.Rounded.Close,
                            contentDescription = null,
                            tint = if (step.passed) colors.accent else colors.danger,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(step.label, style = AbTheme.type.footnote.copy(fontWeight = FontWeight.Medium), color = colors.label)
                            Text(step.detail, style = AbTheme.type.footnote, color = colors.label2)
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
            Text("Recent HCE events", style = AbTheme.type.headline, color = colors.label)
            if (events.isEmpty()) {
                Text(
                    text = "No events yet. Tap another iPhone/Android on the NFC area while a session is active.",
                    style = AbTheme.type.footnote,
                    color = colors.label2
                )
            } else {
                events.asReversed().forEach { event ->
                    HorizontalDivider(thickness = 0.5.dp, color = colors.separator)
                    Text(
                        text = "${clock(event.atMs)}  ${event.kind}",
                        style = AbTheme.type.footnote.copy(fontWeight = FontWeight.SemiBold, fontFeatureSettings = "tnum"),
                        color = colors.label
                    )
                    Text(
                        text = InMemoryNfcDiagnostics.sanitize(event.detail),
                        style = AbTheme.type.footnote,
                        color = colors.label2
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        val report = buildString {
                            appendLine("AirBridge $installedVersion (${BuildConfig.VERSION_CODE})")
                            appendLine("NFC: ${if (adapter == null) "absent" else if (adapter.isEnabled) "on" else "off"}")
                            appendLine("Battery: ${if (batteryIgnored) "unrestricted" else "optimized"}")
                            appendLine("HCE: hardware=$hceHardware • service=${component.flattenToShortString()} • resolved=$serviceResolved")
                            appendLine("NFC preference: nfcHeld=${InMemoryNfcDiagnostics.isHeld()} • serviceAlive=${InMemoryNfcDiagnostics.isServiceAlive()}")
                            appendLine("Registered HCE AIDs: $aidsLabel")
                            appendLine("HCE default AID: v2.0=$defaultForAid • v1.0=$defaultForAidV1 • foreground=$foregroundAllowed • selection=${selectionModeLabel(selectionMode)}")
                            appendLine("Wi-Fi band (STA): ${WifiBandReader.currentLabel(context)}")
                            hotspotRows.forEach { (label, value) -> appendLine("$label: $value") }
                            appendLine(
                                "Throughput: live=${speedLabel(TransferMetrics.lastSampleBytesPerSec)}" +
                                    " average=${speedLabel(TransferMetrics.lastAverageBytesPerSec)}" +
                                    " peak=${speedLabel(TransferMetrics.peakBytesPerSec)}"
                            )
                            simulation?.let { r ->
                                appendLine("Self-test: ${r.passedCount}/${r.steps.size} passed")
                                appendLine("URL decode: ${r.decodedUrl ?: "-"}")
                                r.steps.forEach { s ->
                                    appendLine("${if (s.passed) "PASS" else "FAIL"} ${s.label} • ${s.detail}")
                                }
                            }
                            append(InMemoryNfcDiagnostics.report())
                        }
                        clipboard.setText(AnnotatedString(InMemoryNfcDiagnostics.sanitize(report)))
                        copied = true
                    },
                    modifier = Modifier.weight(1f).height(48.dp),
                    shape = CircleShape,
                    elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)
                ) {
                    Text(if (copied) "Copied" else "Copy Report", style = AbTheme.type.subhead)
                }
                Button(
                    onClick = {
                        InMemoryNfcDiagnostics.clear()
                        events = InMemoryNfcDiagnostics.snapshot()
                    },
                    modifier = Modifier.height(48.dp),
                    shape = CircleShape,
                    elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.surface2, contentColor = colors.label)
                ) {
                    Text("Clear", style = AbTheme.type.subhead)
                }
            }
        }
    }
}

@Composable
private fun DiagnosticRow(label: String, value: String) {
    val colors = AbTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = AbTheme.type.footnote, color = colors.label2, modifier = Modifier.weight(1f))
        Text(
            text = value,
            style = AbTheme.type.footnote.copy(fontWeight = FontWeight.Medium, fontFeatureSettings = "tnum"),
            color = colors.label,
            textAlign = TextAlign.End
        )
    }
}

@Composable
private fun DiagnosticBlock(label: String, value: String) {
    val colors = AbTheme.colors
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(label, style = AbTheme.type.footnote, color = colors.label2)
        Text(value, style = AbTheme.type.footnote.copy(fontWeight = FontWeight.Medium), color = colors.label)
    }
}

private fun clock(atMs: Long): String =
    java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.US).format(java.util.Date(atMs))

@Composable
private fun WifiOffCard(
    onOpenSettings: () -> Unit,
    onContinue: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = AbTheme.colors
    AbInsetGroupedCard {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(stringResource(R.string.wifi_off_title), style = AbTheme.type.headline, color = colors.label)
            Spacer(Modifier.height(4.dp))
            Text(stringResource(R.string.wifi_off_body), style = AbTheme.type.footnote, color = colors.label2)
            Spacer(Modifier.height(10.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onOpenSettings,
                    shape = CircleShape,
                    elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = colors.accent, contentColor = colors.onAccent)
                ) {
                    Text(stringResource(R.string.open_wifi_settings), style = AbTheme.type.subhead)
                }
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.later), style = AbTheme.type.footnote, color = colors.label2)
                }
            }
            TextButton(onClick = onContinue) {
                Text(stringResource(R.string.continue_without_wifi), style = AbTheme.type.footnote, color = colors.accent)
            }
        }
    }
}

private fun speedLabel(bytesPerSec: Long): String =
    if (bytesPerSec > 0L) "${formatFileSize(bytesPerSec)}/s" else "none yet"

private fun bandLabel(band: HotspotBandPreference): String = when (band) {
    HotspotBandPreference.GHZ_5 -> "5 GHz"
    HotspotBandPreference.GHZ_2_4 -> "2.4 GHz"
    HotspotBandPreference.AUTO -> "unknown"
}

private fun selectionModeLabel(mode: Int): String = when (mode) {
    CardEmulation.SELECTION_MODE_PREFER_DEFAULT -> "prefer default ($mode)"
    CardEmulation.SELECTION_MODE_ALWAYS_ASK -> "always ask ($mode)"
    CardEmulation.SELECTION_MODE_ASK_IF_CONFLICT -> "ask if conflict ($mode)"
    else -> "- ($mode)"
}
