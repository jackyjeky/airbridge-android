package com.airbridge.local.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.airbridge.local.model.HotspotInfo
import com.airbridge.local.model.IncomingTransferRequest
import com.airbridge.local.model.TransferPhase
import com.airbridge.local.model.TransferUiState
import com.airbridge.local.model.formatFileSize
import com.airbridge.local.service.TransferController
import com.airbridge.local.ui.theme.AppleGreen
import com.airbridge.local.ui.theme.AppleRed
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel

@Composable
fun AirDropRadarRing(
    phase: TransferPhase,
    progress: Float,
    speedBytesPerSec: Long,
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
            animation = tween(1800, delayMillis = 900, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulse2"
    )
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(180),
        label = "progress"
    )

    Box(
        modifier = modifier.size(148.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(148.dp)) {
            val center = Offset(size.width / 2f, size.height / 2f)
            val maxR = size.minDimension / 2f

            if (phase == TransferPhase.WAITING_CONNECTION || phase == TransferPhase.STARTING || phase == TransferPhase.WAITING_APPROVAL) {
                listOf(pulse1, pulse2).forEach { p ->
                    drawCircle(
                        color = primary.copy(alpha = (1f - p) * 0.38f),
                        radius = maxR * (0.35f + p * 0.65f),
                        center = center,
                        style = Stroke(width = 4.dp.toPx())
                    )
                }
            }

            if (phase == TransferPhase.TRANSFERRING || phase == TransferPhase.COMPLETED) {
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
                    color = if (phase == TransferPhase.COMPLETED) AppleGreen else primary,
                    startAngle = -90f,
                    sweepAngle = 360f * if (phase == TransferPhase.COMPLETED) 1f else animatedProgress,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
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
                        TransferPhase.COMPLETED -> AppleGreen.copy(alpha = 0.16f)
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
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = primary
                        )
                        if (speedBytesPerSec > 0L) {
                            Text(
                                text = "${formatFileSize(speedBytesPerSec)}/s",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                TransferPhase.COMPLETED -> {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Selesai",
                        tint = AppleGreen,
                        modifier = Modifier.size(44.dp)
                    )
                }
                TransferPhase.DECLINED, TransferPhase.ERROR -> {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Gagal",
                        tint = AppleRed,
                        modifier = Modifier.size(40.dp)
                    )
                }
                else -> {
                    Icon(
                        imageVector = Icons.Rounded.WifiTethering,
                        contentDescription = "Radar",
                        tint = primary,
                        modifier = Modifier.size(40.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun RoundedQrCode(
    content: String,
    size: Dp = 210.dp,
    modifier: Modifier = Modifier
) {
    val matrix = remember(content) {
        val hints = mapOf(
            EncodeHintType.MARGIN to 1,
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
            val dotColor = Color(0xFF0F172A)

            for (y in 0 until rows) {
                for (x in 0 until cols) {
                    if (matrix.get(x, y)) {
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

@Composable
fun ActiveSessionPanel(
    state: TransferUiState,
    onStop: () -> Unit,
    onSwitchToHotspot: () -> Unit,
    onSwitchToWifi: () -> Unit,
    onAddFiles: () -> Unit,
    onAddText: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var qrStep by remember(state.isUsingHotspot, state.serverUrl) {
        mutableIntStateOf(if (state.isUsingHotspot) 1 else 2)
    }
    // A connected device folds the QR away; it can always be shown again.
    var showQr by remember(state.peerConnected, state.phase) {
        mutableStateOf(!state.peerConnected)
    }
    var textOpen by remember { mutableStateOf(false) }
    var roomText by remember { mutableStateOf("") }

    val haptic = LocalHapticFeedback.current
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

    // QR 1 -> QR 2 by itself once a device appears on the hotspot, best effort:
    // a light TCP probe of the subnet, no blind timer.
    LaunchedEffect(state.phase, state.isUsingHotspot, qrStep, state.serverUrl) {
        val url = state.serverUrl
        if (state.phase == TransferPhase.WAITING_CONNECTION &&
            state.isUsingHotspot && qrStep == 1 && url != null
        ) {
            TransferController.probeHotspotPeer(url) { qrStep = 2 }
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AirDropRadarRing(
            phase = state.phase,
            progress = state.progressFraction,
            speedBytesPerSec = state.speedBytesPerSec
        )

        Spacer(Modifier.height(12.dp))

        Text(
            text = state.statusMessage.ifBlank { "Menunggu perangkat..." },
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center
        )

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
                        text = "${state.peerDeviceName} terhubung",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = AppleGreen
                    )
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Lanjut di browser perangkat: pilih file untuk dikirim, atau unduh file dari Android.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }

        if (state.phase == TransferPhase.TRANSFERRING && state.totalBytes > 0L) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = "${formatFileSize(state.bytesTransferred)} / ${formatFileSize(state.totalBytes)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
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

        if (state.phase == TransferPhase.WAITING_CONNECTION && state.serverUrl != null) {
            Spacer(Modifier.height(16.dp))

            if (state.pinRequired && state.sessionPin.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)
                ) {
                    Text(
                        text = "PIN: ${state.sessionPin}",
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(Modifier.height(10.dp))
            }

            if (showQr) {
                if (state.isUsingHotspot && state.hotspotInfo != null) {
                    HotspotStepSwitcher(
                        step = qrStep,
                        hotspotInfo = state.hotspotInfo,
                        serverUrl = state.serverUrl,
                        canReturnToWifi = state.canReturnToWifi,
                        onSelectStep = { qrStep = it },
                        onSwitchToWifi = onSwitchToWifi
                    )
                } else {
                    RoundedQrCode(content = state.serverUrl, size = 200.dp)
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = "Scan QR dengan kamera atau buka URL di browser",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = state.serverUrl,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Medium
                    )
                    TextButton(onClick = onSwitchToHotspot) {
                        Text(
                            text = "Perangkat beda Wi-Fi / gagal buka? Beralih ke Hotspot Offline",
                            style = MaterialTheme.typography.labelSmall,
                            textAlign = TextAlign.Center
                        )
                    }
                }
                if (state.peerConnected) {
                    TextButton(onClick = { showQr = false }) {
                        Text("Sembunyikan QR", style = MaterialTheme.typography.labelSmall)
                    }
                }
            } else {
                TextButton(onClick = { showQr = true }) {
                    Text("Tampilkan QR lagi", style = MaterialTheme.typography.labelSmall)
                }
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
        }

        if (state.peerConnected) {
            Spacer(Modifier.height(12.dp))
            Text(
                text = "Ruang sesi dua arah • tetap terbuka sampai ditutup",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(onClick = onAddFiles, modifier = Modifier.weight(1f)) {
                    Text("+ Kirim File")
                }
                OutlinedButton(onClick = { textOpen = !textOpen }, modifier = Modifier.weight(1f)) {
                    Text("+ Kirim Teks")
                }
            }
            if (textOpen) {
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = roomText,
                    onValueChange = { roomText = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Teks atau link...") },
                    maxLines = 3,
                    shape = RoundedCornerShape(12.dp)
                )
                Spacer(Modifier.height(6.dp))
                Button(
                    onClick = {
                        val note = roomText.trim()
                        if (note.isNotEmpty()) {
                            onAddText(note)
                            roomText = ""
                            textOpen = false
                        }
                    },
                    enabled = roomText.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Kirim")
                }
            }
        }

        Spacer(Modifier.height(20.dp))

        OutlinedButton(
            onClick = onStop,
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp),
            shape = RoundedCornerShape(16.dp)
        ) {
            Text(
                text = when {
                    state.peerConnected -> "Tutup Sesi"
                    state.phase == TransferPhase.COMPLETED -> "Selesai"
                    else -> "Batalkan Sesi"
                },
                fontWeight = FontWeight.SemiBold,
                fontSize = 15.sp
            )
        }
    }
}

@Composable
private fun HotspotStepSwitcher(
    step: Int,
    hotspotInfo: HotspotInfo,
    serverUrl: String,
    canReturnToWifi: Boolean,
    onSelectStep: (Int) -> Unit,
    onSwitchToWifi: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        StepPill(
            selected = step == 1,
            icon = Icons.Rounded.Wifi,
            label = "1. Konek Wi-Fi",
            onClick = { onSelectStep(1) },
            modifier = Modifier.weight(1f)
        )
        StepPill(
            selected = step == 2,
            icon = Icons.Rounded.QrCode2,
            label = "2. Buka Browser",
            onClick = { onSelectStep(2) },
            modifier = Modifier.weight(1f)
        )
    }

    Spacer(Modifier.height(14.dp))

    if (step == 1) {
        RoundedQrCode(content = hotspotInfo.wifiQrPayload, size = 195.dp)
        Spacer(Modifier.height(10.dp))
        Text(
            text = "Langkah 1: Scan QR Wi-Fi di perangkat tujuan",
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center
        )
        Text(
            text = "SSID: ${hotspotInfo.ssid}  •  Pass: ${hotspotInfo.password}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(10.dp))
        Button(
            onClick = { onSelectStep(2) },
            shape = RoundedCornerShape(14.dp)
        ) {
            Text("Perangkat Sudah Konek → Lanjut QR 2")
        }
        if (canReturnToWifi) {
            TextButton(onClick = onSwitchToWifi) {
                Text("Kembali ke Wi-Fi (1 QR)", style = MaterialTheme.typography.labelSmall)
            }
        }
    } else {
        RoundedQrCode(content = serverUrl, size = 195.dp)
        Spacer(Modifier.height(10.dp))
        Text(
            text = "Langkah 2: Scan QR ini di perangkat tujuan untuk membuka halaman AirBridge di browser",
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            textAlign = TextAlign.Center
        )
        Text(
            text = serverUrl,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
private fun StepPill(
    selected: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(38.dp),
        shape = RoundedCornerShape(10.dp),
        color = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
        shadowElevation = if (selected) 2.dp else 0.dp
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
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
                text = "${request.senderName} ingin berbagi",
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
        },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "${request.files.size} file • ${formatFileSize(request.totalSize)}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(8.dp))
                request.files.take(4).forEach { f ->
                    Text(
                        text = "• ${f.name} (${formatFileSize(f.size)})",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (request.files.size > 4) {
                    Text(
                        text = "... dan ${request.files.size - 4} file lainnya",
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
                Text("Tolak")
            }
        },
        confirmButton = {
            Button(onClick = onAccept) {
                Text("Terima")
            }
        },
        shape = RoundedCornerShape(26.dp)
    )
}
