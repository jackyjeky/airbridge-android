package com.airbridge.local.ui.components

import android.os.Build
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.graphics.shapes.CornerRounding
import androidx.graphics.shapes.RoundedPolygon
import androidx.graphics.shapes.toPath
import com.airbridge.local.ui.theme.AbTheme
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import kotlin.math.min
import kotlin.math.roundToInt

/** Radius tokens aligned with AirBridge-DESIGN.md v1.3 Section 2.3. */
object AbRadius {
    val xs = 9.dp
    val sm = 12.dp
    val md = 16.dp
    val lg = 24.dp
    val xl = 38.dp
    val full = 999.dp

    /** Concentric corner geometry: R_inner = max(8, R_outer - padding). */
    fun concentric(outer: Dp, padding: Dp): Dp = maxOf(8.dp, outer - padding)
}

/**
 * Continuous-corner squircle built with `androidx.graphics:graphics-shapes`
 * (`smoothing = 0.6f`), matching Apple HIG continuous curvature.
 */
class SquircleShape(
    private val topStart: Dp,
    private val topEnd: Dp = topStart,
    private val bottomEnd: Dp = topStart,
    private val bottomStart: Dp = topStart,
    private val smoothing: Float = 0.6f
) : Shape {
    constructor(radius: Dp, smoothing: Float = 0.6f) : this(
        topStart = radius,
        topEnd = radius,
        bottomEnd = radius,
        bottomStart = radius,
        smoothing = smoothing
    )

    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        if (!size.width.isFinite() || !size.height.isFinite() || size.width <= 0f || size.height <= 0f) {
            return Outline.Rectangle(androidx.compose.ui.geometry.Rect.Zero)
        }
        val maxR = min(size.width, size.height) / 2f
        val tl = with(density) { topStart.toPx() }.let { if (it.isFinite()) it.coerceIn(0f, maxR) else 0f }
        val tr = with(density) { topEnd.toPx() }.let { if (it.isFinite()) it.coerceIn(0f, maxR) else 0f }
        val br = with(density) { bottomEnd.toPx() }.let { if (it.isFinite()) it.coerceIn(0f, maxR) else 0f }
        val bl = with(density) { bottomStart.toPx() }.let { if (it.isFinite()) it.coerceIn(0f, maxR) else 0f }

        if (tl <= 0f && tr <= 0f && br <= 0f && bl <= 0f) {
            return Outline.Rectangle(androidx.compose.ui.geometry.Rect(0f, 0f, size.width, size.height))
        }

        val vertices = floatArrayOf(
            0f, 0f,
            size.width, 0f,
            size.width, size.height,
            0f, size.height
        )
        val roundings = listOf(
            CornerRounding(tl, smoothing = if (tl > 0f) smoothing else 0f),
            CornerRounding(tr, smoothing = if (tr > 0f) smoothing else 0f),
            CornerRounding(br, smoothing = if (br > 0f) smoothing else 0f),
            CornerRounding(bl, smoothing = if (bl > 0f) smoothing else 0f)
        )
        return runCatching {
            val path = RoundedPolygon(vertices = vertices, perVertexRounding = roundings)
                .toPath()
                .asComposePath()
            Outline.Generic(path)
        }.getOrElse {
            Outline.Rounded(
                androidx.compose.ui.geometry.RoundRect(
                    left = 0f,
                    top = 0f,
                    right = size.width,
                    bottom = size.height,
                    topLeftCornerRadius = CornerRadius(tl),
                    topRightCornerRadius = CornerRadius(tr),
                    bottomRightCornerRadius = CornerRadius(br),
                    bottomLeftCornerRadius = CornerRadius(bl)
                )
            )
        }
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is SquircleShape) return false
        return topStart == other.topStart &&
            topEnd == other.topEnd &&
            bottomEnd == other.bottomEnd &&
            bottomStart == other.bottomStart &&
            smoothing == other.smoothing
    }

    override fun hashCode(): Int {
        var result = topStart.hashCode()
        result = 31 * result + topEnd.hashCode()
        result = 31 * result + bottomEnd.hashCode()
        result = 31 * result + bottomStart.hashCode()
        result = 31 * result + smoothing.hashCode()
        return result
    }
}

