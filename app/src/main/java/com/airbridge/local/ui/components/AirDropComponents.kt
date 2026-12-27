package com.airbridge.local.ui.components

import android.graphics.BitmapFactory
import android.os.SystemClock
import android.view.View
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
import com.airbridge.local.model.FileNameFormat
import com.airbridge.local.model.HotspotBandPreference
import com.airbridge.local.model.HotspotInfo
import com.airbridge.local.model.HotspotNudge
import com.airbridge.local.model.IncomingTransferRequest
import com.airbridge.local.model.PairingSheetGeometry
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
import com.airbridge.local.ui.theme.AbTheme
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

enum class PairingDetent { HALF, FULL }

/** Splits decimal transfer speed (1 MB = 1,000,000 B) into hero number + unit label. */
internal fun speedParts(bytesPerSec: Long, locale: Locale = Locale.getDefault()): Pair<String, String> {
    if (bytesPerSec <= 0L) {
        val zero = if (locale.language == "in" || locale.language == "id") "0,0" else "0.0"
        return zero to "MB/s"
    }
    val useMb = bytesPerSec >= 1_000_000L
    val value = if (useMb) bytesPerSec / 1_000_000.0 else bytesPerSec / 1_000.0
    val raw = String.format(Locale.US, if (value >= 100.0) "%.0f" else "%.1f", value)
    val localized = if (locale.language == "in" || locale.language == "id") raw.replace('.', ',') else raw
    return localized to if (useMb) "MB/s" else "KB/s"
}

/**
 * 3-detent Inset Floating Half-Sheet (Closed -> Half -> Full) matching
 * AirBridge-DESIGN.md v1.3 Section 6.2.
 * At Half detent: 10dp horizontal & bottom inset with concentric 38dp squircle corners.
 * At Full detent: expands edge-to-edge revealing manual SSID, Password, and IP details.
 */
@Composable
fun PairingInsetSheet(
    state: TransferUiState,
    detent: PairingDetent,
    onDetentChange: (PairingDetent) -> Unit,
    onRequestClose: () -> Unit,
    onSwitchToHotspot: () -> Unit,
    onSwitchToWifi: () -> Unit,
    onUse24Ghz: () -> Unit,
    onRestartSession: () -> Unit,
    onGrantSenderApproval: () -> Unit,
    onDenySenderApproval: () -> Unit,
    onOpenAppSettings: (() -> Unit)? = null,
    nfcConfirmed: Boolean = false,
    modifier: Modifier = Modifier
) {
    val colors = AbTheme.colors
    val reduceMotion = AbTheme.accessibility.reduceMotion
    val view = LocalView.current
    val density = LocalDensity.current
    var dragAccumPx by remember { mutableFloatStateOf(0f) }

    // 0f = Half, 1f = Full (critically damped so inset/radius never overshoot negative)
    val expandProgress by animateFloatAsState(
        targetValue = if (detent == PairingDetent.FULL) 1f else 0f,
        animationSpec = if (reduceMotion) {
            androidx.compose.animation.core.snap()
        } else {
            androidx.compose.animation.core.spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = 380f
            )
        },
        label = "sheet-expand"
    )
    val dragOffsetDp by animateDpAsState(
        targetValue = if (dragAccumPx > 0f) with(density) { dragAccumPx.toDp() }.coerceAtMost(140.dp) else 0.dp,
        animationSpec = AirBridgeMotion.press(reduceMotion),
        label = "sheet-drag"
    )

    val metrics = PairingSheetGeometry.compute(expandProgress)
    val outerInset = metrics.outerInsetDp.dp
    val topRadius = metrics.topRadiusDp.dp
    val bottomRadius = metrics.bottomRadiusDp.dp
    val sheetShape = remember(topRadius, bottomRadius) {
        SquircleShape(
            topStart = topRadius,
            topEnd = topRadius,
            bottomEnd = bottomRadius,
            bottomStart = bottomRadius
        )
    }

    val dragState = rememberDraggableState { delta ->
        dragAccumPx = (dragAccumPx + delta).coerceIn(-180f, 360f)
    }

    val dragModifier = Modifier.draggable(
        orientation = Orientation.Vertical,
        state = dragState,
        onDragStopped = { velocity ->
            val offset = dragAccumPx
            dragAccumPx = 0f
            when (detent) {
                PairingDetent.HALF -> when {
                    velocity < -550f || offset < -85f -> {
                        AbHaptics.tick(view)
                        onDetentChange(PairingDetent.FULL)
                    }
                    velocity > 750f || offset > 140f -> {
                        AbHaptics.tick(view)
                        onRequestClose()
                    }
                }
                PairingDetent.FULL -> when {
                    velocity > 600f || offset > 110f -> {
                        AbHaptics.tick(view)
                        onDetentChange(PairingDetent.HALF)
                    }
                }
            }
        }
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .then(if (detent == PairingDetent.FULL) Modifier.statusBarsPadding() else Modifier),
        contentAlignment = Alignment.BottomCenter
    ) {
        val shadowMod = if (!AbTheme.isDark) {
            Modifier.shadow(
                elevation = 20.dp,
                shape = sheetShape,
                ambientColor = Color.Black.copy(alpha = 0.14f),
                spotColor = Color.Black.copy(alpha = 0.18f)
            )
        } else {
            Modifier
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .then(
                    if (detent == PairingDetent.FULL) Modifier.fillMaxHeight()
                    else Modifier
                )
                .padding(horizontal = outerInset)
                .padding(bottom = outerInset)
                .then(if (detent == PairingDetent.HALF) Modifier.navigationBarsPadding() else Modifier)
                .offset(y = dragOffsetDp.coerceAtLeast(0.dp))
                .then(shadowMod)
                .abTonalSurface(shape = sheetShape, fill = colors.surface)
        ) {
            // Drag grabber zone
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(dragModifier)
                    .padding(top = 10.dp, bottom = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 36.dp, height = 5.dp)
                        .clip(CircleShape)
                        .background(colors.fill)
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (detent == PairingDetent.FULL) Modifier.weight(1f) else Modifier)
                    .verticalScroll(rememberScrollState())
                    .then(if (detent == PairingDetent.FULL) Modifier.navigationBarsPadding() else Modifier)
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 20.dp)
            ) {
                // Header: Connect + [Session MM:SS] + (x)
                PairingSheetHeader(
                    idleTimeoutAtElapsedMs = state.idleTimeoutAtElapsedMs,
                    onClose = onRequestClose
                )

                Spacer(Modifier.height(10.dp))

                ActiveSessionPanel(
                    state = state,
                    onStop = onRequestClose,
                    onSwitchToHotspot = onSwitchToHotspot,
                    onSwitchToWifi = onSwitchToWifi,
                    onUse24Ghz = onUse24Ghz,
                    onRestartSession = onRestartSession,
                    onGrantSenderApproval = onGrantSenderApproval,
                    onDenySenderApproval = onDenySenderApproval,
                    onOpenAppSettings = onOpenAppSettings,
                    expandedDetails = detent == PairingDetent.FULL,
                    onToggleExpandedDetails = {
                        AbHaptics.tick(view)
                        onDetentChange(
                            if (detent == PairingDetent.FULL) PairingDetent.HALF else PairingDetent.FULL
                        )
                    },
                    embedInPairingSheet = true,
                    nfcConfirmed = nfcConfirmed
                )
            }
        }
    }
}

