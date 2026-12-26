package com.airbridge.local.ui.screens

import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.net.wifi.WifiManager
import android.nfc.cardemulation.CardEmulation
import android.os.Build
import android.os.PowerManager
import android.os.SystemClock
import android.provider.Settings
import android.text.format.DateUtils
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.Button
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.airbridge.local.BuildConfig
import com.airbridge.local.R
import com.airbridge.local.model.AppUpdateInfo
import com.airbridge.local.model.BackAction
import com.airbridge.local.model.BackNavigator
import com.airbridge.local.model.DeviceName
import com.airbridge.local.model.HotspotBandPreference
import com.airbridge.local.model.TransferPhase
import com.airbridge.local.model.TransferUiState
import com.airbridge.local.model.UpdateCheckResult
import com.airbridge.local.model.TransferMetrics
import com.airbridge.local.model.formatFileSize
import com.airbridge.local.network.NetworkUtils
import com.airbridge.local.network.WifiBandReader
import com.airbridge.local.nfc.ActiveNfcSession
import com.airbridge.local.nfc.InMemoryNfcDiagnostics
import com.airbridge.local.nfc.IosCoreNfcSimulator
import com.airbridge.local.nfc.NfcSupport
import com.airbridge.local.nfc.SimulationResult
import com.airbridge.local.storage.TransferRecord
import com.airbridge.local.ui.components.ActiveSessionPanel
import com.airbridge.local.ui.components.AirBridgeMotion
import com.airbridge.local.ui.components.IncomingApprovalDialog
import com.airbridge.local.ui.components.NfcTapGlowOverlay
import com.airbridge.local.ui.components.airDropCardBorder
import com.airbridge.local.ui.components.appleGlassSurface
import com.airbridge.local.ui.components.pressScale
import com.airbridge.local.ui.theme.AirBridgeEmerald
import com.airbridge.local.ui.theme.AirBridgeEmeraldDark
import com.airbridge.local.ui.theme.AppleGreen
import com.airbridge.local.ui.theme.successTextColor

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
    onResendRecord: (TransferRecord) -> Unit
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Kirim, 1 = Terima
    val isSessionActive = state.phase != TransferPhase.IDLE
    val fiveGhzSupported = remember {
        (context.applicationContext.getSystemService(android.content.Context.WIFI_SERVICE) as? WifiManager)
            ?.is5GHzBandSupported == true
    }

    // Five quick taps on the device line open the hidden self-test panel.
    var diagnosticsOpen by remember { mutableStateOf(false) }
    var settingsOpen by remember { mutableStateOf(false) }
    var secretTaps by remember { mutableIntStateOf(0) }
    var lastSecretTapAt by remember { mutableLongStateOf(0L) }
    // A Wi-Fi-off warning before the offline hotspot would start empty.
    var wifiWarning by remember { mutableStateOf(false) }
    // Back asks before it stops a transfer or closes a waiting session.
    var stopTransferConfirm by remember { mutableStateOf(false) }
    var closeSessionConfirm by remember { mutableStateOf(false) }
    // Renaming the Android device from the header.
    var renameOpen by remember { mutableStateOf(false) }
    var renameText by remember { mutableStateOf("") }

    var isOnLocalWifi by remember(context) {
        mutableStateOf(
            NetworkUtils.isConnectedToWifi(context) ||
                NetworkUtils.findActivePersonalHotspotIp() != null
        )
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                isOnLocalWifi = NetworkUtils.isConnectedToWifi(context) ||
                    NetworkUtils.findActivePersonalHotspotIp() != null
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Pop-up Konfirmasi ala AirDrop ketika perangkat lain ingin mengirim file
    state.pendingApproval?.let { req ->
        IncomingApprovalDialog(
            request = req,
            onDecline = { onRespondApproval(req.transferId, false) },
            onAccept = { onRespondApproval(req.transferId, true) }
        )
    }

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

    Box(modifier = Modifier.fillMaxSize()) {
        AmbientBackground(phase = state.phase, peerConnected = state.peerConnected)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
        // Header: emerald brand dot, editable device name, History & Settings icons
        val darkTheme = androidx.compose.foundation.isSystemInDarkTheme()
        val brandEmerald = if (darkTheme) AirBridgeEmeraldDark else AirBridgeEmerald
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(brandEmerald.copy(alpha = 0.20f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(brandEmerald)
                        )
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "AirBridge",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = state.deviceName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                val now = SystemClock.elapsedRealtime()
                                secretTaps = if (now - lastSecretTapAt > 1500L) 1 else secretTaps + 1
                                lastSecretTapAt = now
                                if (secretTaps >= 5) {
                                    secretTaps = 0
                                    diagnosticsOpen = true
                                }
                            }
                    )
                    IconButton(
                        onClick = {
                            renameText = state.deviceName
                            renameOpen = true
                        },
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = stringResource(R.string.edit_device_name_desc),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onOpenHistory, modifier = Modifier.size(44.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.History,
                        contentDescription = stringResource(R.string.history_desc),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Box(contentAlignment = Alignment.Center) {
                    IconButton(onClick = { settingsOpen = true }, modifier = Modifier.size(44.dp)) {
                        Icon(
                            imageVector = Icons.Rounded.Settings,
                            contentDescription = stringResource(R.string.settings_desc),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (updateInfo != null || showStabilityTip) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .offset(x = (-9).dp, y = 9.dp)
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                                .border(1.5.dp, MaterialTheme.colorScheme.background, CircleShape)
                        )
                    }
                }
            }
        }

        if (updateInfo != null) {
            Spacer(Modifier.height(10.dp))
            UpdateBanner(
                info = updateInfo,
                onDownload = { onDownloadUpdate(updateInfo) },
                onDismiss = onDismissUpdate
            )
        }

        Spacer(Modifier.height(14.dp))

        // Shown in both branches: the trigger is the active session's switch pill.
        if (wifiWarning) {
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
            Spacer(Modifier.height(14.dp))
        }

        AnimatedContent(
            targetState = isSessionActive,
            transitionSpec = {
                (fadeIn(AirBridgeMotion.gentle()) + scaleIn(initialScale = 0.98f, animationSpec = AirBridgeMotion.gentle()))
                    .togetherWith(fadeOut(tween(140)))
            },
            label = "session-switch",
            modifier = Modifier.fillMaxWidth()
        ) { active ->
            if (active) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateContentSize(AirBridgeMotion.snappy())
                        .appleGlassSurface(RoundedCornerShape(28.dp))
                ) {
                    ActiveSessionPanel(
                        state = state,
                        onStop = onStopSession,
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
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp)
                    )
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Live network readiness + optional PIN chip
                    NetworkStatusRow(
                        isOnLocalWifi = isOnLocalWifi,
                        fiveGhzSupported = fiveGhzSupported,
                        requirePin = requirePin,
                        onPinClick = { settingsOpen = true }
                    )

                    Spacer(Modifier.height(14.dp))

                    // Segmented Control: Kirim vs Terima, with a sliding capsule.
                    AppleSegmentedControl(selectedTab) { selectedTab = it }

                    Spacer(Modifier.height(16.dp))

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateContentSize(AirBridgeMotion.snappy())
                            .appleGlassSurface(RoundedCornerShape(28.dp))
                    ) {
                        AnimatedContent(
                            targetState = selectedTab,
                            transitionSpec = {
                                val direction = if (targetState > initialState) 1 else -1
                                (fadeIn(tween(180)) + slideInHorizontally(AirBridgeMotion.snappy()) { direction * (it / 8) })
                                    .togetherWith(fadeOut(tween(130)) + slideOutHorizontally(AirBridgeMotion.snappy()) { -direction * (it / 8) })
                            },
                            label = "tab-switch"
                        ) { tab ->
                            if (tab == 0) {
                                SendIdleCard(
                                    onPickMedia = onPickMedia,
                                    onPickFiles = onPickFiles
                                )
                            } else {
                                ReceiveIdleCard(onStartReceive = onStartReceive)
                            }
                        }
                    }

                    if (permissionsDenied) {
                        Spacer(Modifier.height(14.dp))
                        PermissionCard(onOpenAppSettings)
                    }

                    AnimatedVisibility(visible = showStabilityTip) {
                        Column {
                            Spacer(Modifier.height(14.dp))
                            StabilityTipCard(
                                onOpen = onOpenBatterySettings,
                                onDismiss = onDismissStabilityTip
                            )
                        }
                    }

                    history.firstOrNull()?.let { latest ->
                        Spacer(Modifier.height(14.dp))
                        RecentTransferStrip(
                            record = latest,
                            onClick = onOpenHistory
                        )
                    }
                }
            }
        }
    }
    }

    // Back: overlays first, then the session state; Idle leaves it to the system.
    val backAction = BackNavigator.resolve(
        phase = state.phase,
        historyOpen = historyOpen,
        diagnosticsOpen = diagnosticsOpen,
        settingsOpen = settingsOpen,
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

    if (stopTransferConfirm) {
        AlertDialog(
            onDismissRequest = { stopTransferConfirm = false },
            title = { Text(stringResource(R.string.back_stop_title)) },
            text = { Text(stringResource(R.string.back_stop_body)) },
            confirmButton = {
                TextButton(onClick = {
                    stopTransferConfirm = false
                    onStopSession()
                }) { Text(stringResource(R.string.back_stop_leave)) }
            },
            dismissButton = {
                TextButton(onClick = { stopTransferConfirm = false }) {
                    Text(stringResource(R.string.back_stay))
                }
            }
        )
    }

    if (closeSessionConfirm) {
        AlertDialog(
            onDismissRequest = { closeSessionConfirm = false },
            title = { Text(stringResource(R.string.back_close_title)) },
            confirmButton = {
                TextButton(onClick = {
                    closeSessionConfirm = false
                    onStopSession()
                }) { Text(stringResource(R.string.back_close_session)) }
            },
            dismissButton = {
                TextButton(onClick = { closeSessionConfirm = false }) {
                    Text(stringResource(R.string.back_keep_open))
                }
            }
        )
    }

    if (renameOpen) {
        AlertDialog(
            onDismissRequest = { renameOpen = false },
            title = { Text(stringResource(R.string.rename_device_title)) },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { if (it.length <= DeviceName.MAX_LENGTH) renameText = it },
                    singleLine = true,
                    label = { Text(stringResource(R.string.rename_device_label)) },
                    supportingText = {
                        Text(
                            stringResource(
                                R.string.rename_device_hint,
                                renameText.length,
                                DeviceName.MAX_LENGTH
                            )
                        )
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onRenameDevice(renameText)
                    renameOpen = false
                }) { Text(stringResource(R.string.rename_save)) }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        onRenameDevice("")
                        renameOpen = false
                    }) { Text(stringResource(R.string.rename_reset)) }
                    TextButton(onClick = { renameOpen = false }) {
                        Text(stringResource(R.string.rename_cancel))
                    }
                }
            }
        )
    }

    if (settingsOpen) {
        SettingsSheet(
            requirePin = requirePin,
            onToggleRequirePin = onToggleRequirePin,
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
            onClose = { diagnosticsOpen = false }
        )
    }
}