/**
 * L2/L3 Liquid Glass modifier using Haze 1.2.1 on Android 12+ when Reduce Transparency
 * is off, falling back to solid `surface` alpha `0.97` with a `0.5dp` divider.
 * Never apply to L1 content cards, list rows, or QR backgrounds.
 */
@Composable
fun Modifier.abGlassSurface(
    hazeState: HazeState?,
    shape: Shape,
    isL3: Boolean = false,
    accentTint: Boolean = false,
    showRim: Boolean = true
): Modifier {
    val colors = AbTheme.colors
    val useBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
        !AbTheme.accessibility.reduceTransparency &&
        hazeState != null

    val tintColor = if (accentTint) {
        colors.accent.copy(alpha = if (AbTheme.isDark) 0.86f else 0.90f)
    } else {
        colors.glass
    }

    val base = if (useBlur) {
        val style = HazeStyle(
            backgroundColor = colors.surface,
            tints = listOf(HazeTint(tintColor)),
            blurRadius = if (isL3) 32.dp else 24.dp,
            noiseFactor = 0.02f,
            fallbackTint = HazeTint(colors.surface.copy(alpha = 0.97f))
        )
        this
            .clip(shape)
            .hazeEffect(state = hazeState!!, style = style)
    } else {
        val fallbackFill = if (accentTint) {
            colors.accent
        } else {
            colors.surface.copy(alpha = 0.97f)
        }
        this
            .clip(shape)
            .background(fallbackFill, shape)
    }

    return if (showRim) {
        val borderColor = when {
            accentTint -> Color.White.copy(alpha = 0.24f)
            useBlur -> colors.rim
            else -> colors.separator
        }
        base.border(0.5.dp, borderColor, shape)
    } else {
        base
    }
}

/** L1 solid inset grouped container (r-lg 24dp, zero blur, zero border, subtle light shadow). */
@Composable
fun AbInsetGroupedCard(
    modifier: Modifier = Modifier,
    radius: Dp = AbRadius.lg,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = remember(radius) { SquircleShape(radius) }
    val colors = AbTheme.colors
    val shadowMod = if (!AbTheme.isDark) {
        Modifier.shadow(
            elevation = 1.dp,
            shape = shape,
            ambientColor = Color.Black.copy(alpha = 0.06f),
            spotColor = Color.Black.copy(alpha = 0.04f)
        )
    } else {
        Modifier
    }
    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(shadowMod)
            .clip(shape)
            .background(colors.surface, shape),
        content = content
    )
}

/** Text-aligned 0.5dp separator inside inset grouped lists. */
@Composable
fun AbInsetDivider(startPadding: Dp = 64.dp) {
    HorizontalDivider(
        modifier = Modifier.padding(start = startPadding),
        thickness = 0.5.dp,
        color = AbTheme.colors.separator
    )
}

