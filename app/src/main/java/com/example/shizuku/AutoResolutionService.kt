package com.example.shizuku

import android.app.KeyguardManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.view.inputmethod.InputMethodManager
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.UltraBoosterApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class AutoResolutionService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var monitorJob: Job? = null

    @Volatile
    private var screenInteractive = true
    @Volatile
    private var currentAppliedByAuto = false
    @Volatile
    private var currentHzAppliedByAuto = false
    @Volatile
    private var activeGamePkg: String = ""
    @Volatile
    private var nonGameSinceMs = 0L

    private val transientPackages = setOf(
        "com.android.systemui",
        "com.google.android.permissioncontroller",
        "com.android.permissioncontroller",
        "com.android.packageinstaller",
        "com.google.android.packageinstaller",
        "android"
    )

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    screenInteractive = false
                    nonGameSinceMs = 0L
                    ShizukuManager.pausedAutoPackage = ""
                    serviceScope.launch { restoreIfNeeded("screen off") }
                }
                Intent.ACTION_SCREEN_ON, Intent.ACTION_USER_PRESENT -> {
                    val km = getSystemService(KeyguardManager::class.java)
                    screenInteractive = (km?.isKeyguardLocked != true)
                }
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        val pm = getSystemService(PowerManager::class.java)
        val km = getSystemService(KeyguardManager::class.java)
        screenInteractive = (pm?.isInteractive == true) && (km?.isKeyguardLocked != true)
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        registerReceiver(screenReceiver, filter)
        ShizukuManager.init(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            serviceScope.launch {
                restoreIfNeeded("service stopped")
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
            return START_NOT_STICKY
        }
        startForegroundNotif("Monitoring chosen games…")
        if (monitorJob == null) {
            monitorJob = serviceScope.launch { monitorLoop() }
        }
        return START_STICKY
    }

    private suspend fun monitorLoop() {
        val app = applicationContext as? UltraBoosterApp ?: return
        while (serviceScope.isActive) {
            if (!screenInteractive) {
                delay(2500L)
                continue
            }
            val prefs = app.repository.prefs.first()
            val hasAnyPending = prefs.autoResRestorePending || prefs.refreshRateRestorePending
            if (!prefs.autoGameResEnabled && !hasAnyPending) {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return
            }

            if (ShizukuManager.status.value != ShizukuStatus.READY) {
                ShizukuManager.refreshStatus(this)
                delay(3000L)
                continue
            }

            val games = app.repository.games.first()
            val chosenGamesByPkg = games
                .filter { it.autoHalfRes || it.targetRefreshRateHz > 0 }
                .associateBy { it.packageName }
            val imePackages = getEnabledImePackages()

            val fgPkg = ShizukuManager.getForegroundPackage()
            val now = System.currentTimeMillis()

            // If we have a pending crash/reboot AUTO restore and we are NOT inside a chosen game, restore immediately.
            val canRecoverRes = ResolutionPolicy.shouldAutoRestoreResolution(
                currentAppliedByAuto = currentAppliedByAuto,
                halfResActive = prefs.halfResActive,
                autoResRestorePending = prefs.autoResRestorePending,
                halfResSource = prefs.halfResSource
            )
            if ((canRecoverRes || prefs.refreshRateRestorePending) && !currentAppliedByAuto && !currentHzAppliedByAuto && fgPkg !in chosenGamesByPkg) {
                if (fgPkg.isNotBlank() && fgPkg !in transientPackages && fgPkg !in imePackages) {
                    restoreIfNeeded("recovery after restart/kill")
                }
            }

            when {
                fgPkg.isBlank() || fgPkg in transientPackages || fgPkg in imePackages ||
                    (fgPkg == packageName && !prefs.halfResApproved) -> {
                    // Ignore short interruptions (notification shade, keyboard, permission dialog)
                    // and the initial unapproved 15s test dialog inside Ultra booster.
                    nonGameSinceMs = 0L
                }
                fgPkg in chosenGamesByPkg -> {
                    nonGameSinceMs = 0L
                    val game = chosenGamesByPkg.getValue(fgPkg)

                    // If the user explicitly tapped Restore while in this game, stay paused until they leave it.
                    if (ShizukuManager.pausedAutoPackage == fgPkg) {
                        if (!prefs.halfResActive && !prefs.autoResRestorePending) currentAppliedByAuto = false
                        if (!prefs.refreshRateActive && !prefs.refreshRateRestorePending) currentHzAppliedByAuto = false
                        updateNotif("Paused until you leave ${game.label}")
                        delay(POLL_INTERVAL_MS)
                        continue
                    } else if (ShizukuManager.pausedAutoPackage.isNotBlank()) {
                        // User switched directly into a different game; clear previous pause.
                        ShizukuManager.pausedAutoPackage = ""
                    }

                    val activeParts = mutableListOf<String>()

                    if (game.autoHalfRes) {
                        val manualOwned = ResolutionPolicy.isManualOrTileOwned(prefs.halfResActive, prefs.halfResSource)
                        if (manualOwned) {
                            // Never hijack or undo a manual/tile Half Resolution!
                            currentAppliedByAuto = false
                            activeParts.add("Half Res (Manual)")
                        } else if (!currentAppliedByAuto && !prefs.halfResActive) {
                            val (ok, _, prev) = ShizukuManager.applyHalfResolutionImmediate(
                                this,
                                prefs.savedSizeOverride,
                                prefs.savedDensityOverride,
                                alreadyApplied = prefs.autoResRestorePending
                            )
                            if (ok) {
                                currentAppliedByAuto = true
                                activeGamePkg = fgPkg
                                app.repository.prefsRepo.saveHalfResState(
                                    active = true,
                                    sizeOverride = prev.first,
                                    densityOverride = prev.second,
                                    restorePending = true,
                                    source = ResolutionPolicy.SOURCE_AUTO
                                )
                            }
                            if (currentAppliedByAuto) activeParts.add("Half Res")
                        } else {
                            if (prefs.halfResSource == ResolutionPolicy.SOURCE_AUTO || prefs.halfResSource == ResolutionPolicy.SOURCE_NONE) {
                                currentAppliedByAuto = true
                                activeGamePkg = fgPkg
                            }
                            if (currentAppliedByAuto) activeParts.add("Half Res")
                        }
                    }

                    if (game.targetRefreshRateHz > 0) {
                        val needsApply = !currentHzAppliedByAuto ||
                            prefs.activeRefreshRateTarget != game.targetRefreshRateHz
                        if (needsApply) {
                            val latestPrefs = app.repository.prefs.first()
                            val (result, originals) = ShizukuManager.applyRefreshRate(
                                targetHz = game.targetRefreshRateHz,
                                alreadyPending = latestPrefs.refreshRateRestorePending,
                                existingSavedPeak = latestPrefs.savedPeakRefreshRate,
                                existingSavedMin = latestPrefs.savedMinRefreshRate
                            )
                            if (result.first) {
                                currentHzAppliedByAuto = true
                                activeGamePkg = fgPkg
                                app.repository.prefsRepo.saveRefreshRateState(
                                    active = true,
                                    targetHz = game.targetRefreshRateHz,
                                    savedPeak = originals.first,
                                    savedMin = originals.second,
                                    restorePending = true
                                )
                            }
                        }
                        if (currentHzAppliedByAuto) activeParts.add("${game.targetRefreshRateHz} Hz")
                    }

                    if (activeParts.isNotEmpty()) {
                        updateNotif("${activeParts.joinToString(" + ")} active for ${game.label}")
                    }
                }
                else -> {
                    // User switched to home, recents, launcher, or another non-game app.
                    if (ShizukuManager.pausedAutoPackage.isNotBlank()) {
                        ShizukuManager.pausedAutoPackage = ""
                        updateNotif("Monitoring chosen games…")
                    }
                    val shouldRestoreRes = ResolutionPolicy.shouldAutoRestoreResolution(
                        currentAppliedByAuto = currentAppliedByAuto,
                        halfResActive = prefs.halfResActive,
                        autoResRestorePending = prefs.autoResRestorePending,
                        halfResSource = prefs.halfResSource
                    )
                    if (shouldRestoreRes || currentHzAppliedByAuto || prefs.refreshRateActive) {
                        if (nonGameSinceMs == 0L) {
                            nonGameSinceMs = now
                        } else if (now - nonGameSinceMs >= RESTORE_DEBOUNCE_MS) {
                            restoreIfNeeded("left game")
                            nonGameSinceMs = 0L
                        }
                    }
                }
            }
            delay(POLL_INTERVAL_MS)
        }
    }

    private suspend fun restoreIfNeeded(reason: String) {
        val app = applicationContext as? UltraBoosterApp ?: return
        val prefs = app.repository.prefs.first()
        val needRes = ResolutionPolicy.shouldAutoRestoreResolution(
            currentAppliedByAuto = currentAppliedByAuto,
            halfResActive = prefs.halfResActive,
            autoResRestorePending = prefs.autoResRestorePending,
            halfResSource = prefs.halfResSource
        )
        val needHz = currentHzAppliedByAuto || prefs.refreshRateActive || prefs.refreshRateRestorePending
        if (!needRes && !needHz) return
        if (!ShizukuManager.awaitServiceReady(this, 4000L)) return

        var restoredAny = false
        if (needRes) {
            val res = ShizukuManager.restoreNow(this, prefs.savedSizeOverride, prefs.savedDensityOverride)
            if (res == "OK") {
                currentAppliedByAuto = false
                app.repository.prefsRepo.saveHalfResState(
                    active = false,
                    sizeOverride = "",
                    densityOverride = "",
                    restorePending = false,
                    source = ResolutionPolicy.SOURCE_NONE
                )
                restoredAny = true
            }
        }
        if (needHz) {
            val hzRes = ShizukuManager.restoreRefreshRate(prefs.savedPeakRefreshRate, prefs.savedMinRefreshRate)
            if (hzRes == "OK") {
                currentHzAppliedByAuto = false
                app.repository.prefsRepo.saveRefreshRateState(
                    active = false,
                    targetHz = 0,
                    savedPeak = "",
                    savedMin = "",
                    restorePending = false
                )
                restoredAny = true
            }
        }
        if (restoredAny && !currentAppliedByAuto && !currentHzAppliedByAuto) {
            activeGamePkg = ""
            updateNotif("Monitoring chosen games…")
        }
    }

    private fun getEnabledImePackages(): Set<String> = try {
        val imm = getSystemService(InputMethodManager::class.java)
        imm?.enabledInputMethodList?.map { it.packageName }?.toSet() ?: emptySet()
    } catch (_: Throwable) {
        emptySet()
    }

    private fun buildNotification(text: String) = NotificationCompat.Builder(this, UltraBoosterApp.CHANNEL_BOOST)
        .setSmallIcon(R.drawable.ic_tile_resolution)
        .setColor(0xFFA3243B.toInt())
        .setContentTitle("Auto Game Resolution")
        .setContentText(text)
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .setPriority(NotificationCompat.PRIORITY_LOW)
        .setContentIntent(
            PendingIntent.getActivity(
                this, 10, Intent(this, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        )
        .addAction(
            0,
            getString(R.string.action_restore),
            PendingIntent.getBroadcast(
                this, 11, Intent(this, ResolutionRestoreReceiver::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        )
        .addAction(
            0,
            getString(R.string.action_stop),
            PendingIntent.getService(
                this, 12, Intent(this, AutoResolutionService::class.java).apply { action = ACTION_STOP },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        )
        .build()

    private fun startForegroundNotif(text: String) {
        val notif = buildNotification(text)
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, notif)
        }
    }

    private fun updateNotif(text: String) {
        try {
            val nm = getSystemService(android.app.NotificationManager::class.java)
            nm?.notify(NOTIF_ID, buildNotification(text))
        } catch (_: Throwable) {}
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        serviceScope.launch { restoreIfNeeded("task removed") }
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        try { unregisterReceiver(screenReceiver) } catch (_: Throwable) {}
        monitorJob?.cancel()
        // Best-effort restore before shutting down scope
        val app = applicationContext as? UltraBoosterApp
        if (app != null && (currentAppliedByAuto || currentHzAppliedByAuto)) {
            val restoreRes = currentAppliedByAuto
            val restoreHz = currentHzAppliedByAuto
            CoroutineScope(Dispatchers.IO).launch {
                val p = app.repository.prefs.first()
                if (restoreRes) {
                    ShizukuManager.restoreNow(app, p.savedSizeOverride, p.savedDensityOverride)
                    app.repository.prefsRepo.saveHalfResState(false, "", "", false)
                }
                if (restoreHz) {
                    ShizukuManager.restoreRefreshRate(p.savedPeakRefreshRate, p.savedMinRefreshRate)
                    app.repository.prefsRepo.saveRefreshRateState(false, 0, "", "", false)
                }
            }
        }
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_STOP = "com.example.action.STOP_AUTO_RES"
        const val NOTIF_ID = 2050
        private const val POLL_INTERVAL_MS = 1350L
        private const val RESTORE_DEBOUNCE_MS = 2000L

        fun start(context: Context) {
            val intent = Intent(context, AutoResolutionService::class.java)
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            } catch (_: Throwable) {}
        }

        fun stop(context: Context) {
            val intent = Intent(context, AutoResolutionService::class.java).apply {
                action = ACTION_STOP
            }
            try {
                context.startService(intent)
            } catch (_: Throwable) {}
        }
    }
}
