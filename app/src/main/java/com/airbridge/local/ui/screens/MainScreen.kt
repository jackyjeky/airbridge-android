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
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.HelpOutline
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Edit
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
import androidx.compose.material.icons.rounded.NorthEast
import androidx.compose.material.icons.rounded.SouthWest
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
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
import com.airbridge.local.model.TransferMetrics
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
import com.airbridge.local.ui.components.ActiveSessionPanel
import com.airbridge.local.ui.components.AirBridgeMotion
import com.airbridge.local.ui.components.IncomingApprovalDialog
import com.airbridge.local.ui.components.NfcTapGlowOverlay
import com.airbridge.local.ui.components.iosPill
import com.airbridge.local.ui.components.iosSurfaceCard
import com.airbridge.local.ui.components.pressScale
import com.airbridge.local.ui.theme.AirBridgeEmerald
import com.airbridge.local.ui.theme.AirBridgeIosGreen
import com.airbridge.local.ui.theme.AppleRed
import com.airbridge.local.ui.theme.iosInsetSurfaceColor
import com.airbridge.local.ui.theme.successTextColor
import kotlin.math.pow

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
    val isSessionActive = state.phase != TransferPhase.IDLE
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
            diagnosticsOpen = true
        }
    }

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

    // Pure Apple iOS canvas (#000000 OLED black dark / #F2F2F7 grouped light), zero borders.
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        val minViewportHeight = maxHeight
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = minViewportHeight)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = if (isSessionActive) Arrangement.Top else Arrangement.SpaceBetween
        ) {
            // --- 1. Minimalist iOS Header Bar ---
            Column(modifier = Modifier.fillMaxWidth()) {
                IosHomeHeader(
                    hasBadge = updateInfo != null || showStabilityTip,
                    onOpenHistory = onOpenHistory,
                    onOpenSettings = { settingsOpen = true }
                )

                if (updateInfo != null) {
                    Spacer(Modifier.height(12.dp))
                    UpdateBanner(
                        info = updateInfo,
                        onDownload = { onDownloadUpdate(updateInfo) },
                        onDismiss = onDismissUpdate
                    )
                }

                if (wifiWarning) {
                    Spacer(Modifier.height(12.dp))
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
            }

            if (isSessionActive) {
                Spacer(Modifier.height(16.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateContentSize(AirBridgeMotion.snappy())
                        .iosSurfaceCard(RoundedCornerShape(28.dp))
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
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 22.dp)
                    )
                }
            } else {
                // --- 2. Center-Top AirDrop Radar Hero ---
                AirDropRadarHero(
                    deviceName = state.deviceName,
                    isOnLocalWifi = isOnLocalWifi,
                    fiveGhzSupported = fiveGhzSupported,
                    nfcReady = nfcReady,
                    requirePin = requirePin,
                    onSecretTap = handleSecretTap,
                    onRenameClick = {
                        renameText = state.deviceName
                        renameOpen = true
                    },
                    onPinClick = { settingsOpen = true }
                )

                // --- 3 & 4. Symmetric 2-Column Bento Grid + Single Bottom History Pill ---
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SendBentoCard(
                            onClick = { sendSheetOpen = true },
                            modifier = Modifier.weight(1f)
                        )
                        ReceiveBentoCard(
                            onClick = onStartReceive,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    if (permissionsDenied) {
                        PermissionCard(onOpenAppSettings)
                    }

                    AnimatedVisibility(visible = showStabilityTip) {
                        StabilityTipCard(
                            onOpen = onOpenBatterySettings,
                            onDismiss = onDismissStabilityTip
                        )
                    }

                    history.firstOrNull()?.let { latest ->
                        RecentTransferPill(
                            record = latest,
                            onClick = onOpenHistory
                        )
                    }
                }
            }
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

    if (stopTransferConfirm) {
        AlertDialog(
            onDismissRequest = { stopTransferConfirm = false },
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(24.dp),
            title = { Text(stringResource(R.string.back_stop_title), fontWeight = FontWeight.Bold) },
            text = { Text(stringResource(R.string.back_stop_body)) },
            confirmButton = {
                TextButton(onClick = {
                    stopTransferConfirm = false
                    onStopSession()
                }) { Text(stringResource(R.string.back_stop_leave), color = AppleRed, fontWeight = FontWeight.SemiBold) }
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
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(24.dp),
            title = { Text(stringResource(R.string.back_close_title), fontWeight = FontWeight.Bold) },
            confirmButton = {
                TextButton(onClick = {
                    closeSessionConfirm = false
                    onStopSession()
                }) { Text(stringResource(R.string.back_close_session), color = AppleRed, fontWeight = FontWeight.SemiBold) }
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
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(24.dp),
            title = { Text(stringResource(R.string.rename_device_title), fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { if (it.length <= DeviceName.MAX_LENGTH) renameText = it },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    label = { Text(stringResource(R.string.rename_device_label)) },
                    supportingText = {
                        Text(
                            stringResource(
                                R.string.rename_device_hint,
                                renameText.length,
                                DeviceName.MAX_LENGTH
                            ),
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum")
                        )
                    }
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onRenameDevice(renameText)
                    renameOpen = false
                }) { Text(stringResource(R.string.rename_save), fontWeight = FontWeight.SemiBold) }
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
private fun IosHomeHeader(
    hasBadge: Boolean,
    onOpenHistory: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "AirBridge",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            softWrap = false
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IosCircleIconButton(
                icon = Icons.Outlined.History,
                contentDescription = stringResource(R.string.history_desc),
                onClick = onOpenHistory
            )
            Box(contentAlignment = Alignment.Center) {
                IosCircleIconButton(
                    icon = Icons.Outlined.Settings,
                    contentDescription = stringResource(R.string.settings_desc),
                    onClick = onOpenSettings
                )
                if (hasBadge) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = (-4).dp, y = 4.dp)
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(AirBridgeIosGreen)
                    )
                }
            }
        }
    }
}

