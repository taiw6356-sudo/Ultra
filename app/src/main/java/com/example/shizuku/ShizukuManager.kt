package com.example.shizuku

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.BuildConfig
import com.example.MainActivity
import com.example.R
import com.example.UltraBoosterApp
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import rikka.shizuku.Shizuku

enum class ShizukuStatus {
    NOT_INSTALLED,
    NOT_RUNNING,
    PERMISSION_NEEDED,
    READY
}

data class ResolutionInfo(
    val physicalSize: String = "",
    val overrideSize: String = "",
    val physicalDensity: String = "",
    val overrideDensity: String = "",
    val targetHalfSize: String = "",
    val targetHalfDensity: String = "",
    val lastError: String = ""
) {
    val isHalfOrOverridden: Boolean get() = overrideSize.isNotBlank() || overrideDensity.isNotBlank()
}

object ShizukuManager {
    private const val SHIZUKU_PKG = "moe.shizuku.privileged.api"
    const val REQ_CODE_SHIZUKU = 4102
    const val NOTIF_ID_RES = 2041

    private val _status = MutableStateFlow(ShizukuStatus.NOT_INSTALLED)
    val status: StateFlow<ShizukuStatus> = _status.asStateFlow()

    private val _info = MutableStateFlow(ResolutionInfo())
    val info: StateFlow<ResolutionInfo> = _info.asStateFlow()

    private val _serviceBound = MutableStateFlow(false)
    val serviceBound: StateFlow<Boolean> = _serviceBound.asStateFlow()

    private var userService: IResolutionService? = null

    private val userServiceArgs by lazy {
        Shizuku.UserServiceArgs(
            ComponentName(BuildConfig.APPLICATION_ID, ResolutionUserService::class.java.name)
        )
            .daemon(true)
            .processNameSuffix("resolution")
            .debuggable(BuildConfig.DEBUG)
            .version(BuildConfig.VERSION_CODE)
    }

    const val EXTRA_OPEN_HALF_RES_CONFIRM = "com.example.extra.OPEN_HALF_RES_CONFIRM"

    @Volatile
    var onServiceReadyListener: (() -> Unit)? = null

    /** Package name temporarily paused from Auto Game Resolution/Hz after manual Restore. */
    @Volatile
    var pausedAutoPackage: String = ""