/** Standard 32dp circular close button with 48dp touch target. */
@Composable
fun AbCloseButton(
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .size(48.dp)
            .semantics { this.contentDescription = contentDescription }
            .pressScale(interaction, pressedScale = 0.90f)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = {
                    AbHaptics.press(view)
                    onClick()
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(32.dp)
                .clip(CircleShape)
                .background(AbTheme.colors.fill),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = null,
                tint = AbTheme.colors.label,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

/**
 * Filled tonal elevated surface with a 0.5dp top-weighted specular hairline rim.
 * Replaces hollow Material Outlined styling for pills, icon circles, and avatar discs.
 */
@Composable
fun Modifier.abTonalSurface(
    shape: Shape,
    fill: Color = Color.Unspecified
): Modifier {
    val colors = AbTheme.colors
    val resolvedFill = if (fill != Color.Unspecified) fill else colors.surface
    val topRim = if (AbTheme.isDark) Color.White.copy(alpha = 0.14f) else Color.White.copy(alpha = 0.85f)
    val bottomRim = if (AbTheme.isDark) Color.White.copy(alpha = 0.03f) else Color.Black.copy(alpha = 0.07f)
    return this
        .clip(shape)
        .background(resolvedFill, shape)
        .border(
            width = 0.5.dp,
            brush = Brush.verticalGradient(listOf(topRim, bottomRim)),
            shape = shape
        )
}

/** 38dp filled tonal circular icon button with a 48dp touch target and 0.5dp specular rim. */
@Composable
fun AbGlassCircleIconButton(
    @Suppress("UNUSED_PARAMETER") hazeState: HazeState? = null,
    icon: ImageVector,
    contentDescription: String,
    hasBadge: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    val interaction = remember { MutableInteractionSource() }
    val colors = AbTheme.colors
    Box(
        modifier = modifier
            .size(48.dp)
            .semantics { this.contentDescription = contentDescription }
            .pressScale(interaction, pressedScale = 0.90f)
            .clickable(
                interactionSource = interaction,
                indication = null,
                role = Role.Button,
                onClick = {
                    AbHaptics.press(view)
                    onClick()
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .abTonalSurface(shape = CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = colors.label,
                modifier = Modifier.size(19.dp)
            )
        }
        if (hasBadge) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = 6.dp, end = 6.dp)
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(colors.accent)
            )
        }
    }
}

/** Soft vertical Scroll Edge Effect gradient separating floating L2 chrome from L0/L1 content. */
@Composable
fun AbScrollEdgeFade(
    top: Boolean,
    height: Dp = 24.dp,
    modifier: Modifier = Modifier
) {
    val bg = AbTheme.colors.bg
    val brush = if (top) {
        Brush.verticalGradient(listOf(bg.copy(alpha = 0.94f), bg.copy(alpha = 0.0f)))
    } else {
        Brush.verticalGradient(listOf(bg.copy(alpha = 0.0f), bg.copy(alpha = 0.96f)))
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .background(brush)
    )
}

/**
 * iOS 26 style L3 glass confirmation alert with hairline action dividers.
 * Keeps destructive action colored in `ab.danger` and supports optional extra body content.
 */
