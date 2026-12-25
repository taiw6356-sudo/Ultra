package com.example.ui.screens

import android.view.Choreographer
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.GlBenchmark
import com.example.core.SystemHelpers
import com.example.core.i18n.tr
import com.example.data.BenchmarkRunEntity
import com.example.ui.components.BottomActionBar
import com.example.ui.components.MetricChip
import com.example.ui.components.SectionLabel
import com.example.ui.components.TestPageHeader
import com.example.ui.components.ThemeBackdrop
import com.example.ui.components.UltraCard
import com.example.ui.components.UltraPrimaryButton
import com.example.ui.components.UltraSecondaryButton
import com.example.ui.theme.LocalUltraPalette
import com.example.ui.theme.UltraThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

@Composable
fun BenchmarkScreen(
    runs: List<BenchmarkRunEntity>,
    appStartTimeMs: Long,
    onSaveRun: (BenchmarkRunEntity) -> Unit,
    onBack: () -> Unit
) {
    val s = tr()
    val pal = LocalUltraPalette.current
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var running by remember { mutableStateOf(false) }
    var stage by remember { mutableStateOf("Ready") }
    var progress by remember { mutableFloatStateOf(0f) }

    var cpuSingle by remember { mutableIntStateOf(0) }
    var cpuMulti by remember { mutableIntStateOf(0) }
    var memScore by remember { mutableIntStateOf(0) }
    var gpuScore by remember { mutableIntStateOf(0) }
    var gpuAvailable by remember { mutableStateOf(true) }
    var gpuDetail by remember { mutableStateOf("OpenGL ES 2.0 shader") }
    var storageScore by remember { mutableIntStateOf(0) }
    var stabilityPct by remember { mutableFloatStateOf(0f) }
    var stabilityRunning by remember { mutableStateOf(false) }
    var stabilitySecLeft by remember { mutableIntStateOf(0) }
    val stabilitySamples = remember { mutableStateListOf<Float>() }

    var liveFps by remember { mutableFloatStateOf(0f) }
    var frameTestResult by remember { mutableStateOf("Not run yet") }
    var testingFrames by remember { mutableStateOf(false) }
    val startupElapsedMs = remember { (System.currentTimeMillis() - appStartTimeMs).coerceAtLeast(10L) }

    DisposableEffect(Unit) {
        val ch = Choreographer.getInstance()
        var last = 0L
        var active = true
        val cb = object : Choreographer.FrameCallback {
            override fun doFrame(frameTimeNanos: Long) {
                if (!active) return
                if (last != 0L) {
                    val dt = (frameTimeNanos - last) / 1_000_000f
                    if (dt in 2f..200f) liveFps = (liveFps * 0.85f) + ((1000f / dt) * 0.15f)
                }
                last = frameTimeNanos
                ch.postFrameCallback(this)
            }
        }
        ch.postFrameCallback(cb)
        onDispose { active = false; ch.removeFrameCallback(cb) }
    }

    fun cpuWork(iterations: Int): Long {
        val t0 = System.nanoTime()
        var acc = 0.0
        for (i in 1..iterations) {
            acc += sqrt(i.toDouble()) * sin(i * 0.001) + cos(i * 0.002)
        }
        if (acc == -1.0) println(acc)
        return ((System.nanoTime() - t0) / 1_000_000L).coerceAtLeast(1L)
    }

    fun runFullBenchmark() {
        if (running || stabilityRunning) return
        running = true
        progress = 0.05f
        scope.launch(Dispatchers.Default) {
            withContext(Dispatchers.Main) { stage = "CPU Single-Core..." }
            val singleMs = cpuWork(600_000)
            val sScore = ((120_000.0 / singleMs) * 10.0).toInt().coerceIn(50, 25000)

            withContext(Dispatchers.Main) { cpuSingle = sScore; progress = 0.30f; stage = "CPU Multi-Core..." }
            val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(2)
            val tMulti = System.nanoTime()
            coroutineScope {
                (0 until cores).map { async { cpuWork(450_000) } }.awaitAll()
            }
            val multiMs = ((System.nanoTime() - tMulti) / 1_000_000L).coerceAtLeast(1L)
            val mScore = ((120_000.0 * cores / multiMs) * 6.0).toInt().coerceIn(100, 90000)

            withContext(Dispatchers.Main) { cpuMulti = mScore; progress = 0.55f; stage = "Memory Bandwidth..." }
            val tMem = System.nanoTime()
            val arr = IntArray(4_000_000)
            for (i in arr.indices) arr[i] = i xor (i shl 3)
            var sum = 0L
            for (i in arr.indices step 2) sum += arr[i]
            val memMs = ((System.nanoTime() - tMem) / 1_000_000L).coerceAtLeast(1L)
            val rMemScore = ((150_000.0 / memMs) * (if (sum != 0L) 1.0 else 1.0)).toInt().coerceIn(50, 25000)

            withContext(Dispatchers.Main) { memScore = rMemScore; progress = 0.72f; stage = "OpenGL ES 2.0 GPU Shader..." }
            val glRes = GlBenchmark.runOffscreenBenchmark()
            val gScore = glRes?.score ?: 0

            withContext(Dispatchers.Main) {
                gpuScore = gScore
                gpuAvailable = glRes != null
                gpuDetail = if (glRes != null) {
                    "${glRes.rendererName} · ${"%.1f".format(glRes.fps)} FPS"
                } else {
                    "Unavailable (EGL/GLES2 failed)"
                }
                progress = 0.86f
                stage = "Storage Sequential I/O..."
            }
            val tmp = File(ctx.cacheDir, "ultra_bench_io.bin")
            val block = ByteArray(1024 * 1024) { 0x5A }
            var ioScore = 500
            try {
                val tIo = System.nanoTime()
                FileOutputStream(tmp).use { out ->
                    repeat(16) { out.write(block) }
                    out.fd.sync()
                }
                FileInputStream(tmp).use { inp ->
                    val buf = ByteArray(1024 * 1024)
                    while (inp.read(buf) > 0) { /* read */ }
                }
                val ioSec = ((System.nanoTime() - tIo) / 1_000_000_000.0).coerceAtLeast(0.01)
                val mbS = 32.0 / ioSec
                ioScore = (mbS * 8.0).toInt().coerceIn(50, 25000)
            } finally {
                tmp.delete()
            }

            val total = sScore + mScore + rMemScore + gScore + ioScore
            val run = BenchmarkRunEntity(
                cpuSingle = sScore,
                cpuMulti = mScore,
                memoryScore = rMemScore,
                gpuScore = gScore,
                storageScore = ioScore,
                totalScore = total,
                stabilityMinPct = stabilityPct,
                notes = "Ultra booster internal scale"
            )
            onSaveRun(run)
            withContext(Dispatchers.Main) {
                storageScore = ioScore
                progress = 1f
                stage = "Completed · Total $total (app scale)"
                running = false
            }
        }
    }

    fun run2MinStabilityTest() {
        if (running || stabilityRunning) return
        stabilityRunning = true
        stabilitySamples.clear()
        stabilitySecLeft = 120
        scope.launch(Dispatchers.Default) {
            val baselineMs = cpuWork(260_000).toFloat()
            val endAt = System.currentTimeMillis() + 120_000L
            while (System.currentTimeMillis() < endAt && stabilityRunning) {
                val ms = cpuWork(260_000).toFloat()
                val pct = ((baselineMs / ms) * 100f).coerceIn(10f, 115f)
                val left = ((endAt - System.currentTimeMillis()) / 1000L).toInt().coerceAtLeast(0)
                withContext(Dispatchers.Main) {
                    stabilitySamples.add(pct)
                    stabilityPct = stabilitySamples.minOrNull() ?: pct
                    stabilitySecLeft = left
                }
                delay(400L)
            }
            withContext(Dispatchers.Main) { stabilityRunning = false }
        }
    }

    fun run3SecFrameTest() {
        if (testingFrames) return
        testingFrames = true
        val samples = mutableListOf<Float>()
        val ch = Choreographer.getInstance()
        var last = 0L
        val start = System.currentTimeMillis()
        val cb = object : Choreographer.FrameCallback {
            override fun doFrame(frameTimeNanos: Long) {
                if (last != 0L) {
                    val dt = (frameTimeNanos - last) / 1_000_000f
                    if (dt in 2f..200f) samples.add(dt)
                }
                last = frameTimeNanos
                if (System.currentTimeMillis() - start < 3000L) {
                    ch.postFrameCallback(this)
                } else {
                    val avgMs = if (samples.isNotEmpty()) samples.average() else 16.6
                    val fps = 1000.0 / avgMs
                    val jank = samples.count { it > avgMs * 1.5 }
                    frameTestResult = "${"%.1f".format(fps)} FPS avg · ${samples.size} frames · $jank janky"
                    testingFrames = false
                }
            }
        }
        ch.postFrameCallback(cb)
    }

    val totalCurrent = cpuSingle + cpuMulti + memScore + gpuScore + storageScore

    ThemeBackdrop(mode = UltraThemeMode.ICE_LAB) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            TestPageHeader(title = s.benchmark, onBack = onBack)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                UltraCard(modifier = Modifier.fillMaxWidth(), elevated = true, doubleBorder = true) {
                    Text("ULTRA BOOSTER INTERNAL SCALE", style = MaterialTheme.typography.labelSmall, color = pal.secondary)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        if (totalCurrent > 0) "$totalCurrent pts" else "Ready to Benchmark",
                        style = MaterialTheme.typography.displayMedium,
                        color = pal.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text("Scores use this app's own scale for comparing runs on this device.", style = MaterialTheme.typography.bodyMedium, color = pal.textSecondary)
                    Spacer(Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                        color = pal.secondary,
                        trackColor = pal.hairline
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(stage, style = MaterialTheme.typography.labelMedium, color = pal.textSecondary)
                    Spacer(Modifier.height(12.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MetricChip("CPU 1C", "$cpuSingle", pal.primary, Modifier.weight(1f))
                        MetricChip("CPU MC", "$cpuMulti", pal.secondary, Modifier.weight(1f))
                        MetricChip("Memory", "$memScore", pal.text, Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MetricChip("GPU (GLES2)", if (gpuAvailable) "$gpuScore" else "N/A", pal.secondary, Modifier.weight(1f))
                        MetricChip("Storage", "$storageScore", pal.pass, Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(gpuDetail, style = MaterialTheme.typography.labelSmall, color = pal.textSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }

                UltraCard(modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("2-Minute Stability Test", style = MaterialTheme.typography.titleMedium, color = pal.text, modifier = Modifier.weight(1f))
                        if (stabilityRunning) Text("${stabilitySecLeft}s left", color = pal.warn, style = MaterialTheme.typography.labelLarge)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        if (stabilityPct > 0f) "Minimum sustained: ${"%.1f".format(stabilityPct)}%" else "Measures thermal throttling over 120 seconds.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = pal.textSecondary
                    )
                    if (stabilitySamples.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(64.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(pal.background)
                        ) {
                            val bw = size.width / stabilitySamples.size.coerceAtLeast(1)
                            stabilitySamples.forEachIndexed { idx, pct ->
                                val h = ((pct / 115f) * size.height).coerceIn(4f, size.height)
                                drawLine(
                                    color = if (pct < 75f) pal.warn else pal.secondary,
                                    start = Offset(idx * bw, size.height),
                                    end = Offset(idx * bw, size.height - h),
                                    strokeWidth = bw.coerceAtLeast(2f)
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    UltraSecondaryButton(
                        text = if (stabilityRunning) "Stop Stability Test" else "Start 2-Min Stability Test",
                        onClick = { if (stabilityRunning) stabilityRunning = false else run2MinStabilityTest() },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                SectionLabel("App Performance")
                UltraCard(modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MetricChip("Live FPS", "${"%.0f".format(liveFps)}", pal.pass, Modifier.weight(1f))
                        MetricChip("Cold Start", "${startupElapsedMs.coerceAtMost(9999)} ms", pal.secondary, Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(8.dp))
                    Text("3s Frame Test: $frameTestResult", style = MaterialTheme.typography.bodyMedium, color = pal.textSecondary)
                    Spacer(Modifier.height(10.dp))
                    UltraSecondaryButton(
                        text = if (testingFrames) "Sampling 3s…" else "Run 3-Second Frame Test",
                        enabled = !testingFrames,
                        onClick = { run3SecFrameTest() },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (runs.isNotEmpty()) {
                    SectionLabel("Run History")
                    val fmt = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }
                    runs.take(10).forEach { r ->
                        UltraCard(modifier = Modifier.fillMaxWidth()) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${r.totalScore} pts", style = MaterialTheme.typography.titleMedium, color = pal.secondary)
                                Text(fmt.format(Date(r.timestamp)), style = MaterialTheme.typography.labelSmall, color = pal.textSecondary)
                            }
                            Text(
                                "1C ${r.cpuSingle} · MC ${r.cpuMulti} · MEM ${r.memoryScore} · GPU ${r.gpuScore} · IO ${r.storageScore}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = pal.textSecondary
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }

            BottomActionBar {
                if (totalCurrent > 0) {
                    UltraSecondaryButton(
                        text = s.share,
                        icon = Icons.Outlined.Share,
                        onClick = {
                            val txt = "Ultra booster Benchmark (internal scale)\nTotal: $totalCurrent\nCPU Single: $cpuSingle | Multi: $cpuMulti\nMemory: $memScore | GPU: $gpuScore | Storage: $storageScore"
                            SystemHelpers.shareText(ctx, "Share Benchmark", txt)
                        },
                        modifier = Modifier.weight(0.45f)
                    )
                }
                UltraPrimaryButton(
                    text = if (running) "Running…" else "Run Benchmark",
                    icon = Icons.Outlined.Speed,
                    enabled = !running && !stabilityRunning,
                    onClick = { runFullBenchmark() },
                    modifier = Modifier.weight(if (totalCurrent > 0) 0.55f else 1f)
                )
            }
        }
    }
}