@Composable
private fun PairingSheetHeader(
    idleTimeoutAtElapsedMs: Long?,
    onClose: () -> Unit
) {
    val colors = AbTheme.colors
    var now by remember(idleTimeoutAtElapsedMs) { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(idleTimeoutAtElapsedMs) {
        if (idleTimeoutAtElapsedMs == null) return@LaunchedEffect
        while (true) {
            now = SystemClock.elapsedRealtime()
            delay(1000)
        }
    }
    val countdown = idleTimeoutAtElapsedMs?.let {
        SessionLifecycle.countdownText(SessionLifecycle.remainingMs(it, now))
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(R.string.pairing_title),
            style = AbTheme.type.title2,
            color = colors.label,
            maxLines = 1
        )
        if (countdown != null) {
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(colors.fill)
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Text(
                    text = stringResource(R.string.pairing_session_timer, countdown),
                    style = AbTheme.type.footnote.copy(
                        fontWeight = FontWeight.Medium,
                        fontFeatureSettings = "tnum"
                    ),
                    color = colors.label2,
                    maxLines = 1
                )
            }
        }
        Spacer(Modifier.weight(1f))
        AbCloseButton(
            contentDescription = stringResource(R.string.close),
            onClick = onClose
        )
    }
}

/**
 * Full-screen Active Transfer, Completed, and Error view matching
 * AirBridge-DESIGN.md v1.3 Section 6.3.
 * Zero blur is active here to keep active transfer performance clean.
 */
