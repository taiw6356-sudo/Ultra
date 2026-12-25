package com.example.ui.screens.tests

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import coil.compose.AsyncImage
import com.example.core.SystemHelpers
import com.example.ui.components.MetricChip
import com.example.ui.components.UltraCard
import com.example.ui.theme.AccentBlue
import com.example.ui.theme.AccentMint
import com.example.ui.theme.PureBlack
import com.example.ui.theme.StatusFail
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.tan

// 10. Network (Cloudflare real speed test)
@Composable
fun NetworkTestContent(onSummary: (String) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val net = remember { SystemHelpers.getNetworkStatus(ctx) }
    var running by remember { mutableStateOf(false) }
    var stage by remember { mutableStateOf("Idle") }
    var downMbps by remember { mutableDoubleStateOf(0.0) }
    var upMbps by remember { mutableDoubleStateOf(0.0) }
    var pingMs by remember { mutableDoubleStateOf(0.0) }
    var jitterMs by remember { mutableDoubleStateOf(0.0) }
    var packetLoss by remember { mutableIntStateOf(0) }
    var bufferbloatMs by remember { mutableDoubleStateOf(0.0) }
    var dlBloatMs by remember { mutableDoubleStateOf(0.0) }
    var ulBloatMs by remember { mutableDoubleStateOf(0.0) }

    fun runCloudflareTest() {
        if (running) return
        running = true
        stage = "Measuring idle ping & jitter..."
        scope.launch(Dispatchers.IO) {
            val client = OkHttpClient.Builder()
                .connectTimeout(8, TimeUnit.SECONDS)
                .readTimeout(15, TimeUnit.SECONDS)
                .writeTimeout(15, TimeUnit.SECONDS)
                .build()
            val probeClient = client.newBuilder().build()

            suspend fun probeOnce(): Double? {
                val t0 = System.nanoTime()
                return try {
                    val req = Request.Builder().url("https://speed.cloudflare.com/__down?bytes=0").build()
                    probeClient.newCall(req).execute().use { resp ->
                        if (resp.isSuccessful) (System.nanoTime() - t0) / 1_000_000.0 else null
                    }
                } catch (_: Throwable) {
                    null
                }
            }

            val pings = mutableListOf<Double>()
            var lost = 0
            repeat(6) {
                val r = probeOnce()
                if (r != null) pings.add(r) else lost++
            }
            val avgPing = if (pings.isNotEmpty()) pings.average() else 0.0
            val jitter = if (pings.size > 1) pings.zipWithNext { a, b -> abs(a - b) }.average() else 0.0
            withContext(Dispatchers.Main) {
                pingMs = avgPing; jitterMs = jitter; packetLoss = (lost * 100) / 6
                stage = "Downloading 5 MB + measuring bufferbloat..."
            }

            var dMbps = 0.0
            val dlProbes = mutableListOf<Double>()
            coroutineScope {
                val dlActive = AtomicBoolean(true)
                val probeJob = async(Dispatchers.IO) {
                    while (dlActive.get()) {
                        probeOnce()?.let { synchronized(dlProbes) { dlProbes.add(it) } }
                        delay(120L)
                    }
                }
                val tDown = System.nanoTime()
                try {
                    val req = Request.Builder().url("https://speed.cloudflare.com/__down?bytes=5000000").build()
                    client.newCall(req).execute().use { resp ->
                        val bytes = resp.body?.bytes()?.size ?: 0
                        val sec = ((System.nanoTime() - tDown) / 1_000_000_000.0).coerceAtLeast(0.05)
                        dMbps = (bytes * 8.0) / (sec * 1_000_000.0)
                    }
                } catch (_: Throwable) {
                } finally {
                    dlActive.set(false)
                }
                probeJob.await()
            }
            val dlLoaded = synchronized(dlProbes) { if (dlProbes.isNotEmpty()) dlProbes.average() else avgPing }
            val dlBloat = (dlLoaded - avgPing).coerceAtLeast(0.0)

            withContext(Dispatchers.Main) {
                downMbps = dMbps
                dlBloatMs = dlBloat
                stage = "Uploading 2 MB + measuring bufferbloat..."
            }

            var uMbps = 0.0
            val ulProbes = mutableListOf<Double>()
            coroutineScope {
                val ulActive = AtomicBoolean(true)
                val probeJob = async(Dispatchers.IO) {
                    while (ulActive.get()) {
                        probeOnce()?.let { synchronized(ulProbes) { ulProbes.add(it) } }
                        delay(120L)
                    }
                }
                val tUp = System.nanoTime()
                try {
                    val payload = ByteArray(2_000_000)
                    val body = payload.toRequestBody("application/octet-stream".toMediaType())
                    val req = Request.Builder().url("https://speed.cloudflare.com/__up").post(body).build()
                    client.newCall(req).execute().use {
                        val sec = ((System.nanoTime() - tUp) / 1_000_000_000.0).coerceAtLeast(0.05)
                        uMbps = (payload.size * 8.0) / (sec * 1_000_000.0)
                    }
                } catch (_: Throwable) {
                } finally {
                    ulActive.set(false)
                }
                probeJob.await()
            }
            val ulLoaded = synchronized(ulProbes) { if (ulProbes.isNotEmpty()) ulProbes.average() else avgPing }
            val ulBloat = (ulLoaded - avgPing).coerceAtLeast(0.0)
            val worstBloat = maxOf(dlBloat, ulBloat)

            withContext(Dispatchers.Main) {
                upMbps = uMbps
                ulBloatMs = ulBloat
                bufferbloatMs = worstBloat
                stage = if (dMbps > 0) "Done (Cloudflare · concurrent probes)" else "Offline / blocked"
                running = false
                onSummary("${"%.1f".format(dMbps)}↓ ${"%.1f".format(uMbps)}↑ · +${"%.0f".format(worstBloat)}ms bloat")
            }
        }
    }

    fun shareImage() {
        val bmp = Bitmap.createBitmap(900, 480, Bitmap.Config.ARGB_8888)
        val c = AndroidCanvas(bmp)
        c.drawColor(android.graphics.Color.parseColor("#0A1020"))
        val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.parseColor("#9BE7F5")
            textSize = 44f
        }
        c.drawText("Ultra booster — Network Test", 48f, 80f, p)
        p.color = android.graphics.Color.parseColor("#EEF2FF")
        p.textSize = 34f
        c.drawText("Download: ${"%.2f".format(downMbps)} Mbps", 48f, 170f, p)
        c.drawText("Upload: ${"%.2f".format(upMbps)} Mbps", 48f, 230f, p)
        c.drawText("Ping: ${"%.1f".format(pingMs)} ms  |  Jitter: ${"%.1f".format(jitterMs)} ms", 48f, 290f, p)
        c.drawText("Packet Loss: $packetLoss%  |  Bufferbloat: +${"%.1f".format(bufferbloatMs)} ms", 48f, 350f, p)
        p.color = android.graphics.Color.parseColor("#A7B6D1")
        p.textSize = 24f
        c.drawText("Connection: ${net.type} · Cloudflare endpoint", 48f, 420f, p)
        SystemHelpers.shareBitmap(ctx, "Share Speed Test", bmp, "network_test.png")
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        UltraCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
            Text("${net.type} · $stage", style = MaterialTheme.typography.labelMedium, color = AccentBlue)
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricChip("Download", "${"%.1f".format(downMbps)} Mbps", AccentMint, Modifier.weight(1f))
                MetricChip("Upload", "${"%.1f".format(upMbps)} Mbps", AccentBlue, Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricChip("Ping", "${"%.1f".format(pingMs)} ms", TextPrimary, Modifier.weight(1f))
                MetricChip("Jitter", "${"%.1f".format(jitterMs)} ms", TextPrimary, Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricChip("Loss", "$packetLoss%", if (packetLoss > 0) StatusFail else AccentMint, Modifier.weight(1f))
                MetricChip("Bufferbloat", "+${"%.1f".format(bufferbloatMs)} ms", if (bufferbloatMs > 60) StatusWarning else AccentMint, Modifier.weight(1f))
            }
            Spacer(Modifier.height(6.dp))
            Text(
                "Loaded latency delta · DL +${"%.1f".format(dlBloatMs)} ms · UL +${"%.1f".format(ulBloatMs)} ms",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary
            )
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = { runCloudflareTest() },
                    enabled = !running,
                    modifier = Modifier.weight(1f).height(50.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AccentMint, contentColor = PureBlack)
                ) { Text(if (running) "Testing..." else "Run Speed Test", fontWeight = FontWeight.Bold) }
                OutlinedButton(
                    onClick = { shareImage() },
                    enabled = downMbps > 0,
                    modifier = Modifier.weight(1f).height(50.dp)
                ) { Text("Share Image", color = AccentBlue) }
            }
        }
    }
}

