package com.example.ui.components

import androidx.compose.animation.core.EaseInOutCubic
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.core.i18n.tr
import com.example.ui.theme.DangerFillDim
import com.example.ui.theme.DangerOutlineRed
import com.example.ui.theme.LocalUltraPalette
import com.example.ui.theme.UltraThemeMode
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

@Immutable
data class EffectsConfig(
    val level: String = "Balanced", // "Light", "Balanced", "Full"
    val showGrain: Boolean = true,
    val grainThreshold: Float = 0.68f,
    val shadowScale: Float = 1f,
    val animDurationMs: Int = 480,
    val crossfadeDurationMs: Int = 260
)

val LocalEffectsConfig = staticCompositionLocalOf { EffectsConfig() }

fun resolveEffectsConfig(levelSetting: String, powerSaveOn: Boolean, lowRam: Boolean): EffectsConfig {
    val effective = if (levelSetting == "Auto") {
        when {
            powerSaveOn || lowRam -> "Light"
            else -> "Balanced"
        }
    } else levelSetting
    return when (effective) {
        "Light" -> EffectsConfig(
            level = "Light",
            showGrain = false,
            grainThreshold = 1.0f,
            shadowScale = 0f,
            animDurationMs = 0,
            crossfadeDurationMs = 0
        )
        "Full" -> EffectsConfig(
            level = "Full",
            showGrain = true,
            grainThreshold = 0.48f,
            shadowScale = 1.4f,
            animDurationMs = 760,
            crossfadeDurationMs = 420
        )
        else -> EffectsConfig(
            level = "Balanced",
            showGrain = true,
            grainThreshold = 0.72f,
            shadowScale = 1.0f,
            animDurationMs = 420,
            crossfadeDurationMs = 240
        )
    }
}

/**
 * Dual-theme atmospheric backdrop:
 * - Ice Lab: Deep navy (#0A1020) with a crisp, subtle hexagon grid & cool top glow.
 * - Obsidian Citadel: Obsidian (#0C0A0D) with a subtle dark stone texture & faint crimson/gold depth.
 */
