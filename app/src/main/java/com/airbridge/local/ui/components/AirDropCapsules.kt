package com.airbridge.local.ui.components

import android.graphics.BitmapFactory
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.InsertDriveFile
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.airbridge.local.R
import com.airbridge.local.model.SharedFileItem
import com.airbridge.local.model.TransferMode
import com.airbridge.local.model.TransferUiState
import com.airbridge.local.storage.FileResolver
import com.airbridge.local.ui.theme.AbTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val CapsuleBg = Color(0xFF0A0A0C)
private val CapsuleSubtitle = Color(0xFFAEAEB2)
private val CapsuleDeclineBg = Color(0xFF2C2C2E)
private val CapsuleMint = Color(0xFF3DDC97)
private val CapsuleAcceptDarkBg = Color(0xFF0A3D2E)
private val CapsuleAcceptLightBg = Color(0xFF007A55)

/** Compact open-source 3-arc AirBridge wave glyph matching AirDrop capsule proportions. */
@Composable
fun AirBridgeWaveGlyph(
    tint: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        if (!size.width.isFinite() || !size.height.isFinite() || size.minDimension <= 0f) return@Canvas
        val w = size.width
        val h = size.height
        val stroke = (size.minDimension * 0.12f).coerceAtLeast(1.1.dp.toPx())
        val cx = w * 0.5f
        val cy = h * 0.56f
        val radii = floatArrayOf(0.24f, 0.42f)
        for (factor in radii) {
            val r = size.minDimension * factor
            drawArc(
                color = tint,
                startAngle = 140f,
                sweepAngle = 260f,
                useCenter = false,
                topLeft = Offset(cx - r, cy - r),
                size = Size(r * 2f, r * 2f),
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
        }
        drawCircle(
            color = tint,
            radius = size.minDimension * 0.09f,
            center = Offset(cx, cy)
        )
    }
}

/** Resolves localized singular/plural media or generic file count label for approval subtitles. */
@Composable
fun formatApprovalCountLabel(count: Int, mimeTypes: List<String>): String {
    val safeCount = count.coerceAtLeast(0)
    val allImages = mimeTypes.isNotEmpty() && mimeTypes.all { it.startsWith("image/", ignoreCase = true) }
    val allVideos = mimeTypes.isNotEmpty() && mimeTypes.all { it.startsWith("video/", ignoreCase = true) }
    return when {
        allImages && safeCount == 1 -> stringResource(R.string.approval_count_photo_one)
        allImages -> stringResource(R.string.approval_count_photos, safeCount)
        allVideos && safeCount == 1 -> stringResource(R.string.approval_count_video_one)
        allVideos -> stringResource(R.string.approval_count_videos, safeCount)
        safeCount == 1 -> stringResource(R.string.approval_count_file_one)
        else -> stringResource(R.string.approval_count_files, safeCount)
    }
}

@Composable
private fun rememberPreviewBitmap(file: SharedFileItem?): ImageBitmap? {
    val context = LocalContext.current
    val bitmap by produceState<ImageBitmap?>(initialValue = null, key1 = file?.id, key2 = file?.hasThumb) {
        value = if (file != null && file.hasThumb) {
            withContext(Dispatchers.IO) {
                runCatching {
                    val bytes = FileResolver.generatePreviewThumbnail(context, file) ?: return@runCatching null
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                }.getOrNull()
            }
        } else {
            null
        }
    }
    return bitmap
}

private fun previewIconForMime(mimeType: String?) = when {
    mimeType?.startsWith("image/", ignoreCase = true) == true -> Icons.Outlined.Image
    mimeType?.startsWith("video/", ignoreCase = true) == true -> Icons.Outlined.Videocam
    else -> Icons.AutoMirrored.Rounded.InsertDriveFile
}

private fun Modifier.capsuleRim(shape: RoundedCornerShape): Modifier = this.border(
    width = 0.5.dp,
    brush = Brush.verticalGradient(
        listOf(Color.White.copy(alpha = 0.18f), Color.White.copy(alpha = 0.04f))
    ),
    shape = shape
)

/**
 * Top-edge AirDrop approval capsule (Dynamic Island geometry) replacing centered alert dialogs
 * for both incoming Receive approvals and shared Wi-Fi Send approvals.
 */
