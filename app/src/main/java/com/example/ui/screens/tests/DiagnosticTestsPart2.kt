package com.example.ui.screens.tests

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.core.SystemHelpers
import com.example.ui.components.MetricChip
import com.example.ui.components.UltraCard
import com.example.ui.theme.AccentBlue
import com.example.ui.theme.AccentMint
import com.example.ui.theme.PureBlack
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.SurfaceBorder
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

// 6. Sensors test
@Composable
fun SensorsTestContent(onSummary: (String) -> Unit) {
    val ctx = LocalContext.current
    val sm = remember { ctx.getSystemService(SensorManager::class.java) }
    val sensorList = remember { sm?.getSensorList(Sensor.TYPE_ALL) ?: emptyList() }
    val values = remember { mutableStateMapOf<Int, String>() }
    var tiltX by remember { mutableFloatStateOf(0f) }
    var tiltY by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(sensorList.size) { onSummary("${sensorList.size} sensors") }

    DisposableEffect(sm) {
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val str = event.values.take(3).joinToString(", ") { "%.2f".format(it) }
                values[event.sensor.type] = str
                if (event.sensor.type == Sensor.TYPE_ACCELEROMETER) {
                    tiltX = event.values[0]
                    tiltY = event.values[1]
                }
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }
        sensorList.take(20).forEach { sm?.registerListener(listener, it, SensorManager.SENSOR_DELAY_UI) }
        onDispose { sm?.unregisterListener(listener) }
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        UltraCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
            Text("Tilt Bubble Level (${sensorList.size} sensors found)", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Spacer(Modifier.height(10.dp))
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Canvas(modifier = Modifier.size(130.dp)) {
                    val r = size.minDimension / 2f
                    drawCircle(SurfaceBorder, radius = r, style = Stroke(3f))
                    drawCircle(SurfaceBorder, radius = r * 0.4f, style = Stroke(2f))
                    val bx = (center.x - (tiltX / 9.8f) * r * 0.75f).coerceIn(16f, size.width - 16f)
                    val by = (center.y + (tiltY / 9.8f) * r * 0.75f).coerceIn(16f, size.height - 16f)
                    drawCircle(AccentMint, radius = 14.dp.toPx(), center = Offset(bx, by))
                }
            }
        }
        sensorList.take(24).forEach { sensor ->
            UltraCard(modifier = Modifier.fillMaxWidth()) {
                Text(sensor.name, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Text(
                    values[sensor.type] ?: "Waiting for reading...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = AccentBlue
                )
            }
        }
    }
}

// 7. Camera test (CameraX)
@Composable
fun CameraTestContent(onSummary: (String) -> Unit) {
    val ctx = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var hasPerm by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { hasPerm = it }
    var useFront by remember { mutableStateOf(false) }
    var torchOn by remember { mutableStateOf(false) }
    var zoomRatio by remember { mutableFloatStateOf(1f) }
    var maxZoom by remember { mutableFloatStateOf(4f) }
    var cameraRef by remember { mutableStateOf<Camera?>(null) }
    var camError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(useFront) { onSummary(if (useFront) "Front camera" else "Rear camera") }

    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (!hasPerm) {
            UltraCard(modifier = Modifier.fillMaxWidth()) {
                Text("Camera Permission Required", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Spacer(Modifier.height(6.dp))
                Text("Used strictly for live front/back preview, zoom, torch, and autofocus checks.", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = { launcher.launch(Manifest.permission.CAMERA) },
                    colors = ButtonDefaults.buttonColors(containerColor = AccentMint, contentColor = PureBlack)
                ) { Text("Grant Camera Permission") }
            }
        } else {
            val previewView = remember { PreviewView(ctx) }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .clip(RoundedCornerShape(22.dp))
                    .background(PureBlack)
                    .pointerInput(cameraRef) {
                        detectTapGestures { offset ->
                            val factory = previewView.meteringPointFactory
                            val pt = factory.createPoint(offset.x, offset.y)
                            val action = FocusMeteringAction.Builder(pt).build()
                            try { cameraRef?.cameraControl?.startFocusAndMetering(action) } catch (_: Throwable) {}
                        }
                    }
            ) {
                AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
                if (camError != null) {
                    Text(camError!!, color = StatusWarning, modifier = Modifier.align(Alignment.Center).padding(16.dp))
                }
            }
            DisposableEffect(useFront, hasPerm) {
                val future = ProcessCameraProvider.getInstance(ctx)
                var provider: ProcessCameraProvider? = null
                future.addListener({
                    try {
                        provider = future.get()
                        val preview = Preview.Builder().build().also {
                            it.setSurfaceProvider(previewView.surfaceProvider)
                        }
                        val selector = if (useFront) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
                        provider?.unbindAll()
                        val cam = provider?.bindToLifecycle(lifecycleOwner, selector, preview)
                        cameraRef = cam
                        maxZoom = cam?.cameraInfo?.zoomState?.value?.maxZoomRatio?.coerceAtLeast(1f) ?: 4f
                        zoomRatio = 1f
                        camError = null
                    } catch (t: Throwable) {
                        camError = "Camera unavailable: ${t.message}"
                    }
                }, ContextCompat.getMainExecutor(ctx))
                onDispose {
                    try { provider?.unbindAll() } catch (_: Throwable) {}
                }
            }
            UltraCard(modifier = Modifier.fillMaxWidth()) {
                Text("Zoom: ${"%.1f".format(zoomRatio)}× (tap preview to autofocus)", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                Slider(
                    value = zoomRatio,
                    onValueChange = {
                        zoomRatio = it
                        try { cameraRef?.cameraControl?.setZoomRatio(it) } catch (_: Throwable) {}
                    },
                    valueRange = 1f..maxZoom.coerceAtLeast(1.5f),
                    colors = SliderDefaults.colors(thumbColor = AccentMint, activeTrackColor = AccentMint)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = { useFront = !useFront; torchOn = false },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = AccentBlue, contentColor = PureBlack)
                    ) { Text(if (useFront) "Use Rear" else "Use Front") }
                    OutlinedButton(
                        onClick = {
                            torchOn = !torchOn
                            try { cameraRef?.cameraControl?.enableTorch(torchOn) } catch (_: Throwable) {}
                        },
                        enabled = !useFront,
                        modifier = Modifier.weight(1f)
                    ) { Text(if (torchOn) "Torch Off" else "Torch On", color = AccentMint) }
                }
            }
        }
    }
}

