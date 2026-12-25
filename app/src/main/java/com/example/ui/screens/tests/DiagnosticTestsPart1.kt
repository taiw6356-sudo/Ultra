package com.example.ui.screens.tests

import android.Manifest
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.view.Choreographer
import android.view.MotionEvent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInteropFilter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.core.SystemHelpers
import com.example.ui.components.MetricChip
import com.example.ui.components.UltraCard
import com.example.ui.theme.AccentBlue
import com.example.ui.theme.AccentMint
import com.example.ui.theme.AccentMintDim
import com.example.ui.theme.PureBlack
import com.example.ui.theme.StatusFail
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.SurfaceBorder
import com.example.ui.theme.SurfaceCardElevated
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.log10
import kotlin.math.sin
import kotlin.math.sqrt

// 1. Display test
@Composable
fun DisplayTestContent(onSummary: (String) -> Unit) {
    val ctx = LocalContext.current
    val disp = remember { SystemHelpers.getDisplaySnapshot(ctx) }
    var fullColorMode by remember { mutableStateOf<Int?>(null) }
    val modes = listOf("Red", "Green", "Blue", "White", "Black", "Gray", "Gradient")

    LaunchedEffect(disp) {
        onSummary("${disp.widthPx}x${disp.heightPx} · ${"%.0f".format(disp.refreshHz)}Hz")
    }

    if (fullColorMode != null) {
        val idx = fullColorMode!!
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    when (idx) {
                        0 -> Color.Red
                        1 -> Color.Green
                        2 -> Color.Blue
                        3 -> Color.White
                        4 -> Color.Black
                        5 -> Color(0xFF808080)
                        else -> Color.Black
                    }
                )
                .clickable {
                    fullColorMode = if (idx < modes.lastIndex) idx + 1 else null
                }
        ) {
            if (idx == 6) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(listOf(Color.Black, AccentMint, AccentBlue, Color.White)))
                )
            }
            Text(
                text = "${modes[idx]} — Tap for next",
                color = if (idx == 3) Color.Black else Color.White,
                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 42.dp)
                    .background(Color.Black.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 14.dp, vertical = 6.dp)
            )
        }
        return
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        UltraCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricChip("Resolution", "${disp.widthPx}×${disp.heightPx}", AccentMint, Modifier.weight(1f))
                MetricChip("Refresh", "${"%.0f".format(disp.refreshHz)} Hz", AccentBlue, Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricChip("Density", "${disp.densityDpi} dpi", TextPrimary, Modifier.weight(1f))
                MetricChip("Size", "${"%.2f".format(disp.diagonalInches)}\"", TextPrimary, Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricChip("HDR", if (disp.hdrSupported) "Supported" else "No", if (disp.hdrSupported) AccentMint else TextSecondary, Modifier.weight(1f))
                MetricChip("Modes", disp.supportedModesHz.joinToString("/") { "${it.toInt()}" } + "Hz", AccentBlue, Modifier.weight(1f))
            }
        }
        UltraCard(modifier = Modifier.fillMaxWidth()) {
            Text("Dead Pixel & Gradient Check", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Spacer(Modifier.height(6.dp))
            Text("Opens full-screen color panels. Tap anywhere to cycle through colors and exit.", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = { fullColorMode = 0 },
                modifier = Modifier.fillMaxWidth().height(50.dp),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = AccentMint, contentColor = PureBlack)
            ) { Text("Start Full-Screen Color Cycle", fontWeight = FontWeight.Bold) }
        }
    }
}