@Composable
fun AirDropApprovalCapsule(
    visible: Boolean,
    subtitle: String,
    previewFile: SharedFileItem?,
    fallbackMimeType: String?,
    onDecline: () -> Unit,
    onAccept: () -> Unit,
    modifier: Modifier = Modifier
) {
    val reduceMotion = AbTheme.accessibility.reduceMotion
    val isDark = AbTheme.isDark
    val view = LocalView.current
    val shape = remember { RoundedCornerShape(36.dp) }
    val thumbShape = remember { RoundedCornerShape(14.dp) }
    val thumb = rememberPreviewBitmap(if (visible) previewFile else null)

    val enterAnim = if (reduceMotion) {
        fadeIn(tween(140))
    } else {
        slideInVertically(
            animationSpec = spring(dampingRatio = 0.80f, stiffness = 380f),
            initialOffsetY = { -it - 32 }
        ) + scaleIn(
            animationSpec = spring(dampingRatio = 0.80f, stiffness = 380f),
            initialScale = 0.88f,
            transformOrigin = TransformOrigin(0.5f, 0f)
        ) + fadeIn(tween(140))
    }
    val exitAnim = if (reduceMotion) {
        fadeOut(tween(120))
    } else {
        slideOutVertically(
            animationSpec = spring(dampingRatio = 0.90f, stiffness = 420f),
            targetOffsetY = { -it - 32 }
        ) + scaleOut(
            animationSpec = tween(160),
            targetScale = 0.92f,
            transformOrigin = TransformOrigin(0.5f, 0f)
        ) + fadeOut(tween(140))
    }

    AnimatedVisibility(
        visible = visible,
        enter = enterAnim,
        exit = exitAnim,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .padding(top = 6.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(
                    elevation = 24.dp,
                    shape = shape,
                    ambientColor = Color.Black.copy(alpha = 0.42f),
                    spotColor = Color.Black.copy(alpha = 0.50f)
                )
                .clip(shape)
                .background(CapsuleBg, shape)
                .capsuleRim(shape)
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        AirBridgeWaveGlyph(
                            tint = CapsuleMint,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "AirBridge",
                            style = AbTheme.type.subhead.copy(
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = Color.White,
                            maxLines = 1
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = subtitle,
                        style = AbTheme.type.footnote.copy(
                            fontSize = 13.5.sp,
                            lineHeight = 18.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = CapsuleSubtitle,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(12.dp))
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(thumbShape)
                        .background(Color(0xFF1C1C1E))
                        .border(0.5.dp, Color.White.copy(alpha = 0.14f), thumbShape),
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
                            imageVector = previewIconForMime(previewFile?.mimeType ?: fallbackMimeType),
                            contentDescription = null,
                            tint = CapsuleSubtitle,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val declineInteraction = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                        .pressScale(declineInteraction, pressedScale = 0.96f)
                        .clip(CircleShape)
                        .background(CapsuleDeclineBg)
                        .clickable(
                            interactionSource = declineInteraction,
                            indication = null,
                            role = Role.Button,
                            onClick = {
                                AbHaptics.reject(view)
                                onDecline()
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.decline),
                        style = AbTheme.type.subhead.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = Color.White,
                        maxLines = 1
                    )
                }

                val acceptInteraction = remember { MutableInteractionSource() }
                val acceptBg = if (isDark) CapsuleAcceptDarkBg else CapsuleAcceptLightBg
                val acceptFg = if (isDark) CapsuleMint else Color.White
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(46.dp)
                        .pressScale(acceptInteraction, pressedScale = 0.96f)
                        .clip(CircleShape)
                        .background(acceptBg)
                        .clickable(
                            interactionSource = acceptInteraction,
                            indication = null,
                            role = Role.Button,
                            onClick = {
                                AbHaptics.confirm(view)
                                onAccept()
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.accept),
                        style = AbTheme.type.subhead.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = acceptFg,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

/**
 * Top-edge compact progress capsule shown over Home while an active transfer is minimized.
 * Tapping the capsule expands [TransferFullView]; tapping the progress ring prompts cancel.
 */
@Composable
fun MiniTransferCapsule(
    visible: Boolean,
    state: TransferUiState,
    onExpand: () -> Unit,
    onRequestCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    val reduceMotion = AbTheme.accessibility.reduceMotion
    val view = LocalView.current
    val shape = remember { RoundedCornerShape(32.dp) }
    val thumbShape = remember { RoundedCornerShape(10.dp) }
    val activeFile = remember(state.filesToSend, state.currentFileName) {
        state.filesToSend.firstOrNull { it.name == state.currentFileName }
            ?: state.filesToSend.firstOrNull()
    }
    val thumb = rememberPreviewBitmap(if (visible) activeFile else null)
    val expandDesc = stringResource(R.string.mini_transfer_expand_desc)
    val stopDesc = stringResource(R.string.a11y_stop_file)
    val isSending = state.mode == TransferMode.SEND
    val pct = (state.progressFraction * 100f).toInt().coerceIn(0, 100)
    val statusText = if (state.speedBytesPerSec > 0L) {
        val (num, unit) = speedParts(state.speedBytesPerSec)
        stringResource(
            if (isSending) R.string.mini_transfer_sending_speed else R.string.mini_transfer_receiving_speed,
            state.peerDeviceName,
            "$num $unit"
        )
    } else {
        stringResource(
            if (isSending) R.string.mini_transfer_sending_pct else R.string.mini_transfer_receiving_pct,
            state.peerDeviceName,
            pct
        )
    }

    val enterAnim = if (reduceMotion) {
        fadeIn(tween(140))
    } else {
        slideInVertically(
            animationSpec = spring(dampingRatio = 0.80f, stiffness = 380f),
            initialOffsetY = { -it - 28 }
        ) + scaleIn(
            animationSpec = spring(dampingRatio = 0.80f, stiffness = 380f),
            initialScale = 0.90f,
            transformOrigin = TransformOrigin(0.5f, 0f)
        ) + fadeIn(tween(140))
    }
    val exitAnim = if (reduceMotion) {
        fadeOut(tween(120))
    } else {
        slideOutVertically(
            animationSpec = spring(dampingRatio = 0.90f, stiffness = 420f),
            targetOffsetY = { -it - 28 }
        ) + scaleOut(
            animationSpec = tween(150),
            targetScale = 0.92f,
            transformOrigin = TransformOrigin(0.5f, 0f)
        ) + fadeOut(tween(120))
    }

    AnimatedVisibility(
        visible = visible,
        enter = enterAnim,
        exit = exitAnim,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .padding(top = 6.dp)
    ) {
        val capsuleInteraction = remember { MutableInteractionSource() }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(
                    elevation = 20.dp,
                    shape = shape,
                    ambientColor = Color.Black.copy(alpha = 0.40f),
                    spotColor = Color.Black.copy(alpha = 0.46f)
                )
                .pressScale(capsuleInteraction, pressedScale = 0.98f)
                .clip(shape)
                .background(CapsuleBg, shape)
                .capsuleRim(shape)
                .semantics { contentDescription = expandDesc }
                .clickable(
                    interactionSource = capsuleInteraction,
                    indication = null,
                    role = Role.Button,
                    onClick = {
                        AbHaptics.press(view)
                        onExpand()
                    }
                )
                .padding(start = 12.dp, end = 8.dp, top = 9.dp, bottom = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.size(width = 44.dp, height = 42.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(thumbShape)
                        .background(Color(0xFF1C1C1E))
                        .border(0.5.dp, Color.White.copy(alpha = 0.14f), thumbShape),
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
                            imageVector = previewIconForMime(activeFile?.mimeType),
                            contentDescription = null,
                            tint = CapsuleSubtitle,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(16.dp)
                        .clip(CircleShape)
                        .background(CapsuleAcceptLightBg)
                        .border(1.5.dp, CapsuleBg, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    AirBridgeWaveGlyph(tint = Color.White, modifier = Modifier.size(9.dp))
                }
            }

            Spacer(Modifier.width(10.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "AirBridge",
                    style = AbTheme.type.subhead.copy(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = Color.White,
                    maxLines = 1
                )
                Text(
                    text = statusText,
                    style = AbTheme.type.footnote.copy(
                        fontSize = 12.5.sp,
                        fontFeatureSettings = "tnum"
                    ),
                    color = CapsuleSubtitle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.width(6.dp))

            val clampedProgress = if (state.progressFraction.isFinite()) {
                state.progressFraction.coerceIn(0f, 1f)
            } else {
                0f
            }
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .semantics { contentDescription = stopDesc }
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        role = Role.Button,
                        onClick = {
                            AbHaptics.press(view)
                            onRequestCancel()
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.size(32.dp)) {
                    val strokePx = 3.dp.toPx()
                    val inset = strokePx / 2f
                    val arcSize = Size(
                        (size.width - strokePx).coerceAtLeast(0f),
                        (size.height - strokePx).coerceAtLeast(0f)
                    )
                    drawArc(
                        color = Color.White.copy(alpha = 0.16f),
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = strokePx)
                    )
                    drawArc(
                        color = CapsuleMint,
                        startAngle = -90f,
                        sweepAngle = maxOf(14f, clampedProgress * 360f),
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round)
                    )
                    val sq = 9.dp.toPx()
                    drawRoundRect(
                        color = CapsuleMint,
                        topLeft = Offset((size.width - sq) / 2f, (size.height - sq) / 2f),
                        size = Size(sq, sq),
                        cornerRadius = CornerRadius(2.5.dp.toPx(), 2.5.dp.toPx())
                    )
                }
            }
        }
    }
}
