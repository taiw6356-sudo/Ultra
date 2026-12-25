package com.example.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.EaseInOutCubic
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeviceHub
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.DiagnosticCatalog
import com.example.core.SystemHelpers
import com.example.core.i18n.tr
import com.example.data.DiagnosticResultEntity
import com.example.ui.components.BottomActionBar
import com.example.ui.components.LocalEffectsConfig
import com.example.ui.components.SectionLabel
import com.example.ui.components.SegmentedBarGauge
import com.example.ui.components.StatusDot
import com.example.ui.components.UltraCard
import com.example.ui.components.UltraPrimaryButton
import com.example.ui.components.UltraSecondaryButton
import com.example.ui.theme.LocalUltraPalette
import com.example.ui.theme.UltraThemeMode
import kotlinx.coroutines.delay

@Composable
fun TopSideSwitcher(
    activeSide: Int,
    onSelectSide: (Int) -> Unit,
    onOpenSettings: () -> Unit
) {
    val s = tr()
    val pal = LocalUltraPalette.current
    val fx = LocalEffectsConfig.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(pal.background.copy(alpha = 0.90f))
    ) {
        androidx.compose.foundation.layout.BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp)
        ) {
            val stacked = maxWidth < 400.dp
            if (stacked) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = s.appName,
                            style = MaterialTheme.typography.titleLarge,
                            color = pal.text,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier.testTag("top_settings_button")
                        ) {
                            Icon(Icons.Outlined.Settings, contentDescription = s.settings, tint = pal.secondary)
                        }
                    }
                    Surface(
                        color = pal.card,
                        shape = pal.smallShape,
                        border = BorderStroke(1.dp, pal.border),
                        modifier = Modifier.fillMaxWidth().padding(end = 10.dp)
                    ) {
                        Row(modifier = Modifier.fillMaxWidth().padding(2.dp)) {
                            SideTabPill(
                                label = s.diagnostics,
                                selected = activeSide == 0,
                                onClick = { onSelectSide(0) },
                                modifier = Modifier.weight(1f).testTag("tab_diagnostics")
                            )
                            SideTabPill(
                                label = s.gameZone,
                                selected = activeSide == 1,
                                onClick = { onSelectSide(1) },
                                modifier = Modifier.weight(1f).testTag("tab_game_zone")
                            )
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = s.appName,
                        style = MaterialTheme.typography.titleLarge,
                        color = pal.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        color = pal.card,
                        shape = pal.smallShape,
                        border = BorderStroke(1.dp, pal.border)
                    ) {
                        Row(modifier = Modifier.padding(2.dp)) {
                            SideTabPill(
                                label = s.diagnostics,
                                selected = activeSide == 0,
                                onClick = { onSelectSide(0) },
                                modifier = Modifier.testTag("tab_diagnostics")
                            )
                            SideTabPill(
                                label = s.gameZone,
                                selected = activeSide == 1,
                                onClick = { onSelectSide(1) },
                                modifier = Modifier.testTag("tab_game_zone")
                            )
                        }
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("top_settings_button")
                    ) {
                        Icon(Icons.Outlined.Settings, contentDescription = s.settings, tint = pal.secondary)
                    }
                }
            }
        }
        val dividerColor by animateColorAsState(
            targetValue = if (pal.mode == UltraThemeMode.OBSIDIAN_CITADEL) pal.secondary.copy(alpha = 0.35f) else pal.hairline,
            animationSpec = tween(fx.crossfadeDurationMs),
            label = "top_divider"
        )
        HorizontalDivider(thickness = 0.9.dp, color = dividerColor)
    }
}