@Composable
private fun IosCircleIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .size(44.dp)
            .pressScale(interaction, pressedScale = 0.90f)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surface),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(19.dp)
            )
        }
    }
}

@Composable
private fun AirDropRadarHero(
    deviceName: String,
    isOnLocalWifi: Boolean,
    fiveGhzSupported: Boolean,
    nfcReady: Boolean,
    requirePin: Boolean,
    onSecretTap: () -> Unit,
    onRenameClick: () -> Unit,
    onPinClick: () -> Unit
) {
    val statusRes = when {
        isOnLocalWifi && nfcReady -> R.string.status_wifi_nfc_ready
        isOnLocalWifi -> R.string.status_wifi_ready
        fiveGhzSupported && nfcReady -> R.string.status_hotspot_nfc_ready
        fiveGhzSupported -> R.string.status_hotspot_ready
        nfcReady -> R.string.status_local_hotspot_nfc_ready
        else -> R.string.status_local_hotspot_ready
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AirDropRadarGraphic(onCenterTap = onSecretTap)

        Spacer(Modifier.height(14.dp))

        Row(
            modifier = Modifier
                .heightIn(min = 40.dp)
                .clip(RoundedCornerShape(12.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onRenameClick
                )
                .padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = deviceName,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            Spacer(Modifier.width(6.dp))
            Icon(
                imageVector = Icons.Outlined.Edit,
                contentDescription = stringResource(R.string.edit_device_name_desc),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(15.dp)
            )
        }

        Spacer(Modifier.height(4.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Row(
                modifier = Modifier
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onSecretTap
                    )
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(AirBridgeIosGreen)
                )
                Spacer(Modifier.width(7.dp))
                Text(
                    text = stringResource(statusRes),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false
                )
            }
            if (requirePin) {
                Spacer(Modifier.width(4.dp))
                Row(
                    modifier = Modifier
                        .iosPill(tint = AirBridgeIosGreen.copy(alpha = 0.16f))
                        .clickable(onClick = onPinClick)
                        .padding(horizontal = 9.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Lock,
                        contentDescription = null,
                        tint = successTextColor(),
                        modifier = Modifier.size(11.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.pin_on_chip),
                        style = MaterialTheme.typography.labelSmall,
                        color = successTextColor(),
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@Composable
private fun AirDropRadarGraphic(onCenterTap: () -> Unit) {
    val dark = isSystemInDarkTheme()
    val waveColor = AirBridgeIosGreen
    val transition = rememberInfiniteTransition(label = "airdrop-radar")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3200, easing = LinearEasing)
        ),
        label = "radar-phase"
    )
    val iconTint = if (dark) AirBridgeIosGreen else AirBridgeEmerald
    val interaction = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .size(184.dp)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onCenterTap
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = this.center
            val minR = 36.dp.toPx()
            val maxR = 88.dp.toPx()

            drawCircle(
                color = waveColor.copy(alpha = if (dark) 0.12f else 0.10f),
                radius = 46.dp.toPx(),
                center = center
            )

            for (i in 0 until 3) {
                val raw = (phase + i / 3f) % 1f
                val eased = 1f - (1f - raw).pow(2.2f)
                val radius = minR + (maxR - minR) * eased
                val alpha = (1f - eased) * (if (dark) 0.42f else 0.36f)
                drawCircle(
                    color = waveColor.copy(alpha = alpha),
                    radius = radius,
                    center = center,
                    style = Stroke(width = 1.6.dp.toPx())
                )
            }
        }
        Box(
            modifier = Modifier
                .size(68.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surface),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.Smartphone,
                contentDescription = stringResource(R.string.radar_idle),
                tint = iconTint,
                modifier = Modifier.size(30.dp)
            )
        }
    }
}