@Composable
private fun AmbientBackground(phase: TransferPhase, peerConnected: Boolean) {
    val dark = androidx.compose.foundation.isSystemInDarkTheme()
    val emerald = if (dark) AirBridgeEmeraldDark else AirBridgeEmerald
    val accent = when {
        peerConnected || phase == TransferPhase.COMPLETED -> Color(0xFF34C759)
        phase == TransferPhase.WAITING_APPROVAL -> Color(0xFFFF9500)
        phase == TransferPhase.DECLINED || phase == TransferPhase.ERROR -> Color(0xFFFF3B30)
        phase == TransferPhase.WAITING_CONNECTION || phase == TransferPhase.STARTING -> Color(0xFF5856D6)
        else -> Color(0xFF007AFF)
    }
    val wash by animateColorAsState(accent, tween(700), label = "ambient-color")
    val breathe = rememberInfiniteTransition(label = "ambient")
    val breath by breathe.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(5200, easing = LinearEasing), RepeatMode.Reverse),
        label = "breath"
    )
    Box(
        modifier = Modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(if (dark) Color.Black else Color(0xFFF2F2F7))
                val isCalm = phase == TransferPhase.IDLE || peerConnected || phase == TransferPhase.COMPLETED
                val orbs = listOf(
                    Triple(0.18f, 0.12f, 0.62f + 0.05f * breath) to (if (isCalm) emerald else wash),
                    Triple(0.86f, 0.34f, 0.50f - 0.04f * breath) to wash,
                    Triple(0.50f, 0.96f, 0.58f + 0.03f * breath) to (if (isCalm) emerald else wash)
                )
                for ((geom, orbColor) in orbs) {
                    val (fx, fy, fr) = geom
                    val center = Offset(size.width * fx, size.height * fy)
                    val radius = size.minDimension * fr
                    val alpha = if (dark) 0.14f else 0.17f
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(orbColor.copy(alpha = alpha), Color.Transparent),
                            center = center,
                            radius = radius
                        ),
                        radius = radius,
                        center = center
                    )
                }
            }
    )
}