// 8. Vibration test
@Composable
fun VibrationTestContent(onSummary: (String) -> Unit) {
    val ctx = LocalContext.current
    val vibrator = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ctx.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }
    val hasVib = vibrator?.hasVibrator() == true
    var strength by remember { mutableFloatStateOf(0.8f) }
    LaunchedEffect(hasVib) { onSummary(if (hasVib) "Motor detected" else "No vibrator") }

    fun pulse(ms: Long, amp: Int = 255) {
        if (!hasVib) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator?.vibrate(VibrationEffect.createOneShot(ms, amp.coerceIn(1, 255)))
        } else {
            @Suppress("DEPRECATION") vibrator?.vibrate(ms)
        }
    }

    fun pattern(timings: LongArray) {
        if (!hasVib) return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator?.vibrate(VibrationEffect.createWaveform(timings, -1))
        } else {
            @Suppress("DEPRECATION") vibrator?.vibrate(timings, -1)
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        UltraCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
            Text(
                if (hasVib) "Vibration motor available" else "Hardware vibrator not available on this device.",
                style = MaterialTheme.typography.titleMedium,
                color = if (hasVib) AccentMint else StatusWarning
            )
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = { pulse(120) }, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = AccentMint, contentColor = PureBlack)) { Text("Short") }
                Button(onClick = { pulse(600) }, modifier = Modifier.weight(1f), colors = ButtonDefaults.buttonColors(containerColor = AccentBlue, contentColor = PureBlack)) { Text("Long") }
            }
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(onClick = { pattern(longArrayOf(0, 120, 90, 120, 90, 260)) }, modifier = Modifier.weight(1f)) { Text("Pattern", color = TextPrimary) }
                OutlinedButton(onClick = { pattern(longArrayOf(0, 120, 80, 120, 80, 120, 180, 350, 80, 350, 80, 350, 180, 120, 80, 120, 80, 120)) }, modifier = Modifier.weight(1f)) { Text("SOS", color = AccentMint) }
            }
            Spacer(Modifier.height(16.dp))
            Text("Strength Test: ${(strength * 100).toInt()}%", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            Slider(value = strength, onValueChange = { strength = it }, colors = SliderDefaults.colors(thumbColor = AccentMint, activeTrackColor = AccentMint))
            Button(
                onClick = { pulse(280, (strength * 255).toInt()) },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = AccentMint, contentColor = PureBlack)
            ) { Text("Test Strength") }
        }
    }
}

// 9. Battery test
@Composable
fun BatteryTestContent(
    ratedCapacityMah: Int,
    onUpdateRatedCapacity: (Int) -> Unit,
    onSummary: (String) -> Unit
) {
    val ctx = LocalContext.current
    val bat = remember { SystemHelpers.getBatterySnapshot(ctx) }
    var ratedInput by remember(ratedCapacityMah) { mutableStateOf(ratedCapacityMah.toString()) }
    val estimatedMah = bat.chargeCounterMah?.let { cc ->
        if (bat.levelPct > 10) (cc * 100) / bat.levelPct else null
    }
    LaunchedEffect(bat.levelPct) { onSummary("${bat.levelPct}% · ${"%.1f".format(bat.tempC)}°C") }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        UltraCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricChip("Level", "${bat.levelPct}%", AccentMint, Modifier.weight(1f))
                MetricChip("State", bat.statusText, AccentBlue, Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricChip("Temp", "${"%.1f".format(bat.tempC)}°C", if (bat.tempC > 42f) StatusWarning else TextPrimary, Modifier.weight(1f))
                MetricChip("Health", bat.healthText, AccentMint, Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricChip("Source", bat.pluggedText, TextPrimary, Modifier.weight(1f))
                MetricChip("Voltage", "${bat.voltageMv} mV", TextPrimary, Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricChip("Est. Capacity", estimatedMah?.let { "$it mAh" } ?: "Not available", AccentBlue, Modifier.weight(1f))
                MetricChip("Charge Cycles", bat.cycleCount?.toString() ?: "Not available", TextPrimary, Modifier.weight(1f))
            }
        }
        UltraCard(modifier = Modifier.fillMaxWidth()) {
            Text("Rated Capacity (mAh)", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Spacer(Modifier.height(6.dp))
            OutlinedTextField(
                value = ratedInput,
                onValueChange = { v ->
                    ratedInput = v.filter { it.isDigit() }
                    ratedInput.toIntOrNull()?.let(onUpdateRatedCapacity)
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            if (estimatedMah != null && ratedCapacityMah > 0) {
                val ratio = ((estimatedMah.toFloat() / ratedCapacityMah) * 100).toInt()
                Spacer(Modifier.height(8.dp))
                Text("Estimated wear ratio vs rated: $ratio%", style = MaterialTheme.typography.bodyMedium, color = AccentMint)
            }
        }
    }
}
