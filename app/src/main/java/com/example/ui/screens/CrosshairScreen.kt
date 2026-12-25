package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.core.i18n.tr
import com.example.data.CrosshairConfig
import com.example.ui.components.BottomActionBar
import com.example.ui.components.TestPageHeader
import com.example.ui.components.ThemeBackdrop
import com.example.ui.components.UltraCard
import com.example.ui.components.UltraDangerButton
import com.example.ui.components.UltraPrimaryButton
import com.example.ui.theme.LocalUltraPalette
import com.example.ui.theme.UltraThemeMode

@Composable
fun CrosshairScreen(
    config: CrosshairConfig,
    onSave: (CrosshairConfig) -> Unit,
    onToggleOverlay: (Boolean) -> Unit,
    onBack: () -> Unit
) {
    val s = tr()
    val pal = LocalUltraPalette.current
    val ctx = LocalContext.current
    var cfg by remember(config) { mutableStateOf(config) }
    var sceneMode by remember { mutableStateOf("Night") } // Day, Dusk, Night
    val canOverlay = Settings.canDrawOverlays(ctx)
    // Original theme palette: antique gold, dark crimson, ice cyan, violet, ivory
    val palette = listOf(0xFFC9A45CL, 0xFFA3243BL, 0xFF9BE7F5L, 0xFF8B7CFFL, 0xFFF3E9DCL)

    val previewBg = when (sceneMode) {
        "Day" -> Color(0xFFD5CCB8)
        "Dusk" -> Color(0xFF422931)
        else -> Color(0xFF0C0A0D)
    }

    ThemeBackdrop(mode = UltraThemeMode.OBSIDIAN_CITADEL) {
        Column(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            TestPageHeader(title = s.crosshair, onBack = onBack)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                UltraCard(modifier = Modifier.fillMaxWidth(), elevated = true, archTop = true) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Day", "Dusk", "Night").forEach { m ->
                            FilterChip(
                                selected = sceneMode == m,
                                onClick = { sceneMode = m },
                                label = { Text(m) },
                                modifier = Modifier.heightIn(min = 48.dp),
                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = pal.primaryDim, selectedLabelColor = pal.secondary)
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Canvas(
                        modifier = Modifier.fillMaxWidth().height(142.dp).clip(pal.smallShape).background(previewBg)
                    ) {
                        val cx = size.width / 2f + cfg.offsetX * density
                        val cy = size.height / 2f + cfg.offsetY * density
                        val half = cfg.sizeDp * density / 2f
                        val st = cfg.thicknessDp * density
                        val col = Color(cfg.colorHex).copy(alpha = cfg.opacity)
                        val out = Color.Black.copy(alpha = cfg.opacity * 0.72f)

                        fun line(a: Offset, b: Offset) {
                            if (cfg.outline) drawLine(out, a, b, st + 3f, StrokeCap.Round)
                            drawLine(col, a, b, st, StrokeCap.Round)
                        }
                        when (cfg.style) {
                            "Dot" -> {
                                if (cfg.outline) drawCircle(out, st * 1.4f + 2f, Offset(cx, cy))
                                drawCircle(col, st * 1.4f, Offset(cx, cy))
                            }
                            "Circle" -> {
                                if (cfg.outline) drawCircle(out, half * 0.7f, Offset(cx, cy), style = Stroke(st + 3f))
                                drawCircle(col, half * 0.7f, Offset(cx, cy), style = Stroke(st))
                                drawCircle(col, st * 0.8f, Offset(cx, cy))
                            }
                            "T-Shape" -> {
                                val g = half * 0.25f
                                line(Offset(cx - half, cy), Offset(cx - g, cy))
                                line(Offset(cx + g, cy), Offset(cx + half, cy))
                                line(Offset(cx, cy + g), Offset(cx, cy + half))
                            }
                            "Diamond" -> {
                                val r = half * 0.75f
                                line(Offset(cx, cy - r), Offset(cx + r, cy))
                                line(Offset(cx + r, cy), Offset(cx, cy + r))
                                line(Offset(cx, cy + r), Offset(cx - r, cy))
                                line(Offset(cx - r, cy), Offset(cx, cy - r))
                            }
                            else -> {
                                val g = half * 0.22f
                                line(Offset(cx - half, cy), Offset(cx - g, cy))
                                line(Offset(cx + g, cy), Offset(cx + half, cy))
                                line(Offset(cx, cy - half), Offset(cx, cy - g))
                                line(Offset(cx, cy + g), Offset(cx, cy + half))
                            }
                        }
                    }
                }

                UltraCard(modifier = Modifier.fillMaxWidth()) {
                    Text("STYLE", style = MaterialTheme.typography.labelSmall, color = pal.textSecondary)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Dot", "Cross", "Circle", "T-Shape", "Diamond").forEach { st ->
                            FilterChip(
                                selected = cfg.style == st,
                                onClick = { cfg = cfg.copy(style = st); onSave(cfg) },
                                label = { Text(st, style = MaterialTheme.typography.labelSmall) },
                                modifier = Modifier.heightIn(min = 48.dp),
                                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = pal.primaryDim, selectedLabelColor = pal.secondary)
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("COLOR", style = MaterialTheme.typography.labelSmall, color = pal.textSecondary)
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        palette.forEach { hex ->
                            Box(
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(Color(hex))
                                    .border(
                                        if (cfg.colorHex == hex) 2.dp else 1.dp,
                                        if (cfg.colorHex == hex) pal.text else pal.border,
                                        CircleShape
                                    )
                                    .clickable { cfg = cfg.copy(colorHex = hex); onSave(cfg) }
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("Size: ${cfg.sizeDp.toInt()} dp", color = pal.text)
                    Slider(value = cfg.sizeDp, onValueChange = { cfg = cfg.copy(sizeDp = it) }, onValueChangeFinished = { onSave(cfg) }, valueRange = 12f..60f, colors = SliderDefaults.colors(thumbColor = pal.secondary, activeTrackColor = pal.secondary))
                    Text("Thickness: ${"%.1f".format(cfg.thicknessDp)} dp", color = pal.text)
                    Slider(value = cfg.thicknessDp, onValueChange = { cfg = cfg.copy(thicknessDp = it) }, onValueChangeFinished = { onSave(cfg) }, valueRange = 1f..8f, colors = SliderDefaults.colors(thumbColor = pal.primary, activeTrackColor = pal.primary))
                    Text("Opacity: ${(cfg.opacity * 100).toInt()}%", color = pal.text)
                    Slider(value = cfg.opacity, onValueChange = { cfg = cfg.copy(opacity = it) }, onValueChangeFinished = { onSave(cfg) }, valueRange = 0.2f..1f, colors = SliderDefaults.colors(thumbColor = pal.secondary, activeTrackColor = pal.secondary))
                    Text("Offset X: ${cfg.offsetX.toInt()} / Y: ${cfg.offsetY.toInt()}", color = pal.text)
                    Slider(value = cfg.offsetX, onValueChange = { cfg = cfg.copy(offsetX = it) }, onValueChangeFinished = { onSave(cfg) }, valueRange = -80f..80f, colors = SliderDefaults.colors(thumbColor = pal.primary, activeTrackColor = pal.primary))
                    Slider(value = cfg.offsetY, onValueChange = { cfg = cfg.copy(offsetY = it) }, onValueChangeFinished = { onSave(cfg) }, valueRange = -80f..80f, colors = SliderDefaults.colors(thumbColor = pal.primary, activeTrackColor = pal.primary))
                    Row(modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Outline", color = pal.text)
                        Switch(checked = cfg.outline, onCheckedChange = { cfg = cfg.copy(outline = it); onSave(cfg) }, colors = SwitchDefaults.colors(checkedThumbColor = pal.onPrimary, checkedTrackColor = pal.primary))
                    }
                    Row(modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("Show only in chosen games", color = pal.text)
                        Switch(checked = cfg.onlyChosenGames, onCheckedChange = { cfg = cfg.copy(onlyChosenGames = it); onSave(cfg) }, colors = SwitchDefaults.colors(checkedThumbColor = pal.onPrimary, checkedTrackColor = pal.primary))
                    }
                }
                Spacer(Modifier.height(8.dp))
            }

            BottomActionBar {
                if (!canOverlay) {
                    UltraPrimaryButton(
                        text = "Grant Draw Over Other Apps",
                        onClick = {
                            val intent = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${ctx.packageName}"))
                            ctx.startActivity(intent)
                        },
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    UltraDangerButton(
                        text = "Hide Overlay",
                        active = cfg.enabled,
                        onClick = { cfg = cfg.copy(enabled = false); onSave(cfg); onToggleOverlay(false) },
                        modifier = Modifier.weight(0.45f)
                    )
                    UltraPrimaryButton(
                        text = "Show Overlay",
                        onClick = { cfg = cfg.copy(enabled = true, glow = false); onSave(cfg); onToggleOverlay(true) },
                        modifier = Modifier.weight(0.55f)
                    )
                }
            }
        }
    }
}