@Composable
private fun AppleSegmentedControl(selected: Int, onSelect: (Int) -> Unit) {
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(46.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
    ) {
        val thumbWidth = (maxWidth - 8.dp) / 2
        val offset by animateDpAsState(
            targetValue = if (selected == 0) 4.dp else 4.dp + thumbWidth,
            animationSpec = AirBridgeMotion.snappy(),
            label = "segment-thumb"
        )
        Box(
            modifier = Modifier
                .offset(x = offset, y = 4.dp)
                .width(thumbWidth)
                .height(maxHeight - 8.dp)
                .shadow(2.dp, RoundedCornerShape(999.dp))
                .clip(RoundedCornerShape(999.dp))
                .background(MaterialTheme.colorScheme.surface)
        )
        Row(modifier = Modifier.fillMaxSize()) {
            SegmentLabel(stringResource(R.string.tab_send), Icons.Rounded.ArrowUpward, selected == 0, { onSelect(0) }, Modifier.weight(1f))
            SegmentLabel(stringResource(R.string.tab_receive), Icons.Rounded.ArrowDownward, selected == 1, { onSelect(1) }, Modifier.weight(1f))
        }
    }
}

@Composable
private fun SegmentLabel(
    title: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .fillMaxHeight()
            .clip(RoundedCornerShape(999.dp))
            .pressScale(interaction)
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun UpdateBanner(
    info: AppUpdateInfo,
    onDownload: () -> Unit,
    onDismiss: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .airDropCardBorder(RoundedCornerShape(18.dp)),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.10f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.update_available, info.latestVersion),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = stringResource(R.string.apk_from_github),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Button(onClick = onDownload, shape = RoundedCornerShape(12.dp)) {
                Text(stringResource(R.string.download), fontWeight = FontWeight.SemiBold)
            }
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.later))
            }
        }
    }
}

