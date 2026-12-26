package com.airbridge.local.ui.components

import android.graphics.BitmapFactory
import android.os.Build
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.airbridge.local.R
import com.airbridge.local.model.BandStrategy
import com.airbridge.local.model.HotspotBandPreference
import com.airbridge.local.model.HotspotInfo
import com.airbridge.local.model.HotspotNudge
import com.airbridge.local.model.IncomingTransferRequest
import com.airbridge.local.model.QrStage
import com.airbridge.local.model.QrStageMachine
import com.airbridge.local.model.SharedFileItem
import com.airbridge.local.model.TransferMode
import com.airbridge.local.model.TransferPhase
import com.airbridge.local.model.TransferUiState
import com.airbridge.local.model.formatFileSize
import com.airbridge.local.nfc.ActiveNfcSession
import com.airbridge.local.nfc.InMemoryNfcDiagnostics
import com.airbridge.local.nfc.NfcSupport
import com.airbridge.local.server.SessionLifecycle
import com.airbridge.local.service.TransferController
import com.airbridge.local.storage.FileResolver
import com.airbridge.local.ui.theme.AirBridgeEmerald
import com.airbridge.local.ui.theme.AirBridgeEmeraldOnFill
import com.airbridge.local.ui.theme.AppleAmber
import com.airbridge.local.ui.theme.AppleRed
import com.airbridge.local.ui.theme.successTextColor
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Clean minimal status badge for Completed / Waiting / Error / Timeout states. */
@Composable
private fun CompactPhaseIcon(phase: TransferPhase, connected: Boolean) {
    when (phase) {
        TransferPhase.COMPLETED -> IosSuccessMark()
        TransferPhase.DECLINED, TransferPhase.CANCELLED, TransferPhase.ERROR -> {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(AppleRed.copy(alpha = 0.12f))
                    .border(1.dp, AppleRed.copy(alpha = 0.28f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.radar_failed),
                    tint = AppleRed,
                    modifier = Modifier.size(30.dp)
                )
            }
        }
        TransferPhase.TIMEOUT -> {
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.AccessTime,
                    contentDescription = stringResource(R.string.radar_timeout),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(28.dp)
                )
            }
        }
        else -> {
            val pulse = rememberInfiniteTransition(label = "phase-pulse")
            val scale by pulse.animateFloat(
                initialValue = 0.92f,
                targetValue = 1.08f,
                animationSpec = infiniteRepeatable(tween(1500, easing = LinearEasing), RepeatMode.Reverse),
                label = "phase-scale"
            )
            Box(
                modifier = Modifier.size(68.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(68.dp)
                        .graphicsLayer {
                            scaleX = if (connected) 1f else scale
                            scaleY = if (connected) 1f else scale
                            alpha = if (connected) 0.22f else 0.14f
                        }
                        .clip(CircleShape)
                        .border(1.dp, AirBridgeEmerald, CircleShape)
                )
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(AirBridgeEmerald.copy(alpha = 0.12f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WifiTethering,
                        contentDescription = stringResource(R.string.radar_idle),
                        tint = successTextColor(),
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }
    }
}

/** Crisp emerald checkmark that scales in once upon completion. */
@Composable
private fun IosSuccessMark() {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val scale by animateFloatAsState(
        targetValue = if (shown) 1f else 0.72f,
        animationSpec = AirBridgeMotion.bouncy(),
        label = "success-scale"
    )
    val alpha by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = tween(220),
        label = "success-alpha"
    )
    Box(
        modifier = Modifier
            .size(68.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                this.alpha = alpha
            }
            .clip(CircleShape)
            .background(AirBridgeEmerald.copy(alpha = 0.12f))
            .border(1.5.dp, AirBridgeEmerald.copy(alpha = 0.65f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.Check,
            contentDescription = stringResource(R.string.done),
            tint = successTextColor(),
            modifier = Modifier.size(32.dp)
        )
    }
}

/** Clean Linear file list with sharp thumbnails, tabular sizes, active dot, and LIVE micro-badge. */
@Composable
private fun TransferFileList(
    files: List<SharedFileItem>,
    maxVisible: Int,
    activeFileName: String = "",
    scrollable: Boolean = false
) {
    val context = LocalContext.current
    val shown = if (scrollable) files else files.take(maxVisible)
    val thumbnails by produceState<Map<String, ImageBitmap?>>(
        initialValue = emptyMap(),
        key1 = shown.map { it.id }
    ) {
        value = withContext(Dispatchers.IO) {
            shown.associate { item ->
                val bmp = if (item.hasThumb) {
                    runCatching {
                        val bytes = FileResolver.generatePreviewThumbnail(context, item) ?: return@runCatching null
                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                    }.getOrNull()
                } else {
                    null
                }
                item.id to bmp
            }
        }
    }

    val modifier = if (scrollable) {
        Modifier
            .fillMaxWidth()
            .heightIn(max = 200.dp)
            .verticalScroll(rememberScrollState())
    } else {
        Modifier.fillMaxWidth()
    }

    Column(modifier = modifier) {
        HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        shown.forEachIndexed { index, item ->
            val isActive = activeFileName.isNotBlank() && item.name == activeFileName
            TransferFileRow(
                item = item,
                thumb = thumbnails[item.id],
                isActive = isActive
            )
            if (index < shown.lastIndex) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
            }
        }
        if (!scrollable && files.size > maxVisible) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.more_files_compact, files.size - maxVisible),
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun TransferFileRow(
    item: SharedFileItem,
    thumb: ImageBitmap?,
    isActive: Boolean
) {
    val dark = isSystemInDarkTheme()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(9.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (thumb != null) {
                Image(
                    bitmap = thumb,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.InsertDriveFile,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(17.dp)
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (isActive) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(AirBridgeEmerald)
                    )
                    Spacer(Modifier.width(6.dp))
                }
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (item.isMotionPhoto) {
                    Spacer(Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(AirBridgeEmerald.copy(alpha = if (dark) 0.16f else 0.12f))
                            .border(
                                1.dp,
                                AirBridgeEmerald.copy(alpha = 0.34f),
                                RoundedCornerShape(999.dp)
                            )
                            .padding(horizontal = 6.dp, vertical = 1.5.dp)
                    ) {
                        Text(
                            text = "LIVE",
                            color = successTextColor(),
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.5.sp,
                            lineHeight = 10.sp
                        )
                    }
                }
            }
        }
        Spacer(Modifier.width(10.dp))
        Text(
            text = formatFileSize(item.size),
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun TransportBadge(isUsingHotspot: Boolean, band: HotspotBandPreference) {
    val labelRes = when {
        !isUsingHotspot -> R.string.band_badge_wifi
        band == HotspotBandPreference.GHZ_5 -> R.string.band_badge_5ghz
        band == HotspotBandPreference.GHZ_2_4 -> R.string.band_badge_24ghz
        else -> R.string.band_badge_local
    }
    val highlight = isUsingHotspot && band == HotspotBandPreference.GHZ_5
    Row(
        modifier = Modifier
            .linearSubtlePill(
                tint = if (highlight) AirBridgeEmerald.copy(alpha = 0.12f) else Color.Unspecified
            )
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (highlight) {
            Box(
                modifier = Modifier
                    .size(5.dp)
                    .clip(CircleShape)
                    .background(AirBridgeEmerald)
            )
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = stringResource(labelRes),
            style = MaterialTheme.typography.labelSmall,
            color = if (highlight) successTextColor() else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun ConnectionTopStrip(
    connected: Boolean,
    isUsingHotspot: Boolean,
    band: HotspotBandPreference,
    nfcReady: Boolean,
    statusMessage: String
) {
    val pulse = rememberInfiniteTransition(label = "conn-dot")
    val alpha by pulse.animateFloat(
        initialValue = 0.55f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Reverse),
        label = "conn-dot-alpha"
    )
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier
                    .linearSubtlePill()
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .graphicsLayer { this.alpha = if (connected) 1f else alpha }
                        .clip(CircleShape)
                        .background(AirBridgeEmerald)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = stringResource(
                        when {
                            !isUsingHotspot -> R.string.band_badge_wifi
                            band == HotspotBandPreference.GHZ_5 -> R.string.band_badge_5ghz
                            band == HotspotBandPreference.GHZ_2_4 -> R.string.band_badge_24ghz
                            else -> R.string.band_badge_local
                        }
                    ),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    softWrap = false
                )
            }
            if (nfcReady) {
                Row(
                    modifier = Modifier
                        .linearSubtlePill(tint = AirBridgeEmerald.copy(alpha = 0.12f))
                        .padding(horizontal = 9.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WifiTethering,
                        contentDescription = null,
                        tint = successTextColor(),
                        modifier = Modifier.size(11.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = stringResource(R.string.nfc_ready_badge),
                        style = MaterialTheme.typography.labelSmall,
                        color = successTextColor(),
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = statusMessage,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
    }
}

/** Sharp Wallet-style QR container with 1.dp hairline border and zero dirty shadows. */
@Composable
private fun QrWithCopy(content: String, size: Dp) {
    val clipboard = LocalClipboardManager.current
    val haptic = LocalHapticFeedback.current
    val copiedText = stringResource(R.string.link_copied)
    var message by remember(content) { mutableStateOf<String?>(null) }
    LaunchedEffect(message) {
        if (message != null) {
            delay(2800)
            message = null
        }
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        RoundedQrCode(
            content = content,
            size = size,
            modifier = Modifier.pointerInput(content) {
                detectTapGestures(
                    onTap = { message = content },
                    onLongPress = {
                        clipboard.setText(AnnotatedString(content))
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        message = copiedText
                    }
                )
            }
        )
        message?.let {
            Spacer(Modifier.height(6.dp))
            Text(
                text = it,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                color = successTextColor(),
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun RoundedQrCode(
    content: String,
    size: Dp = 204.dp,
    modifier: Modifier = Modifier,
    square: Boolean = false,
    margin: Int = 1
) {
    val matrix = remember(content, margin) {
        val hints = mapOf(
            EncodeHintType.MARGIN to margin,
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M
        )
        QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, 0, 0, hints)
    }

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(Color.White)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
            .padding(14.dp)
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val cols = matrix.width
            val rows = matrix.height
            val cellW = this.size.width / cols
            val cellH = this.size.height / rows
            val radius = CornerRadius(cellW * 0.30f, cellH * 0.30f)
            val dotColor = Color(0xFF09090B)

            for (y in 0 until rows) {
                for (x in 0 until cols) {
                    if (matrix.get(x, y)) {
                        if (square) {
                            drawRect(
                                color = dotColor,
                                topLeft = Offset(x * cellW, y * cellH),
                                size = Size(cellW + 0.4f, cellH + 0.4f)
                            )
                        } else {
                            drawRoundRect(
                                color = dotColor,
                                topLeft = Offset(x * cellW, y * cellH),
                                size = Size(cellW * 0.90f, cellH * 0.90f),
                                cornerRadius = radius
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ActiveSessionPanel(
    state: TransferUiState,
    onStop: () -> Unit,
    onSwitchToHotspot: () -> Unit,
    onSwitchToWifi: () -> Unit,
    onUse24Ghz: () -> Unit,
    onRestartSession: () -> Unit,
    onGrantSenderApproval: () -> Unit,
    onDenySenderApproval: () -> Unit,
    onOpenAppSettings: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val stageMachine = remember(state.isUsingHotspot, state.serverUrl) {
        QrStageMachine().apply { start(state.isUsingHotspot) }
    }
    var stage by remember(stageMachine) { mutableStateOf(stageMachine.stage) }
    var showQr by remember(state.peerConnected, state.phase) {
        mutableStateOf(!state.peerConnected)
    }

    val shake = remember { Animatable(0f) }
    LaunchedEffect(state.phase) {
        if (state.phase == TransferPhase.ERROR || state.phase == TransferPhase.DECLINED) {
            shake.animateTo(
                0f,
                keyframes {
                    durationMillis = 320
                    0f at 0
                    (-8f) at 40
                    7f at 90
                    (-5f) at 140
                    4f at 190
                    (-2f) at 240
                    0f at 320
                }
            )
        }
    }

    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    LaunchedEffect(state.peerConnected) {
        if (state.peerConnected) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    }
    LaunchedEffect(state.pendingApproval) {
        if (state.pendingApproval != null) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    }
    LaunchedEffect(state.phase) {
        if (state.phase == TransferPhase.COMPLETED) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    val context = LocalContext.current
    LaunchedEffect(state.phase, state.isUsingHotspot, stage, state.serverUrl) {
        val url = state.serverUrl
        if (state.phase == TransferPhase.WAITING_CONNECTION &&
            state.isUsingHotspot && stage == QrStage.WIFI && url != null
        ) {
            TransferController.awaitHotspotPeer(context, url) {
                scope.launch {
                    delay(450)
                    if (stageMachine.peerSeen()) {
                        stage = stageMachine.stage
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    }
                }
            }
        }
    }

    LaunchedEffect(state.peerConnected, state.isUsingHotspot, stage) {
        if (state.peerConnected && state.isUsingHotspot && stage == QrStage.WIFI) {
            InMemoryNfcDiagnostics.record("Hotspot", "HTTP dari peer (halaman dibuka)")
            delay(450)
            if (stageMachine.peerSeen()) {
                stage = stageMachine.stage
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            }
        }
    }

    LaunchedEffect(stage) { TransferController.onQrStepChanged() }

    val nfcAdapter = remember(context) { NfcSupport.adapter(context) }
    val nfcReady = nfcAdapter?.isEnabled == true
    val view = LocalView.current
    var tapTrigger by remember { mutableLongStateOf(0L) }
    var nfcMessage by remember { mutableStateOf<String?>(null) }
    var nfcLinkSent by remember { mutableStateOf(false) }
    val nfcSentText = stringResource(R.string.nfc_link_sent)
    val nfcNotOpenedText = stringResource(R.string.nfc_link_not_opened)
    val bumpScale = remember { Animatable(1f) }
    val bumpLift = remember { Animatable(0f) }

    LaunchedEffect(nfcReady, state.phase, state.peerConnected) {
        if (!nfcReady || state.phase != TransferPhase.WAITING_CONNECTION || state.peerConnected) {
            return@LaunchedEffect
        }
        ActiveNfcSession.tapEvents.collect {
            tapTrigger = SystemClock.elapsedRealtime()
            nfcMessage = nfcSentText
            nfcLinkSent = true
            tapHaptics(view)
            scope.launch {
                bumpScale.snapTo(1f)
                bumpLift.snapTo(0f)
                bumpScale.animateTo(0.985f, tween(120))
                bumpLift.animateTo(4f, tween(120))
                bumpScale.animateTo(1f, AirBridgeMotion.bouncy())
                bumpLift.animateTo(0f, AirBridgeMotion.bouncy())
            }
            scope.launch {
                delay(8000)
                if (nfcLinkSent) {
                    nfcMessage = nfcNotOpenedText
                }
            }
        }
    }

    Box(modifier = modifier.fillMaxWidth()) {
        NfcTapGlowOverlay(
            tapTrigger = tapTrigger,
            nfcReady = nfcReady &&
                state.phase == TransferPhase.WAITING_CONNECTION &&
                !state.peerConnected,
            modifier = Modifier.matchParentSize()
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .offset(x = shake.value.dp)
                .graphicsLayer {
                    scaleX = bumpScale.value
                    scaleY = bumpScale.value
                    translationY = bumpLift.value * density
                }
                .animateContentSize(AirBridgeMotion.snappy()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val pageUrl = state.serverUrl
            val isQrScreen = state.phase == TransferPhase.WAITING_CONNECTION && pageUrl != null && showQr

            when {
                // --- 1. Apple Boarding-Pass / Wallet QR Card ---
                isQrScreen -> {
                    ConnectionTopStrip(
                        connected = state.peerConnected,
                        isUsingHotspot = state.isUsingHotspot,
                        band = state.activeHotspotBand,
                        nfcReady = nfcReady,
                        statusMessage = state.statusMessage.ifBlank { stringResource(R.string.waiting_device) }
                    )
                }

                // --- 2. Linear Active Transfer Screen (Large Tabular Telemetry) ---
                state.phase == TransferPhase.TRANSFERRING -> {
                    LinearTransferView(state = state)
                }

                // --- 3. Waiting / Approval / Completed / Error ---
                else -> {
                    CompactPhaseIcon(phase = state.phase, connected = state.peerConnected)
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = state.statusMessage.ifBlank { stringResource(R.string.waiting_device) },
                        style = MaterialTheme.typography.titleMedium,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            if (state.isSharedWifiNetwork && state.phase == TransferPhase.WAITING_CONNECTION) {
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(AppleAmber.copy(alpha = 0.10f))
                        .border(1.dp, AppleAmber.copy(alpha = 0.28f), RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.WarningAmber,
                        contentDescription = null,
                        tint = AppleAmber,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.shared_wifi_warning),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            if (state.mode == TransferMode.SEND && state.phase == TransferPhase.WAITING_APPROVAL) {
                Spacer(Modifier.height(14.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(16.dp))
                        .padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = stringResource(R.string.sender_approval_title, state.peerDeviceName),
                        style = MaterialTheme.typography.titleSmall,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.sender_approval_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = onDenySenderApproval,
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) { Text(stringResource(R.string.decline)) }
                        Button(
                            onClick = onGrantSenderApproval,
                            modifier = Modifier
                                .weight(1f)
                                .height(46.dp),
                            shape = RoundedCornerShape(12.dp),
                            elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp)
                        ) { Text(stringResource(R.string.allow)) }
                    }
                }
            }

            if (state.peerConnected && state.phase == TransferPhase.WAITING_CONNECTION) {
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .linearSubtlePill(tint = AirBridgeEmerald.copy(alpha = 0.12f))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(AirBridgeEmerald)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.peer_connected, state.peerDeviceName),
                        style = MaterialTheme.typography.labelMedium,
                        color = successTextColor()
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (state.mode == TransferMode.RECEIVE) {
                        stringResource(R.string.peer_receive_hint)
                    } else {
                        stringResource(R.string.peer_send_hint)
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }

            if (state.phase == TransferPhase.WAITING_CONNECTION && pageUrl != null) {
                Spacer(Modifier.height(14.dp))

                if (state.pinRequired && state.sessionPin.isNotBlank()) {
                    Row(
                        modifier = Modifier
                            .linearSubtlePill(tint = AirBridgeEmerald.copy(alpha = 0.10f))
                            .padding(horizontal = 14.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.pin_label, state.sessionPin),
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFeatureSettings = "tnum",
                                letterSpacing = 1.6.sp
                            ),
                            color = successTextColor()
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                }

                AnimatedContent(
                    targetState = showQr,
                    transitionSpec = {
                        (fadeIn(AirBridgeMotion.gentle()) + scaleIn(initialScale = 0.97f)) togetherWith
                            fadeOut(tween(130))
                    },
                    label = "qr-reveal"
                ) { shown ->
                    if (shown) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            if (state.isUsingHotspot && state.hotspotInfo != null) {
                                HotspotStepSwitcher(
                                    stage = stage,
                                    hotspotInfo = state.hotspotInfo,
                                    serverUrl = pageUrl,
                                    canReturnToWifi = state.canReturnToWifi,
                                    onShowWifi = {
                                        stageMachine.showWifi()
                                        stage = stageMachine.stage
                                    },
                                    onShowLink = {
                                        stageMachine.showLink()
                                        stage = stageMachine.stage
                                    },
                                    onSwitchToWifi = onSwitchToWifi,
                                    onUse24Ghz = onUse24Ghz,
                                    peerConnected = state.peerConnected
                                )
                            } else {
                                QrWithCopy(content = pageUrl, size = 200.dp)
                                Spacer(Modifier.height(12.dp))
                                Text(
                                    text = stringResource(R.string.scan_qr_hint),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(Modifier.height(8.dp))
                                UrlPill(pageUrl)
                                NfcHint()
                                Spacer(Modifier.height(6.dp))
                                SwitchPill(stringResource(R.string.switch_hotspot), onSwitchToHotspot)
                            }
                            if (state.peerConnected) {
                                TextButton(
                                    onClick = { showQr = false },
                                    modifier = Modifier.heightIn(min = 44.dp)
                                ) {
                                    Text(stringResource(R.string.hide_qr), style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    } else {
                        TextButton(
                            onClick = { showQr = true },
                            modifier = Modifier.heightIn(min = 44.dp)
                        ) {
                            Text(stringResource(R.string.show_qr), style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                nfcMessage?.let { message ->
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = message,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (state.peerConnected) successTextColor() else MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }

            // Compact file preview list on Waiting/Approval screens
            if ((state.phase == TransferPhase.WAITING_CONNECTION || state.phase == TransferPhase.WAITING_APPROVAL) &&
                state.filesToSend.isNotEmpty()
            ) {
                Spacer(Modifier.height(14.dp))
                TransferFileList(
                    files = state.filesToSend,
                    maxVisible = 3,
                    scrollable = false
                )
            }

            if (state.errorMessage != null) {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = state.errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = AppleRed,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(4.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (onOpenAppSettings != null) {
                        OutlinedButton(
                            onClick = onOpenAppSettings,
                            modifier = Modifier.heightIn(min = 44.dp),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Text(stringResource(R.string.open_permissions), style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    TextButton(
                        onClick = onRestartSession,
                        modifier = Modifier.heightIn(min = 44.dp)
                    ) {
                        Text(stringResource(R.string.restart_session), style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            if (state.idleTimeoutAtElapsedMs != null &&
                (state.phase == TransferPhase.WAITING_CONNECTION ||
                    state.phase == TransferPhase.TRANSFERRING)
            ) {
                var now by remember(state.idleTimeoutAtElapsedMs) {
                    mutableLongStateOf(SystemClock.elapsedRealtime())
                }
                LaunchedEffect(state.idleTimeoutAtElapsedMs) {
                    while (true) {
                        now = SystemClock.elapsedRealtime()
                        delay(1000)
                    }
                }
                val countdown = SessionLifecycle.countdownText(
                    SessionLifecycle.remainingMs(state.idleTimeoutAtElapsedMs, now)
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = countdown?.let { stringResource(R.string.auto_close_in, it) }
                        ?: stringResource(R.string.auto_close_idle),
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(Modifier.height(18.dp))

            val finished = state.phase == TransferPhase.COMPLETED ||
                state.phase == TransferPhase.DECLINED ||
                state.phase == TransferPhase.CANCELLED ||
                state.phase == TransferPhase.TIMEOUT
            if (finished) {
                Button(
                    onClick = onStop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(14.dp),
                    elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    )
                ) {
                    Text(stringResource(R.string.done), style = MaterialTheme.typography.labelLarge)
                }
            } else {
                OutlinedButton(
                    onClick = onStop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.onSurface
                    )
                ) {
                    Text(stringResource(R.string.cancel_session), style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

/** Linear precision active transfer layout: giant tabular %, Emerald MB/s, 5.dp bar, file list. */
@Composable
private fun LinearTransferView(state: TransferUiState) {
    val animatedProgress by animateFloatAsState(
        targetValue = state.progressFraction.coerceIn(0f, 1f),
        animationSpec = tween(180),
        label = "linear-progress"
    )
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "${(animatedProgress * 100).toInt()}%",
                style = MaterialTheme.typography.displayMedium.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurface
            )
            Column(horizontalAlignment = Alignment.End) {
                if (state.speedBytesPerSec > 0L) {
                    Text(
                        text = "${formatFileSize(state.speedBytesPerSec)}/s",
                        style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                        color = successTextColor()
                    )
                }
                state.etaText?.let { eta ->
                    Text(
                        text = eta,
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        // Razor-thin precision progress bar (Linear style).
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(animatedProgress.coerceAtLeast(0.02f))
                    .clip(RoundedCornerShape(999.dp))
                    .background(AirBridgeEmerald)
            )
        }

        Spacer(Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = if (state.totalBytes > 0L) {
                    "${formatFileSize(state.bytesTransferred)} / ${formatFileSize(state.totalBytes)}"
                } else {
                    state.statusMessage
                },
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(8.dp))
            TransportBadge(
                isUsingHotspot = state.isUsingHotspot,
                band = state.activeHotspotBand
            )
        }

        if (state.currentFileName.isNotBlank() && state.filesToSend.isEmpty()) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = state.currentFileName,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (state.filesToSend.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            TransferFileList(
                files = state.filesToSend,
                maxVisible = 4,
                activeFileName = state.currentFileName,
                scrollable = true
            )
        }
    }
}

@Composable
private fun HotspotStepSwitcher(
    stage: QrStage,
    hotspotInfo: HotspotInfo,
    serverUrl: String,
    canReturnToWifi: Boolean,
    onShowWifi: () -> Unit,
    onShowLink: () -> Unit,
    onSwitchToWifi: () -> Unit,
    onUse24Ghz: () -> Unit,
    peerConnected: Boolean
) {
    var wifiDetailsOpen by remember { mutableStateOf(false) }
    var wifiShownAt by remember { mutableLongStateOf(0L) }
    var nowMs by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(stage) {
        if (stage == QrStage.WIFI) {
            wifiShownAt = SystemClock.elapsedRealtime()
            while (true) {
                nowMs = SystemClock.elapsedRealtime()
                delay(1000)
            }
        }
    }
    val nudge24 = HotspotNudge.shouldHighlight(
        elapsedMs = if (wifiShownAt == 0L) 0L else nowMs - wifiShownAt,
        peerConnected = peerConnected,
        band = hotspotInfo.band
    )

    // Smooth 2-step segmented tab switcher (Step 1: Wi-Fi -> Step 2: Browser).
    StepSegmentedTab(
        stage = stage,
        onSelectWifi = onShowWifi,
        onSelectLink = onShowLink
    )
    Spacer(Modifier.height(14.dp))

    AnimatedContent(
        targetState = stage,
        transitionSpec = {
            val forward = targetState == QrStage.LINK
            val direction = if (forward) 1 else -1
            (fadeIn(tween(200)) + slideInHorizontally(AirBridgeMotion.snappy()) { direction * (it / 5) })
                .togetherWith(fadeOut(tween(140)) + slideOutHorizontally(AirBridgeMotion.snappy()) { -direction * (it / 5) })
        },
        label = "qr-stage"
    ) { current ->
        if (current == QrStage.WIFI) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                RoundedQrCode(
                    content = hotspotInfo.wifiQrPayload,
                    size = 196.dp,
                    modifier = Modifier.clickable { wifiDetailsOpen = true },
                    square = true,
                    margin = 4
                )
                Spacer(Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.scan_wifi_qr),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .linearSubtlePill()
                        .clickable { wifiDetailsOpen = true }
                        .heightIn(min = 44.dp)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.hotspot_credentials, hotspotInfo.ssid, hotspotInfo.password),
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.Outlined.ContentCopy,
                        contentDescription = null,
                        tint = successTextColor(),
                        modifier = Modifier.size(13.dp)
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.after_connect_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                if (BandStrategy.shows24GhzLink(hotspotInfo.band)) {
                    TextButton(
                        onClick = onUse24Ghz,
                        modifier = Modifier.heightIn(min = 44.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.use_24ghz),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (nudge24) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (nudge24) successTextColor() else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            if (wifiDetailsOpen) {
                WifiDetailsDialog(
                    ssid = hotspotInfo.ssid,
                    password = hotspotInfo.password,
                    onContinue = {
                        wifiDetailsOpen = false
                        onShowLink()
                    },
                    onDismiss = { wifiDetailsOpen = false }
                )
            }
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                QrWithCopy(content = serverUrl, size = 196.dp)
                Spacer(Modifier.height(12.dp))
                UrlPill(serverUrl)
                NfcHint()
                if (canReturnToWifi) {
                    TextButton(
                        onClick = onSwitchToWifi,
                        modifier = Modifier.heightIn(min = 44.dp)
                    ) {
                        Text(stringResource(R.string.back_to_wifi_qr), style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun StepSegmentedTab(
    stage: QrStage,
    onSelectWifi: () -> Unit,
    onSelectLink: () -> Unit
) {
    val dark = isSystemInDarkTheme()
    val thumbColor = if (dark) Color(0xFF27272A) else Color.White
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
    ) {
        val thumbWidth = (maxWidth - 6.dp) / 2
        val offset by animateDpAsState(
            targetValue = if (stage == QrStage.WIFI) 3.dp else 3.dp + thumbWidth,
            animationSpec = AirBridgeMotion.snappy(),
            label = "qr-step-thumb"
        )
        Box(
            modifier = Modifier
                .offset(x = offset, y = 3.dp)
                .width(thumbWidth)
                .height(maxHeight - 6.dp)
                .clip(RoundedCornerShape(9.dp))
                .background(thumbColor)
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(9.dp))
        )
        Row(modifier = Modifier.fillMaxSize()) {
            StepTabItem(
                label = stringResource(R.string.step_tab_wifi),
                selected = stage == QrStage.WIFI,
                onClick = onSelectWifi,
                modifier = Modifier.weight(1f)
            )
            StepTabItem(
                label = stringResource(R.string.step_tab_browser),
                selected = stage == QrStage.LINK,
                onClick = onSelectLink,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun StepTabItem(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .fillMaxHeight()
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun WifiDetailsDialog(
    ssid: String,
    password: String,
    onContinue: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(stringResource(R.string.hotspot_dialog_title), fontWeight = FontWeight.SemiBold)
        },
        text = {
            Column {
                CopyDetailRow(label = stringResource(R.string.wifi_ssid_label), value = ssid)
                Spacer(Modifier.height(10.dp))
                CopyDetailRow(label = stringResource(R.string.wifi_password_label), value = password)
                Spacer(Modifier.height(14.dp))
                Text(
                    text = stringResource(R.string.wifi_manual_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onContinue,
                shape = RoundedCornerShape(12.dp),
                elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp)
            ) { Text(stringResource(R.string.continue_to_link_qr)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) }
        },
        shape = RoundedCornerShape(22.dp)
    )
}

@Composable
private fun CopyDetailRow(label: String, value: String) {
    val clipboard = LocalClipboardManager.current
    val haptic = LocalHapticFeedback.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))
            .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                fontWeight = FontWeight.Medium
            )
        }
        IconButton(
            onClick = {
                clipboard.setText(AnnotatedString(value))
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            },
            modifier = Modifier.size(44.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.ContentCopy,
                contentDescription = stringResource(R.string.copy_label, label),
                tint = successTextColor(),
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

private fun tapHaptics(view: View) {
    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
    } else {
        view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
    }
}

@Composable
private fun NfcHint() {
    val context = LocalContext.current
    val adapter = remember(context) { NfcSupport.adapter(context) } ?: return
    Spacer(Modifier.height(6.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(
            imageVector = Icons.Rounded.WifiTethering,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(13.dp)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = if (adapter.isEnabled) {
                stringResource(R.string.nfc_tap_hint)
            } else {
                stringResource(R.string.nfc_off_hint)
            },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun UrlPill(url: String) {
    val clipboard = LocalClipboardManager.current
    val haptic = LocalHapticFeedback.current
    var copied by remember(url) { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(2000)
            copied = false
        }
    }
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Row(
            modifier = Modifier
                .linearSubtlePill()
                .clickable {
                    clipboard.setText(AnnotatedString(url))
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    copied = true
                }
                .heightIn(min = 44.dp)
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(AirBridgeEmerald)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = url,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            Spacer(Modifier.width(8.dp))
            AnimatedContent(
                targetState = copied,
                transitionSpec = {
                    (fadeIn(tween(150)) + scaleIn(initialScale = 0.7f)) togetherWith fadeOut(tween(100))
                },
                label = "copy-morph"
            ) { done ->
                Icon(
                    imageVector = if (done) Icons.Rounded.Check else Icons.Outlined.ContentCopy,
                    contentDescription = if (done) stringResource(R.string.copied) else stringResource(R.string.copy_link),
                    tint = if (done) AirBridgeEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
        if (copied) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.link_copied),
                style = MaterialTheme.typography.labelSmall,
                color = successTextColor()
            )
        }
    }
}

@Composable
private fun SwitchPill(text: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier.heightIn(min = 44.dp),
        shape = RoundedCornerShape(999.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = "$text ›",
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
fun IncomingApprovalDialog(
    request: IncomingTransferRequest,
    onDecline: () -> Unit,
    onAccept: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDecline,
        containerColor = MaterialTheme.colorScheme.surface,
        icon = {
            Icon(
                imageVector = Icons.Outlined.Smartphone,
                contentDescription = null,
                tint = successTextColor(),
                modifier = Modifier.size(30.dp)
            )
        },
        title = {
            Text(
                text = stringResource(R.string.incoming_share_title, request.senderName),
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
        },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(R.string.incoming_share_summary, request.files.size, formatFileSize(request.totalSize)),
                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.SemiBold,
                    color = successTextColor()
                )
                Spacer(Modifier.height(8.dp))
                request.files.take(4).forEach { f ->
                    Text(
                        text = stringResource(R.string.file_line, f.name, formatFileSize(f.size)),
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (request.files.size > 4) {
                    Text(
                        text = stringResource(R.string.more_files, request.files.size - 4),
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDecline,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, AppleRed.copy(alpha = 0.4f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = AppleRed)
            ) {
                Text(stringResource(R.string.decline))
            }
        },
        confirmButton = {
            Button(
                onClick = onAccept,
                shape = RoundedCornerShape(12.dp),
                elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = if (isSystemInDarkTheme()) AirBridgeEmeraldOnFill else Color.White
                )
            ) {
                Text(stringResource(R.string.accept))
            }
        },
        shape = RoundedCornerShape(24.dp)
    )
}