@Composable
fun ThemeBackdrop(
    modifier: Modifier = Modifier,
    mode: UltraThemeMode = LocalUltraPalette.current.mode,
    content: @Composable BoxScope.() -> Unit
) {
    val fx = LocalEffectsConfig.current
    val pal = LocalUltraPalette.current
    val bgColor = pal.background
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgColor)
            .drawBehind {
                if (mode == UltraThemeMode.ICE_LAB) {
                    // Cool subtle radial ambience
                    if (fx.showGrain) {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color(0x188B7CFF), Color.Transparent),
                                center = Offset(size.width * 0.15f, size.height * 0.08f),
                                radius = size.minDimension * 0.9f
                            ),
                            radius = size.minDimension * 0.9f,
                            center = Offset(size.width * 0.15f, size.height * 0.08f)
                        )
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color(0x149BE7F5), Color.Transparent),
                                center = Offset(size.width * 0.88f, size.height * 0.35f),
                                radius = size.minDimension * 0.75f
                            ),
                            radius = size.minDimension * 0.75f,
                            center = Offset(size.width * 0.88f, size.height * 0.35f)
                        )
                    }
                    // Faint hexagon grid
                    if (fx.showGrain) {
                        val hexR = if (fx.level == "Full") 24.dp.toPx() else 30.dp.toPx()
                        val dx = hexR * 1.5f
                        val dy = hexR * sqrt(3f)
                        val lineCol = if (fx.level == "Full") Color(0x189BE7F5) else Color(0x109BE7F5)
                        val stroke = 0.8.dp.toPx()
                        var col = 0
                        var cx = 0f
                        while (cx < size.width + hexR) {
                            var cy = if (col % 2 == 0) 0f else dy / 2f
                            while (cy < size.height + hexR) {
                                val path = Path()
                                for (i in 0..5) {
                                    val angle = (i * 60.0) * PI / 180.0
                                    val vx = cx + (hexR * cos(angle)).toFloat()
                                    val vy = cy + (hexR * sin(angle)).toFloat()
                                    if (i == 0) path.moveTo(vx, vy) else path.lineTo(vx, vy)
                                }
                                path.close()
                                drawPath(path, color = lineCol, style = Stroke(width = stroke))
                                cy += dy
                            }
                            cx += dx
                            col++
                        }
                    }
                } else {
                    // Obsidian Citadel: faint stone texture + subtle crimson ambient vignette
                    if (fx.showGrain) {
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color(0x1AA3243B), Color.Transparent),
                                center = Offset(size.width * 0.5f, size.height * 0.12f),
                                radius = size.minDimension * 0.85f
                            ),
                            radius = size.minDimension * 0.85f,
                            center = Offset(size.width * 0.5f, size.height * 0.12f)
                        )
                        // Subtle ashlar stone joints
                        val courseH = 38.dp.toPx()
                        val brickW = 76.dp.toPx()
                        val jointCol = if (fx.level == "Full") Color(0x14C9A45C) else Color(0x0CC9A45C)
                        var row = 0
                        var y = 0f
                        while (y < size.height) {
                            drawLine(jointCol, Offset(0f, y), Offset(size.width, y), strokeWidth = 0.7.dp.toPx())
                            val xOffset = if (row % 2 == 0) 0f else brickW / 2f
                            var x = xOffset
                            while (x < size.width) {
                                drawLine(jointCol, Offset(x, y), Offset(x, (y + courseH).coerceAtMost(size.height)), strokeWidth = 0.6.dp.toPx())
                                x += brickW
                            }
                            y += courseH
                            row++
                        }
                        // Fine mineral grain
                        val step = if (fx.level == "Full") 14.dp.toPx() else 22.dp.toPx()
                        val speckLight = if (fx.level == "Full") Color(0x12F3E9DC) else Color(0x0AF3E9DC)
                        val speckDark = if (fx.level == "Full") Color(0x16000000) else Color(0x0D000000)
                        var seed = 2077
                        var gy = 0f
                        while (gy < size.height) {
                            var gx = 0f
                            while (gx < size.width) {
                                seed = (seed * 1103515245 + 12345) and 0x7fffffff
                                val r = (seed % 100) / 100f
                                if (r > fx.grainThreshold) {
                                    val ox = ((seed shr 4) % 12).toFloat()
                                    val oy = ((seed shr 8) % 12).toFloat()
                                    drawCircle(
                                        color = if (r > 0.82f) speckLight else speckDark,
                                        radius = if (r > 0.92f) 1.5f else 1.0f,
                                        center = Offset(gx + ox, gy + oy)
                                    )
                                }
                                gx += step
                            }
                            gy += step
                        }
                    }
                }
            }
    ) {
        content()
    }
}

// Backwards-compatible wrapper used by existing screens
@Composable
fun VintageBackground(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) = ThemeBackdrop(modifier = modifier, content = content)

/**
 * Theme-adaptive card:
 * - Ice Lab: Thin glass card with subtle cyan/violet top sheen & crisp hairline border.
 * - Obsidian Citadel: Sharp cut-corner slate card; when [doubleBorder] or [archTop] is true,
 *   draws a gothic pointed-arch crest line in antique gold across the top.
 */