// 2. Refresh rate test
@Composable
fun RefreshRateTestContent(onSummary: (String) -> Unit) {
    val frameTimes = remember { mutableStateListOf<Float>() }
    var currentHz by remember { mutableFloatStateOf(0f) }
    var skippedFrames by remember { mutableIntStateOf(0) }
    var avgFrameMs by remember { mutableFloatStateOf(0f) }
    var motionPhase by remember { mutableFloatStateOf(0f) }
    var motionTest by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val choreographer = Choreographer.getInstance()
        var lastNs = 0L
        var active = true
        val callback = object : Choreographer.FrameCallback {
            override fun doFrame(frameTimeNanos: Long) {
                if (!active) return
                if (lastNs != 0L) {
                    val dtMs = (frameTimeNanos - lastNs) / 1_000_000f
                    if (dtMs in 2f..250f) {
                        frameTimes.add(dtMs)
                        if (frameTimes.size > 90) frameTimes.removeAt(0)
                        val avg = frameTimes.average().toFloat()
                        avgFrameMs = avg
                        if (avg > 0f) currentHz = 1000f / avg
                        if (dtMs > avg * 1.65f && frameTimes.size > 15) skippedFrames++
                    }
                    motionPhase = (motionPhase + dtMs * 0.00055f) % 1f
                }
                lastNs = frameTimeNanos
                choreographer.postFrameCallback(this)
            }
        }
        choreographer.postFrameCallback(callback)
        onDispose {
            active = false
            choreographer.removeFrameCallback(callback)
        }
    }

    LaunchedEffect(currentHz.toInt()) {
        if (currentHz > 10f) onSummary("${"%.1f".format(currentHz)} Hz measured")
    }

    if (motionTest) {
        Box(
            modifier = Modifier.fillMaxSize().background(PureBlack).clickable { motionTest = false }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val x1 = motionPhase * size.width
                val x2 = ((motionPhase * 1.8f) % 1f) * size.width
                drawRect(AccentMint, Offset(x1, size.height * 0.25f), Size(44.dp.toPx(), 44.dp.toPx()))
                drawRect(AccentBlue, Offset(x2, size.height * 0.55f), Size(44.dp.toPx(), 44.dp.toPx()))
            }
            Text(
                "${"%.1f".format(currentHz)} Hz · Tap to exit motion test",
                color = TextPrimary,
                modifier = Modifier.align(Alignment.BottomCenter).padding(32.dp)
            )
        }
        return
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        UltraCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricChip("Live Hz", "${"%.1f".format(currentHz)}", AccentMint, Modifier.weight(1f))
                MetricChip("Frame ms", "${"%.1f".format(avgFrameMs)}", AccentBlue, Modifier.weight(1f))
                MetricChip("Skipped", "$skippedFrames", if (skippedFrames > 0) StatusWarning else AccentMint, Modifier.weight(1f))
            }
            Spacer(Modifier.height(14.dp))
            Text("FRAME TIME GRAPH (MS)", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
            Spacer(Modifier.height(8.dp))
            Canvas(
                modifier = Modifier.fillMaxWidth().height(120.dp)
                    .clip(RoundedCornerShape(14.dp)).background(PureBlack)
            ) {
                if (frameTimes.size > 1) {
                    val maxMs = 40f
                    val step = size.width / (90f)
                    val path = Path()
                    frameTimes.forEachIndexed { idx, ms ->
                        val x = idx * step
                        val y = size.height - (ms.coerceAtMost(maxMs) / maxMs) * size.height
                        if (idx == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    drawLine(
                        color = SurfaceBorder,
                        start = Offset(0f, size.height - (16.67f / maxMs) * size.height),
                        end = Offset(size.width, size.height - (16.67f / maxMs) * size.height),
                        strokeWidth = 2f
                    )
                    drawPath(path, AccentMint, style = Stroke(width = 3f))
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = { motionTest = true },
                modifier = Modifier.weight(1f).height(50.dp),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = AccentBlue, contentColor = PureBlack)
            ) { Text("Motion Test", fontWeight = FontWeight.Bold) }
            OutlinedButton(
                onClick = { skippedFrames = 0; frameTimes.clear() },
                modifier = Modifier.weight(1f).height(50.dp),
                shape = RoundedCornerShape(18.dp)
            ) { Text("Reset Counter", color = TextPrimary) }
        }
    }
}