@Composable
private fun VersionCard(
    installedVersion: String,
    status: UpdateCheckResult,
    onCheck: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .airDropCardBorder(RoundedCornerShape(20.dp)),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.version_label, installedVersion),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = when (status) {
                        is UpdateCheckResult.Checking -> stringResource(R.string.update_checking)
                        is UpdateCheckResult.UpToDate -> stringResource(R.string.update_current)
                        is UpdateCheckResult.UpdateAvailable -> stringResource(R.string.update_available, status.info.latestVersion)
                        is UpdateCheckResult.Error -> status.message
                        UpdateCheckResult.Idle -> stringResource(R.string.update_idle)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (status is UpdateCheckResult.Checking) {
                CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
            } else {
                OutlinedButton(onClick = onCheck, shape = RoundedCornerShape(12.dp)) {
                    Text(stringResource(R.string.check_update))
                }
            }
        }
    }
}

@Composable
private fun NetworkStatusRow(
    isOnLocalWifi: Boolean,
    fiveGhzSupported: Boolean,
    requirePin: Boolean,
    onPinClick: () -> Unit
) {
    val label = when {
        isOnLocalWifi -> stringResource(R.string.net_ready_wifi)
        fiveGhzSupported -> stringResource(R.string.net_ready_hotspot_5g)
        else -> stringResource(R.string.net_ready_hotspot)
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier
                .weight(1f, fill = false)
                .appleGlassSurface(RoundedCornerShape(999.dp))
                .padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(AppleGreen)
            )
            Spacer(Modifier.width(7.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (requirePin) {
            Row(
                modifier = Modifier
                    .appleGlassSurface(RoundedCornerShape(999.dp), tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                    .clickable(onClick = onPinClick)
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(13.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = stringResource(R.string.pin_on_chip),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
private fun FeaturePillsStrip() {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)
    ) {
        listOf(
            R.string.pill_zero_compression,
            R.string.pill_no_app,
            R.string.pill_no_data
        ).forEach { resId ->
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
            ) {
                Text(
                    text = stringResource(resId),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                )
            }
        }
    }
}

@Composable
private fun RecentTransferStrip(
    record: TransferRecord,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .appleGlassSurface(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(
                    if (record.direction == TransferRecord.SENT) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                    } else {
                        AppleGreen.copy(alpha = 0.15f)
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (record.direction == TransferRecord.SENT) {
                    Icons.Rounded.ArrowUpward
                } else {
                    Icons.Rounded.ArrowDownward
                },
                contentDescription = null,
                tint = if (record.direction == TransferRecord.SENT) {
                    MaterialTheme.colorScheme.primary
                } else {
                    successTextColor()
                },
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "${stringResource(R.string.recent_transfer_label)} • ${record.title}",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${record.peerDeviceName} • ${formatFileSize(record.totalBytes)} • ${formatFileSize(record.avgSpeedBytesPerSec)}/s",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            text = stringResource(R.string.see_all),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary
        )
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun HaloHeroIcon(icon: ImageVector, tint: Color) {
    val dark = androidx.compose.foundation.isSystemInDarkTheme()
    val outerRing = Brush.verticalGradient(
        colors = if (dark) {
            listOf(Color.White.copy(alpha = 0.22f), tint.copy(alpha = 0.08f))
        } else {
            listOf(Color.White.copy(alpha = 0.85f), tint.copy(alpha = 0.14f))
        }
    )
    Box(
        modifier = Modifier
            .size(78.dp)
            .clip(CircleShape)
            .background(tint.copy(alpha = if (dark) 0.12f else 0.09f))
            .border(0.9.dp, outerRing, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(tint.copy(alpha = if (dark) 0.20f else 0.15f))
                .border(0.75.dp, tint.copy(alpha = 0.22f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(30.dp)
            )
        }
    }
}

@Composable
private fun SendIdleCard(
    onPickMedia: () -> Unit,
    onPickFiles: () -> Unit
) {
    val mediaInteraction = remember { MutableInteractionSource() }
    val fileInteraction = remember { MutableInteractionSource() }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        HaloHeroIcon(Icons.Rounded.Bolt, MaterialTheme.colorScheme.primary)

        Spacer(Modifier.height(14.dp))

        Text(
            text = stringResource(R.string.send_original_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.send_original_sub),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(22.dp))

        Button(
            onClick = onPickMedia,
            interactionSource = mediaInteraction,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .pressScale(mediaInteraction),
            shape = RoundedCornerShape(16.dp)
        ) {
            Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.pick_media), fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
        }

        Spacer(Modifier.height(10.dp))

        OutlinedButton(
            onClick = onPickFiles,
            interactionSource = fileInteraction,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .pressScale(fileInteraction),
            shape = RoundedCornerShape(16.dp)
        ) {
            Icon(Icons.AutoMirrored.Rounded.InsertDriveFile, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.pick_all_files), fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
        }

        Spacer(Modifier.height(18.dp))
        FeaturePillsStrip()
    }
}

@Composable
private fun ReceiveIdleCard(
    onStartReceive: () -> Unit
) {
    val receiveInteraction = remember { MutableInteractionSource() }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        HaloHeroIcon(Icons.Rounded.WifiTethering, AppleGreen)

        Spacer(Modifier.height(14.dp))

        Text(
            text = stringResource(R.string.receive_title),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.receive_sub),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(22.dp))

        Button(
            onClick = onStartReceive,
            interactionSource = receiveInteraction,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .pressScale(receiveInteraction),
            shape = RoundedCornerShape(16.dp)
        ) {
            Icon(Icons.Rounded.ArrowDownward, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(stringResource(R.string.start_receive), fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
        }

        Spacer(Modifier.height(18.dp))
        FeaturePillsStrip()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsSheet(
    requirePin: Boolean,
    onToggleRequirePin: (Boolean) -> Unit,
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
    ModalBottomSheet(
        onDismissRequest = onClose,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            PinSettingCard(requirePin, onToggleRequirePin)

            VersionCard(
                installedVersion = installedVersion,
                status = updateStatus,
                onCheck = onCheckUpdate
            )

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .airDropCardBorder(RoundedCornerShape(20.dp)),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface
            ) {
                Column {
                    SettingsRow(
                        icon = Icons.Rounded.Bolt,
                        title = stringResource(R.string.battery_tips),
                        onClick = {
                            if (showStabilityTip) {
                                onOpenBatterySettings()
                            } else {
                                onShowStabilityTipAgain()
                                onClose()
                            }
                        }
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    SettingsRow(
                        icon = Icons.AutoMirrored.Rounded.HelpOutline,
                        title = stringResource(R.string.tour_reopen),
                        onClick = onOpenTour
                    )
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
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

            Button(
                onClick = onClose,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(stringResource(R.string.close))
            }
        }
    }
}

@Composable
private fun SettingsRow(
    icon: ImageVector,
    title: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            modifier = Modifier.weight(1f)
        )
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun PermissionCard(onOpenSettings: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = stringResource(R.string.permissions_title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.error
            )
            Text(
                text = stringResource(R.string.permissions_body),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = onOpenSettings) {
                Text(stringResource(R.string.open_app_settings))
            }
        }
    }
}

@Composable
private fun StabilityTipCard(onOpen: () -> Unit, onDismiss: () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .airDropCardBorder(RoundedCornerShape(20.dp)),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Bolt,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.battery_tip_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = stringResource(R.string.battery_tip_body),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(onClick = onOpen, contentPadding = PaddingValues(0.dp)) {
                    Text(stringResource(R.string.open_setting))
                }
            }
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.dismiss_tips),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun PinSettingCard(requirePin: Boolean, onToggle: (Boolean) -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .airDropCardBorder(RoundedCornerShape(20.dp)),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.require_pin_title),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = stringResource(R.string.require_pin_sub),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(checked = requirePin, onCheckedChange = onToggle)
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
    ModalBottomSheet(
        onDismissRequest = onClose,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.history_title),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onClear, enabled = records.isNotEmpty()) {
                    Text(stringResource(R.string.clear_all))
                }
            }
            if (records.isEmpty()) {
                Text(
                    text = stringResource(R.string.history_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 24.dp)
                )
            } else {
                LazyColumn(modifier = Modifier.heightIn(max = 420.dp)) {
                    items(records, key = { it.id }) { record ->
                        HistoryRow(record, onOpen, onCopy, onResend)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = onClose,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text(stringResource(R.string.close))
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
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = if (record.direction == TransferRecord.SENT) "↑" else "↓",
            fontSize = 20.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(28.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = record.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${record.peerDeviceName} • ${formatFileSize(record.totalBytes)} • " +
                    "${formatFileSize(record.avgSpeedBytesPerSec)}/s • " +
                    DateUtils.getRelativeTimeSpanString(record.timestampMs),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        when {
            record.type == TransferRecord.TEXT -> Row {
                TextButton(onClick = { onCopy(record) }) { Text(stringResource(R.string.copy)) }
            }
            record.direction == TransferRecord.RECEIVED && record.contentUri != null ->
                TextButton(onClick = { onOpen(record) }) { Text(stringResource(R.string.open)) }
            record.direction == TransferRecord.SENT && record.contentUri != null ->
                TextButton(onClick = { onResend(record) }) { Text(stringResource(R.string.resend)) }
        }
    }
}

/**
 * The hidden self-test panel: build and NFC state, a full simulated iPhone
 * read, a NameDrop animation preview and the last HCE events. Everything stays
 * in memory; the copied report masks the session token.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DiagnosticsSheet(
    installedVersion: String,
    hotspotBand: HotspotBandPreference,
    hotspotMode: String,
    fiveGhzSupported: Boolean,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val haptic = LocalHapticFeedback.current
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
    // getSelectionModeForCategory returns one of the SELECTION_MODE_* ints.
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
    var previewTrigger by remember { mutableLongStateOf(0L) }
    var previewVisible by remember { mutableStateOf(false) }
    var copied by remember { mutableStateOf(false) }

    // One source for the screen and the copied report: they can never drift.
    val hotspotRows = listOf(
        "Hotspot band" to bandLabel(hotspotBand),
        "Hotspot mode" to hotspotMode,
        "5 GHz supported" to if (fiveGhzSupported) "yes" else "no"
    )

    ModalBottomSheet(
        onDismissRequest = onClose,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            Text(
                text = "Self Diagnostics",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Hidden panel: tap the device line on the home screen 5 times quickly to reopen it.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))

            DiagnosticRow("Version", "$installedVersion (${BuildConfig.VERSION_CODE})")
            DiagnosticRow(
                "NFC",
                when {
                    adapter == null -> "No hardware"
                    adapter?.isEnabled == true -> "Present • on"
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
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Simulate iPhone Tap (Self-Test)", fontWeight = FontWeight.SemiBold)
            }

            simulation?.let { result ->
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "${if (result.passed) "Passed" else "Failed"} • ${result.passedCount}/${result.steps.size} steps",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (result.passed) AppleGreen else MaterialTheme.colorScheme.error
                )
                Text(
                    text = "URL decode: ${result.decodedUrl ?: "-"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "NLEN: ${result.nlen}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(6.dp))
                result.steps.forEach { step ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = if (step.passed) Icons.Rounded.Check else Icons.Rounded.Close,
                            contentDescription = null,
                            tint = if (step.passed) AppleGreen else MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(step.label, style = MaterialTheme.typography.labelMedium)
                            Text(
                                text = step.detail,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        previewVisible = true
                        previewTrigger = SystemClock.elapsedRealtime()
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Preview NFC animation")
                }
            }

            if (previewVisible) {
                Spacer(Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                ) {
                    NfcTapGlowOverlay(
                        tapTrigger = previewTrigger,
                        nfcReady = true,
                        modifier = Modifier.matchParentSize()
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
            Text(
                text = "Recent HCE events",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            if (events.isEmpty()) {
                Text(
                    text = "No events yet. Tap another iPhone/Android on the NFC area while a session is active.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                events.asReversed().forEach { event ->
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                    Text(
                        text = "${clock(event.atMs)}  ${event.kind}",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = InMemoryNfcDiagnostics.sanitize(event.detail),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        val report = buildString {
                            appendLine("AirBridge $installedVersion (${BuildConfig.VERSION_CODE})")
                            appendLine("NFC: ${if (adapter == null) "absent" else if (adapter?.isEnabled == true) "on" else "off"}")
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
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text(if (copied) "Copied" else "Copy Report")
                }
                OutlinedButton(
                    onClick = {
                        InMemoryNfcDiagnostics.clear()
                        events = InMemoryNfcDiagnostics.snapshot()
                    },
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Clear")
                }
            }
        }
    }
}

@Composable
private fun DiagnosticRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End
        )
    }
}

/** Label on its own line, value under it: for long component names. */
@Composable
private fun DiagnosticBlock(label: String, value: String) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

private fun clock(atMs: Long): String =
    java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.US).format(java.util.Date(atMs))

/** One-tap guidance when Wi-Fi is off before an offline hotspot would start. */
@Composable
private fun WifiOffCard(
    onOpenSettings: () -> Unit,
    onContinue: () -> Unit,
    onDismiss: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .airDropCardBorder(RoundedCornerShape(20.dp)),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = stringResource(R.string.wifi_off_title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = stringResource(R.string.wifi_off_body),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(onClick = onOpenSettings, shape = RoundedCornerShape(12.dp)) {
                    Text(stringResource(R.string.open_wifi_settings))
                }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.later)) }
            }
            TextButton(onClick = onContinue) {
                Text(stringResource(R.string.continue_without_wifi), style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

private fun speedLabel(bytesPerSec: Long): String =
    if (bytesPerSec > 0L) "${formatFileSize(bytesPerSec)}/s" else "none yet"

/** The band as Diagnostics reads it; AUTO means the system did not say. */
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