@Composable
fun AbGlassAlertDialog(
    title: String,
    message: String? = null,
    confirmLabel: String,
    dismissLabel: String,
    destructive: Boolean = false,
    hazeState: HazeState? = null,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    extraContent: (@Composable ColumnScope.() -> Unit)? = null
) {
    val colors = AbTheme.colors
    val view = LocalView.current
    val shape = remember { SquircleShape(AbRadius.lg) }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 32.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = Modifier
                    .widthIn(max = 320.dp)
                    .fillMaxWidth()
                    .abGlassSurface(hazeState = hazeState, shape = shape, isL3 = true),
                shape = shape,
                color = Color.Transparent,
                border = BorderStroke(0.5.dp, colors.separator)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = title,
                            style = AbTheme.type.headline,
                            color = colors.label,
                            textAlign = TextAlign.Center
                        )
                        if (!message.isNullOrBlank()) {
                            Text(
                                text = message,
                                style = AbTheme.type.footnote,
                                color = colors.label2,
                                textAlign = TextAlign.Center
                            )
                        }
                        if (extraContent != null) {
                            extraContent()
                        }
                    }
                    HorizontalDivider(thickness = 0.5.dp, color = colors.separator)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clickable(role = Role.Button) {
                                    AbHaptics.press(view)
                                    onDismiss()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = dismissLabel,
                                style = AbTheme.type.headline.copy(fontWeight = FontWeight.Normal),
                                color = colors.label,
                                maxLines = 1
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(width = 0.5.dp, height = 48.dp)
                                .background(colors.separator)
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clickable(role = Role.Button) {
                                    if (destructive) AbHaptics.reject(view) else AbHaptics.confirm(view)
                                    onConfirm()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = confirmLabel,
                                style = AbTheme.type.headline,
                                color = if (destructive) colors.danger else colors.accent,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Thin-bezel modern smartphone silhouette drawn cleanly on Canvas
 * (`strokeWidth = 1.75.dp`, rounded body, subtle dynamic pill and home bar).
 */
@Composable
fun AbModernPhoneSilhouette(
    tint: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val strokePx = 1.75.dp.toPx()
        val bodyW = size.width * 0.62f
        val bodyH = size.height * 0.88f
        val left = (size.width - bodyW) / 2f
        val top = (size.height - bodyH) / 2f
        val corner = bodyW * 0.22f

        drawRoundRect(
            color = tint,
            topLeft = Offset(left, top),
            size = Size(bodyW, bodyH),
            cornerRadius = CornerRadius(corner, corner),
            style = Stroke(width = strokePx, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )

        // Dynamic pill accent near top edge
        val pillW = bodyW * 0.34f
        val pillH = maxOf(1.6.dp.toPx(), bodyH * 0.055f)
        drawRoundRect(
            color = tint.copy(alpha = 0.88f),
            topLeft = Offset(size.width / 2f - pillW / 2f, top + bodyH * 0.11f),
            size = Size(pillW, pillH),
            cornerRadius = CornerRadius(pillH / 2f, pillH / 2f)
        )

        // Subtle home indicator bar near bottom edge
        val barW = bodyW * 0.38f
        val barY = top + bodyH * 0.89f
        drawLine(
            color = tint.copy(alpha = 0.72f),
            start = Offset(size.width / 2f - barW / 2f, barY),
            end = Offset(size.width / 2f + barW / 2f, barY),
            strokeWidth = maxOf(1.25.dp.toPx(), strokePx * 0.8f),
            cap = StrokeCap.Round
        )
    }
}

/**
 * AirDrop-inspired device beacon: 88dp elevated tonal circular avatar with 0.5dp
 * top specular rim, thin modern smartphone silhouette, and dual alternating pulsing
 * halos behind (`scale 1.0 -> 1.78`, `alpha 0.26 -> 0`, `2200ms`, `1100ms` stagger).
 * Halos stay hidden when Reduce Motion is enabled.
 */
@Composable
fun AirDropDeviceBeacon(modifier: Modifier = Modifier) {
    val colors = AbTheme.colors
    val reduceMotion = AbTheme.accessibility.reduceMotion

    val p1: Float
    val p2: Float
    if (reduceMotion) {
        p1 = 0f
        p2 = 0f
    } else {
        val transition = rememberInfiniteTransition(label = "airdrop-beacon-halo")
        val phase by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "airdrop-beacon-phase"
        )
        p1 = phase
        p2 = (phase + 0.5f) % 1f
    }

    Box(
        modifier = modifier.size(164.dp),
        contentAlignment = Alignment.Center
    ) {
        if (!reduceMotion) {
            Canvas(modifier = Modifier.size(164.dp)) {
                val baseRadius = 44.dp.toPx()
                val ringColor = colors.accent
                val strokePx = 1.25.dp.toPx()
                for (p in floatArrayOf(p1, p2)) {
                    val scale = 1.0f + 0.78f * p
                    val alpha = 0.26f * (1f - p)
                    if (alpha > 0.005f) {
                        drawCircle(
                            color = ringColor.copy(alpha = alpha),
                            radius = baseRadius * scale,
                            style = Stroke(width = strokePx)
                        )
                    }
                }
            }
        }
        Box(
            modifier = Modifier
                .size(88.dp)
                .abTonalSurface(shape = CircleShape),
            contentAlignment = Alignment.Center
        ) {
            AbModernPhoneSilhouette(
                tint = colors.label,
                modifier = Modifier.size(34.dp)
            )
        }
    }
}

/** Crisp 20dp rounded arrow icon (`2dp` stroke) matching Inter SemiBold optical weight. */
@Composable
fun AbArrowIcon(
    up: Boolean,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier.size(20.dp)) {
        val stroke = 2.dp.toPx()
        val cx = size.width / 2f
        val topY = size.height * 0.22f
        val botY = size.height * 0.78f
        val wingX = size.width * 0.27f
        val wingY = size.height * 0.26f

        drawLine(
            color = tint,
            start = Offset(cx, topY),
            end = Offset(cx, botY),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )

        val head = Path().apply {
            if (up) {
                moveTo(cx - wingX, topY + wingY)
                lineTo(cx, topY)
                lineTo(cx + wingX, topY + wingY)
            } else {
                moveTo(cx - wingX, botY - wingY)
                lineTo(cx, botY)
                lineTo(cx + wingX, botY - wingY)
            }
        }
        drawPath(
            path = head,
            color = tint,
            style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round)
        )
    }
}