// 3. Touch test (Grid, Edge / Line, and Ghost Watch)
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun TouchTestContent(onSummary: (String) -> Unit) {
    val cols = 6
    val rows = 8
    var subMode by remember { mutableStateOf("Grid") } // Grid, Edge/Line, Ghost
    val touched = remember { mutableStateListOf<Boolean>().apply { repeat(cols * rows) { add(false) } } }
    // Edge/Line segments: 0=Top, 1=Bottom, 2=Left, 3=Right, 4=Diag\, 5=Diag/
    val lineHits = remember { mutableStateListOf(false, false, false, false, false, false) }
    var activePointers by remember { mutableIntStateOf(0) }
    var maxPointers by remember { mutableIntStateOf(0) }
    var pressure by remember { mutableFloatStateOf(0f) }
    var ghostCount by remember { mutableIntStateOf(0) }
    var ghostWatching by remember { mutableStateOf(false) }
    var ghostSecLeft by remember { mutableIntStateOf(10) }
    var lastGhostInfo by remember { mutableStateOf("No unexpected touches recorded.") }
    var boxW by remember { mutableFloatStateOf(0f) }
    var boxH by remember { mutableFloatStateOf(0f) }
    var lastPt by remember { mutableStateOf<Offset?>(null) }
    var lastEventMs by remember { mutableStateOf(0L) }
    val trail = remember { mutableStateListOf<Offset>() }

    LaunchedEffect(subMode, ghostWatching, ghostSecLeft) {
        if (subMode == "Ghost" && ghostWatching && ghostSecLeft > 0) {
            delay(1000L)
            ghostSecLeft--
            if (ghostSecLeft == 0) ghostWatching = false
        }
    }

    val clearedCount = touched.count { it }
    val lineCount = lineHits.count { it }
    LaunchedEffect(clearedCount, lineCount, maxPointers, ghostCount) {
        onSummary("$clearedCount/${cols * rows} grid · $lineCount/6 lines · ${maxPointers}pt · $ghostCount ghost")
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Grid", "Edge/Line", "Ghost").forEach { m ->
                FilterChip(
                    selected = subMode == m,
                    onClick = {
                        subMode = m
                        trail.clear()
                        if (m != "Ghost") ghostWatching = false
                    },
                    label = { Text(m) },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = AccentMintDim, selectedLabelColor = AccentMint)
                )
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            when (subMode) {
                "Grid" -> {
                    MetricChip("Grid", "$clearedCount/${cols * rows}", AccentMint, Modifier.weight(1f))
                    MetricChip("Fingers", "$activePointers (max $maxPointers)", AccentBlue, Modifier.weight(1f))
                }
                "Edge/Line" -> {
                    MetricChip("Lines", "$lineCount / 6", AccentMint, Modifier.weight(1f))
                    MetricChip("Pressure", "${"%.2f".format(pressure)}", AccentBlue, Modifier.weight(1f))
                }
                else -> {
                    MetricChip("Ghost", "$ghostCount", if (ghostCount > 0) StatusFail else AccentMint, Modifier.weight(1f))
                    MetricChip("Timer", "${ghostSecLeft}s", AccentBlue, Modifier.weight(1f))
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(14.dp))
                .background(SurfaceCardElevated)
                .pointerInteropFilter { event ->
                    val nowMs = System.currentTimeMillis()
                    when (event.actionMasked) {
                        MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN, MotionEvent.ACTION_MOVE -> {
                            activePointers = event.pointerCount
                            if (activePointers > maxPointers) maxPointers = activePointers
                            pressure = event.pressure
                            for (i in 0 until event.pointerCount) {
                                val x = event.getX(i)
                                val y = event.getY(i)
                                val pt = Offset(x, y)
                                trail.add(pt)
                                if (trail.size > 140) trail.removeAt(0)

                                if (subMode == "Ghost" && ghostWatching) {
                                    ghostCount++
                                    lastGhostInfo = "Touch at (${x.toInt()}, ${y.toInt()}) p=${"%.2f".format(event.pressure)}"
                                } else {
                                    // Detect sudden impossible jump or invalid pressure as ghost anomaly
                                    val prev = lastPt
                                    if (prev != null && nowMs - lastEventMs in 1..24) {
                                        val jump = sqrt((x - prev.x) * (x - prev.x) + (y - prev.y) * (y - prev.y))
                                        if (jump > 260f && event.pointerCount == 1) ghostCount++
                                    }
                                    if (event.pressure < 0f || event.pointerCount > 10) ghostCount++
                                    lastPt = pt
                                    lastEventMs = nowMs
                                }

                                if (boxW > 0f && boxH > 0f) {
                                    if (subMode == "Grid") {
                                        val c = ((x / boxW) * cols).toInt().coerceIn(0, cols - 1)
                                        val r = ((y / boxH) * rows).toInt().coerceIn(0, rows - 1)
                                        touched[r * cols + c] = true
                                    } else if (subMode == "Edge/Line") {
                                        val edgeTol = boxW * 0.08f
                                        if (y <= edgeTol) lineHits[0] = true
                                        if (y >= boxH - edgeTol) lineHits[1] = true
                                        if (x <= edgeTol) lineHits[2] = true
                                        if (x >= boxW - edgeTol) lineHits[3] = true
                                        val nx = x / boxW
                                        val ny = y / boxH
                                        if (abs(nx - ny) < 0.08f) lineHits[4] = true
                                        if (abs(nx - (1f - ny)) < 0.08f) lineHits[5] = true
                                    }
                                }
                            }
                        }
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                            activePointers = 0
                            pressure = 0f
                            lastPt = null
                        }
                        MotionEvent.ACTION_POINTER_UP -> {
                            activePointers = (event.pointerCount - 1).coerceAtLeast(0)
                        }
                    }
                    true
                }
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                boxW = size.width
                boxH = size.height
                when (subMode) {
                    "Grid" -> {
                        val cw = size.width / cols
                        val ch = size.height / rows
                        for (r in 0 until rows) {
                            for (c in 0 until cols) {
                                val hit = touched[r * cols + c]
                                drawRect(
                                    color = if (hit) AccentMint.copy(alpha = 0.35f) else Color.Transparent,
                                    topLeft = Offset(c * cw, r * ch),
                                    size = Size(cw, ch)
                                )
                                drawRect(
                                    color = SurfaceBorder,
                                    topLeft = Offset(c * cw, r * ch),
                                    size = Size(cw, ch),
                                    style = Stroke(width = 1.5f)
                                )
                            }
                        }
                    }
                    "Edge/Line" -> {
                        val sw = 18.dp.toPx()
                        val col = { idx: Int -> if (lineHits[idx]) AccentMint else SurfaceBorder }
                        drawLine(col(0), Offset(0f, sw / 2f), Offset(size.width, sw / 2f), sw)
                        drawLine(col(1), Offset(0f, size.height - sw / 2f), Offset(size.width, size.height - sw / 2f), sw)
                        drawLine(col(2), Offset(sw / 2f, 0f), Offset(sw / 2f, size.height), sw)
                        drawLine(col(3), Offset(size.width - sw / 2f, 0f), Offset(size.width - sw / 2f, size.height), sw)
                        drawLine(col(4), Offset(0f, 0f), Offset(size.width, size.height), sw * 0.65f)
                        drawLine(col(5), Offset(size.width, 0f), Offset(0f, size.height), sw * 0.65f)
                    }
                    else -> {
                        // Ghost Watch: highlight any detected phantom touches clearly
                    }
                }
                for (pt in trail) {
                    drawCircle(
                        if (subMode == "Ghost") StatusFail.copy(alpha = 0.8f) else AccentBlue.copy(alpha = 0.65f),
                        radius = 5.dp.toPx(),
                        center = pt
                    )
                }
            }
            if (subMode == "Ghost") {
                Text(
                    if (ghostWatching) "Hands off! Watching for ghost touches (${ghostSecLeft}s)…" else lastGhostInfo,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (ghostCount > 0) StatusFail else TextSecondary,
                    modifier = Modifier.align(Alignment.Center).padding(16.dp)
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (subMode == "Ghost") {
                Button(
                    onClick = {
                        trail.clear()
                        ghostCount = 0
                        ghostSecLeft = 10
                        lastGhostInfo = "Clean — no ghost touches during watch."
                        ghostWatching = true
                    },
                    enabled = !ghostWatching,
                    colors = ButtonDefaults.buttonColors(containerColor = AccentMint, contentColor = PureBlack)
                ) { Text(if (ghostWatching) "Watching…" else "Start 10s Ghost Watch") }
            } else {
                Text("Ghost anomalies: $ghostCount", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            }
            OutlinedButton(onClick = {
                for (i in touched.indices) touched[i] = false
                for (i in lineHits.indices) lineHits[i] = false
                trail.clear()
                maxPointers = 0
                ghostCount = 0
                ghostWatching = false
                ghostSecLeft = 10
                lastGhostInfo = "No unexpected touches recorded."
            }) { Text("Reset", color = AccentMint) }
        }
    }
}