@Composable
private fun SideTabPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val fx = LocalEffectsConfig.current
    val pal = LocalUltraPalette.current
    val bg by animateColorAsState(
        targetValue = if (selected) pal.primary else Color.Transparent,
        animationSpec = tween(fx.animDurationMs, easing = EaseInOutCubic),
        label = "tab_bg"
    )
    val fg by animateColorAsState(
        targetValue = if (selected) pal.onPrimary else pal.textSecondary,
        animationSpec = tween(fx.animDurationMs, easing = EaseInOutCubic),
        label = "tab_fg"
    )
    Box(
        modifier = modifier
            .heightIn(min = 44.dp)
            .clip(pal.smallShape)
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium),
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun DiagnosticsHomeScreen(
    results: Map<String, DiagnosticResultEntity>,
    onOpenTest: (String) -> Unit,
    onStartGuided: () -> Unit,
    onOpenReport: () -> Unit,
    onOpenBenchmark: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val s = tr()
    val pal = LocalUltraPalette.current
    val fx = LocalEffectsConfig.current
    val ctx = LocalContext.current
    val total = DiagnosticCatalog.tests.size
    val passed = results.values.count { it.status == "PASS" }
    val failed = results.values.count { it.status == "FAIL" }
    val tested = passed + failed
    val remaining = (total - tested).coerceAtLeast(0)

    var scanning by remember { mutableStateOf(false) }
    var scanText by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(scanning) {
        if (scanning) {
            delay(if (fx.animDurationMs > 0) 950L else 60L)
            scanText = SystemHelpers.getDeviceScanText(ctx)
            scanning = false
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Main Progress Card — thin glass panel + segmented bar gauge + horizontal ice-cyan scan line
            item {
                UltraCard(modifier = Modifier.fillMaxWidth(), elevated = true, doubleBorder = true) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = s.tested.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = pal.secondary,
                                maxLines = 1
                            )
                            Text(
                                text = "$tested / $total",
                                style = MaterialTheme.typography.displayMedium,
                                color = pal.text,
                                maxLines = 1
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            StatBlock(s.passed, "$passed", pal.pass)
                            StatBlock(s.failed, "$failed", pal.fail)
                            StatBlock(s.remaining, "$remaining", pal.textSecondary)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    SegmentedBarGauge(
                        passed = passed,
                        failed = failed,
                        total = total,
                        scanning = scanning
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = when {
                            scanning -> "Scanning device hardware subsystems…"
                            tested == 0 -> "Tap Scan Device below or select any sensor check."
                            remaining == 0 -> "All 14 hardware checks recorded."
                            else -> "$remaining checks remaining to complete your report."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (scanning) pal.secondary else pal.textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Secondary actions row (outlined)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LabActionTile(
                        label = s.guidedTest,
                        icon = Icons.Outlined.PlayArrow,
                        onClick = onStartGuided,
                        modifier = Modifier.weight(1f).testTag("guided_test_button")
                    )
                    LabActionTile(
                        label = s.viewReport,
                        icon = Icons.Outlined.Assessment,
                        onClick = onOpenReport,
                        modifier = Modifier.weight(1f).testTag("view_report_button")
                    )
                    LabActionTile(
                        label = s.benchmark,
                        icon = Icons.Outlined.Speed,
                        onClick = onOpenBenchmark,
                        modifier = Modifier.weight(1f).testTag("benchmark_button")
                    )
                }
            }

            item {
                SectionLabel(s.hardwareTestsHeader, modifier = Modifier.padding(top = 4.dp))
            }

            // 14 Test tiles in 2-column thin glass grid
            val rows = DiagnosticCatalog.tests.chunked(2)
            items(rows.size) { rowIndex ->
                val pair = rows[rowIndex]
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    pair.forEach { spec ->
                        val res = results[spec.id]
                        val statusColor = when (res?.status) {
                            "PASS" -> pal.pass
                            "FAIL" -> pal.fail
                            else -> pal.textSecondary
                        }
                        val borderCol = when (res?.status) {
                            "PASS" -> pal.pass.copy(alpha = 0.58f)
                            "FAIL" -> pal.fail.copy(alpha = 0.62f)
                            else -> pal.border
                        }
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 98.dp)
                                .then(
                                    if (fx.shadowScale > 0f) Modifier.shadow((2f * fx.shadowScale).dp, pal.cardShape)
                                    else Modifier
                                )
                                .clickable { onOpenTest(spec.id) }
                                .testTag("tile_test_${spec.id}"),
                            color = pal.card.copy(alpha = 0.90f),
                            shape = pal.cardShape,
                            border = BorderStroke(0.9.dp, borderCol)
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(
                                                when (res?.status) {
                                                    "PASS" -> pal.passDim
                                                    "FAIL" -> pal.failDim
                                                    else -> pal.cardRaised
                                                }
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            spec.icon,
                                            contentDescription = spec.title,
                                            tint = if (res == null) pal.secondary else statusColor,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                    when (res?.status) {
                                        "PASS" -> Icon(Icons.Outlined.CheckCircle, contentDescription = "Passed", tint = pal.pass, modifier = Modifier.size(18.dp))
                                        "FAIL" -> Icon(Icons.Outlined.Cancel, contentDescription = "Failed", tint = pal.fail, modifier = Modifier.size(18.dp))
                                        else -> StatusDot(pal.border, size = 7.dp)
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                                Text(
                                    text = spec.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = pal.text,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = res?.summary?.takeIf { it.isNotBlank() } ?: (res?.status ?: s.readyToInspect),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (res == null) pal.textSecondary else statusColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }

            // Settings footer card
            item {
                Spacer(Modifier.height(2.dp))
                UltraCard(modifier = Modifier.fillMaxWidth(), onClick = onOpenSettings) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Icon(Icons.Outlined.Settings, contentDescription = null, tint = pal.secondary)
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(s.settings, style = MaterialTheme.typography.titleMedium, color = pal.text, maxLines = 1)
                                Text(
                                    "Language, effects level, WebView status & privacy",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = pal.textSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Text(s.open, style = MaterialTheme.typography.labelLarge, color = pal.primary)
                    }
                }
                Spacer(Modifier.height(6.dp))
            }
        }

        // Fixed bottom primary action: Scan Device
        BottomActionBar {
            UltraPrimaryButton(
                text = if (scanning) "Scanning…" else s.scanDevice,
                icon = Icons.Outlined.DeviceHub,
                enabled = !scanning,
                onClick = { scanning = true },
                testTag = "scan_device_button",
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    if (scanText != null) {
        AlertDialog(
            onDismissRequest = { scanText = null },
            containerColor = pal.cardRaised,
            title = { Text("Device Hardware Scan", color = pal.text, style = MaterialTheme.typography.headlineMedium) },
            text = {
                Text(
                    scanText ?: "",
                    style = MaterialTheme.typography.bodyMedium,
                    color = pal.textSecondary,
                    modifier = Modifier.verticalScroll(rememberScrollState())
                )
            },
            confirmButton = {
                UltraPrimaryButton(
                    text = s.share,
                    onClick = { SystemHelpers.shareText(ctx, "Device Scan", scanText ?: "") }
                )
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    UltraSecondaryButton(
                        text = s.copy,
                        onClick = { SystemHelpers.copyToClipboard(ctx, "Device Scan", scanText ?: "") }
                    )
                    TextButton(
                        onClick = { scanText = null },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(s.close, color = pal.textSecondary)
                    }
                }
            }
        )
    }
}

@Composable
private fun StatBlock(label: String, value: String, color: Color) {
    val pal = LocalUltraPalette.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.titleLarge, color = color, maxLines = 1)
        Text(label, style = MaterialTheme.typography.labelSmall, color = pal.textSecondary, maxLines = 1)
    }
}

@Composable
private fun LabActionTile(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pal = LocalUltraPalette.current
    Surface(
        modifier = modifier
            .heightIn(min = 72.dp)
            .clickable(onClick = onClick),
        color = pal.cardDeep.copy(alpha = 0.85f),
        shape = pal.cardShape,
        border = BorderStroke(1.dp, pal.border)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, contentDescription = null, tint = pal.secondary, modifier = Modifier.size(20.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = pal.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