    private val connection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            userService = IResolutionService.Stub.asInterface(service)
            _serviceBound.value = userService != null
            refreshResolutionInfo()
            onServiceReadyListener?.invoke()
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            userService = null
            _serviceBound.value = false
        }
    }

    private val binderListener = Shizuku.OnBinderReceivedListener { refreshStatus() }
    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        userService = null
        _serviceBound.value = false
        refreshStatus()
    }
    private val permListener = Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
        if (requestCode == REQ_CODE_SHIZUKU) {
            refreshStatus()
            if (grantResult == PackageManager.PERMISSION_GRANTED) {
                bindService()
            }
        }
    }

    private var listenersRegistered = false

    fun init(context: Context) {
        if (!listenersRegistered) {
            listenersRegistered = true
            try {
                Shizuku.addBinderReceivedListenerSticky(binderListener)
                Shizuku.addBinderDeadListener(binderDeadListener)
                Shizuku.addRequestPermissionResultListener(permListener)
            } catch (_: Throwable) {}
        }
        refreshStatus(context)
    }

    fun cleanup() {
        try {
            Shizuku.removeBinderReceivedListener(binderListener)
            Shizuku.removeBinderDeadListener(binderDeadListener)
            Shizuku.removeRequestPermissionResultListener(permListener)
            listenersRegistered = false
        } catch (_: Throwable) {}
    }

    fun isShizukuInstalled(context: Context): Boolean = try {
        context.packageManager.getPackageInfo(SHIZUKU_PKG, 0)
        true
    } catch (_: Throwable) {
        false
    }

    fun refreshStatus(context: Context? = null) {
        val installed = if (context != null) isShizukuInstalled(context) else true
        val newStatus = try {
            when {
                !installed && !Shizuku.pingBinder() -> ShizukuStatus.NOT_INSTALLED
                !Shizuku.pingBinder() -> ShizukuStatus.NOT_RUNNING
                Shizuku.isPreV11() -> ShizukuStatus.NOT_RUNNING
                Shizuku.checkSelfPermission() != PackageManager.PERMISSION_GRANTED -> ShizukuStatus.PERMISSION_NEEDED
                else -> ShizukuStatus.READY
            }
        } catch (_: Throwable) {
            if (installed) ShizukuStatus.NOT_RUNNING else ShizukuStatus.NOT_INSTALLED
        }
        _status.value = newStatus
        if (newStatus == ShizukuStatus.READY && userService == null) {
            bindService()
        }
    }

    fun requestPermission() {
        try {
            if (Shizuku.pingBinder() && !Shizuku.isPreV11()) {
                Shizuku.requestPermission(REQ_CODE_SHIZUKU)
            }
        } catch (_: Throwable) {}
    }

    fun bindService() {
        try {
            if (Shizuku.pingBinder() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED) {
                Shizuku.bindUserService(userServiceArgs, connection)
            }
        } catch (t: Throwable) {
            _info.value = _info.value.copy(lastError = "Bind error: ${t.message}")
        }
    }

    /**
     * Initializes Shizuku, requests binding, and suspends until the UserService binder
     * connects (or [timeoutMs] expires). Essential when restoring from a dead app process.
     */
    suspend fun awaitServiceReady(context: Context, timeoutMs: Long = 6000L): Boolean {
        init(context)
        if (userService != null) return true
        val connected = withTimeoutOrNull(timeoutMs) {
            var attempts = 0
            while (userService == null) {
                refreshStatus(context)
                if (_status.value == ShizukuStatus.READY && userService == null) {
                    bindService()
                }
                if (_serviceBound.value && userService != null) return@withTimeoutOrNull true
                delay(if (attempts < 4) 150L else 300L)
                attempts++
            }
            true
        }
        return connected == true && userService != null
    }

    fun getTimerRemainingSeconds(): Int = try {
        userService?.timerRemainingSeconds ?: 0
    } catch (_: Throwable) {
        0
    }

    fun isTimerActive(): Boolean = try {
        userService?.isTimerActive == true
    } catch (_: Throwable) {
        false
    }

    fun refreshResolutionInfo() {
        val svc = userService ?: return
        try {
            val sizeOut = svc.execCommand("wm size")
            val densityOut = svc.execCommand("wm density")
            val physSize = parseValue(sizeOut, "Physical size:")
            val ovrSize = parseValue(sizeOut, "Override size:")
            val physDensity = parseValue(densityOut, "Physical density:")
            val ovrDensity = parseValue(densityOut, "Override density:")
            val halfSize = computeHalfSize(physSize)
            val halfDensity = computeHalfDensity(physDensity)
            val err = listOf(sizeOut, densityOut).filter { it.startsWith("ERR") }.joinToString(" | ")
            _info.value = ResolutionInfo(
                physicalSize = physSize,
                overrideSize = ovrSize,
                physicalDensity = physDensity,
                overrideDensity = ovrDensity,
                targetHalfSize = halfSize,
                targetHalfDensity = halfDensity,
                lastError = err
            )
        } catch (t: Throwable) {
            _info.value = _info.value.copy(lastError = t.message ?: "Failed reading wm size/density")
        }
    }

    fun applyHalfResolution(
        context: Context,
        savedSizeOverride: String,
        savedDensityOverride: String,
        alreadyApplied: Boolean = false,
        onResult: (ok: Boolean, error: String, prevSize: String, prevDensity: String) -> Unit
    ) {
        val svc = userService
        if (svc == null) {
            bindService()
            onResult(false, "Shizuku service is still connecting. Tap again in a moment.", "", "")
            return
        }
        refreshResolutionInfo()
        val cur = _info.value
        if (cur.targetHalfSize.isBlank() || cur.targetHalfDensity.isBlank()) {
            val msg = cur.lastError.ifBlank { "Could not read physical resolution with wm size/density." }
            onResult(false, msg, "", "")
            return
        }
        val (prevSize, prevDensity) = ResolutionPolicy.resolveOriginalOverrides(
            alreadyApplied = alreadyApplied,
            currentOverrideSize = cur.overrideSize,
            currentOverrideDensity = cur.overrideDensity,
            physicalSize = cur.physicalSize,
            physicalDensity = cur.physicalDensity,
            targetHalfSize = cur.targetHalfSize,
            targetHalfDensity = cur.targetHalfDensity,
            existingSavedSize = savedSizeOverride,
            existingSavedDensity = savedDensityOverride
        )
        try {
            val res = svc.applyHalfResolutionWithTimer(
                cur.targetHalfSize,
                cur.targetHalfDensity,
                prevSize,
                prevDensity,
                ResolutionPolicy.CONFIRM_TIMEOUT_SECONDS
            )
            if (res == "OK") {
                showRestoreNotification(context, cur.targetHalfSize, cur.targetHalfDensity)
                refreshResolutionInfo()
                onResult(true, "", prevSize, prevDensity)
            } else {
                _info.value = _info.value.copy(lastError = res)
                onResult(false, res, prevSize, prevDensity)
            }
        } catch (t: Throwable) {
            val msg = t.message ?: "Command failed"
            _info.value = _info.value.copy(lastError = msg)
            onResult(false, msg, prevSize, prevDensity)
        }
    }

    fun applyHalfResolutionImmediate(
        context: Context,
        savedSizeOverride: String,
        savedDensityOverride: String,
        alreadyApplied: Boolean = false
    ): Triple<Boolean, String, Pair<String, String>> {
        val svc = userService
        if (svc == null) {
            bindService()
            return Triple(false, "Shizuku service is still connecting.", savedSizeOverride to savedDensityOverride)
        }
        refreshResolutionInfo()
        val cur = _info.value
        if (cur.targetHalfSize.isBlank() || cur.targetHalfDensity.isBlank()) {
            return Triple(false, cur.lastError.ifBlank { "Unable to read physical wm size/density." }, savedSizeOverride to savedDensityOverride)
        }
        val (prevSize, prevDensity) = ResolutionPolicy.resolveOriginalOverrides(
            alreadyApplied = alreadyApplied,
            currentOverrideSize = cur.overrideSize,
            currentOverrideDensity = cur.overrideDensity,
            physicalSize = cur.physicalSize,
            physicalDensity = cur.physicalDensity,
            targetHalfSize = cur.targetHalfSize,
            targetHalfDensity = cur.targetHalfDensity,
            existingSavedSize = savedSizeOverride,
            existingSavedDensity = savedDensityOverride
        )
        return try {
            val res = svc.applyHalfResolutionImmediate(
                cur.targetHalfSize,
                cur.targetHalfDensity,
                prevSize,
                prevDensity
            )
            if (res == "OK") {
                showRestoreNotification(context, cur.targetHalfSize, cur.targetHalfDensity)
                refreshResolutionInfo()
                Triple(true, "", prevSize to prevDensity)
            } else {
                _info.value = _info.value.copy(lastError = res)
                Triple(false, res, prevSize to prevDensity)
            }
        } catch (t: Throwable) {
            val msg = t.message ?: "Command failed"
            _info.value = _info.value.copy(lastError = msg)
            Triple(false, msg, prevSize to prevDensity)
        }
    }

    fun getForegroundPackage(): String {
        return try {
            userService?.foregroundPackage.orEmpty()
        } catch (_: Throwable) {
            ""
        }
    }

    fun readRefreshRateSetting(key: String): String {
        return try {
            userService?.readSystemRefreshRate(key).orEmpty()
        } catch (t: Throwable) {
            "ERR: ${t.message}"
        }
    }

    /**
     * Applies peak_refresh_rate and min_refresh_rate via Shizuku.
     * Saves the original system values ONLY when [alreadyPending] is false so chaining
     * multiple overrides never overwrites the real original defaults.
     * Returns (ok to error) to (origPeak to origMin).
     */
    fun applyRefreshRate(
        targetHz: Int,
        alreadyPending: Boolean,
        existingSavedPeak: String,
        existingSavedMin: String
    ): Pair<Pair<Boolean, String>, Pair<String, String>> {
        val svc = userService
        if (svc == null) {
            bindService()
            return (false to "Shizuku service is still connecting. Tap again in a moment.") to
                (existingSavedPeak to existingSavedMin)
        }
        val origPeak = if (alreadyPending && existingSavedPeak.isNotBlank()) {
            existingSavedPeak
        } else {
            val read = try { svc.readSystemRefreshRate("peak_refresh_rate") } catch (t: Throwable) { "ERR: ${t.message}" }
            if (read.startsWith("ERR")) {
                return (false to read) to (existingSavedPeak to existingSavedMin)
            }
            read
        }
        val origMin = if (alreadyPending && existingSavedMin.isNotBlank()) {
            existingSavedMin
        } else {
            val read = try { svc.readSystemRefreshRate("min_refresh_rate") } catch (t: Throwable) { "ERR: ${t.message}" }
            if (read.startsWith("ERR")) {
                return (false to read) to (origPeak to existingSavedMin)
            }
            read
        }
        return try {
            val res = svc.applyRefreshRate(targetHz)
            if (res == "OK") {
                (true to "") to (origPeak to origMin)
            } else {
                _info.value = _info.value.copy(lastError = res)
                (false to res) to (origPeak to origMin)
            }
        } catch (t: Throwable) {
            val msg = "ERR: ${t.message}"
            _info.value = _info.value.copy(lastError = msg)
            (false to msg) to (origPeak to origMin)
        }
    }

    fun restoreRefreshRate(savedPeak: String, savedMin: String): String {
        val svc = userService ?: return "Shizuku UserService not bound"
        return try {
            val res = svc.restoreRefreshRate(savedPeak, savedMin)
            if (res.startsWith("ERR")) {
                _info.value = _info.value.copy(lastError = res)
            }
            res
        } catch (t: Throwable) {
            val msg = "ERR: ${t.message}"
            _info.value = _info.value.copy(lastError = msg)
            msg
        }
    }

    fun confirmKeep() {
        try {
            userService?.cancelAutoRestore()
        } catch (_: Throwable) {}
    }

    fun restoreNow(context: Context, prevSize: String, prevDensity: String): String {
        val svc = userService ?: return "Shizuku UserService not bound"
        val cur = _info.value
        val (safeSize, safeDensity) = ResolutionPolicy.sanitizeRestoreTarget(
            savedSize = prevSize,
            savedDensity = prevDensity,
            physicalSize = cur.physicalSize,
            physicalDensity = cur.physicalDensity,
            targetHalfSize = cur.targetHalfSize,
            targetHalfDensity = cur.targetHalfDensity
        )
        return try {
            val res = svc.restoreNow(safeSize, safeDensity)
            if (res == "OK") {
                cancelRestoreNotification(context)
            } else {
                _info.value = _info.value.copy(lastError = res)
            }
            refreshResolutionInfo()
            res
        } catch (t: Throwable) {
            val msg = "ERR: ${t.message}"
            _info.value = _info.value.copy(lastError = msg)
            msg
        }
    }

    fun showRestoreNotification(
        context: Context,
        size: String,
        density: String,
        customText: String? = null
    ) {
        if (Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) return
        val restoreIntent = Intent(context, ResolutionRestoreReceiver::class.java)
        val restorePi = PendingIntent.getBroadcast(
            context, 1, restoreIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val openPi = PendingIntent.getActivity(
            context, 2, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notif = NotificationCompat.Builder(context, UltraBoosterApp.CHANNEL_RES)
            .setSmallIcon(R.drawable.ic_tile_resolution)
            .setColor(0xFF8B7CFF.toInt())
            .setContentTitle("Half Resolution active ($size @ ${density}dpi)")
            .setContentText(customText ?: "Tap Restore to revert to original display settings.")
            .setOngoing(true)
            .setContentIntent(openPi)
            .addAction(0, context.getString(R.string.action_restore), restorePi)
            .build()
        try {
            NotificationManagerCompat.from(context).notify(NOTIF_ID_RES, notif)
        } catch (_: Throwable) {}
    }

    fun cancelRestoreNotification(context: Context) {
        try {
            NotificationManagerCompat.from(context).cancel(NOTIF_ID_RES)
        } catch (_: Throwable) {}
    }

    private fun parseValue(output: String, prefix: String): String {
        val line = output.lines().firstOrNull { it.trim().startsWith(prefix) } ?: return ""
        return line.substringAfter(prefix).trim()
    }

    private fun computeHalfSize(physical: String): String {
        val parts = physical.lowercase().split("x")
        if (parts.size != 2) return ""
        val w = parts[0].trim().toIntOrNull() ?: return ""
        val h = parts[1].trim().toIntOrNull() ?: return ""
        val hw = (w / 2).coerceAtLeast(240)
        val hh = (h / 2).coerceAtLeast(240)
        return "${hw}x${hh}"
    }

    private fun computeHalfDensity(physical: String): String {
        val d = physical.trim().toIntOrNull() ?: return ""
        return (d / 2).coerceAtLeast(100).toString()
    }
}