/**
 * Custom layout placing [deviceName] at dead optical horizontal center while
 * keeping the 14dp edit pencil visually 6dp to the right with a 44dp touch target.
 * Tapping the name triggers [onSecretTap] (5x quick tap = Self Diagnostics).
 */
@Composable
fun DeadCenterDeviceNameRow(
    deviceName: String,
    editContentDescription: String,
    onSecretTap: () -> Unit,
    onEditClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = AbTheme.colors
    val view = LocalView.current
    val nameInteraction = remember { MutableInteractionSource() }
    val editInteraction = remember { MutableInteractionSource() }

    Layout(
        modifier = modifier.fillMaxWidth(),
        content = {
            Text(
                text = deviceName,
                style = AbTheme.type.title1,
                color = colors.label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .clip(SquircleShape(AbRadius.sm))
                    .clickable(
                        interactionSource = nameInteraction,
                        indication = null,
                        onClick = onSecretTap
                    )
                    .padding(vertical = 4.dp)
            )
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .semantics { this.contentDescription = editContentDescription }
                    .pressScale(editInteraction, pressedScale = 0.88f)
                    .clickable(
                        interactionSource = editInteraction,
                        indication = null,
                        role = Role.Button,
                        onClick = {
                            AbHaptics.press(view)
                            onEditClick()
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Edit,
                    contentDescription = null,
                    tint = colors.label2,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    ) { measurables, constraints ->
        val editTouchPx = 44.dp.roundToPx()
        val editIconPx = 14.dp.roundToPx()
        val visualGapPx = 6.dp.roundToPx()
        // Symmetrical side reserve ensures long names still stay dead-centered.
        val sideReservePx = visualGapPx + editIconPx + (editTouchPx - editIconPx) / 2
        val maxTextWidth = (constraints.maxWidth - sideReservePx * 2).coerceAtLeast(0)

        val textPlaceable = measurables[0].measure(
            Constraints(
                minWidth = 0,
                maxWidth = maxTextWidth,
                minHeight = 0,
                maxHeight = constraints.maxHeight
            )
        )
        val editPlaceable = measurables[1].measure(
            Constraints.fixed(editTouchPx, editTouchPx)
        )

        val layoutWidth = if (constraints.hasBoundedWidth) {
            constraints.maxWidth
        } else {
            textPlaceable.width + sideReservePx * 2
        }
        val layoutHeight = maxOf(textPlaceable.height, editPlaceable.height)

        val textX = ((layoutWidth - textPlaceable.width) / 2f).roundToInt()
        val textY = ((layoutHeight - textPlaceable.height) / 2f).roundToInt()
        val iconOffsetInsideTouch = (editTouchPx - editIconPx) / 2
        val editX = (textX + textPlaceable.width + visualGapPx - iconOffsetInsideTouch)
            .coerceIn(0, (layoutWidth - editTouchPx).coerceAtLeast(0))
        val editY = ((layoutHeight - editPlaceable.height) / 2f).roundToInt()

        layout(layoutWidth, layoutHeight) {
            textPlaceable.placeRelative(textX, textY)
            editPlaceable.placeRelative(editX, editY)
        }
    }
}