@Composable
fun TransferFullView(
    state: TransferUiState,
    onRequestCancel: () -> Unit,
    onStop: () -> Unit,
    onRestartSession: () -> Unit,
    onOpenAppSettings: (() -> Unit)? = null,
    onMinimize: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val colors = AbTheme.colors
    val view = LocalView.current
    val context = LocalContext.current
    val reduceMotion = AbTheme.accessibility.reduceMotion

    val isSending = state.mode == TransferMode.SEND
    val headerTitle = when (state.phase) {
        TransferPhase.COMPLETED -> stringResource(R.string.transfer_complete_title)
        TransferPhase.CANCELLED -> ""
        TransferPhase.TIMEOUT -> stringResource(R.string.radar_timeout)
        TransferPhase.ERROR, TransferPhase.DECLINED -> stringResource(R.string.radar_failed)
        else -> if (isSending) {
            stringResource(R.string.transfer_sending_to, state.peerDeviceName)
        } else {
            stringResource(R.string.transfer_receiving_from, state.peerDeviceName)
        }
    }

    // TalkBack milestone announcements every 25%
    var lastAnnouncedMilestone by remember(state.sessionToken) { mutableIntStateOf(0) }
    val pct = (state.progressFraction * 100f).toInt().coerceIn(0, 100)
    LaunchedEffect(pct, state.phase) {
        if (state.phase == TransferPhase.TRANSFERRING || state.phase == TransferPhase.COMPLETED) {
            val milestone = (pct / 25) * 25
            if (milestone >= 25 && milestone > lastAnnouncedMilestone) {
                lastAnnouncedMilestone = milestone
                view.announceForAccessibility(
                    context.getString(R.string.a11y_progress_announce, milestone)
                )
            }
        }
    }

    LaunchedEffect(state.phase) {
        when (state.phase) {
            TransferPhase.COMPLETED -> AbHaptics.confirm(view)
            TransferPhase.ERROR, TransferPhase.DECLINED -> AbHaptics.reject(view)
            else -> Unit
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.bg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp)
            .padding(top = 8.dp, bottom = 20.dp)
    ) {
        // Top bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (state.phase == TransferPhase.TRANSFERRING && onMinimize != null) {
                val minimizeDesc = stringResource(R.string.transfer_minimize_desc)
                val minimizeInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .semantics { contentDescription = minimizeDesc }
                        .pressScale(minimizeInteraction, pressedScale = 0.90f)
                        .clickable(
                            interactionSource = minimizeInteraction,
                            indication = null,
                            role = Role.Button,
                            onClick = {
                                AbHaptics.press(view)
                                onMinimize()
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(colors.fill),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = null,
                            tint = colors.label,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            } else {
                Spacer(Modifier.size(48.dp))
            }
            if (headerTitle.isNotEmpty()) {
                Text(
                    text = headerTitle,
                    style = AbTheme.type.headline,
                    color = colors.label,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
            } else {
                Spacer(Modifier.weight(1f))
            }
            AbCloseButton(
                contentDescription = stringResource(R.string.close),
                onClick = {
                    if (state.phase == TransferPhase.TRANSFERRING) onRequestCancel()
                    else onStop()
                }
            )
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(20.dp))

            when (state.phase) {
                TransferPhase.TRANSFERRING -> {
                    val (speedNum, speedUnit) = speedParts(state.speedBytesPerSec)
                    val animatedProgress by animateFloatAsState(
                        targetValue = state.progressFraction.coerceIn(0f, 1f),
                        animationSpec = AirBridgeMotion.smooth(reduceMotion),
                        label = "hero-progress"
                    )
                    val statusLabel = when {
                        state.progressFraction <= 0f && state.bytesTransferred == 0L ->
                            stringResource(R.string.transfer_status_waiting)
                        isSending -> stringResource(R.string.transfer_status_sending)
                        else -> stringResource(R.string.transfer_status_receiving)
                    }

                    AirDropTransferAvatarRing(
                        progress = animatedProgress,
                        completed = false,
                        reduceMotion = reduceMotion
                    )
                    Spacer(Modifier.height(10.dp))
                    AnimatedContent(
                        targetState = statusLabel,
                        transitionSpec = {
                            fadeIn(tween(if (reduceMotion) 0 else 180)) togetherWith
                                fadeOut(tween(if (reduceMotion) 0 else 120))
                        },
                        label = "transfer-status-fade"
                    ) { label ->
                        Text(
                            text = label,
                            style = AbTheme.type.subhead.copy(fontWeight = FontWeight.Medium),
                            color = colors.accent,
                            maxLines = 1
                        )
                    }
                    Spacer(Modifier.height(12.dp))

                    Text(
                        text = speedNum,
                        style = AbTheme.type.speed,
                        color = colors.label,
                        maxLines = 1
                    )
                    Text(
                        text = speedUnit,
                        style = AbTheme.type.subhead,
                        color = colors.label2,
                        maxLines = 1
                    )

                    Spacer(Modifier.height(18.dp))

                    // 6dp progress capsule
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(colors.fill)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(animatedProgress.coerceAtLeast(0.015f))
                                .clip(CircleShape)
                                .background(colors.accent)
                        )
                    }

                    Spacer(Modifier.height(10.dp))

                    val metaLine = when {
                        state.totalBytes > 0L && state.etaText != null -> stringResource(
                            R.string.transfer_meta_eta_fmt,
                            pct,
                            formatFileSize(state.bytesTransferred),
                            formatFileSize(state.totalBytes),
                            state.etaText
                        )
                        state.totalBytes > 0L -> stringResource(
                            R.string.transfer_meta_fmt,
                            pct,
                            formatFileSize(state.bytesTransferred),
                            formatFileSize(state.totalBytes)
                        )
                        else -> state.statusMessage
                    }
                    Text(
                        text = metaLine,
                        style = AbTheme.type.footnote.copy(fontFeatureSettings = "tnum"),
                        color = colors.label2,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    if (state.filesToSend.isEmpty() && state.currentFileName.isNotBlank()) {
                        Spacer(Modifier.height(16.dp))
                        AbInsetGroupedCard {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(SquircleShape(AbRadius.xs))
                                        .background(colors.surface2),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.InsertDriveFile,
                                        contentDescription = null,
                                        tint = colors.label2,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = FileNameFormat.abbreviateMiddle(state.currentFileName, 26),
                                        style = AbTheme.type.body.copy(fontWeight = FontWeight.Medium),
                                        color = colors.label,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = stringResource(R.string.transfer_row_sending_pct, pct),
                                        style = AbTheme.type.footnote.copy(fontFeatureSettings = "tnum"),
                                        color = colors.label2,
                                        maxLines = 1
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                                AppStoreProgressRing(
                                    progress = animatedProgress,
                                    onClickStop = onRequestCancel
                                )
                            }
                        }
                    }
                }

                TransferPhase.COMPLETED -> {
                    val doneLabel = if (isSending) {
                        stringResource(R.string.transfer_status_sent)
                    } else {
                        stringResource(R.string.transfer_status_received)
                    }
                    AirDropTransferAvatarRing(
                        progress = 1f,
                        completed = true,
                        reduceMotion = reduceMotion
                    )
                    Spacer(Modifier.height(10.dp))
                    AnimatedContent(
                        targetState = doneLabel,
                        transitionSpec = {
                            fadeIn(tween(if (reduceMotion) 0 else 180)) togetherWith
                                fadeOut(tween(if (reduceMotion) 0 else 120))
                        },
                        label = "transfer-status-done"
                    ) { label ->
                        Text(
                            text = label,
                            style = AbTheme.type.subhead.copy(fontWeight = FontWeight.SemiBold),
                            color = colors.accent,
                            maxLines = 1
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = state.statusMessage.ifBlank { stringResource(R.string.done) },
                        style = AbTheme.type.title2,
                        color = colors.label,
                        textAlign = TextAlign.Center
                    )
                    if (state.totalBytes > 0L) {
                        Spacer(Modifier.height(6.dp))
                        val (avgNum, avgUnit) = speedParts(state.speedBytesPerSec)
                        val summary = if (state.speedBytesPerSec > 0L) {
                            "${formatFileSize(state.totalBytes)} · $avgNum $avgUnit"
                        } else {
                            formatFileSize(state.totalBytes)
                        }
                        Text(
                            text = summary,
                            style = AbTheme.type.subhead.copy(fontFeatureSettings = "tnum"),
                            color = colors.label2,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                TransferPhase.ERROR, TransferPhase.DECLINED, TransferPhase.CANCELLED, TransferPhase.TIMEOUT -> {
                    val isError = state.phase == TransferPhase.ERROR || state.phase == TransferPhase.DECLINED
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(
                                if (isError) colors.danger.copy(alpha = 0.14f) else colors.fill
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isError) Icons.Outlined.WarningAmber else Icons.Outlined.AccessTime,
                            contentDescription = stringResource(
                                if (isError) R.string.radar_failed else R.string.radar_timeout
                            ),
                            tint = if (isError) colors.danger else colors.label2,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = when {
                            state.phase == TransferPhase.ERROR -> state.statusMessage.ifBlank {
                                stringResource(R.string.error_connection_lost)
                            }
                            state.phase == TransferPhase.CANCELLED -> state.statusMessage.ifBlank {
                                stringResource(R.string.session_closed_cancelled)
                            }
                            else -> state.statusMessage.ifBlank { stringResource(R.string.radar_timeout) }
                        },
                        style = AbTheme.type.title2,
                        color = colors.label,
                        textAlign = TextAlign.Center
                    )
                    state.errorMessage?.let { msg ->
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = msg,
                            style = AbTheme.type.footnote,
                            color = colors.label2,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                else -> Unit
            }

            if (state.filesToSend.isNotEmpty()) {
                Spacer(Modifier.height(24.dp))
                TransferFileGroupedList(
                    files = state.filesToSend,
                    phase = state.phase,
                    activeFileName = state.currentFileName,
                    fileProgressBytes = state.fileProgressBytes,
                    finishedFileIds = state.finishedFileIds,
                    onRequestStop = onRequestCancel
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        // Bottom primary capsule action
        when (state.phase) {
            TransferPhase.COMPLETED -> {
                Button(
                    onClick = {
                        AbHaptics.press(view)
                        onStop()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = CircleShape,
                    elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accent,
                        contentColor = colors.onAccent
                    )
                ) {
                    Text(stringResource(R.string.done), style = AbTheme.type.headline)
                }
            }
            TransferPhase.ERROR, TransferPhase.TIMEOUT, TransferPhase.DECLINED -> {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            AbHaptics.press(view)
                            onRestartSession()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp),
                        shape = CircleShape,
                        elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.accent,
                            contentColor = colors.onAccent
                        )
                    ) {
                        Text(stringResource(R.string.try_again), style = AbTheme.type.headline)
                    }
                    if (onOpenAppSettings != null && state.phase == TransferPhase.ERROR) {
                        TextButton(
                            onClick = onOpenAppSettings,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                        ) {
                            Text(
                                stringResource(R.string.open_permissions),
                                style = AbTheme.type.subhead,
                                color = colors.label2
                            )
                        }
                    }
                }
            }
            TransferPhase.CANCELLED -> {
                Button(
                    onClick = {
                        AbHaptics.press(view)
                        onStop()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = CircleShape,
                    elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.surface,
                        contentColor = colors.label
                    )
                ) {
                    Text(stringResource(R.string.close), style = AbTheme.type.headline)
                }
            }
            else -> Unit
        }
    }
}

@Composable
private fun AbSuccessMark(reduceMotion: Boolean) {
    val colors = AbTheme.colors
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val scale by animateFloatAsState(
        targetValue = if (shown) 1f else 0.72f,
        animationSpec = AirBridgeMotion.celebrate(reduceMotion),
        label = "success-scale"
    )
    Box(
        modifier = Modifier
            .size(68.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(colors.accent),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.Check,
            contentDescription = stringResource(R.string.done),
            tint = colors.onAccent,
            modifier = Modifier.size(34.dp)
        )
    }
}

/**
 * AirDrop signature progress hero: 88dp tonal circular device avatar wrapped by a
 * 98dp circular progress ring (`3.5dp`, `StrokeCap.Round`, start `-90f`). Morphs cleanly
 * to an emerald checkmark circle on completion using `spring(0.60f, 420f)`.
 */
@Composable
private fun AirDropTransferAvatarRing(
    progress: Float,
    completed: Boolean,
    reduceMotion: Boolean
) {
    val colors = AbTheme.colors
    val clamped = if (completed) 1f else progress.coerceIn(0f, 1f)
    val morphScale by animateFloatAsState(
        targetValue = if (completed) 1f else 0.94f,
        animationSpec = if (reduceMotion) {
            androidx.compose.animation.core.snap()
        } else {
            androidx.compose.animation.core.spring(dampingRatio = 0.60f, stiffness = 420f)
        },
        label = "avatar-ring-morph"
    )

    Box(
        modifier = Modifier.size(104.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(98.dp)) {
            val strokePx = 3.5.dp.toPx()
            val inset = strokePx / 2f
            val arcSize = Size(size.width - strokePx, size.height - strokePx)
            drawArc(
                color = colors.fill,
                startAngle = 0f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(inset, inset),
                size = arcSize,
                style = Stroke(width = strokePx)
            )
            val sweep = if (completed) 360f else maxOf(0f, clamped * 360f)
            if (sweep > 0f) {
                drawArc(
                    color = colors.accent,
                    startAngle = -90f,
                    sweepAngle = sweep,
                    useCenter = false,
                    topLeft = Offset(inset, inset),
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }
        }

        AnimatedContent(
            targetState = completed,
            transitionSpec = {
                fadeIn(tween(if (reduceMotion) 0 else 200)) togetherWith
                    fadeOut(tween(if (reduceMotion) 0 else 120))
            },
            label = "avatar-ring-center"
        ) { isDone ->
            if (isDone) {
                Box(
                    modifier = Modifier
                        .size(88.dp)
                        .graphicsLayer {
                            scaleX = morphScale
                            scaleY = morphScale
                        }
                        .clip(CircleShape)
                        .background(colors.accent),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = stringResource(R.string.done),
                        tint = colors.onAccent,
                        modifier = Modifier.size(38.dp)
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .size(88.dp)
                        .abTonalSurface(shape = CircleShape, fill = colors.surface),
                    contentAlignment = Alignment.Center
                ) {
                    AbModernPhoneSilhouette(
                        tint = colors.label,
                        modifier = Modifier.size(34.dp)
                    )
                }
            }
        }
    }
}

/** App Store style circular progress ring with centered rounded stop square. */
@Composable
private fun AppStoreProgressRing(
    progress: Float,
    onClickStop: () -> Unit
) {
    val colors = AbTheme.colors
    val stopLabel = stringResource(R.string.a11y_stop_file)
    val clamped = progress.coerceIn(0f, 1f)
    val view = LocalView.current

    Box(
        modifier = Modifier
            .size(44.dp)
            .semantics { contentDescription = stopLabel }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Button,
                onClick = {
                    AbHaptics.press(view)
                    onClickStop()
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(24.dp)) {
            val stroke = 2.5.dp.toPx()
            drawCircle(
                color = colors.fill,
                style = Stroke(width = stroke)
            )
            drawArc(
                color = colors.accent,
                startAngle = -90f,
                sweepAngle = maxOf(14f, clamped * 360f),
                useCenter = false,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            val sq = 7.dp.toPx()
            drawRoundRect(
                color = colors.accent,
                topLeft = Offset((size.width - sq) / 2f, (size.height - sq) / 2f),
                size = Size(sq, sq),
                cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
            )
        }
    }
}

/** Uniform L1 inset grouped file list (every row shares identical `ab.surface` background). */
@Composable
private fun TransferFileGroupedList(
    files: List<SharedFileItem>,
    phase: TransferPhase,
    activeFileName: String,
    fileProgressBytes: Map<String, Long>,
    finishedFileIds: Set<String>,
    onRequestStop: () -> Unit
) {
    val context = LocalContext.current
    val thumbnails by produceState<Map<String, ImageBitmap?>>(
        initialValue = emptyMap(),
        key1 = files.map { it.id }
    ) {
        value = withContext(Dispatchers.IO) {
            files.associate { item ->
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

    AbInsetGroupedCard {
        files.forEachIndexed { index, item ->
            val sent = fileProgressBytes[item.id] ?: 0L
            val isDone = phase == TransferPhase.COMPLETED || item.id in finishedFileIds
            val isActive = !isDone && phase == TransferPhase.TRANSFERRING &&
                (item.name == activeFileName || sent > 0L)
            val rowProgress = if (item.size > 0L) (sent.toFloat() / item.size.toFloat()).coerceIn(0f, 1f) else 0f

            TransferFileRow(
                item = item,
                thumb = thumbnails[item.id],
                isDone = isDone,
                isActive = isActive,
                progress = rowProgress,
                onClickStop = onRequestStop
            )
            if (index < files.lastIndex) {
                AbInsetDivider(startPadding = 66.dp)
            }
        }
    }
}

@Composable
private fun TransferFileRow(
    item: SharedFileItem,
    thumb: ImageBitmap?,
    isDone: Boolean,
    isActive: Boolean,
    progress: Float,
    onClickStop: () -> Unit
) {
    val colors = AbTheme.colors
    val reduceMotion = AbTheme.accessibility.reduceMotion
    val doneScale by animateFloatAsState(
        targetValue = if (isDone) 1f else 0.7f,
        animationSpec = AirBridgeMotion.celebrate(reduceMotion),
        label = "row-done-scale"
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface) // Uniform surface on every row (no active green tint).
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(SquircleShape(AbRadius.xs))
                .background(colors.surface2),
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
                    tint = colors.label2,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = FileNameFormat.abbreviateMiddle(item.name, 24),
                    style = AbTheme.type.body.copy(fontWeight = FontWeight.Medium),
                    color = colors.label,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (item.isMotionPhoto) {
                    Spacer(Modifier.width(6.dp))
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(colors.accentSoft)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "LIVE",
                            style = AbTheme.type.caption2,
                            color = colors.accent,
                            maxLines = 1
                        )
                    }
                }
            }
            val subText = when {
                isDone -> stringResource(R.string.transfer_row_sent, formatFileSize(item.size))
                isActive -> stringResource(R.string.transfer_row_sending_pct, (progress * 100f).toInt().coerceIn(0, 99))
                else -> stringResource(R.string.transfer_row_waiting, formatFileSize(item.size))
            }
            Text(
                text = subText,
                style = AbTheme.type.footnote.copy(fontFeatureSettings = "tnum"),
                color = colors.label2,
                maxLines = 1
            )
        }
        Spacer(Modifier.width(8.dp))
        when {
            isDone -> Box(
                modifier = Modifier
                    .size(44.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .graphicsLayer {
                            scaleX = doneScale
                            scaleY = doneScale
                        }
                        .clip(CircleShape)
                        .background(colors.accent),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = stringResource(R.string.done),
                        tint = colors.onAccent,
                        modifier = Modifier.size(14.dp)
                    )
                }
            }
            isActive -> AppStoreProgressRing(progress = progress, onClickStop = onClickStop)
            else -> Box(
                modifier = Modifier.size(44.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(colors.label3)
                )
            }
        }
    }
}

/**
 * Sharp QR code: in Light Mode drawn directly on the sheet surface (zero double-boxing);
 * in Dark Mode wrapped in a tight scan-safe white quiet zone with no outer card border.
 */
@Composable
fun RoundedQrCode(
    content: String,
    size: Dp = 192.dp,
    modifier: Modifier = Modifier,
    square: Boolean = false,
    margin: Int = 1
) {
    val isDark = AbTheme.isDark
    val matrix = remember(content, margin) {
        val hints = mapOf(
            EncodeHintType.MARGIN to margin,
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M
        )
        QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, 0, 0, hints)
    }
    val quietPadding = if (isDark) 10.dp else 4.dp
    val containerMod = if (isDark) {
        modifier
            .clip(SquircleShape(AbRadius.md))
            .background(Color.White)
            .padding(quietPadding)
    } else {
        modifier.padding(quietPadding)
    }

    Box(modifier = containerMod, contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(size)) {
            val cols = matrix.width
            val rows = matrix.height
            val cellW = this.size.width / cols
            val cellH = this.size.height / rows
            val radius = CornerRadius(cellW * 0.28f, cellH * 0.28f)
            val dotColor = Color(0xFF000000)

            for (y in 0 until rows) {
                for (x in 0 until cols) {
                    if (matrix.get(x, y)) {
                        if (square) {
                            drawRect(
                                color = dotColor,
                                topLeft = Offset(x * cellW, y * cellH),
                                size = Size(cellW + 0.35f, cellH + 0.35f)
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

/**
 * Pairing/Session panel reused by both `PairingInsetSheet` (MainScreen) and
 * `ShareActivity` (which keeps its translucent gallery overlay sheet).
 */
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
    expandedDetails: Boolean = false,
    onToggleExpandedDetails: (() -> Unit)? = null,
    embedInPairingSheet: Boolean = false,
    nfcConfirmed: Boolean = false,
    modifier: Modifier = Modifier
) {
    val colors = AbTheme.colors
    val reduceMotion = AbTheme.accessibility.reduceMotion
    val view = LocalView.current
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    val stageMachine = remember(state.isUsingHotspot, state.serverUrl) {
        QrStageMachine().apply { start(state.isUsingHotspot) }
    }
    var stage by remember(stageMachine) { mutableStateOf(stageMachine.stage) }
    var showQr by remember(state.peerConnected, state.phase) {
        mutableStateOf(!state.peerConnected)
    }

    val shake = remember { Animatable(0f) }
    LaunchedEffect(state.phase) {
        if (!reduceMotion && (state.phase == TransferPhase.ERROR || state.phase == TransferPhase.DECLINED)) {
            shake.animateTo(
                0f,
                keyframes {
                    durationMillis = 300
                    0f at 0
                    (-7f) at 40
                    6f at 90
                    (-4f) at 140
                    3f at 190
                    0f at 300
                }
            )
        }
    }

    val scope = rememberCoroutineScope()
    LaunchedEffect(state.peerConnected) {
        if (state.peerConnected) AbHaptics.confirm(view)
    }
    LaunchedEffect(state.pendingApproval) {
        if (state.pendingApproval != null) AbHaptics.tick(view)
    }
    LaunchedEffect(state.phase) {
        if (state.phase == TransferPhase.COMPLETED) AbHaptics.confirm(view)
    }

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
                        AbHaptics.confirm(view)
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
                AbHaptics.confirm(view)
            }
        }
    }

    LaunchedEffect(stage) { TransferController.onQrStepChanged() }

    val nfcAdapter = remember(context) { NfcSupport.adapter(context) }
    val nfcReady = nfcAdapter?.isEnabled == true
    var tapTrigger by remember { mutableLongStateOf(0L) }
    var localNfcConfirmed by remember(state.sessionToken) { mutableStateOf(false) }
    var nfcMessage by remember(state.sessionToken) { mutableStateOf<String?>(null) }
    var nfcLinkSent by remember(state.sessionToken) { mutableStateOf(false) }
    val nfcSentText = stringResource(R.string.nfc_link_sent)
    val nfcNotOpenedText = stringResource(R.string.nfc_link_not_opened)
    val effectiveNfcConfirmed = if (embedInPairingSheet) nfcConfirmed else (nfcConfirmed || localNfcConfirmed)
    val bumpScale = remember { Animatable(1f) }
    var copiedFeedback by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(copiedFeedback) {
        if (copiedFeedback != null) {
            delay(2000)
            copiedFeedback = null
        }
    }

    LaunchedEffect(nfcReady, state.phase, state.peerConnected, embedInPairingSheet) {
        if (!nfcReady || state.phase != TransferPhase.WAITING_CONNECTION || state.peerConnected) {
            return@LaunchedEffect
        }
        ActiveNfcSession.feedbackEvents.collect { event ->
            when (event) {
                is ActiveNfcSession.NfcFeedbackEvent.TapStarted -> {
                    localNfcConfirmed = false
                    if (!embedInPairingSheet) {
                        tapTrigger = event.atMs
                        AbHaptics.nfcCrescendo(context, view)
                        if (!reduceMotion) {
                            scope.launch {
                                bumpScale.snapTo(1f)
                                bumpScale.animateTo(1.015f, tween(110))
                                bumpScale.animateTo(
                                    targetValue = 1f,
                                    animationSpec = androidx.compose.animation.core.spring(
                                        dampingRatio = 0.75f,
                                        stiffness = 380f
                                    )
                                )
                            }
                        }
                    }
                }
                is ActiveNfcSession.NfcFeedbackEvent.PayloadServed -> {
                    localNfcConfirmed = true
                    nfcMessage = nfcSentText
                    nfcLinkSent = true
                    if (!embedInPairingSheet) {
                        tapTrigger = event.atMs
                    }
                    scope.launch {
                        delay(8000)
                        if (nfcLinkSent) nfcMessage = nfcNotOpenedText
                    }
                }
            }
        }
    }

    Box(modifier = modifier.fillMaxWidth()) {
        NfcTapGlowOverlay(
            tapTrigger = if (embedInPairingSheet) 0L else tapTrigger,
            nfcReady = !embedInPairingSheet &&
                nfcReady &&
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
                }
                .animateContentSize(AirBridgeMotion.smooth(reduceMotion)),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            val pageUrl = state.serverUrl

            // Non-embedded fallback (ShareActivity) shows transfer progress/completion inline.
            if (!embedInPairingSheet && state.phase == TransferPhase.TRANSFERRING) {
                val (speedNum, speedUnit) = speedParts(state.speedBytesPerSec)
                val pct = (state.progressFraction * 100f).toInt().coerceIn(0, 100)
                Text(speedNum, style = AbTheme.type.speed, color = colors.label)
                Text(speedUnit, style = AbTheme.type.subhead, color = colors.label2)
                Spacer(Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(colors.fill)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(state.progressFraction.coerceIn(0.02f, 1f))
                            .clip(CircleShape)
                            .background(colors.accent)
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = if (state.totalBytes > 0L) {
                        stringResource(
                            R.string.transfer_meta_fmt,
                            pct,
                            formatFileSize(state.bytesTransferred),
                            formatFileSize(state.totalBytes)
                        )
                    } else state.statusMessage,
                    style = AbTheme.type.footnote.copy(fontFeatureSettings = "tnum"),
                    color = colors.label2
                )
                Spacer(Modifier.height(14.dp))
            } else if (!embedInPairingSheet && state.phase == TransferPhase.COMPLETED) {
                AbSuccessMark(reduceMotion = reduceMotion)
                Spacer(Modifier.height(12.dp))
                Text(
                    text = state.statusMessage.ifBlank { stringResource(R.string.done) },
                    style = AbTheme.type.headline,
                    color = colors.label,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(14.dp))
            }

            // Starting phase
            if (state.phase == TransferPhase.STARTING) {
                Spacer(Modifier.height(18.dp))
                Text(
                    text = state.statusMessage.ifBlank { stringResource(R.string.preparing_server) },
                    style = AbTheme.type.subhead,
                    color = colors.label2,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(24.dp))
            }

            // Shared Wi-Fi security notice (only when on shared Wi-Fi and PIN is off)
            if (state.isSharedWifiNetwork && !state.isUsingHotspot && !state.pinRequired &&
                state.phase == TransferPhase.WAITING_CONNECTION
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(SquircleShape(AbRadius.sm))
                        .background(colors.warning.copy(alpha = 0.12f))
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Outlined.WarningAmber,
                        contentDescription = null,
                        tint = colors.warning,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.shared_wifi_warning),
                        style = AbTheme.type.footnote,
                        color = colors.label
                    )
                }
                Spacer(Modifier.height(12.dp))
            }

            // Sender approval on shared Wi-Fi (MainScreen renders the top-edge AirDropApprovalCapsule)
            if (!embedInPairingSheet && state.mode == TransferMode.SEND && state.phase == TransferPhase.WAITING_APPROVAL) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(SquircleShape(AbRadius.md))
                        .background(colors.surface2)
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = stringResource(R.string.sender_approval_title, state.peerDeviceName),
                        style = AbTheme.type.headline,
                        color = colors.label,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = stringResource(R.string.sender_approval_body),
                        style = AbTheme.type.footnote,
                        color = colors.label2,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onDenySenderApproval,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            shape = CircleShape,
                            elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.surface,
                                contentColor = colors.label
                            )
                        ) { Text(stringResource(R.string.decline), style = AbTheme.type.subhead) }
                        Button(
                            onClick = onGrantSenderApproval,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            shape = CircleShape,
                            elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.accent,
                                contentColor = colors.onAccent
                            )
                        ) { Text(stringResource(R.string.allow), style = AbTheme.type.subhead) }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }

            // Peer connected pill
            if (state.peerConnected && state.phase == TransferPhase.WAITING_CONNECTION) {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(colors.accentSoft)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(colors.accent)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.peer_connected, state.peerDeviceName),
                        style = AbTheme.type.subhead.copy(fontSize = 13.5.sp),
                        color = colors.accent
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (state.mode == TransferMode.RECEIVE) {
                        stringResource(R.string.peer_receive_hint)
                    } else {
                        stringResource(R.string.peer_send_hint)
                    },
                    style = AbTheme.type.footnote,
                    color = colors.label2,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(12.dp))
            }

            // AirDrop-style PIN code typography block above QR
            if (state.phase == TransferPhase.WAITING_CONNECTION &&
                state.pinRequired && state.sessionPin.isNotBlank()
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = stringResource(R.string.pin_code_header),
                        style = AbTheme.type.caption2.copy(
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 1.4.sp
                        ),
                        color = colors.label2,
                        maxLines = 1
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = state.sessionPin,
                        style = AbTheme.type.title1.copy(
                            fontSize = 26.sp,
                            lineHeight = 30.sp,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum",
                            letterSpacing = 8.sp
                        ),
                        color = colors.label,
                        maxLines = 1,
                        modifier = Modifier.padding(start = 8.dp)
                    )
                }
                Spacer(Modifier.height(10.dp))
            }

            // QR content (no double-boxing, no ticket notches)
            if (state.phase == TransferPhase.WAITING_CONNECTION && pageUrl != null) {
                AnimatedContent(
                    targetState = showQr,
                    transitionSpec = {
                        (fadeIn(AirBridgeMotion.smooth(reduceMotion)) + scaleIn(initialScale = 0.97f)) togetherWith
                            fadeOut(tween(if (reduceMotion) 0 else 120))
                    },
                    label = "qr-reveal"
                ) { shown ->
                    if (shown) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            if (state.isUsingHotspot && state.hotspotInfo != null) {
                                HotspotPairingContent(
                                    stage = stage,
                                    hotspotInfo = state.hotspotInfo,
                                    serverUrl = pageUrl,
                                    canReturnToWifi = state.canReturnToWifi,
                                    peerConnected = state.peerConnected,
                                    onShowWifi = {
                                        AbHaptics.tick(view)
                                        stageMachine.showWifi()
                                        stage = stageMachine.stage
                                    },
                                    onShowLink = {
                                        AbHaptics.tick(view)
                                        stageMachine.showLink()
                                        stage = stageMachine.stage
                                    },
                                    onCopyText = { textToCopy, label ->
                                        clipboard.setText(AnnotatedString(textToCopy))
                                        AbHaptics.confirm(view)
                                        copiedFeedback = label
                                    },
                                    onSwitchToWifi = onSwitchToWifi,
                                    onUse24Ghz = onUse24Ghz,
                                    onToggleExpandedDetails = onToggleExpandedDetails,
                                    nfcReady = nfcReady,
                                    nfcConfirmed = effectiveNfcConfirmed,
                                    copiedFeedback = copiedFeedback
                                )
                            } else {
                                // LAN mode: single QR directly on sheet surface (no segmented control)
                                RoundedQrCode(
                                    content = pageUrl,
                                    size = 192.dp,
                                    modifier = Modifier.pointerInput(pageUrl) {
                                        detectTapGestures(
                                            onTap = {
                                                clipboard.setText(AnnotatedString(pageUrl))
                                                AbHaptics.confirm(view)
                                                copiedFeedback = context.getString(R.string.link_copied)
                                            }
                                        )
                                    }
                                )
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = copiedFeedback ?: pageUrl,
                                    style = AbTheme.type.subhead.copy(
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 13.sp
                                    ),
                                    color = if (copiedFeedback != null) colors.accent else colors.label2,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable {
                                            clipboard.setText(AnnotatedString(pageUrl))
                                            AbHaptics.confirm(view)
                                            copiedFeedback = context.getString(R.string.link_copied)
                                        }
                                        .padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                                Spacer(Modifier.height(10.dp))
                                HorizontalDivider(thickness = 0.5.dp, color = colors.separator)
                                if (nfcReady) {
                                    Spacer(Modifier.height(10.dp))
                                    NfcPairingHintRow(
                                        active = nfcReady,
                                        confirmed = effectiveNfcConfirmed
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    if (onToggleExpandedDetails != null) {
                                        TextButton(
                                            onClick = onToggleExpandedDetails,
                                            modifier = Modifier.heightIn(min = 44.dp),
                                            contentPadding = PaddingValues(horizontal = 8.dp)
                                        ) {
                                            Text(
                                                text = stringResource(R.string.pairing_network_details),
                                                style = AbTheme.type.footnote,
                                                color = colors.label2
                                            )
                                        }
                                        Text("·", style = AbTheme.type.footnote, color = colors.label2)
                                    }
                                    TextButton(
                                        onClick = onSwitchToHotspot,
                                        modifier = Modifier.heightIn(min = 44.dp),
                                        contentPadding = PaddingValues(horizontal = 8.dp)
                                    ) {
                                        Text(
                                            text = stringResource(R.string.pairing_offline_hotspot_short),
                                            style = AbTheme.type.footnote,
                                            color = colors.accent
                                        )
                                    }
                                }
                            }

                            if (state.peerConnected) {
                                TextButton(
                                    onClick = { showQr = false },
                                    modifier = Modifier.heightIn(min = 44.dp)
                                ) {
                                    Text(
                                        stringResource(R.string.hide_qr),
                                        style = AbTheme.type.footnote,
                                        color = colors.label2
                                    )
                                }
                            }
                        }
                    } else {
                        TextButton(
                            onClick = { showQr = true },
                            modifier = Modifier.heightIn(min = 44.dp)
                        ) {
                            Text(
                                stringResource(R.string.show_qr),
                                style = AbTheme.type.subhead,
                                color = colors.accent
                            )
                        }
                    }
                }

                nfcMessage?.let { message ->
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = message,
                        style = AbTheme.type.footnote,
                        color = if (state.peerConnected) colors.accent else colors.label2,
                        textAlign = TextAlign.Center
                    )
                }

                // Manual connection details shown at Full detent (SSID, Password, Local IP)
                if (expandedDetails) {
                    Spacer(Modifier.height(14.dp))
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        state.hotspotInfo?.let { info ->
                            CopyDetailRow(
                                label = stringResource(R.string.wifi_ssid_label),
                                value = info.ssid
                            )
                            CopyDetailRow(
                                label = stringResource(R.string.wifi_password_label),
                                value = info.password
                            )
                        }
                        CopyDetailRow(
                            label = stringResource(R.string.pairing_ip_label),
                            value = pageUrl
                        )
                    }
                }
            }

            // File preview list when Full detent expanded (or in ShareActivity)
            if ((expandedDetails || !embedInPairingSheet) &&
                (state.phase == TransferPhase.WAITING_CONNECTION || state.phase == TransferPhase.WAITING_APPROVAL) &&
                state.filesToSend.isNotEmpty()
            ) {
                Spacer(Modifier.height(16.dp))
                TransferFileGroupedList(
                    files = state.filesToSend.take(if (expandedDetails) 20 else 3),
                    phase = state.phase,
                    activeFileName = "",
                    fileProgressBytes = emptyMap(),
                    finishedFileIds = emptySet(),
                    onRequestStop = onStop
                )
            }

            if (!embedInPairingSheet && state.errorMessage != null) {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = state.errorMessage,
                    style = AbTheme.type.footnote,
                    color = colors.danger,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (onOpenAppSettings != null) {
                        Button(
                            onClick = onOpenAppSettings,
                            shape = CircleShape,
                            elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.surface2,
                                contentColor = colors.label
                            )
                        ) {
                            Text(stringResource(R.string.open_permissions), style = AbTheme.type.subhead)
                        }
                    }
                    TextButton(onClick = onRestartSession) {
                        Text(stringResource(R.string.restart_session), style = AbTheme.type.subhead, color = colors.accent)
                    }
                }
            }

            if (!embedInPairingSheet) {
                Spacer(Modifier.height(16.dp))
                val finished = state.phase == TransferPhase.COMPLETED ||
                    state.phase == TransferPhase.DECLINED ||
                    state.phase == TransferPhase.CANCELLED ||
                    state.phase == TransferPhase.TIMEOUT
                Button(
                    onClick = onStop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = CircleShape,
                    elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (finished) colors.accent else colors.surface2,
                        contentColor = if (finished) colors.onAccent else colors.label
                    )
                ) {
                    Text(
                        stringResource(if (finished) R.string.done else R.string.cancel_session),
                        style = AbTheme.type.headline
                    )
                }
            }
        }
    }
}