@Composable
private fun SendBentoCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interaction = remember { MutableInteractionSource() }
    Column(
        modifier = modifier
            .height(140.dp)
            .pressScale(interaction, pressedScale = 0.96f)
            .iosSurfaceCard(
                shape = RoundedCornerShape(26.dp),
                tint = AirBridgeEmerald
            )
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick
            )
            .padding(18.dp),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.Start
    ) {
        Icon(
            imageVector = Icons.Rounded.NorthEast,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(28.dp)
        )
        Column {
            Text(
                text = stringResource(R.string.bento_send_title),
                fontSize = 20.sp,
                lineHeight = 24.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.4).sp,
                color = Color.White,
                maxLines = 1,
                softWrap = false
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = stringResource(R.string.bento_send_sub),
                fontSize = 13.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.Medium,
                color = Color.White.copy(alpha = 0.88f),
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun ReceiveBentoCard(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val dark = isSystemInDarkTheme()
    val interaction = remember { MutableInteractionSource() }
    Column(
        modifier = modifier
            .height(140.dp)
            .pressScale(interaction, pressedScale = 0.96f)
            .iosSurfaceCard(shape = RoundedCornerShape(26.dp))
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick
            )
            .padding(18.dp),
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = Alignment.Start
    ) {
        Icon(
            imageVector = Icons.Rounded.SouthWest,
            contentDescription = null,
            tint = if (dark) AirBridgeIosGreen else AirBridgeEmerald,
            modifier = Modifier.size(28.dp)
        )
        Column {
            Text(
                text = stringResource(R.string.bento_receive_title),
                fontSize = 20.sp,
                lineHeight = 24.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-0.4).sp,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = stringResource(R.string.bento_receive_sub),
                fontSize = 13.sp,
                lineHeight = 16.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun RecentTransferPill(
    record: TransferRecord,
    onClick: () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .pressScale(interaction, pressedScale = 0.98f)
            .iosSurfaceCard(RoundedCornerShape(22.dp))
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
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
                    MaterialTheme.colorScheme.onSurface
                } else {
                    successTextColor()
                },
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Text(
            text = record.title,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = "${formatFileSize(record.avgSpeedBytesPerSec)}/s",
            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false
        )
        Spacer(Modifier.width(4.dp))
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(18.dp)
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
    val inset = iosInsetSurfaceColor()
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = stringResource(R.string.send_sheet_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .iosSurfaceCard(shape = RoundedCornerShape(22.dp), tint = inset)
            ) {
                SendOptionRow(
                    icon = Icons.Outlined.PhotoLibrary,
                    iconBg = AirBridgeEmerald,
                    iconTint = Color.White,
                    title = stringResource(R.string.send_sheet_media_title),
                    subtitle = stringResource(R.string.send_sheet_media_sub),
                    onClick = onPickMedia
                )
                HorizontalDivider(
                    modifier = Modifier.padding(start = 70.dp),
                    color = MaterialTheme.colorScheme.outline
                )
                SendOptionRow(
                    icon = Icons.Outlined.Description,
                    iconBg = AirBridgeIosGreen.copy(alpha = 0.16f),
                    iconTint = successTextColor(),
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
                .size(42.dp)
                .clip(CircleShape)
                .background(iconBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(21.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(Modifier.width(8.dp))
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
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
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .iosSurfaceCard(RoundedCornerShape(22.dp))
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.update_available, info.latestVersion),
                style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                color = successTextColor()
            )
            Text(
                text = stringResource(R.string.apk_from_github),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Button(
            onClick = onDownload,
            shape = RoundedCornerShape(12.dp),
            elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            modifier = Modifier.heightIn(min = 44.dp)
        ) {
            Text(stringResource(R.string.download), style = MaterialTheme.typography.labelMedium)
        }
        TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = 44.dp)) {
            Text(stringResource(R.string.later), style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun VersionCard(
    installedVersion: String,
    status: UpdateCheckResult,
    onCheck: () -> Unit
) {
    val inset = iosInsetSurfaceColor()
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = inset
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.version_label, installedVersion),
                    style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum")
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
            Spacer(Modifier.width(10.dp))
            if (status is UpdateCheckResult.Checking) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                    color = AirBridgeIosGreen
                )
            } else {
                Button(
                    onClick = onCheck,
                    shape = RoundedCornerShape(12.dp),
                    elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    )
                ) {
                    Text(stringResource(R.string.check_update), maxLines = 1, softWrap = false)
                }
            }
        }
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
    val inset = iosInsetSurfaceColor()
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
                .padding(bottom = 26.dp),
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
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                color = inset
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
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 48.dp),
                        color = MaterialTheme.colorScheme.outline
                    )
                    SettingsRow(
                        icon = Icons.AutoMirrored.Rounded.HelpOutline,
                        title = stringResource(R.string.tour_reopen),
                        onClick = onOpenTour
                    )
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 48.dp),
                            color = MaterialTheme.colorScheme.outline
                        )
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
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp),
                elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = inset,
                    contentColor = MaterialTheme.colorScheme.onSurface
                )
            ) {
                Text(stringResource(R.string.close), style = MaterialTheme.typography.labelLarge)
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
            .heightIn(min = 52.dp)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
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
        shape = RoundedCornerShape(22.dp),
        color = AppleRed.copy(alpha = 0.14f)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = stringResource(R.string.permissions_title),
                style = MaterialTheme.typography.titleSmall,
                color = AppleRed
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.permissions_body),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = onOpenSettings,
                shape = RoundedCornerShape(12.dp),
                elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AppleRed,
                    contentColor = Color.White
                )
            ) {
                Text(stringResource(R.string.open_app_settings))
            }
        }
    }
}