// 11. GPS test
@SuppressLint("MissingPermission")
@Composable
fun GpsTestContent(onSummary: (String) -> Unit) {
    val ctx = LocalContext.current
    var hasPerm by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED)
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { hasPerm = it }
    var location by remember { mutableStateOf<Location?>(null) }
    val track = remember { mutableStateListOf<Pair<Double, Double>>() }
    var showOsmTiles by remember { mutableStateOf(false) }

    DisposableEffect(hasPerm) {
        if (!hasPerm) return@DisposableEffect onDispose {}
        val lm = ctx.getSystemService(LocationManager::class.java)
        val listener = object : LocationListener {
            override fun onLocationChanged(loc: Location) {
                location = loc
                track.add(loc.latitude to loc.longitude)
                if (track.size > 100) track.removeAt(0)
                onSummary("±${"%.0f".format(loc.accuracy)}m accuracy")
            }
            @Deprecated("Deprecated") override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
        }
        try {
            if (lm?.isProviderEnabled(LocationManager.GPS_PROVIDER) == true) {
                lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1500L, 1f, listener)
            }
            if (lm?.isProviderEnabled(LocationManager.NETWORK_PROVIDER) == true) {
                lm.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 2500L, 5f, listener)
            }
        } catch (_: Throwable) {}
        onDispose { try { lm?.removeUpdates(listener) } catch (_: Throwable) {} }
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (!hasPerm) {
            UltraCard(modifier = Modifier.fillMaxWidth()) {
                Text("Location Permission Required", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
                Spacer(Modifier.height(6.dp))
                Text("Reads GPS coordinates, accuracy, altitude, speed, and heading on-device.", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = { launcher.launch(Manifest.permission.ACCESS_FINE_LOCATION) },
                    colors = ButtonDefaults.buttonColors(containerColor = AccentMint, contentColor = PureBlack)
                ) { Text("Grant Location Permission") }
            }
        } else {
            val loc = location
            UltraCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricChip("Latitude", loc?.let { "%.5f".format(it.latitude) } ?: "Waiting...", AccentMint, Modifier.weight(1f))
                    MetricChip("Longitude", loc?.let { "%.5f".format(it.longitude) } ?: "Waiting...", AccentMint, Modifier.weight(1f))
                }
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricChip("Accuracy", loc?.let { "±${"%.1f".format(it.accuracy)} m" } ?: "—", AccentBlue, Modifier.weight(1f))
                    MetricChip("Altitude", loc?.let { "${"%.1f".format(it.altitude)} m" } ?: "—", TextPrimary, Modifier.weight(1f))
                }
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricChip("Speed", loc?.let { "${"%.1f".format(it.speed * 3.6f)} km/h" } ?: "—", TextPrimary, Modifier.weight(1f))
                    MetricChip("Heading", loc?.let { "${"%.0f".format(it.bearing)}°" } ?: "—", TextPrimary, Modifier.weight(1f))
                }
                Spacer(Modifier.height(10.dp))
                Text("Track points logged: ${track.size}", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("OpenStreetMap tile preview (uses internet)", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                    Switch(
                        checked = showOsmTiles,
                        onCheckedChange = { showOsmTiles = it },
                        colors = SwitchDefaults.colors(checkedThumbColor = PureBlack, checkedTrackColor = AccentBlue)
                    )
                }
                if (showOsmTiles && loc != null) {
                    val zoom = 15
                    val x = floor((loc.longitude + 180.0) / 360.0 * (1 shl zoom)).toInt()
                    val latRad = Math.toRadians(loc.latitude)
                    val y = floor((1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / Math.PI) / 2.0 * (1 shl zoom)).toInt()
                    val url = "https://tile.openstreetmap.org/$zoom/$x/$y.png"
                    Spacer(Modifier.height(10.dp))
                    AsyncImage(
                        model = url,
                        contentDescription = "OpenStreetMap tile",
                        modifier = Modifier.fillMaxWidth().height(180.dp).clip(RoundedCornerShape(16.dp))
                    )
                }
                if (track.size > 1) {
                    Spacer(Modifier.height(10.dp))
                    Canvas(modifier = Modifier.fillMaxWidth().height(90.dp).clip(RoundedCornerShape(14.dp)).background(PureBlack)) {
                        val minLat = track.minOf { it.first }
                        val maxLat = (track.maxOf { it.first } - minLat).coerceAtLeast(0.0001)
                        val minLon = track.minOf { it.second }
                        val maxLon = (track.maxOf { it.second } - minLon).coerceAtLeast(0.0001)
                        val p = Path()
                        track.forEachIndexed { idx, (la, lo) ->
                            val px = (((lo - minLon) / maxLon) * (size.width - 20f) + 10f).toFloat()
                            val py = (size.height - ((la - minLat) / maxLat) * (size.height - 20f) - 10f).toFloat()
                            if (idx == 0) p.moveTo(px, py) else p.lineTo(px, py)
                        }
                        drawPath(p, AccentMint, style = Stroke(3f))
                    }
                }
            }
        }
    }
}