@Composable
private fun HotspotPairingContent(
    stage: QrStage,
    hotspotInfo: HotspotInfo,
    serverUrl: String,
    canReturnToWifi: Boolean,
    peerConnected: Boolean,
    onShowWifi: () -> Unit,
    onShowLink: () -> Unit,
    onCopyText: (String, String) -> Unit,
    onSwitchToWifi: () -> Unit,
    onUse24Ghz: () -> Unit,
    onToggleExpandedDetails: (() -> Unit)?,
    nfcReady: Boolean,
    nfcConfirmed: Boolean = false,
    copiedFeedback: String?
) {
    val colors = AbTheme.colors
    val reduceMotion = AbTheme.accessibility.reduceMotion
    val context = LocalContext.current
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
            if (reduceMotion) {
                fadeIn(tween(0)) togetherWith fadeOut(tween(0))
            } else {
                (fadeIn(tween(180)) + slideInHorizontally(AirBridgeMotion.snappy(false)) { direction * (it / 5) })
                    .togetherWith(fadeOut(tween(120)) + slideOutHorizontally(AirBridgeMotion.snappy(false)) { -direction * (it / 5) })
            }
        },
        label = "qr-stage"
    ) { current ->
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (current == QrStage.WIFI) {
                RoundedQrCode(
                    content = hotspotInfo.wifiQrPayload,
                    size = 192.dp,
                    square = true,
                    margin = 4,
                    modifier = Modifier.clickable {
                        onCopyText(hotspotInfo.password, context.getString(R.string.toast_copied))
                    }
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = copiedFeedback ?: stringResource(R.string.pairing_tap_copy_ssid, hotspotInfo.ssid),
                    style = AbTheme.type.subhead,
                    color = if (copiedFeedback != null) colors.accent else colors.label,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable {
                            onCopyText(hotspotInfo.password, context.getString(R.string.toast_copied))
                        }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                )
            } else {
                RoundedQrCode(
                    content = serverUrl,
                    size = 192.dp,
                    modifier = Modifier.clickable {
                        onCopyText(serverUrl, context.getString(R.string.link_copied))
                    }
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = copiedFeedback ?: serverUrl,
                    style = AbTheme.type.subhead.copy(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 13.sp
                    ),
                    color = if (copiedFeedback != null) colors.accent else colors.label2,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .clip(CircleShape)
                        .clickable {
                            onCopyText(serverUrl, context.getString(R.string.link_copied))
                        }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }

            Spacer(Modifier.height(10.dp))
            HorizontalDivider(thickness = 0.5.dp, color = colors.separator)

            if (nfcReady) {
                Spacer(Modifier.height(10.dp))
                NfcPairingHintRow(
                    active = nfcReady,
                    confirmed = nfcConfirmed
                )
            }

            Spacer(Modifier.height(4.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                if (onToggleExpandedDetails != null) {
                    TextButton(
                        onClick = onToggleExpandedDetails,
                        modifier = Modifier.heightIn(min = 44.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.pairing_network_details),
                            style = AbTheme.type.footnote,
                            color = colors.label2
                        )
                    }
                }
                if (current == QrStage.WIFI && BandStrategy.shows24GhzLink(hotspotInfo.band)) {
                    if (onToggleExpandedDetails != null) {
                        Text("·", style = AbTheme.type.footnote, color = colors.label2)
                    }
                    TextButton(
                        onClick = onUse24Ghz,
                        modifier = Modifier.heightIn(min = 44.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.pairing_use_24ghz_short),
                            style = AbTheme.type.footnote.copy(
                                fontWeight = if (nudge24) FontWeight.SemiBold else FontWeight.Normal
                            ),
                            color = if (nudge24) colors.accent else colors.label2
                        )
                    }
                } else if (current == QrStage.LINK && canReturnToWifi) {
                    if (onToggleExpandedDetails != null) {
                        Text("·", style = AbTheme.type.footnote, color = colors.label2)
                    }
                    TextButton(
                        onClick = onSwitchToWifi,
                        modifier = Modifier.heightIn(min = 44.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.back_to_wifi_qr_short),
                            style = AbTheme.type.footnote,
                            color = colors.accent
                        )
                    }
                }
            }
        }
    }
}