@Composable
fun UltraCard(
    modifier: Modifier = Modifier,
    elevated: Boolean = false,
    doubleBorder: Boolean = false,
    archTop: Boolean = false,
    borderColor: Color? = null,
    shapeRadius: Dp = 14.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val fx = LocalEffectsConfig.current
    val pal = LocalUltraPalette.current
    val isCitadel = pal.mode == UltraThemeMode.OBSIDIAN_CITADEL
    val bg = if (elevated) pal.cardRaised else pal.card
    val resolvedBorder = borderColor ?: if (doubleBorder && !isCitadel) pal.secondary.copy(alpha = 0.42f) else pal.border
    val shape = if (isCitadel) CutCornerShape((shapeRadius * 0.72f).coerceIn(6.dp, 12.dp)) else RoundedCornerShape(shapeRadius)
    val baseElev = if (elevated) 6f else 2f
    val shadowDp = (baseElev * fx.shadowScale).dp

    Surface(
        modifier = modifier
            .then(
                if (shadowDp > 0.dp) {
                    Modifier.shadow(elevation = shadowDp, shape = shape, ambientColor = Color.Black, spotColor = Color.Black)
                } else Modifier
            )
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier),
        color = bg.copy(alpha = if (!isCitadel) 0.88f else 0.96f),
        shape = shape,
        border = BorderStroke(if (doubleBorder) 1.1.dp else 0.9.dp, resolvedBorder)
    ) {
        Box(
            modifier = Modifier
                .drawWithContent {
                    drawContent()
                    if (isCitadel && (archTop || doubleBorder)) {
                        // Gothic pointed arch crest accent in antique gold along top edge
                        val inset = 10.dp.toPx()
                        val midX = size.width / 2f
                        val peakY = 4.dp.toPx()
                        val springY = 14.dp.toPx()
                        val archPath = Path().apply {
                            moveTo(inset, springY)
                            quadraticTo(midX - (midX - inset) * 0.25f, peakY + 2.dp.toPx(), midX, peakY)
                            quadraticTo(midX + (midX - inset) * 0.25f, peakY + 2.dp.toPx(), size.width - inset, springY)
                        }
                        drawPath(
                            path = archPath,
                            color = pal.secondary.copy(alpha = 0.55f),
                            style = Stroke(width = 1.dp.toPx())
                        )
                        // Small central finial diamond
                        val d = 3.dp.toPx()
                        val finial = Path().apply {
                            moveTo(midX, peakY - d)
                            lineTo(midX + d, peakY)
                            lineTo(midX, peakY + d)
                            lineTo(midX - d, peakY)
                            close()
                        }
                        drawPath(finial, color = pal.secondary.copy(alpha = 0.75f))
                    } else if (!isCitadel && doubleBorder) {
                        // Subtle thin glass top-edge ice cyan sheen
                        drawLine(
                            brush = Brush.horizontalGradient(
                                listOf(Color.Transparent, pal.secondary.copy(alpha = 0.65f), pal.primary.copy(alpha = 0.45f), Color.Transparent)
                            ),
                            start = Offset(12.dp.toPx(), 1.dp.toPx()),
                            end = Offset(size.width - 12.dp.toPx(), 1.dp.toPx()),
                            strokeWidth = 1.2.dp.toPx()
                        )
                    }
                }
        ) {
            Column(
                modifier = Modifier.padding(
                    start = 16.dp,
                    end = 16.dp,
                    top = if (isCitadel && (archTop || doubleBorder)) 22.dp else 16.dp,
                    bottom = 16.dp
                ),
                content = content
            )
        }
    }
}

/**
 * Ice Lab segmented bar gauge with optional horizontal ice-cyan scan line sweep while scanning.
 */
@Composable
fun SegmentedBarGauge(
    passed: Int,
    failed: Int,
    total: Int,
    scanning: Boolean = false,
    modifier: Modifier = Modifier
) {
    val pal = LocalUltraPalette.current
    val fx = LocalEffectsConfig.current
    val safeTotal = total.coerceAtLeast(1)
    val sweepFraction = if (scanning && fx.animDurationMs > 0) {
        val infinite = rememberInfiniteTransition(label = "scan_sweep")
        val pos by infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1100, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "scan_x"
        )
        pos
    } else -1f

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(22.dp)
            .clip(RoundedCornerShape(6.dp))
    ) {
        val gap = 4.dp.toPx()
        val segW = ((size.width - gap * (safeTotal - 1)) / safeTotal).coerceAtLeast(2f)
        val segH = size.height - 6.dp.toPx()
        val topY = 3.dp.toPx()

        for (i in 0 until safeTotal) {
            val x = i * (segW + gap)
            val color = when {
                i < passed -> pal.pass
                i < passed + failed -> pal.fail
                else -> pal.hairline
            }
            drawRoundRect(
                color = color,
                topLeft = Offset(x, topY),
                size = Size(segW, segH),
                cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
            )
            // Highlight subtle inner cap on filled segments
            if (i < passed + failed) {
                drawLine(
                    color = Color.White.copy(alpha = 0.25f),
                    start = Offset(x + 2f, topY + 2f),
                    end = Offset(x + segW - 2f, topY + 2f),
                    strokeWidth = 1.dp.toPx()
                )
            }
        }
        if (sweepFraction >= 0f) {
            val scanX = sweepFraction * size.width
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(Color.Transparent, pal.secondary.copy(alpha = 0.9f), Color.Transparent),
                    startX = (scanX - 36.dp.toPx()),
                    endX = (scanX + 36.dp.toPx())
                ),
                topLeft = Offset(0f, 0f),
                size = size
            )
        }
    }
}

