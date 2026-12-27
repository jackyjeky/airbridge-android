package com.airbridge.local.ui.components

import android.os.Build
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
        if (size.width <= 0f || size.height <= 0f) {
            return Outline.Rectangle(androidx.compose.ui.geometry.Rect.Zero)
        }
        val maxR = min(size.width, size.height) / 2f
        val tl = with(density) { topStart.toPx() }.coerceIn(0f, maxR)
        val tr = with(density) { topEnd.toPx() }.coerceIn(0f, maxR)
        val br = with(density) { bottomEnd.toPx() }.coerceIn(0f, maxR)
        val bl = with(density) { bottomStart.toPx() }.coerceIn(0f, maxR)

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
        val path = RoundedPolygon(vertices = vertices, perVertexRounding = roundings)
            .toPath()
            .asComposePath()
        return Outline.Generic(path)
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

/** 36dp L2 glass circular icon button with a 48dp touch target. */
@Composable
fun AbGlassCircleIconButton(
    hazeState: HazeState?,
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
                .size(36.dp)
                .abGlassSurface(hazeState = hazeState, shape = CircleShape),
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
