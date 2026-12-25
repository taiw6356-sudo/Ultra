package com.example.shizuku

import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.example.MainActivity
import com.example.UltraBoosterApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class ResolutionQuickTileService : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        val app = applicationContext as? UltraBoosterApp
        ShizukuManager.init(this)
        if (app != null) {
            CoroutineScope(Dispatchers.IO).launch {
                val prefs = app.repository.prefs.first()
                val active = prefs.halfResActive || prefs.refreshRateActive ||
                    ShizukuManager.info.value.isHalfOrOverridden
                updateTile(isActiveNow = active)
            }
        } else {
            updateTile()
        }
    }

    override fun onClick() {
        super.onClick()
        val app = applicationContext as? UltraBoosterApp ?: return
        CoroutineScope(Dispatchers.IO).launch {
            val prefs = app.repository.prefs.first()
            val ready = ShizukuManager.awaitServiceReady(this@ResolutionQuickTileService, timeoutMs = 6000L)
            if (!ready) {
                updateTile(isActiveNow = prefs.halfResActive || prefs.refreshRateActive)
                return@launch
            }

            val anyActive = prefs.halfResActive || prefs.autoResRestorePending ||
                prefs.refreshRateActive || prefs.refreshRateRestorePending ||
                ShizukuManager.info.value.isHalfOrOverridden

            if (anyActive) {
                val fgPkg = ShizukuManager.getForegroundPackage().ifBlank { prefs.activeGamePkg }
                if (fgPkg.isNotBlank() && fgPkg != packageName) {
                    ShizukuManager.pausedAutoPackage = fgPkg
                }
                var allRestored = true
                if (prefs.halfResActive || prefs.autoResRestorePending || ShizukuManager.info.value.isHalfOrOverridden) {
                    val res = ShizukuManager.restoreNow(
                        this@ResolutionQuickTileService,
                        prefs.savedSizeOverride,
                        prefs.savedDensityOverride
                    )
                    if (res == "OK") {
                        app.repository.prefsRepo.saveHalfResState(
                            active = false,
                            sizeOverride = "",
                            densityOverride = "",
                            restorePending = false,
                            source = ResolutionPolicy.SOURCE_NONE
                        )
                    } else {
                        allRestored = false
                    }
                }
                if (prefs.refreshRateActive || prefs.refreshRateRestorePending) {
                    val hzRes = ShizukuManager.restoreRefreshRate(
                        prefs.savedPeakRefreshRate,
                        prefs.savedMinRefreshRate
                    )
                    if (hzRes == "OK") {
                        app.repository.prefsRepo.saveRefreshRateState(false, 0, "", "", false)
                    } else {
                        allRestored = false
                    }
                }
                if (allRestored) {
                    ShizukuManager.cancelRestoreNotification(this@ResolutionQuickTileService)
                }
                updateTile(isActiveNow = !allRestored)
            } else {
                // Enforce the exact same approval and 15s confirmation rules as in-app Half Resolution.
                when (ResolutionPolicy.tileApplyMode(prefs.halfResApproved)) {
                    ResolutionPolicy.TileApplyMode.IMMEDIATE -> {
                        val (ok, _, prev) = ShizukuManager.applyHalfResolutionImmediate(
                            this@ResolutionQuickTileService,
                            prefs.savedSizeOverride,
                            prefs.savedDensityOverride,
                            alreadyApplied = prefs.halfResActive || prefs.autoResRestorePending
                        )
                        if (ok) {
                            app.repository.prefsRepo.saveHalfResState(
                                active = true,
                                sizeOverride = prev.first,
                                densityOverride = prev.second,
                                restorePending = true,
                                source = ResolutionPolicy.SOURCE_TILE
                            )
                        }
                        updateTile(isActiveNow = ok)
                    }
                    ResolutionPolicy.TileApplyMode.TIMED_CONFIRM_15S -> {
                        ShizukuManager.applyHalfResolution(
                            this@ResolutionQuickTileService,
                            prefs.savedSizeOverride,
                            prefs.savedDensityOverride,
                            alreadyApplied = prefs.halfResActive || prefs.autoResRestorePending
                        ) { ok, _, prevSize, prevDensity ->
                            if (ok) {
                                // Do NOT call confirmKeep() here! Keep the 15s daemon timer alive
                                // and open the confirmation dialog in MainActivity.
                                CoroutineScope(Dispatchers.IO).launch {
                                    app.repository.prefsRepo.saveHalfResState(
                                        active = true,
                                        sizeOverride = prevSize,
                                        densityOverride = prevDensity,
                                        restorePending = true,
                                        source = ResolutionPolicy.SOURCE_TILE
                                    )
                                }
                                launchConfirmDialogActivity()
                            }
                            updateTile(isActiveNow = ok)
                        }
                    }
                }
            }
        }
    }

    private fun launchConfirmDialogActivity() {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            putExtra(ShizukuManager.EXTRA_OPEN_HALF_RES_CONFIRM, true)
        }
        try {
            if (Build.VERSION.SDK_INT >= 34) {
                val pi = PendingIntent.getActivity(
                    this, 44, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                startActivityAndCollapse(pi)
            } else {
                @Suppress("DEPRECATION")
                startActivityAndCollapse(intent)
            }
        } catch (_: Throwable) {
            try { startActivity(intent) } catch (_: Throwable) {}
        }
    }

    private fun updateTile(isActiveNow: Boolean? = null) {
        val tile = qsTile ?: return
        val status = ShizukuManager.status.value
        val active = isActiveNow ?: ShizukuManager.info.value.isHalfOrOverridden
        tile.state = when {
            status != ShizukuStatus.READY -> Tile.STATE_UNAVAILABLE
            active -> Tile.STATE_ACTIVE
            else -> Tile.STATE_INACTIVE
        }
        tile.label = if (active) "Restore Display" else "Half Res"
        tile.updateTile()
    }
}