/**
 * Simple segmented horizontal bar for Obsidian Citadel RAM / resource meters.
 */
@Composable
fun SegmentedMeterBar(
    fraction: Float,
    accentColor: Color,
    segments: Int = 18,
    modifier: Modifier = Modifier
) {
    val pal = LocalUltraPalette.current
    val filled = (fraction.coerceIn(0f, 1f) * segments).toInt()
    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(10.dp)
    ) {
        val gap = 3.dp.toPx()
        val segW = ((size.width - gap * (segments - 1)) / segments).coerceAtLeast(2f)
        for (i in 0 until segments) {
            val x = i * (segW + gap)
            drawRect(
                color = if (i < filled) accentColor else pal.hairline,
                topLeft = Offset(x, 0f),
                size = Size(segW, size.height)
            )
        }
    }
}

/**
 * Theme-aware circular gauge (thin technical ticks in Ice Lab, antique gold ring in Obsidian Citadel).
 */
@Composable
fun ProgressRing(
    progress: Float,
    color: Color = LocalUltraPalette.current.primary,
    trackColor: Color = LocalUltraPalette.current.hairline,
    size: Dp = 104.dp,
    strokeWidth: Dp = 7.dp,
    centerContent: @Composable () -> Unit
) {
    val fx = LocalEffectsConfig.current
    val pal = LocalUltraPalette.current
    val animated by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = fx.animDurationMs, easing = EaseInOutCubic),
        label = "progress_ring"
    )
    Box(modifier = Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(size)) {
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val outerR = this.size.minDimension / 2f - 2f
            val strokePx = strokeWidth.toPx()

            drawCircle(
                color = pal.border,
                radius = outerR,
                center = center,
                style = Stroke(width = 1.dp.toPx())
            )
            val tickOuter = outerR - 3.dp.toPx()
            for (i in 0 until 24) {
                val angle = (i * 15.0 - 90.0) * PI / 180.0
                val isMajor = i % 6 == 0
                val len = if (isMajor) 5.5.dp.toPx() else 3.dp.toPx()
                val start = Offset(
                    center.x + ((tickOuter - len) * cos(angle)).toFloat(),
                    center.y + ((tickOuter - len) * sin(angle)).toFloat()
                )
                val end = Offset(
                    center.x + (tickOuter * cos(angle)).toFloat(),
                    center.y + (tickOuter * sin(angle)).toFloat()
                )
                drawLine(
                    color = if (isMajor) pal.secondary.copy(alpha = 0.72f) else pal.border,
                    start = start,
                    end = end,
                    strokeWidth = if (isMajor) 1.5.dp.toPx() else 0.9.dp.toPx()
                )
            }
            val arcInset = 11.dp.toPx()
            val arcSize = Size(
                this.size.width - arcInset * 2,
                this.size.height - arcInset * 2
            )
            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = Offset(arcInset, arcInset),
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Butt)
            )
            if (animated > 0.001f) {
                drawArc(
                    color = color,
                    startAngle = -90f,
                    sweepAngle = animated * 360f,
                    useCenter = false,
                    topLeft = Offset(arcInset, arcInset),
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Butt)
                )
            }
            drawCircle(
                color = pal.border.copy(alpha = 0.65f),
                radius = (this.size.minDimension / 2f) - arcInset - strokePx - 3.dp.toPx(),
                center = center,
                style = Stroke(width = 0.8.dp.toPx())
            )
        }
        centerContent()
    }
}

// ── Consistent Accessible Button System (all >= 48.dp, high contrast) ────────

@Composable
fun UltraPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    testTag: String? = null
) {
    val pal = LocalUltraPalette.current
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .heightIn(min = 52.dp)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
        shape = pal.buttonShape,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = pal.primary,
            contentColor = pal.onPrimary,
            disabledContainerColor = pal.primary.copy(alpha = 0.32f),
            disabledContentColor = pal.textMuted
        )
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(19.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun UltraSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    enabled: Boolean = true,
    testTag: String? = null
) {
    val pal = LocalUltraPalette.current
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .heightIn(min = 48.dp)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
        shape = pal.buttonShape,
        border = BorderStroke(1.dp, if (enabled) pal.border else pal.hairline),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = pal.cardDeep.copy(alpha = 0.75f),
            contentColor = pal.text,
            disabledContentColor = pal.textMuted
        )
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = if (enabled) pal.secondary else pal.textMuted, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Distinct red-outlined Danger / Restore button used everywhere a destructive or restore action exists.
 */