@Composable
private fun StabilityTipCard(onOpen: () -> Unit, onDismiss: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .iosSurfaceCard(RoundedCornerShape(22.dp))
            .padding(start = 16.dp, top = 14.dp, bottom = 10.dp, end = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Bolt,
                contentDescription = null,
                tint = successTextColor(),
                modifier = Modifier.size(18.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(R.string.battery_tip_title),
                style = MaterialTheme.typography.titleSmall
            )
            Text(
                text = stringResource(R.string.battery_tip_body),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            TextButton(
                onClick = onOpen,
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier.heightIn(min = 40.dp)
            ) {
                Text(stringResource(R.string.open_setting), color = successTextColor())
            }
        }
        IconButton(onClick = onDismiss, modifier = Modifier.size(44.dp)) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = stringResource(R.string.dismiss_tips),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun PinSettingCard(requirePin: Boolean, onToggle: (Boolean) -> Unit) {
    val inset = iosInsetSurfaceColor()
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = inset
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.require_pin_title),
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = stringResource(R.string.require_pin_sub),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.width(12.dp))
            Switch(
                checked = requirePin,
                onCheckedChange = onToggle,
                colors = SwitchDefaults.colors(
                    checkedTrackColor = AirBridgeIosGreen,
                    checkedThumbColor = Color.White
                )
            )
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
    val inset = iosInsetSurfaceColor()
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
                .padding(bottom = 26.dp)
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
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = onClose,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp),
                elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = inset,
                    contentColor = MaterialTheme.colorScheme.onSurface
                )
            ) {
                Text(stringResource(R.string.close), style = MaterialTheme.typography.labelLarge)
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
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.surfaceVariant),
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
                    MaterialTheme.colorScheme.onSurface
                } else {
                    successTextColor()
                },
                modifier = Modifier.size(17.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = record.title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${record.peerDeviceName} · ${formatFileSize(record.totalBytes)} · " +
                    "${formatFileSize(record.avgSpeedBytesPerSec)}/s · " +
                    DateUtils.getRelativeTimeSpanString(record.timestampMs),
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        when {
            record.type == TransferRecord.TEXT ->
                TextButton(onClick = { onCopy(record) }) { Text(stringResource(R.string.copy)) }
            record.direction == TransferRecord.RECEIVED && record.contentUri != null ->
                TextButton(onClick = { onOpen(record) }) { Text(stringResource(R.string.open)) }
            record.direction == TransferRecord.SENT && record.contentUri != null ->
                TextButton(onClick = { onResend(record) }) { Text(stringResource(R.string.resend)) }
        }
    }
}

