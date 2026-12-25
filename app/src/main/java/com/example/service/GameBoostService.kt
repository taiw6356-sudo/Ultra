package com.example.service

import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.UltraBoosterApp
import com.example.core.DndPolicy
import com.example.core.SystemHelpers
import com.example.data.PlaySessionEntity
import com.example.shizuku.ShizukuManager
import com.example.shizuku.ShizukuStatus
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Active Game Boost session monitor:
 * - Tracks real foreground play time for the launched game (never counting home/other apps).
 * - Automatically restores DND (only if we lowered it) and stops Game Boost when the user leaves the game
 *   or locks the screen.
 * - Stops crosshair overlay automatically if "Chosen games only" is enabled.
 */
class GameBoostService : Service() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var monitorJob: Job? = null

    @Volatile private var gamePkg: String = ""
    @Volatile private var gameLabel: String = "Game Session"
    @Volatile private var savedPrevDnd: Int = -1
    @Volatile private var sessionStartedAtMs: Long = 0L
    @Volatile private var realPlayMs: Long = 0L
    @Volatile private var lastTickMs: Long = 0L
    @Volatile private var sawGameInForeground: Boolean = false
    @Volatile private var nonGameSinceMs: Long = 0L
    @Volatile private var finished: Boolean = false
    @Volatile private var ramStartMb: Long = 0L
    @Volatile private var batStartPct: Int = 0

    private val transientPackages = setOf(
        "com.android.systemui",
        "com.google.android.permissioncontroller",
        "com.android.permissioncontroller",
        "android"
    )

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_SCREEN_OFF && !finished) {
                serviceScope.launch { finishSession("screen off") }
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        registerReceiver(screenReceiver, IntentFilter(Intent.ACTION_SCREEN_OFF))
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            serviceScope.launch { finishSession("stopped by user") }
            return START_NOT_STICKY
        }

        gamePkg = intent?.getStringExtra(EXTRA_GAME_PKG).orEmpty()
        gameLabel = intent?.getStringExtra(EXTRA_GAME_NAME) ?: gamePkg.ifBlank { "Game Session" }
        savedPrevDnd = intent?.getIntExtra(EXTRA_PREV_DND, -1) ?: -1
        sessionStartedAtMs = System.currentTimeMillis()
        lastTickMs = sessionStartedAtMs
        realPlayMs = 0L
        sawGameInForeground = false
        nonGameSinceMs = 0L
        finished = false

        val ram = SystemHelpers.getRamSnapshot(this)
        val bat = SystemHelpers.getBatterySnapshot(this)
        ramStartMb = ram.availMb
        batStartPct = bat.levelPct

        startForegroundNotif("Monitoring $gameLabel…")
        monitorJob?.cancel()
        monitorJob = serviceScope.launch { monitorLoop() }
        return START_NOT_STICKY
    }

    private suspend fun monitorLoop() {
        val graceUntilMs = sessionStartedAtMs + 6_000L
        while (serviceScope.isActive && !finished) {
            delay(POLL_MS)
            val now = System.currentTimeMillis()
            val dt = (now - lastTickMs).coerceIn(0L, 5_000L)
            lastTickMs = now

            if (gamePkg.isBlank()) continue

            val fgPkg = resolveForegroundPackage()
            if (fgPkg.isBlank()) {
                // Without Shizuku or Usage Access, we cannot reliably tell foreground exit;
                // stay alive until user returns to Ultra booster or taps Stop.
                continue
            }

            when {
                fgPkg in transientPackages -> {
                    nonGameSinceMs = 0L
                }
                fgPkg == gamePkg -> {
                    sawGameInForeground = true
                    nonGameSinceMs = 0L
                    realPlayMs += dt
                    val mins = realPlayMs / 60_000L
                    val secs = (realPlayMs / 1_000L) % 60L
                    updateNotif("Playing $gameLabel · ${mins}m ${secs}s")
                }
                sawGameInForeground || now > graceUntilMs -> {
                    if (nonGameSinceMs == 0L) {
                        nonGameSinceMs = now
                    } else if (now - nonGameSinceMs >= EXIT_DEBOUNCE_MS) {
                        finishSession("left game")
                        return
                    }
                }
            }
        }
    }

    private fun resolveForegroundPackage(): String {
        if (ShizukuManager.status.value == ShizukuStatus.READY) {
            val fromShizuku = ShizukuManager.getForegroundPackage()
            if (fromShizuku.isNotBlank()) return fromShizuku
        }
        return SystemHelpers.getForegroundPackageFromUsageStats(this, lookbackMs = 15_000L)
    }

    private suspend fun finishSession(reason: String) {
        if (finished) return
        finished = true
        val app = applicationContext as? UltraBoosterApp
        try {
            if (DndPolicy.shouldRestoreDnd(savedPrevDnd)) {
                SystemHelpers.restoreDnd(this, savedPrevDnd)
                savedPrevDnd = -1
            }
            if (app != null) {
                val p = app.repository.prefs.first()
                // Also restore DND from prefs if it was stored there and not yet restored.
                if (DndPolicy.shouldRestoreDnd(p.previousDndFilter)) {
                    SystemHelpers.restoreDnd(this, p.previousDndFilter)
                }
                // Count ONLY verified foreground play time when we had foreground visibility;
                // never inflate play time with background/home time.
                val durationToSave = if (sawGameInForeground) realPlayMs else 0L
                if (gamePkg.isNotBlank() && durationToSave >= 4_000L) {
                    app.repository.recordSession(
                        PlaySessionEntity(
                            packageName = gamePkg,
                            gameLabel = gameLabel,
                            startedAt = sessionStartedAtMs,
                            durationMs = durationToSave,
                            ramFreeMbStart = ramStartMb,
                            batteryPctStart = batStartPct
                        )
                    )
                }
                if (p.crosshair.onlyChosenGames) {
                    try {
                        startService(Intent(this, CrosshairOverlayService::class.java).apply {
                            action = CrosshairOverlayService.ACTION_STOP
                        })
                    } catch (_: Throwable) {}
                }
                if (p.activeGamePkg == gamePkg && gamePkg.isNotBlank()) {
                    app.repository.prefsRepo.setActiveSession("", 0L, -1)
                }
            }
        } catch (_: Throwable) {
        } finally {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun buildNotification(text: String) = NotificationCompat.Builder(this, UltraBoosterApp.CHANNEL_BOOST)
        .setSmallIcon(R.drawable.ic_tile_resolution)
        .setColor(0xFFA3243B.toInt())
        .setContentTitle("Game Boost · $gameLabel")
        .setContentText(text)
        .setOngoing(true)
        .setOnlyAlertOnce(true)
        .setPriority(NotificationCompat.PRIORITY_LOW)
        .setContentIntent(
            PendingIntent.getActivity(
                this, 0, Intent(this, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        )
        .addAction(
            0,
            getString(R.string.action_stop),
            PendingIntent.getService(
                this, 1,
                Intent(this, GameBoostService::class.java).apply { action = ACTION_STOP },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        )
        .build()

    private fun startForegroundNotif(text: String) {
        val notif = buildNotification(text)
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(
                NOTIF_ID,
                notif,
                android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIF_ID, notif)
        }
    }

    private fun updateNotif(text: String) {
        try {
            getSystemService(NotificationManager::class.java)?.notify(NOTIF_ID, buildNotification(text))
        } catch (_: Throwable) {}
    }

    override fun onDestroy() {
        try { unregisterReceiver(screenReceiver) } catch (_: Throwable) {}
        monitorJob?.cancel()
        if (!finished && DndPolicy.shouldRestoreDnd(savedPrevDnd)) {
            SystemHelpers.restoreDnd(this, savedPrevDnd)
            savedPrevDnd = -1
        }
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        const val ACTION_STOP = "com.example.action.STOP_GAME_BOOST"
        const val EXTRA_GAME_PKG = "game_pkg"
        const val EXTRA_GAME_NAME = "game_name"
        const val EXTRA_PREV_DND = "prev_dnd"
        const val NOTIF_ID = 2010
        private const val POLL_MS = 1200L
        private const val EXIT_DEBOUNCE_MS = 2000L
    }
}