@Composable
fun UltraDangerButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    active: Boolean = true,
    enabled: Boolean = true,
    testTag: String? = null
) {
    val borderCol = if (enabled && active) DangerOutlineRed else DangerOutlineRed.copy(alpha = 0.45f)
    val contentCol = if (enabled && active) DangerOutlineRed else DangerOutlineRed.copy(alpha = 0.58f)
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .heightIn(min = 48.dp)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
        shape = LocalUltraPalette.current.buttonShape,
        border = BorderStroke(1.2.dp, borderCol),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = if (active) DangerFillDim.copy(alpha = 0.55f) else Color.Transparent,
            contentColor = contentCol,
            disabledContentColor = contentCol.copy(alpha = 0.5f)
        )
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Fixed bottom action container pinning the primary action consistently on every screen.
 */
@Composable
fun BottomActionBar(
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit
) {
    val pal = LocalUltraPalette.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(pal.background.copy(alpha = 0.96f))
    ) {
        HorizontalDivider(thickness = 0.8.dp, color = pal.hairline)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            content = content
        )
    }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    val pal = LocalUltraPalette.current
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = text.uppercase(),
            style = MaterialTheme.typography.labelMedium,
            color = pal.secondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        HorizontalDivider(
            modifier = Modifier.weight(1f),
            thickness = 0.8.dp,
            color = pal.border
        )
    }
}

@Composable
fun StatusPill(
    label: String,
    color: Color,
    bgColor: Color,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier
) {
    val pal = LocalUltraPalette.current
    Row(
        modifier = modifier
            .clip(pal.smallShape)
            .background(bgColor)
            .border(0.8.dp, pal.border, pal.smallShape)
            .padding(horizontal = 8.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(14.dp))
            Spacer(Modifier.width(4.dp))
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun TestPageHeader(
    title: String,
    onBack: () -> Unit,
    trailing: (@Composable () -> Unit)? = null
) {
    val pal = LocalUltraPalette.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(pal.background.copy(alpha = 0.92f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("test_back_button")
            ) {
                Icon(
                    Icons.AutoMirrored.Outlined.ArrowBack,
                    contentDescription = tr().back,
                    tint = pal.secondary
                )
            }
            Spacer(Modifier.width(4.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = pal.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            trailing?.invoke()
        }
        HorizontalDivider(thickness = 0.8.dp, color = pal.hairline)
    }
}

@Composable
fun PassFailBar(
    currentStatus: String?,
    onPass: () -> Unit,
    onFail: () -> Unit,
    modifier: Modifier = Modifier
) {
    val s = tr()
    val pal = LocalUltraPalette.current
    BottomActionBar(modifier = modifier) {
        OutlinedButton(
            onClick = onFail,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 50.dp)
                .testTag("test_fail_button"),
            shape = pal.buttonShape,
            border = BorderStroke(1.2.dp, DangerOutlineRed),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = if (currentStatus == "FAIL") DangerFillDim else pal.background,
                contentColor = DangerOutlineRed
            )
        ) {
            Icon(Icons.Outlined.Cancel, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(s.fail, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Button(
            onClick = onPass,
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 50.dp)
                .testTag("test_pass_button"),
            shape = pal.buttonShape,
            border = BorderStroke(1.dp, pal.pass),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (currentStatus == "PASS") pal.pass else pal.passDim,
                contentColor = if (currentStatus == "PASS") pal.background else pal.pass
            )
        ) {
            Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text(s.pass, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
fun MetricChip(
    label: String,
    value: String,
    accent: Color = LocalUltraPalette.current.secondary,
    modifier: Modifier = Modifier
) {
    val pal = LocalUltraPalette.current
    Column(
        modifier = modifier
            .clip(pal.smallShape)
            .background(pal.background.copy(alpha = 0.78f))
            .border(0.8.dp, pal.hairline, pal.smallShape)
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = pal.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            color = accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun StatusDot(color: Color, size: Dp = 8.dp) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(color)
    )
}