// 12. Storage & RAM (48 MB real sequential write test that deletes its file)
@Composable
fun StorageRamTestContent(onSummary: (String) -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val storage = remember { SystemHelpers.getStorageSnapshot() }
    val ram = remember { SystemHelpers.getRamSnapshot(ctx) }
    var testing by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var writeSpeedMbS by remember { mutableDoubleStateOf(0.0) }
    var status by remember { mutableStateOf("Ready to write & delete a temporary 48 MB file.") }

    fun runWriteTest() {
        if (testing) return
        testing = true
        progress = 0f
        status = "Writing 48 MB to app cache..."
        scope.launch(Dispatchers.IO) {
            val file = File(ctx.cacheDir, "ultra_speed_test_48mb.bin")
            val chunk = ByteArray(1024 * 1024) { (it % 127).toByte() } // 1 MB
            val totalMb = 48
            val t0 = System.nanoTime()
            try {
                FileOutputStream(file).use { out ->
                    for (i in 1..totalMb) {
                        out.write(chunk)
                        withContext(Dispatchers.Main) { progress = i.toFloat() / totalMb }
                    }
                    out.fd.sync()
                }
                val sec = ((System.nanoTime() - t0) / 1_000_000_000.0).coerceAtLeast(0.01)
                val mbPerSec = totalMb / sec
                file.delete()
                withContext(Dispatchers.Main) {
                    writeSpeedMbS = mbPerSec
                    status = "Done! Temporary 48 MB file deleted."
                    onSummary("${"%.0f".format(mbPerSec)} MB/s write")
                }
            } catch (t: Throwable) {
                file.delete()
                withContext(Dispatchers.Main) { status = "Error: ${t.message}" }
            }
            withContext(Dispatchers.Main) { testing = false }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        UltraCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricChip("Storage Used", "${"%.1f".format(storage.usedGb)} / ${"%.1f".format(storage.totalGb)} GB", AccentBlue, Modifier.weight(1f))
                MetricChip("Storage Free", "${"%.1f".format(storage.freeGb)} GB", AccentMint, Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MetricChip("RAM Used", "${ram.usedMb} / ${ram.totalMb} MB", AccentBlue, Modifier.weight(1f))
                MetricChip("RAM Free", "${ram.availMb} MB", AccentMint, Modifier.weight(1f))
            }
            Spacer(Modifier.height(16.dp))
            Text(
                if (writeSpeedMbS > 0) "Sequential Write: ${"%.1f".format(writeSpeedMbS)} MB/s" else "48 MB Write Speed Test",
                style = MaterialTheme.typography.titleMedium,
                color = AccentMint
            )
            Spacer(Modifier.height(6.dp))
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                color = AccentMint
            )
            Spacer(Modifier.height(6.dp))
            Text(status, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = { runWriteTest() },
                enabled = !testing,
                modifier = Modifier.fillMaxWidth().height(50.dp),
                colors = ButtonDefaults.buttonColors(containerColor = AccentMint, contentColor = PureBlack)
            ) { Text(if (testing) "Writing..." else "Run 48 MB Write Test", fontWeight = FontWeight.Bold) }
        }
    }
}

