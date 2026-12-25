package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.example.core.i18n.tr
import com.example.data.TouchLabRunEntity
import com.example.ui.components.MetricChip
import com.example.ui.components.SectionLabel
import com.example.ui.components.TestPageHeader
import com.example.ui.components.ThemeBackdrop
import com.example.ui.components.UltraCard
import com.example.ui.components.UltraPrimaryButton
import com.example.ui.theme.LocalUltraPalette
import com.example.ui.theme.UltraThemeMode
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.hypot
import kotlin.random.Random

@Composable
fun TouchLabScreen(
    runs: List<TouchLabRunEntity>,
    onSaveCalibration: (Int, Float) -> Unit,
    onSaveRun: (mode: String, scoreText: String, avgOffsetPx: Float, ox: Float, oy: Float) -> Unit,
    onApplyOffsetToCrosshair: (dxPx: Float, dyPx: Float) -> Unit,
    onBack: () -> Unit
) {
    val s = tr()
    val pal = LocalUltraPalette.current
    var mode by remember { mutableStateOf("Calibrate") } // Calibrate, Swipe, Flick, Tracking, TapSpeed, Report, History
    val hits = remember { mutableStateListOf<Pair<Offset, Float>>() }
    val driftDeltas = remember { mutableStateListOf<Offset>() }
    var targetNorm by remember { mutableStateOf(Offset(0.5f, 0.5f)) }
    var count by remember { mutableIntStateOf(0) }
    var avgOffsetPx by remember { mutableFloatStateOf(0f) }
    var avgDriftX by remember { mutableFloatStateOf(0f) }
    var avgDriftY by remember { mutableFloatStateOf(0f) }
    var swipeDist by remember { mutableFloatStateOf(0f) }
    var trackingScore by remember { mutableIntStateOf(0) }
    var tapCount by remember { mutableIntStateOf(0) }
    var tapTimer by remember { mutableIntStateOf(0) }
    var showTouchBoostDialog by remember { mutableStateOf(false) }
    val trail = remember { mutableStateListOf<Offset>() }

    LaunchedEffect(mode, tapTimer) {
        if (mode == "TapSpeed" && tapTimer > 0) {
            delay(1000L)
            tapTimer--
            if (tapTimer == 0 && tapCount > 0) {
                onSaveRun("TapSpeed", "${"%.1f".format(tapCount / 5f)} CPS ($tapCount taps)", 0f, 0f, 0f)
            }
        }
    }

    LaunchedEffect(mode) {
        while (mode == "Tracking") {
            delay(50L)
            targetNorm = Offset(
                (targetNorm.x + (Random.nextFloat() - 0.5f) * 0.06f).coerceIn(0.15f, 0.85f),
                (targetNorm.y + (Random.nextFloat() - 0.5f) * 0.06f).coerceIn(0.15f, 0.85f)
            )
        }
    }

    ThemeBackdrop(mode = UltraThemeMode.OBSIDIAN_CITADEL) {
        Column(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            TestPageHeader(
                title = s.touchLab,
                onBack = onBack,
                trailing = {
                    TextButton(
                        onClick = { showTouchBoostDialog = true },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Touch Boost", color = pal.secondary, style = MaterialTheme.typography.labelMedium)
                    }
                }
            )
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("Calibrate", "Swipe", "Flick", "Tracking", "TapSpeed", "Report", "History").forEach { m ->
                    FilterChip(
                        selected = mode == m,
                        onClick = {
                            mode = m
                            count = 0; hits.clear(); driftDeltas.clear(); trail.clear(); swipeDist = 0f; trackingScore = 0; tapCount = 0; tapTimer = 0
                        },
                        label = { Text(if (m == "TapSpeed") "CPS" else m, style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.heightIn(min = 48.dp),
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = pal.primaryDim, selectedLabelColor = pal.secondary)
                    )
                }
            }

            if (mode == "History") {
                val fmt = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }
                Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionLabel("Saved Touch Lab History")
                    if (runs.isEmpty()) {
                        UltraCard(modifier = Modifier.fillMaxWidth()) { Text("Complete a calibration or CPS test to save real results here.", color = pal.textSecondary) }
                    } else {
                        runs.forEach { r ->
                            UltraCard(modifier = Modifier.fillMaxWidth()) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(r.mode, style = MaterialTheme.typography.titleMedium, color = pal.text)
                                    Text(fmt.format(Date(r.timestamp)), style = MaterialTheme.typography.labelSmall, color = pal.textSecondary)
                                }
                                Text(r.scoreText, color = pal.secondary, style = MaterialTheme.typography.bodyMedium)
                                if (r.offsetX != 0f || r.offsetY != 0f) {
                                    Text("Offset fix suggestion: ΔX ${"%.1f".format(-r.offsetX)} px, ΔY ${"%.1f".format(-r.offsetY)} px", style = MaterialTheme.typography.labelSmall, color = pal.textSecondary)
                                }
                            }
                        }
                    }
                }
                return@Column
            }

            if (mode == "Report") {
                val lastCal = runs.firstOrNull { it.mode == "Calibrate" }
                Column(modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    UltraCard(modifier = Modifier.fillMaxWidth(), elevated = true, archTop = true) {
                        Text("Touch Accuracy Report", style = MaterialTheme.typography.headlineMedium, color = pal.text)
                        Spacer(Modifier.height(10.dp))
                        if (lastCal == null) {
                            Text("Run the 15-circle Calibrate test to generate your offset fix report.", color = pal.textSecondary)
                        } else {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                MetricChip("Avg Error", "${"%.1f".format(lastCal.avgOffsetPx)} px", pal.secondary, Modifier.weight(1f))
                                MetricChip("Drift X", "${"%.1f".format(lastCal.offsetX)} px", pal.text, Modifier.weight(1f))
                                MetricChip("Drift Y", "${"%.1f".format(lastCal.offsetY)} px", pal.text, Modifier.weight(1f))
                            }
                            Spacer(Modifier.height(10.dp))
                            Text(
                                "Offset Fix applies ΔX ${"%.1f".format(-lastCal.offsetX)} px / ΔY ${"%.1f".format(-lastCal.offsetY)} px directly to your crosshair overlay (Android blocks apps from altering global touchscreen driver matrices).",
                                style = MaterialTheme.typography.bodyMedium,
                                color = pal.textSecondary
                            )
                            Spacer(Modifier.height(12.dp))
                            UltraPrimaryButton(
                                text = "Apply Offset Fix to Crosshair",
                                onClick = { onApplyOffsetToCrosshair(-lastCal.offsetX, -lastCal.offsetY) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
                return@Column
            }

            Spacer(Modifier.height(4.dp))
            Row(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                when (mode) {
                    "Calibrate" -> {
                        MetricChip("Circles", "$count / 15", pal.secondary, Modifier.weight(1f))
                        MetricChip("Avg Offset", "${"%.1f".format(avgOffsetPx)} px", pal.text, Modifier.weight(1f))
                    }
                    "Swipe" -> MetricChip("Swipe Length", "${"%.0f".format(swipeDist)} px", pal.secondary, Modifier.fillMaxWidth())
                    "Flick" -> MetricChip("Flick Hits", "$count", pal.secondary, Modifier.fillMaxWidth())
                    "Tracking" -> MetricChip("Tracking Pts", "$trackingScore", pal.secondary, Modifier.fillMaxWidth())
                    "TapSpeed" -> {
                        MetricChip("Taps", "$tapCount", pal.secondary, Modifier.weight(1f))
                        MetricChip("Timer", "${tapTimer}s", pal.text, Modifier.weight(1f))
                    }
                }
            }
            Spacer(Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(horizontal = 16.dp)
                    .clip(pal.cardShape)
                    .background(pal.cardRaised)
                    .pointerInput(mode, targetNorm, tapTimer) {
                        if (mode == "Calibrate" || mode == "Flick") {
                            detectTapGestures { pt ->
                                val target = Offset(targetNorm.x * size.width, targetNorm.y * size.height)
                                val err = hypot(pt.x - target.x, pt.y - target.y)
                                hits.add(pt to err)
                                driftDeltas.add(Offset(pt.x - target.x, pt.y - target.y))
                                count++
                                avgOffsetPx = hits.map { it.second }.average().toFloat()
                                avgDriftX = driftDeltas.map { it.x }.average().toFloat()
                                avgDriftY = driftDeltas.map { it.y }.average().toFloat()
                                if (mode == "Calibrate" && count == 15) {
                                    onSaveCalibration(count, avgOffsetPx)
                                    onSaveRun("Calibrate", "Avg ${"%.1f".format(avgOffsetPx)} px (15 circles)", avgOffsetPx, avgDriftX, avgDriftY)
                                }
                                targetNorm = Offset(Random.nextFloat() * 0.72f + 0.14f, Random.nextFloat() * 0.72f + 0.14f)
                            }
                        } else if (mode == "TapSpeed") {
                            detectTapGestures {
                                if (tapTimer == 0) { tapCount = 1; tapTimer = 5 } else tapCount++
                            }
                        }
                    }
                    .pointerInput(mode) {
                        if (mode == "Swipe" || mode == "Tracking") {
                            detectDragGestures { change, dragAmount ->
                                change.consume()
                                val pt = change.position
                                trail.add(pt)
                                if (trail.size > 90) trail.removeAt(0)
                                swipeDist += hypot(dragAmount.x, dragAmount.y)
                                if (mode == "Tracking") {
                                    val tgt = Offset(targetNorm.x * size.width, targetNorm.y * size.height)
                                    if (hypot(pt.x - tgt.x, pt.y - tgt.y) < 70f) trackingScore++
                                }
                            }
                        }
                    }
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    if (mode == "Calibrate" || mode == "Flick" || mode == "Tracking") {
                        val c = Offset(targetNorm.x * size.width, targetNorm.y * size.height)
                        drawCircle(pal.primary.copy(alpha = 0.28f), 34.dp.toPx(), c)
                        drawCircle(pal.secondary, 18.dp.toPx(), c, style = Stroke(2.dp.toPx()))
                        drawCircle(pal.text, 3.5.dp.toPx(), c)
                    }
                    trail.forEach { pt -> drawCircle(pal.secondary.copy(alpha = 0.65f), 4.dp.toPx(), pt) }
                    hits.forEach { (pt, err) ->
                        drawCircle(if (err < 60f) pal.pass else pal.fail, 4.5.dp.toPx(), pt)
                    }
                }
                if (mode == "TapSpeed") {
                    Text(
                        if (tapTimer > 0) "TAP FAST! (${tapTimer}s)" else "Tap anywhere for a 5-second CPS test",
                        color = pal.text,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }
                if (mode == "Calibrate" && count >= 15) {
                    UltraCard(modifier = Modifier.align(Alignment.BottomCenter).padding(14.dp)) {
                        Text("Saved: avg ${"%.1f".format(avgOffsetPx)} px · Drift (${"%.1f".format(avgDriftX)}, ${"%.1f".format(avgDriftY)})", color = pal.pass)
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
        }
    }

    if (showTouchBoostDialog) {
        AlertDialog(
            onDismissRequest = { showTouchBoostDialog = false },
            containerColor = pal.cardRaised,
            title = { Text("Touch Boost Notice", style = MaterialTheme.typography.headlineMedium, color = pal.text) },
            text = {
                Text(
                    "Android does not allow regular apps to raise touchscreen hardware polling rate or lower kernel input latency. Ultra booster never fakes touch boosts — use Calibrate, Offset Fix, and the system Pointer Speed setting instead.",
                    color = pal.textSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = { showTouchBoostDialog = false },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("Understood", color = pal.secondary) }
            }
        )
    }
}
