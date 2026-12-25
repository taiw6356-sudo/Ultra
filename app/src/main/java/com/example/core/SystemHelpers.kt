package com.example.core

import android.app.ActivityManager
import android.app.GameManager
import android.app.NotificationManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.hardware.display.DisplayManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.PowerManager
import android.os.StatFs
import android.provider.Settings
import android.util.DisplayMetrics
import android.view.Display
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import kotlin.math.sqrt

data class RamSnapshot(
    val totalMb: Long,
    val usedMb: Long,
    val availMb: Long,
    val lowMemory: Boolean
) {
    val usedFraction: Float get() = if (totalMb > 0) (usedMb.toFloat() / totalMb.toFloat()).coerceIn(0f, 1f) else 0f
}

data class StorageSnapshot(
    val totalGb: Float,
    val usedGb: Float,
    val freeGb: Float
) {
    val usedFraction: Float get() = if (totalGb > 0f) (usedGb / totalGb).coerceIn(0f, 1f) else 0f
}

data class NetworkStatusInfo(
    val connected: Boolean,
    val type: String, // "Wi-Fi", "Cellular", "Ethernet", "Offline"
    val downstreamKbps: Int
)

data class DisplaySnapshot(
    val widthPx: Int,
    val heightPx: Int,
    val densityDpi: Int,
    val refreshHz: Float,
    val hdrSupported: Boolean,
    val diagonalInches: Float,
    val supportedModesHz: List<Float>
)

data class BatterySnapshot(
    val levelPct: Int,
    val statusText: String,
    val pluggedText: String,
    val tempC: Float,
    val voltageMv: Int,
    val healthText: String,
    val chargeCounterMah: Int?,
    val cycleCount: Int?,
    val technology: String
)

object SystemHelpers {
    fun getRamSnapshot(context: Context): RamSnapshot {
        val am = context.getSystemService(ActivityManager::class.java)
        val info = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(info)
        val total = info.totalMem / (1024L * 1024L)
        val avail = info.availMem / (1024L * 1024L)
        return RamSnapshot(total, (total - avail).coerceAtLeast(0L), avail, info.lowMemory)
    }

    fun getStorageSnapshot(): StorageSnapshot {
        val stat = StatFs(Environment.getDataDirectory().path)
        val totalBytes = stat.blockCountLong * stat.blockSizeLong
        val freeBytes = stat.availableBlocksLong * stat.blockSizeLong
        val usedBytes = (totalBytes - freeBytes).coerceAtLeast(0L)
        val gb = 1024f * 1024f * 1024f
        return StorageSnapshot(totalBytes / gb, usedBytes / gb, freeBytes / gb)
    }