/**
 * Hidden self-test diagnostics sheet opened by tapping the radar or status line
 * 5 times quickly. Everything stays in memory; copied report masks the token.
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
    val inset = iosInsetSurfaceColor()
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
    var previewTrigger by remember { mutableLongStateOf(0L) }
    var previewVisible by remember { mutableStateOf(false) }
    var copied by remember { mutableStateOf(false) }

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
                .padding(bottom = 26.dp)
        ) {
            Text(
                text = "Self Diagnostics",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Hidden panel: tap the radar or status line on the home screen 5 times quickly to reopen it.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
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
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp)
            ) {
                Text("Simulate iPhone Tap (Self-Test)", fontWeight = FontWeight.SemiBold)
            }

            simulation?.let { result ->
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "${if (result.passed) "Passed" else "Failed"} • ${result.passedCount}/${result.steps.size} steps",
                    style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                    color = if (result.passed) successTextColor() else AppleRed
                )
                Text(
                    text = "URL decode: ${result.decodedUrl ?: "-"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "NLEN: ${result.nlen}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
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
                            tint = if (step.passed) AirBridgeIosGreen else AppleRed,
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
                Button(
                    onClick = {
                        previewVisible = true
                        previewTrigger = SystemClock.elapsedRealtime()
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = inset,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    )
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
                        .background(inset)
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
                style = MaterialTheme.typography.titleSmall
            )
            if (events.isEmpty()) {
                Text(
                    text = "No events yet. Tap another iPhone/Android on the NFC area while a session is active.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                events.asReversed().forEach { event ->
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    Text(
                        text = "${clock(event.atMs)}  ${event.kind}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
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
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp)
                ) {
                    Text(if (copied) "Copied" else "Copy Report")
                }
                Button(
                    onClick = {
                        InMemoryNfcDiagnostics.clear()
                        events = InMemoryNfcDiagnostics.snapshot()
                    },
                    shape = RoundedCornerShape(14.dp),
                    elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = inset,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    )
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
            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End
        )
    }
}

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

@Composable
private fun WifiOffCard(
    onOpenSettings: () -> Unit,
    onContinue: () -> Unit,
    onDismiss: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .iosSurfaceCard(RoundedCornerShape(22.dp))
            .padding(16.dp)
    ) {
        Text(
            text = stringResource(R.string.wifi_off_title),
            style = MaterialTheme.typography.titleSmall
        )
        Spacer(Modifier.height(4.dp))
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
            Button(
                onClick = onOpenSettings,
                shape = RoundedCornerShape(12.dp),
                elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp)
            ) {
                Text(stringResource(R.string.open_wifi_settings))
            }
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.later)) }
        }
        TextButton(onClick = onContinue) {
            Text(stringResource(R.string.continue_without_wifi), style = MaterialTheme.typography.labelSmall)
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