// 4. Speakers test
@Composable
fun SpeakersTestContent(onSummary: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    var channel by remember { mutableStateOf("Both") }
    var freq by remember { mutableFloatStateOf(440f) }
    var playing by remember { mutableStateOf(false) }
    var playJob by remember { mutableStateOf<Job?>(null) }

    fun stopAudio() {
        playJob?.cancel()
        playJob = null
        playing = false
    }

    fun startTone(sweep: Boolean) {
        stopAudio()
        playing = true
        onSummary(if (sweep) "20Hz-20kHz sweep" else "${freq.toInt()}Hz $channel")
        playJob = scope.launch(Dispatchers.IO) {
            val sr = 44100
            val durSec = if (sweep) 5 else 3
            val totalSamples = sr * durSec
            val buffer = ShortArray(totalSamples * 2)
            var phase = 0.0
            for (i in 0 until totalSamples) {
                if (!isActive) break
                val t = i.toFloat() / totalSamples
                val curFreq = if (sweep) 20.0 * Math.pow(1000.0, t.toDouble()) else freq.toDouble()
                phase += 2.0 * PI * curFreq / sr
                val sample = (sin(phase) * 18000).toInt().toShort()
                buffer[i * 2] = if (channel == "Right") 0 else sample
                buffer[i * 2 + 1] = if (channel == "Left") 0 else sample
            }
            try {
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(sr)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                            .build()
                    )
                    .setBufferSizeInBytes(buffer.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(buffer, 0, buffer.size)
                track.play()
                delay(durSec * 1000L)
                track.stop()
                track.release()
            } catch (_: Throwable) {}
            withContext(Dispatchers.Main) { playing = false }
        }
    }

    DisposableEffect(Unit) { onDispose { stopAudio() } }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        UltraCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
            Text("Channel", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Left", "Both", "Right").forEach { c ->
                    FilterChip(
                        selected = channel == c,
                        onClick = { channel = c },
                        label = { Text(c) },
                        colors = FilterChipDefaults.filterChipColors(selectedContainerColor = AccentMintDim, selectedLabelColor = AccentMint)
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Text("Frequency: ${freq.toInt()} Hz", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Slider(
                value = freq,
                onValueChange = { freq = it },
                valueRange = 100f..8000f,
                colors = SliderDefaults.colors(thumbColor = AccentMint, activeTrackColor = AccentMint)
            )
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = { if (playing) stopAudio() else startTone(false) },
                    modifier = Modifier.weight(1f).height(50.dp),
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = if (playing) StatusFail else AccentMint, contentColor = PureBlack)
                ) { Text(if (playing) "Stop" else "Play Tone", fontWeight = FontWeight.Bold) }
                OutlinedButton(
                    onClick = { startTone(true) },
                    modifier = Modifier.weight(1f).height(50.dp),
                    shape = RoundedCornerShape(18.dp)
                ) { Text("20Hz–20kHz", color = AccentBlue) }
            }
        }
    }
}