    fun getNetworkStatus(context: Context): NetworkStatusInfo {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return NetworkStatusInfo(false, "Offline", 0)
        val net = cm.activeNetwork ?: return NetworkStatusInfo(false, "Offline", 0)
        val caps = cm.getNetworkCapabilities(net) ?: return NetworkStatusInfo(false, "Offline", 0)
        val type = when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Cellular"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            else -> "Connected"
        }
        return NetworkStatusInfo(
            connected = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET),
            type = type,
            downstreamKbps = caps.linkDownstreamBandwidthKbps
        )
    }

    fun isBatterySaverOn(context: Context): Boolean {
        val pm = context.getSystemService(PowerManager::class.java)
        return pm?.isPowerSaveMode == true
    }

    @Suppress("DEPRECATION")
    fun getDisplaySnapshot(context: Context): DisplaySnapshot {
        val dm = context.getSystemService(DisplayManager::class.java)
        val display: Display? = dm?.getDisplay(Display.DEFAULT_DISPLAY)
        val metrics = DisplayMetrics()
        display?.getRealMetrics(metrics)
        val width = metrics.widthPixels
        val height = metrics.heightPixels
        val dpi = metrics.densityDpi
        val xIn = if (metrics.xdpi > 0) width / metrics.xdpi else 0f
        val yIn = if (metrics.ydpi > 0) height / metrics.ydpi else 0f
        val diag = sqrt(xIn * xIn + yIn * yIn)
        val hz = display?.refreshRate ?: 60f
        val modes = display?.supportedModes?.map { it.refreshRate }?.distinct()?.sortedDescending() ?: listOf(hz)
        val hdr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            (display?.hdrCapabilities?.supportedHdrTypes?.isNotEmpty()) == true
        } else false
        return DisplaySnapshot(width, height, dpi, hz, hdr, diag, modes)
    }

    fun getSupportedRefreshRatesHz(context: Context): List<Int> {
        val dm = context.getSystemService(DisplayManager::class.java)
        val display: Display? = dm?.getDisplay(Display.DEFAULT_DISPLAY)
        val modes = display?.supportedModes
            ?.map { kotlin.math.round(it.refreshRate).toInt() }
            ?.filter { it > 0 }
            ?.distinct()
            ?.sorted()
        return if (!modes.isNullOrEmpty()) {
            modes
        } else {
            val cur = kotlin.math.round(display?.refreshRate ?: 60f).toInt().coerceAtLeast(30)
            listOf(cur)
        }
    }

    fun getCurrentDisplayHz(context: Context): Float {
        val dm = context.getSystemService(DisplayManager::class.java)
        return dm?.getDisplay(Display.DEFAULT_DISPLAY)?.refreshRate ?: 60f
    }

    suspend fun measureActualRefreshRateHz(durationMs: Long = 650L): Float =
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
            kotlinx.coroutines.suspendCancellableCoroutine { cont ->
                val choreographer = android.view.Choreographer.getInstance()
                val startNs = android.os.SystemClock.elapsedRealtimeNanos()
                val targetNs = durationMs * 1_000_000L
                val deltas = ArrayList<Long>(96)
                var lastNs = 0L

                val callback = object : android.view.Choreographer.FrameCallback {
                    override fun doFrame(frameTimeNanos: Long) {
                        if (!cont.isActive) return
                        if (lastNs != 0L) {
                            val dt = frameTimeNanos - lastNs
                            if (dt in 2_000_000L..100_000_000L) {
                                deltas.add(dt)
                            }
                        }
                        lastNs = frameTimeNanos
                        if (frameTimeNanos - startNs >= targetNs && deltas.size >= 4) {
                            val sorted = deltas.sorted()
                            val medianNs = sorted[sorted.size / 2]
                            val hz = (1_000_000_000.0 / medianNs).toFloat()
                            cont.resume(hz) {}
                        } else {
                            choreographer.postFrameCallback(this)
                        }
                    }
                }
                choreographer.postFrameCallback(callback)
                cont.invokeOnCancellation {
                    choreographer.removeFrameCallback(callback)
                }
            }
        }

    fun getBatterySnapshot(context: Context): BatterySnapshot {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val pct = if (level >= 0 && scale > 0) (level * 100) / scale else 0
        val statusInt = intent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val status = when (statusInt) {
            BatteryManager.BATTERY_STATUS_CHARGING -> "Charging"
            BatteryManager.BATTERY_STATUS_FULL -> "Full"
            BatteryManager.BATTERY_STATUS_DISCHARGING -> "Discharging"
            BatteryManager.BATTERY_STATUS_NOT_CHARGING -> "Not charging"
            else -> "Not available"
        }
        val plugged = when (intent?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0) {
            BatteryManager.BATTERY_PLUGGED_AC -> "AC"
            BatteryManager.BATTERY_PLUGGED_USB -> "USB"
            BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Wireless"
            else -> "Battery"
        }
        val tempTenth = intent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
        val voltage = intent?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0
        val health = when (intent?.getIntExtra(BatteryManager.EXTRA_HEALTH, -1) ?: -1) {
            BatteryManager.BATTERY_HEALTH_GOOD -> "Good"
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Overheat"
            BatteryManager.BATTERY_HEALTH_DEAD -> "Dead"
            BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Over voltage"
            BatteryManager.BATTERY_HEALTH_COLD -> "Cold"
            else -> "Not available"
        }
        val tech = intent?.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY).orEmpty().ifBlank { "Not available" }
        val bm = context.getSystemService(BatteryManager::class.java)
        val chargeCounter = try {
            val raw = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CHARGE_COUNTER) ?: Int.MIN_VALUE
            if (raw > 0) raw / 1000 else null
        } catch (_: Throwable) { null }
        val cycles: Int? = if (Build.VERSION.SDK_INT >= 34) {
            val c = intent?.getIntExtra("android.os.extra.CYCLE_COUNT", -1) ?: -1
            if (c >= 0) c else null
        } else null

        return BatterySnapshot(pct, status, plugged, tempTenth / 10f, voltage, health, chargeCounter, cycles, tech)
    }

    fun getDeviceScanText(context: Context): String {
        val ram = getRamSnapshot(context)
        val storage = getStorageSnapshot()
        val display = getDisplaySnapshot(context)
        val battery = getBatterySnapshot(context)
        val net = getNetworkStatus(context)
        val abis = Build.SUPPORTED_ABIS.joinToString(", ")
        return buildString {
            appendLine("Ultra booster — Device Scan")
            appendLine("---------------------------")
            appendLine("Manufacturer: ${Build.MANUFACTURER}")
            appendLine("Model: ${Build.MODEL}")
            appendLine("Device: ${Build.DEVICE} (${Build.HARDWARE})")
            appendLine("Board: ${Build.BOARD}")
            appendLine("Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})")
            appendLine("Security Patch: ${Build.VERSION.SECURITY_PATCH}")
            appendLine("Build: ${Build.DISPLAY}")
            appendLine("CPU Cores: ${Runtime.getRuntime().availableProcessors()}")
            appendLine("ABIs: $abis")
            appendLine("RAM: ${ram.usedMb} / ${ram.totalMb} MB (${ram.availMb} MB free)")
            appendLine("Storage: ${"%.1f".format(storage.usedGb)} / ${"%.1f".format(storage.totalGb)} GB (${"%.1f".format(storage.freeGb)} GB free)")
            appendLine("Display: ${display.widthPx}x${display.heightPx} @ ${"%.0f".format(display.refreshHz)} Hz, ${display.densityDpi} dpi, ${"%.2f".format(display.diagonalInches)}\"")
            appendLine("HDR Supported: ${if (display.hdrSupported) "Yes" else "No"}")
            appendLine("Battery: ${battery.levelPct}% (${battery.statusText}, ${"%.1f".format(battery.tempC)}°C, ${battery.healthText})")
            appendLine("Network: ${net.type} (${if (net.connected) "Online" else "Offline"})")
        }
    }

    fun tryFreeBackgroundRam(
        context: Context,
        skipPackage: String? = null,
        protectedPackages: Set<String> = emptySet()
    ): Long {
        val before = getRamSnapshot(context).availMb
        val am = context.getSystemService(ActivityManager::class.java)
        val pm = context.packageManager
        val skipSet = buildSet {
            add(context.packageName)
            if (!skipPackage.isNullOrBlank()) add(skipPackage)
            addAll(protectedPackages)
        }
        try {
            val apps = pm.getInstalledApplications(0)
            for (app in apps) {
                if (app.packageName !in skipSet) {
                    try {
                        am?.killBackgroundProcesses(app.packageName)
                    } catch (_: Throwable) {}
                }
            }
        } catch (_: Throwable) {}
        val after = getRamSnapshot(context).availMb
        return (after - before).coerceAtLeast(0L)
    }

    fun canControlDnd(context: Context): Boolean {
        val nm = context.getSystemService(NotificationManager::class.java)
        return nm?.isNotificationPolicyAccessGranted == true
    }

    /**
     * Enables Priority DND only if the current interruption filter is LESS strict than Priority.
     * Never loosens Alarms-only or Total Silence. Returns the previous filter ONLY if we changed it,
     * otherwise returns -1 so restoreDnd() leaves the user's stricter DND untouched.
     */
    fun enableDnd(context: Context): Int {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return -1
        if (!nm.isNotificationPolicyAccessGranted) return -1
        val prev = nm.currentInterruptionFilter
        if (!DndPolicy.shouldApplyPriorityDnd(prev)) {
            return -1
        }
        return try {
            nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
            prev
        } catch (_: Throwable) {
            -1
        }
    }

    fun restoreDnd(context: Context, prevFilter: Int) {
        if (!DndPolicy.shouldRestoreDnd(prevFilter)) return
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        if (!nm.isNotificationPolicyAccessGranted) return
        try {
            nm.setInterruptionFilter(prevFilter)
        } catch (_: Throwable) {}
    }

    /** Queries the current foreground package via UsageStatsManager (if granted). */
    fun getForegroundPackageFromUsageStats(context: Context, lookbackMs: Long = 10_000L): String {
        if (!hasUsageStatsPermission(context)) return ""
        return try {
            val usm = context.getSystemService(android.app.usage.UsageStatsManager::class.java) ?: return ""
            val end = System.currentTimeMillis()
            val events = usm.queryEvents(end - lookbackMs, end) ?: return ""
            val event = android.app.usage.UsageEvents.Event()
            var lastPkg = ""
            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                if (event.eventType == android.app.usage.UsageEvents.Event.ACTIVITY_RESUMED) {
                    lastPkg = event.packageName.orEmpty()
                }
            }
            lastPkg
        } catch (_: Throwable) {
            ""
        }
    }

    fun getGameModeStatus(context: Context, pkg: String? = null): String {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return "Android 12+ required"
        return try {
            val gm = context.getSystemService(GameManager::class.java) ?: return "Not available"
            if (pkg != null) {
                when (gm.gameMode) {
                    GameManager.GAME_MODE_PERFORMANCE -> "Performance"
                    GameManager.GAME_MODE_BATTERY -> "Battery Saver"
                    GameManager.GAME_MODE_STANDARD -> "Standard"
                    else -> "Unsupported"
                }
            } else "Supported on API ${Build.VERSION.SDK_INT}"
        } catch (_: Throwable) {
            "Supported (per-game)"
        }
    }

    fun copyToClipboard(context: Context, label: String, text: String) {
        val cb = context.getSystemService(ClipboardManager::class.java)
        cb?.setPrimaryClip(ClipData.newPlainText(label, text))
        Toast.makeText(context, "Copied to clipboard", Toast.LENGTH_SHORT).show()
    }

    fun shareText(context: Context, title: String, text: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(intent, title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun shareBitmap(context: Context, title: String, bitmap: Bitmap, filename: String) {
        try {
            val dir = File(context.cacheDir, "shared").apply { mkdirs() }
            val file = File(dir, filename)
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (t: Throwable) {
            Toast.makeText(context, "Share failed: ${t.message}", Toast.LENGTH_SHORT).show()
        }
    }

    fun openSystemSettings(context: Context, action: String) {
        try {
            context.startActivity(Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (_: Throwable) {
            try {
                context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (_: Throwable) {}
        }
    }

    fun openAppInfo(context: Context, pkg: String) {
        try {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = android.net.Uri.fromParts("package", pkg, null)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Throwable) {}
    }

    fun hasUsageStatsPermission(context: Context): Boolean {
        val appOps = context.getSystemService(android.app.AppOpsManager::class.java) ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                android.app.AppOpsManager.OPSTR_GET_USAGE_STATS,
                android.os.Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                android.app.AppOpsManager.OPSTR_GET_USAGE_STATS,
                android.os.Process.myUid(),
                context.packageName
            )
        }
        return mode == android.app.AppOpsManager.MODE_ALLOWED
    }
}