/** Sliding segmented control: outer r-sm 12dp, padding 3dp, inner concentric thumb 9dp. */
@Composable
private fun StepSegmentedTab(
    stage: QrStage,
    onSelectWifi: () -> Unit,
    onSelectLink: () -> Unit
) {
    val colors = AbTheme.colors
    val reduceMotion = AbTheme.accessibility.reduceMotion
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .height(38.dp)
            .clip(SquircleShape(AbRadius.sm))
            .background(colors.fill)
    ) {
        val thumbWidth = ((maxWidth - 6.dp) / 2).coerceAtLeast(0.dp)
        val thumbHeight = (maxHeight - 6.dp).coerceAtLeast(0.dp)
        val offset by animateDpAsState(
            targetValue = if (stage == QrStage.WIFI) 3.dp else 3.dp + thumbWidth,
            animationSpec = AirBridgeMotion.snappy(reduceMotion),
            label = "qr-step-thumb"
        )
        Box(
            modifier = Modifier
                .offset(x = offset.coerceAtLeast(0.dp), y = 3.dp)
                .width(thumbWidth)
                .height(thumbHeight)
                .clip(SquircleShape(AbRadius.concentric(AbRadius.sm, 3.dp)))
                .background(colors.surface)
        )
        Row(modifier = Modifier.fillMaxSize()) {
            StepTabItem(
                label = stringResource(R.string.pairing_step_wifi),
                selected = stage == QrStage.WIFI,
                onClick = onSelectWifi,
                modifier = Modifier.weight(1f)
            )
            StepTabItem(
                label = stringResource(R.string.pairing_step_link),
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
    val colors = AbTheme.colors
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .fillMaxHeight()
            .clickable(interactionSource = interaction, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = AbTheme.type.subhead.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                fontFeatureSettings = "tnum"
            ),
            color = if (selected) colors.label else colors.label2,
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
private fun NfcPairingHintRow(
    active: Boolean = true,
    confirmed: Boolean = false
) {
    val colors = AbTheme.colors
    Row(verticalAlignment = Alignment.CenterVertically) {
        StaggeredNfcWaveIcon(
            active = active,
            confirmed = confirmed,
            size = 18.dp
        )
        Spacer(Modifier.width(7.dp))
        Text(
            text = if (confirmed) {
                stringResource(R.string.nfc_iphone_detected)
            } else {
                stringResource(R.string.pairing_nfc_hint)
            },
            style = AbTheme.type.footnote.copy(
                fontWeight = if (confirmed) FontWeight.Medium else FontWeight.Normal
            ),
            color = if (confirmed) colors.accent else colors.label2,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CopyDetailRow(label: String, value: String) {
    val colors = AbTheme.colors
    val clipboard = LocalClipboardManager.current
    val view = LocalView.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(SquircleShape(AbRadius.md))
            .background(colors.surface2)
            .padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = AbTheme.type.footnote,
                color = colors.label2
            )
            Text(
                text = value,
                style = AbTheme.type.subhead.copy(fontFamily = FontFamily.Monospace),
                color = colors.label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        IconButton(
            onClick = {
                clipboard.setText(AnnotatedString(value))
                AbHaptics.confirm(view)
            },
            modifier = Modifier.size(48.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.ContentCopy,
                contentDescription = stringResource(R.string.copy_label, label),
                tint = colors.accent,
                modifier = Modifier.size(17.dp)
            )
        }
    }
}

@Composable
fun IncomingApprovalDialog(
    request: IncomingTransferRequest,
    hazeState: HazeState? = null,
    onDecline: () -> Unit,
    onAccept: () -> Unit
) {
    val colors = AbTheme.colors
    AbGlassAlertDialog(
        title = stringResource(R.string.incoming_share_title, request.senderName),
        message = stringResource(
            R.string.incoming_share_summary,
            request.files.size,
            formatFileSize(request.totalSize)
        ),
        confirmLabel = stringResource(R.string.accept),
        dismissLabel = stringResource(R.string.decline),
        hazeState = hazeState,
        onConfirm = onAccept,
        onDismiss = onDecline,
        extraContent = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                request.files.take(4).forEach { f ->
                    Text(
                        text = stringResource(
                            R.string.file_line,
                            FileNameFormat.abbreviateMiddle(f.name, 22),
                            formatFileSize(f.size)
                        ),
                        style = AbTheme.type.footnote.copy(fontFeatureSettings = "tnum"),
                        color = colors.label2,
                        maxLines = 1
                    )
                }
                if (request.files.size > 4) {
                    Text(
                        text = stringResource(R.string.more_files, request.files.size - 4),
                        style = AbTheme.type.footnote.copy(fontFeatureSettings = "tnum"),
                        color = colors.label2
                    )
                }
            }
        }
    )
}