// 5. Microphone test
@Composable
fun MicrophoneTestContent(onSummary: (String) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var hasPerm by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
    }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasPerm = granted
    }
    var recording by remember { mutableStateOf(false) }
    var dbLevel by remember { mutableFloatStateOf(-60f) }
    var clippingEvents by remember { mutableIntStateOf(0) }
    val wave = remember { mutableStateListOf<Float>() }
    var savedPcm by remember { mutableStateOf<ShortArray?>(null) }
    var statusText by remember { mutableStateOf("Ready to record 4 seconds.") }

    fun record4s() {
        if (!hasPerm || recording) return
        recording = true
        clippingEvents = 0
        wave.clear()
        statusText = "Recording 4 seconds..."
        scope.launch(Dispatchers.IO) {
            val sr = 16000
            val minBuf = AudioRecord.getMinBufferSize(sr, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT).coerceAtLeast(2048)
            val total = sr * 4
            val out = ShortArray(total)
            try {
                @Suppress("MissingPermission")
                val rec = AudioRecord(MediaRecorder.AudioSource.MIC, sr, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, minBuf)
                rec.startRecording()
                var offset = 0
                val chunk = ShortArray(1024)
                while (offset < total && isActive) {
                    val read = rec.read(chunk, 0, minOf(chunk.size, total - offset))
                    if (read > 0) {
                        var sumSq = 0.0
                        var clips = 0
                        for (i in 0 until read) {
                            val s = chunk[i]
                            out[offset + i] = s
                            sumSq += (s * s).toDouble()
                            if (abs(s.toInt()) >= 31000) clips++
                        }
                        val rms = sqrt(sumSq / read) / 32768.0
                        val db = if (rms > 1e-6) (20.0 * log10(rms)).toFloat() else -60f
                        withContext(Dispatchers.Main) {
                            dbLevel = db
                            clippingEvents += clips
                            wave.add(rms.toFloat().coerceIn(0f, 1f))
                            if (wave.size > 60) wave.removeAt(0)
                        }
                        offset += read
                    }
                }
                rec.stop()
                rec.release()
                savedPcm = out
                withContext(Dispatchers.Main) {
                    statusText = "Recorded 4 s. Peak clipping: $clippingEvents"
                    onSummary("Recorded 4s · ${"%.0f".format(dbLevel)} dBFS")
                }
            } catch (t: Throwable) {
                withContext(Dispatchers.Main) { statusText = "Mic error: ${t.message}" }
            }
            withContext(Dispatchers.Main) { recording = false }
        }
    }

    fun playback() {
        val pcm = savedPcm ?: return
        statusText = "Playing back..."
        scope.launch(Dispatchers.IO) {
            try {
                val track = AudioTrack.Builder()
                    .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).build())
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setSampleRate(16000)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(pcm.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(pcm, 0, pcm.size)
                track.play()
                delay(4100L)
                track.stop()
                track.release()
            } catch (_: Throwable) {}
            withContext(Dispatchers.Main) { statusText = "Playback finished." }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (!hasPerm) {
            UltraCard(modifier = Modifier.fillMaxWidth()) {
                Text("Microphone Permission Required", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Spacer(Modifier.height(6.dp))
                Text("Used only on-device to measure live level and play back a 4-second clip.", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = { permLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                    colors = ButtonDefaults.buttonColors(containerColor = AccentMint, contentColor = PureBlack)
                ) { Text("Grant Microphone Permission") }
            }
        } else {
            UltraCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricChip("Level", "${"%.1f".format(dbLevel)} dBFS", AccentMint, Modifier.weight(1f))
                    MetricChip("Clips", "$clippingEvents", if (clippingEvents > 0) StatusFail else AccentBlue, Modifier.weight(1f))
                }
                Spacer(Modifier.height(12.dp))
                Canvas(
                    modifier = Modifier.fillMaxWidth().height(100.dp)
                        .clip(RoundedCornerShape(14.dp)).background(PureBlack)
                ) {
                    val barW = size.width / 60f
                    wave.forEachIndexed { idx, amp ->
                        val h = (amp * size.height * 2.5f).coerceIn(4f, size.height)
                        drawRect(
                            color = if (amp > 0.85f) StatusFail else AccentMint,
                            topLeft = Offset(idx * barW, (size.height - h) / 2f),
                            size = Size((barW - 2f).coerceAtLeast(2f), h)
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(statusText, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { record4s() },
                        enabled = !recording,
                        modifier = Modifier.weight(1f).height(50.dp),
                        shape = RoundedCornerShape(18.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AccentMint, contentColor = PureBlack)
                    ) { Text(if (recording) "Recording..." else "Record 4s", fontWeight = FontWeight.Bold) }
                    OutlinedButton(
                        onClick = { playback() },
                        enabled = savedPcm != null && !recording,
                        modifier = Modifier.weight(1f).height(50.dp),
                        shape = RoundedCornerShape(18.dp)
                    ) { Text("Play Back", color = AccentBlue) }
                }
            }
        }
    }
}