// 13. Bluetooth test
@SuppressLint("MissingPermission")
@Composable
fun BluetoothTestContent(onSummary: (String) -> Unit) {
    val ctx = LocalContext.current
    val bm = remember { ctx.getSystemService(BluetoothManager::class.java) }
    val adapter: BluetoothAdapter? = bm?.adapter
    val neededPerms = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }
    var hasPerm by remember {
        mutableStateOf(neededPerms.all { ContextCompat.checkSelfPermission(ctx, it) == PackageManager.PERMISSION_GRANTED })
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { map ->
        hasPerm = map.values.all { it }
    }
    val devices = remember { mutableStateListOf<String>() }
    var scanning by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                when (intent?.action) {
                    BluetoothDevice.ACTION_FOUND -> {
                        val dev = if (Build.VERSION.SDK_INT >= 33) {
                            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                        } else {
                            @Suppress("DEPRECATION") intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                        }
                        val label = try { dev?.name ?: dev?.address ?: "Device" } catch (_: Throwable) { "Device" }
                        if (!devices.contains(label)) devices.add(label)
                    }
                    BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> scanning = false
                }
            }
        }
        val filter = IntentFilter().apply {
            addAction(BluetoothDevice.ACTION_FOUND)
            addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
        }
        ctx.registerReceiver(receiver, filter)
        onDispose {
            try { ctx.unregisterReceiver(receiver) } catch (_: Throwable) {}
            try { if (hasPerm) adapter?.cancelDiscovery() } catch (_: Throwable) {}
        }
    }

    LaunchedEffect(adapter?.isEnabled, devices.size) {
        onSummary(if (adapter == null) "Unsupported" else if (!adapter.isEnabled) "Turned off" else "${devices.size} nearby")
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        UltraCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
            val stateLabel = when {
                adapter == null -> "Hardware not supported"
                adapter.isEnabled -> "Enabled"
                else -> "Disabled"
            }
            MetricChip("Adapter State", stateLabel, if (adapter?.isEnabled == true) AccentMint else StatusWarning, Modifier.fillMaxWidth())
            Spacer(Modifier.height(12.dp))
            if (!hasPerm) {
                Button(
                    onClick = { launcher.launch(neededPerms) },
                    colors = ButtonDefaults.buttonColors(containerColor = AccentMint, contentColor = PureBlack)
                ) { Text("Grant Bluetooth Scan Permission") }
            } else {
                Button(
                    onClick = {
                        devices.clear()
                        try {
                            adapter?.cancelDiscovery()
                            scanning = adapter?.startDiscovery() == true
                        } catch (_: Throwable) { scanning = false }
                    },
                    enabled = adapter?.isEnabled == true,
                    colors = ButtonDefaults.buttonColors(containerColor = AccentBlue, contentColor = PureBlack)
                ) { Text(if (scanning) "Scanning..." else "Scan Nearby Devices") }
            }
        }
        devices.forEach { d ->
            UltraCard(modifier = Modifier.fillMaxWidth()) { Text(d, color = TextPrimary) }
        }
    }
}

