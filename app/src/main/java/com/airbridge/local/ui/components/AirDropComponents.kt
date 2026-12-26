package com.airbridge.local.ui.components

import android.graphics.BitmapFactory
import android.os.Build
import android.os.SystemClock
import android.view.HapticFeedbackConstants
import android.view.View

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.airbridge.local.R
import com.airbridge.local.model.HotspotBandPreference
import com.airbridge.local.model.HotspotInfo
import com.airbridge.local.model.BandStrategy
import com.airbridge.local.model.HotspotNudge
import com.airbridge.local.model.QrStage
import com.airbridge.local.model.QrStageMachine
import com.airbridge.local.model.IncomingTransferRequest
import com.airbridge.local.model.SharedFileItem
import com.airbridge.local.model.TransferPhase
import com.airbridge.local.model.TransferMode
import com.airbridge.local.model.TransferUiState
import com.airbridge.local.model.formatFileSize
import com.airbridge.local.nfc.ActiveNfcSession
import com.airbridge.local.nfc.InMemoryNfcDiagnostics
import com.airbridge.local.nfc.NfcSupport
import com.airbridge.local.server.SessionLifecycle
import com.airbridge.local.service.TransferController
import com.airbridge.local.storage.FileResolver
import com.airbridge.local.ui.theme.AirBridgeEmerald
import com.airbridge.local.ui.theme.AirBridgeEmeraldDark
import com.airbridge.local.ui.theme.AppleGreen
import com.airbridge.local.ui.theme.AppleAmber
import com.airbridge.local.ui.theme.AppleRed
import com.airbridge.local.ui.theme.AppleBlue
import com.airbridge.local.ui.theme.successTextColor
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun AirDropRadarRing(
    phase: TransferPhase,
    progress: Float,
    speedBytesPerSec: Long,
    connected: Boolean = false,
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val infinite = rememberInfiniteTransition(label = "radar")

    val pulse1 by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse1"
    )
    val pulse2 by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, delayMillis = 600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse2"
    )
    val pulse3 by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, delayMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse3"
    )
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(180),
        label = "progress"
    )
    // One expanding ring on completion, then it stops: no looping flourish.
    val burst by animateFloatAsState(
        targetValue = if (phase == TransferPhase.COMPLETED) 1f else 0f,
        animationSpec = tween(700),
        label = "burst"
    )

    Box(
        modifier = modifier.size(148.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(148.dp)) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val maxR = size.minDimension / 2f

            if (!connected && (phase == TransferPhase.WAITING_CONNECTION || phase == TransferPhase.STARTING || phase == TransferPhase.WAITING_APPROVAL)) {
                listOf(pulse1, pulse2, pulse3).forEach { p ->
                    drawCircle(
                        color = primary.copy(alpha = (1f - p) * 0.34f),
                        radius = maxR * (0.28f + p * 0.60f),
                        center = center,
                        style = Stroke(width = 2.5.dp.toPx())
                    )
                }
            } else if (connected) {
                // A quiet halo instead of the search waves.
                drawCircle(
                    color = AppleGreen.copy(alpha = 0.30f),
                    radius = maxR * 0.72f,
                    center = center,
                    style = Stroke(width = 2.dp.toPx())
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(AppleGreen.copy(alpha = 0.20f), Color.Transparent),
                        center = center,
                        radius = maxR * 0.8f
                    ),
                    radius = maxR * 0.8f,
                    center = center
                )
            }

            if (phase == TransferPhase.TRANSFERRING) {
                val strokePx = 9.dp.toPx()
                val arcSize = Size(size.width - strokePx, size.height - strokePx)
                val topLeft = Offset(strokePx / 2f, strokePx / 2f)

                drawArc(
                    color = trackColor,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
                drawArc(
                    color = primary,
                    startAngle = -90f,
                    sweepAngle = 360f * animatedProgress,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }
            // One soft green ripple on completion, then it stops.
            if (phase == TransferPhase.COMPLETED && burst > 0f && burst < 1f) {
                drawCircle(
                    color = AppleGreen.copy(alpha = (1f - burst) * 0.45f),
                    radius = maxR * (0.55f + burst * 0.45f),
                    center = center,
                    style = Stroke(width = 2.dp.toPx())
                )
            }
        }

        // Inner Circle
        Box(
            modifier = Modifier
                .size(96.dp)
                .clip(CircleShape)
                .background(
                    when (phase) {
                        TransferPhase.COMPLETED -> Color.Transparent
                        TransferPhase.DECLINED, TransferPhase.ERROR -> AppleRed.copy(alpha = 0.15f)
                        else -> primary.copy(alpha = 0.14f)
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            when (phase) {
                TransferPhase.TRANSFERRING -> {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "${(animatedProgress * 100).toInt()}%",
                            style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.Bold,
                            color = primary
                        )
                        if (speedBytesPerSec > 0L) {
                            Text(
                                text = "${formatFileSize(speedBytesPerSec)}/s",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                TransferPhase.COMPLETED -> {
                    IosSuccessMark()
                }
                TransferPhase.DECLINED, TransferPhase.CANCELLED, TransferPhase.ERROR -> {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.radar_failed),
                        tint = AppleRed,
                        modifier = Modifier.size(40.dp)
                    )
                }
                TransferPhase.TIMEOUT -> {
                    // Not a failure: the session simply rested too long.
                    Icon(
                        imageVector = Icons.Rounded.AccessTime,
                        contentDescription = stringResource(R.string.radar_timeout),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(40.dp)
                    )
                }
                else -> {
                    Icon(
                        imageVector = Icons.Rounded.WifiTethering,
                        contentDescription = stringResource(R.string.radar_idle),
                        tint = primary,
                        modifier = Modifier.size(40.dp)
                    )
                }
            }
        }
    }
}

/** The iOS success mark: a soft green disc, a thin ring and a sharp check that scales in. */
@Composable
private fun IosSuccessMark() {
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val scale by animateFloatAsState(
        targetValue = if (shown) 1f else 0.65f,
        animationSpec = AirBridgeMotion.bouncy(),
        label = "success-scale"
    )
    val alpha by animateFloatAsState(
        targetValue = if (shown) 1f else 0f,
        animationSpec = tween(280),
        label = "success-alpha"
    )
    Box(
        modifier = Modifier
            .size(84.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                this.alpha = alpha
            }
            .clip(CircleShape)
            .background(AppleGreen.copy(alpha = 0.14f))
            .border(2.dp, AppleGreen.copy(alpha = 0.7f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.Check,
            contentDescription = stringResource(R.string.done),
            tint = AppleGreen,
            modifier = Modifier.size(38.dp)
        )
    }
}

/** Up to three file cards fanned like the iOS share sheet, showing real thumbnails when available. */
@Composable
private fun FileStack(files: List<SharedFileItem>) {
    val context = LocalContext.current
    val shown = files.take(3)
    val thumbnails by produceState<List<ImageBitmap?>>(
        initialValue = List(shown.size) { null },
        key1 = shown.map { it.id }
    ) {
        value = withContext(Dispatchers.IO) {
            shown.map { item ->
                if (!item.hasThumb) return@map null
                runCatching {
                    val bytes = FileResolver.generatePreviewThumbnail(context, item) ?: return@map null
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                }.getOrNull()
            }
        }
    }
    Box(
        modifier = Modifier
            .width(138.dp)
            .height(68.dp),
        contentAlignment = Alignment.Center
    ) {
        shown.forEachIndexed { index, item ->
            val angle = when (shown.size) {
                1 -> 0f
                2 -> listOf(-8f, 8f)[index]
                else -> listOf(-9f, 0f, 9f)[index]
            }
            val thumb = thumbnails.getOrNull(index)
            val dark = androidx.compose.foundation.isSystemInDarkTheme()
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .graphicsLayer {
                        rotationZ = angle
                        translationX = (index - (shown.size - 1) / 2f) * 24f
                        translationY = index * 1.5f
                    }
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant,
                        RoundedCornerShape(12.dp)
                    ),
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
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                if (item.isMotionPhoto) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = (if (dark) AirBridgeEmeraldDark else AirBridgeEmerald).copy(alpha = 0.94f),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(3.dp)
                    ) {
                        Text(
                            text = "LIVE",
                            color = if (dark) Color(0xFF04261B) else Color.White,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.4.sp,
                            lineHeight = 9.sp,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.5.dp)
                        )
                    }
                }
            }
        }
        if (files.size > 1) {
            Surface(
                shape = CircleShape,
                color = AppleGreen,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = (-10).dp, y = (-2).dp)
            ) {
                Text(
                    text = "${files.size}",
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                )
            }
        }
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
    val tint = if (isUsingHotspot && band == HotspotBandPreference.GHZ_5) {
        AppleGreen
    } else {
        MaterialTheme.colorScheme.primary
    }
    val textColor = if (isUsingHotspot && band == HotspotBandPreference.GHZ_5) {
        successTextColor()
    } else {
        MaterialTheme.colorScheme.primary
    }
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = tint.copy(alpha = 0.13f)
    ) {
        Text(
            text = stringResource(labelRes),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = textColor,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
private fun CompactLiveHeader(
    connected: Boolean,
    isUsingHotspot: Boolean,
    band: HotspotBandPreference,
    statusMessage: String
) {
    val accent = if (connected) AppleGreen else MaterialTheme.colorScheme.primary
    val pulse = rememberInfiniteTransition(label = "compact-pulse")
    val pulse1 by pulse.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse1"
    )
    val pulse2 by pulse.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, delayMillis = 900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse2"
    )
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(
                modifier = Modifier.size(46.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val center = Offset(size.width / 2f, size.height / 2f)
                    val maxR = size.minDimension / 2f
                    if (!connected) {
                        listOf(pulse1, pulse2).forEach { p ->
                            drawCircle(
                                color = accent.copy(alpha = (1f - p) * 0.55f),
                                radius = maxR * (0.42f + p * 0.54f),
                                center = center,
                                style = Stroke(width = 1.6.dp.toPx())
                            )
                        }
                    } else {
                        drawCircle(
                            color = AppleGreen.copy(alpha = 0.45f),
                            radius = maxR * 0.78f,
                            center = center,
                            style = Stroke(width = 1.6.dp.toPx())
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WifiTethering,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            TransportBadge(isUsingHotspot = isUsingHotspot, band = band)
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = statusMessage,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

/** A URL QR that can be read: a tap shows it, a long press copies it. */
@Composable
private fun QrWithCopy(content: String, size: Dp) {
    val clipboard = LocalClipboardManager.current
    val haptic = LocalHapticFeedback.current
    val copiedText = stringResource(R.string.link_copied)
    var message by remember(content) { mutableStateOf<String?>(null) }
    LaunchedEffect(message) {
        if (message != null) {
            delay(3000)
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
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
fun RoundedQrCode(
    content: String,
    size: Dp = 210.dp,
    modifier: Modifier = Modifier,
    /** Sharp square modules with a standard finder, for maximum scanner lock. */
    square: Boolean = false,
    /** Quiet zone in modules; the QR spec wants at least 4. */
    margin: Int = 1
) {
    val matrix = remember(content, margin) {
        val hints = mapOf(
            EncodeHintType.MARGIN to margin,
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M
        )
        QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, 0, 0, hints)
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(24.dp),
        color = Color.White,
        shadowElevation = 4.dp
    ) {
        Canvas(
            modifier = Modifier
                .padding(14.dp)
                .size(size)
        ) {
            val cols = matrix.width
            val rows = matrix.height
            val cellW = this.size.width / cols
            val cellH = this.size.height / rows
            val radius = CornerRadius(cellW * 0.36f, cellH * 0.36f)
            val dotColor = if (square) Color.Black else Color(0xFF0F172A)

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
                                size = Size(cellW * 0.92f, cellH * 0.92f),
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
    // A connected device folds the QR away; it can always be shown again.
    var showQr by remember(state.peerConnected, state.phase) {
        mutableStateOf(!state.peerConnected)
    }

    // A short shake when the transfer fails, drawn as an offset only.
    val shake = remember { Animatable(0f) }
    LaunchedEffect(state.phase) {
        if (state.phase == TransferPhase.ERROR || state.phase == TransferPhase.DECLINED) {
            shake.animateTo(
                0f,
                keyframes {
                    durationMillis = 320
                    0f at 0
                    (-10f) at 40
                    9f at 90
                    (-7f) at 140
                    5f at 190
                    (-3f) at 240
                    0f at 320
                }
            )
        }
    }

    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    // A light buzz on the moments that matter, once per change.
    LaunchedEffect(state.peerConnected) {
        if (state.peerConnected) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    }
    LaunchedEffect(state.pendingApproval) {
        if (state.pendingApproval != null) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    }
    LaunchedEffect(state.phase) {
        if (state.phase == TransferPhase.COMPLETED) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
    }

    // WIFI -> LINK by itself once a device really appears on the hotspot:
    // a passive mDNS listener, a dynamic TCP probe and the HTTP request,
    // never a blind timer, with a short debounce and one step per session.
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

    // The page was opened on the other device: that is the surest signal.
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

    // A new stage restarts the idle countdown.
    LaunchedEffect(stage) { TransferController.onQrStepChanged() }

    // --- NameDrop-style NFC feedback ---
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
                bumpScale.animateTo(0.982f, tween(130))
                bumpLift.animateTo(6f, tween(130))
                bumpScale.animateTo(1f, AirBridgeMotion.bouncy())
                bumpLift.animateTo(0f, AirBridgeMotion.bouncy())
            }
            scope.launch {
                delay(8000)
                if (nfcLinkSent) {
                    nfcMessage = nfcNotOpenedText
                    nfcLinkSent = false
                }
            }
        }
    }
    LaunchedEffect(state.peerConnected) {
        if (state.peerConnected) {
            nfcMessage = null
            nfcLinkSent = false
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
        val showingQr = state.phase == TransferPhase.WAITING_CONNECTION && pageUrl != null && showQr
        AnimatedContent(
            targetState = showingQr,
            transitionSpec = {
                (fadeIn(AirBridgeMotion.gentle()) + scaleIn(initialScale = 0.97f, animationSpec = AirBridgeMotion.gentle()))
                    .togetherWith(fadeOut(tween(130)))
            },
            label = "qr-header-switch"
        ) { compact ->
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (compact) {
                    CompactLiveHeader(
                        connected = state.peerConnected,
                        isUsingHotspot = state.isUsingHotspot,
                        band = state.activeHotspotBand,
                        statusMessage = state.statusMessage.ifBlank { stringResource(R.string.waiting_device) }
                    )
                } else {
                    AirDropRadarRing(
                        phase = state.phase,
                        progress = state.progressFraction,
                        speedBytesPerSec = state.speedBytesPerSec,
                        connected = state.peerConnected
                    )

                    Spacer(Modifier.height(12.dp))

                    Text(
                        text = state.statusMessage.ifBlank { stringResource(R.string.waiting_device) },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        if ((state.phase == TransferPhase.WAITING_CONNECTION || state.phase == TransferPhase.WAITING_APPROVAL) &&
            state.filesToSend.isNotEmpty()
        ) {
            Spacer(Modifier.height(8.dp))
            FileStack(state.filesToSend)
        }

        if (state.isSharedWifiNetwork && state.phase == TransferPhase.WAITING_CONNECTION) {
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(AppleAmber.copy(alpha = 0.12f))
                    .border(1.dp, AppleAmber.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Warning,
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
            Spacer(Modifier.height(12.dp))
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = stringResource(R.string.sender_approval_title, state.peerDeviceName),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = stringResource(R.string.sender_approval_body),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = onDenySenderApproval) { Text(stringResource(R.string.decline)) }
                        Button(onClick = onGrantSenderApproval) { Text(stringResource(R.string.allow)) }
                    }
                }
            }
        }

        if (state.peerConnected && state.phase == TransferPhase.WAITING_CONNECTION) {
            Spacer(Modifier.height(12.dp))
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = AppleGreen.copy(alpha = 0.14f)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(AppleGreen)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.peer_connected, state.peerDeviceName),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = successTextColor()
                    )
                }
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

        if (state.phase == TransferPhase.TRANSFERRING) {
            Spacer(Modifier.height(6.dp))
            TransportBadge(
                isUsingHotspot = state.isUsingHotspot,
                band = state.activeHotspotBand
            )
        }
        if (state.phase == TransferPhase.TRANSFERRING && state.totalBytes > 0L) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = "${formatFileSize(state.bytesTransferred)} / ${formatFileSize(state.totalBytes)}",
                style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            state.etaText?.let { eta ->
                Text(
                    text = eta,
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (state.currentFileName.isNotBlank()) {
                Text(
                    text = state.currentFileName,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        if (state.phase == TransferPhase.WAITING_CONNECTION && pageUrl != null) {
            Spacer(Modifier.height(12.dp))

            if (state.pinRequired && state.sessionPin.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                ) {
                    Text(
                        text = stringResource(R.string.pin_label, state.sessionPin),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(Modifier.height(10.dp))
            }

            AnimatedContent(
                targetState = showQr,
                transitionSpec = {
                    (fadeIn(tween(220)) + scaleIn(initialScale = 0.96f)) togetherWith fadeOut(tween(140))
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
                            StepCapsule(
                                if (state.mode == TransferMode.RECEIVE) stringResource(R.string.one_qr_receive_ready)
                                else stringResource(R.string.one_qr_send_ready)
                            )
                            Spacer(Modifier.height(10.dp))
                            QrWithCopy(content = pageUrl, size = 200.dp)
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = stringResource(R.string.scan_qr_hint),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(6.dp))
                            UrlPill(pageUrl)
                            NfcHint()
                            SwitchPill(stringResource(R.string.switch_hotspot), onSwitchToHotspot)
                        }
                        if (state.peerConnected) {
                            TextButton(onClick = { showQr = false }) {
                                Text(stringResource(R.string.hide_qr), style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                } else {
                    TextButton(onClick = { showQr = true }) {
                        Text(stringResource(R.string.show_qr), style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
            nfcMessage?.let { message ->
                Spacer(Modifier.height(6.dp))
                Text(
                    text = message,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (state.peerConnected) AppleGreen else MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center
                )
            }
        }

        if (state.errorMessage != null) {
            Spacer(Modifier.height(10.dp))
            Text(
                text = state.errorMessage,
                style = MaterialTheme.typography.bodySmall,
                color = AppleRed,
                textAlign = TextAlign.Center
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (onOpenAppSettings != null) {
                    OutlinedButton(
                        onClick = onOpenAppSettings,
                        modifier = Modifier.heightIn(min = 44.dp)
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
            Spacer(Modifier.height(8.dp))
            Text(
                text = countdown?.let { stringResource(R.string.auto_close_in, it) }
                    ?: stringResource(R.string.auto_close_idle),
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }

        Spacer(Modifier.height(20.dp))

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
                colors = ButtonDefaults.buttonColors(
                    containerColor = AppleBlue,
                    contentColor = Color.White
                )
            ) {
                Text(stringResource(R.string.done), fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            }
        } else {
            OutlinedButton(
                onClick = onStop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(stringResource(R.string.cancel_session), fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            }
        }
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
    // How long QR 1 has been on screen, to nudge the 2.4 GHz escape link.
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
    StepCapsule(
        if (stage == QrStage.WIFI) stringResource(R.string.step_wifi)
        else stringResource(R.string.step_link)
    )
    Spacer(Modifier.height(6.dp))
    StepProgress(stage)
    Spacer(Modifier.height(10.dp))
    AnimatedContent(
        targetState = stage,
        transitionSpec = {
            val forward = targetState == QrStage.LINK
            val direction = if (forward) 1 else -1
            (fadeIn(tween(240)) + slideInHorizontally(tween(320)) { it * direction } +
                scaleIn(initialScale = 0.97f)) togetherWith
                (fadeOut(tween(150)) + slideOutHorizontally(tween(260)) { -it * direction })
        },
        label = "qr-stage"
    ) { current ->
        if (current == QrStage.WIFI) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                RoundedQrCode(
                    content = hotspotInfo.wifiQrPayload,
                    size = 195.dp,
                    modifier = Modifier.clickable { wifiDetailsOpen = true },
                    // A plain black-on-white QR, quiet zone of 4 modules:
                    // every Android and iOS scanner locks on it directly.
                    square = true,
                    margin = 4
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.scan_wifi_qr),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(6.dp))
                Surface(
                    onClick = { wifiDetailsOpen = true },
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.hotspot_credentials, hotspotInfo.ssid, hotspotInfo.password),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.after_connect_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center
                )
                TextButton(
                    onClick = onShowLink,
                    modifier = Modifier.heightIn(min = 44.dp)
                ) {
                    Text(stringResource(R.string.already_connected), style = MaterialTheme.typography.labelSmall)
                }
                if (BandStrategy.shows24GhzLink(hotspotInfo.band)) {
                    TextButton(
                        onClick = onUse24Ghz,
                        modifier = Modifier.heightIn(min = 44.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.use_24ghz),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (nudge24) FontWeight.Bold else FontWeight.Normal,
                            color = if (nudge24) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                            }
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
                QrWithCopy(content = serverUrl, size = 195.dp)
                Spacer(Modifier.height(10.dp))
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
                TextButton(
                    onClick = onShowWifi,
                    modifier = Modifier.heightIn(min = 44.dp)
                ) {
                    Text(stringResource(R.string.back_to_wifi_qr_short), style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

/** The Wi-Fi QR can fail to scan: the same details, readable and copyable, plus the next step. */
@Composable
private fun WifiDetailsDialog(
    ssid: String,
    password: String,
    onContinue: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(stringResource(R.string.hotspot_dialog_title), fontWeight = FontWeight.Bold)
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
            Button(onClick = onContinue) { Text(stringResource(R.string.continue_to_link_qr)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) }
        },
        shape = RoundedCornerShape(24.dp)
    )
}

/** One labelled value with its own copy button. */
@Composable
private fun CopyDetailRow(label: String, value: String) {
    val clipboard = LocalClipboardManager.current
    val haptic = LocalHapticFeedback.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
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
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
            IconButton(
                onClick = {
                    clipboard.setText(AnnotatedString(value))
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                }
            ) {
                Icon(
                    imageVector = Icons.Rounded.ContentCopy,
                    contentDescription = stringResource(R.string.copy_label, label),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

/** Two or three short ticks: no VIBRATE permission, just the view's feedback. */
private fun tapHaptics(view: View) {
    view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
    view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        view.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
    } else {
        view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
    }
}

/** One quiet line about tapping the phone, only when the device has NFC. */
@Composable
private fun NfcHint() {
    val context = LocalContext.current
    val adapter = remember(context) { NfcSupport.adapter(context) } ?: return
    Spacer(Modifier.height(4.dp))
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

/** The 1·2 / 2·2 progress bar under the step capsule, filled smoothly. */
@Composable
private fun StepProgress(stage: QrStage) {
    val filled by animateFloatAsState(
        targetValue = if (stage == QrStage.WIFI) 0.5f else 1f,
        animationSpec = AirBridgeMotion.snappy(),
        label = "step-progress"
    )
    Box(
        modifier = Modifier
            .width(96.dp)
            .height(4.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Box(
            modifier = Modifier
                .fillMaxHeight()
                .fillMaxWidth(filled)
                .clip(RoundedCornerShape(999.dp))
                .background(MaterialTheme.colorScheme.primary)
        )
    }
}

@Composable
private fun StepCapsule(text: String) {    Surface(
        shape = RoundedCornerShape(999.dp),
        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.primary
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
                .clip(RoundedCornerShape(999.dp))
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.10f))
                .border(
                    0.8.dp,
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.30f),
                    RoundedCornerShape(999.dp)
                )
                .clickable {
                    clipboard.setText(AnnotatedString(url))
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    copied = true
                }
                .heightIn(min = 48.dp)
                .padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = url,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f, fill = false)
            )
            Spacer(Modifier.width(6.dp))
            AnimatedContent(
                targetState = copied,
                transitionSpec = {
                    (fadeIn(tween(160)) + scaleIn(initialScale = 0.7f)) togetherWith fadeOut(tween(120))
                },
                label = "copy-morph"
            ) { done ->
                Icon(
                    imageVector = if (done) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                    contentDescription = if (done) stringResource(R.string.copied) else stringResource(R.string.copy_link),
                    tint = if (done) AppleGreen else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
        if (copied) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.link_copied),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun SwitchPill(text: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier.heightIn(min = 48.dp),
        shape = RoundedCornerShape(999.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = "$text ›",
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                style = MaterialTheme.typography.labelMedium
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
        icon = {
            Icon(
                imageVector = Icons.Rounded.Smartphone,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(34.dp)
            )
        },
        title = {
            Text(
                text = stringResource(R.string.incoming_share_title, request.senderName),
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
        },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(R.string.incoming_share_summary, request.files.size, formatFileSize(request.totalSize)),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(8.dp))
                request.files.take(4).forEach { f ->
                    Text(
                        text = stringResource(R.string.file_line, f.name, formatFileSize(f.size)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (request.files.size > 4) {
                    Text(
                        text = stringResource(R.string.more_files, request.files.size - 4),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onDecline,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = AppleRed)
            ) {
                Text(stringResource(R.string.decline))
            }
        },
        confirmButton = {
            Button(onClick = onAccept) {
                Text(stringResource(R.string.accept))
            }
        },
        shape = RoundedCornerShape(26.dp)
    )
}