// 14. Fingerprint / Biometric test
@Composable
fun FingerprintTestContent(onSummary: (String) -> Unit) {
    val ctx = LocalContext.current
    val bioMgr = remember { BiometricManager.from(ctx) }
    val statusCode = remember { bioMgr.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.BIOMETRIC_WEAK) }
    var resultText by remember { mutableStateOf(
        when (statusCode) {
            BiometricManager.BIOMETRIC_SUCCESS -> "Biometric hardware ready. Tap Test Scan."
            BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE -> "No biometric hardware on this device."
            BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE -> "Biometric hardware temporarily unavailable."
            BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> "No fingerprint/biometric enrolled in Settings."
            else -> "Status: Not available ($statusCode)"
        }
    ) }

    fun triggerScan() {
        val activity = ctx as? FragmentActivity ?: run {
            resultText = "Host activity does not support BiometricPrompt."
            return
        }
        val executor = ContextCompat.getMainExecutor(ctx)
        val prompt = BiometricPrompt(activity, executor, object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                resultText = "Authentication succeeded!"
                onSummary("Verified")
            }
            override fun onAuthenticationFailed() {
                resultText = "Fingerprint not recognized — try again."
            }
            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                resultText = "Stopped: $errString"
            }
        })
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Ultra booster Biometric Check")
            .setSubtitle("Confirm your fingerprint sensor responds")
            .setNegativeButtonText("Cancel")
            .build()
        prompt.authenticate(info)
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        UltraCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
            Text("Sensor Status", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
            Spacer(Modifier.height(6.dp))
            Text(resultText, style = MaterialTheme.typography.titleMedium, color = if (statusCode == BiometricManager.BIOMETRIC_SUCCESS) AccentMint else StatusWarning)
            Spacer(Modifier.height(14.dp))
            Button(
                onClick = { triggerScan() },
                enabled = statusCode == BiometricManager.BIOMETRIC_SUCCESS,
                modifier = Modifier.fillMaxWidth().height(50.dp),
                colors = ButtonDefaults.buttonColors(containerColor = AccentMint, contentColor = PureBlack)
            ) { Text("Test Biometric Scan", fontWeight = FontWeight.Bold) }
        }
    }
}
