package com.example.shizuku

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.UltraBoosterApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class ResolutionRestoreReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val app = context.applicationContext as? UltraBoosterApp ?: return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefs = app.repository.prefs.first()
                val needRes = prefs.halfResActive || prefs.autoResRestorePending
                val needHz = prefs.refreshRateActive || prefs.refreshRateRestorePending

                // Wait for Shizuku UserService to bind even if the app process was dead.
                val ready = ShizukuManager.awaitServiceReady(context, timeoutMs = 6000L)
                if (!ready) {
                    if (needRes) {
                        ShizukuManager.showRestoreNotification(
                            context,
                            prefs.savedSizeOverride.ifBlank { "override" },
                            prefs.savedDensityOverride.ifBlank { "dpi" },
                            customText = "Waiting for Shizuku service — tap Restore again."
                        )
                    }
                    return@launch
                }

                val fgPkg = ShizukuManager.getForegroundPackage().ifBlank { prefs.activeGamePkg }
                if (fgPkg.isNotBlank() && fgPkg != context.packageName) {
                    ShizukuManager.pausedAutoPackage = fgPkg
                }

                var allRestored = true
                if (needRes) {
                    val res = ShizukuManager.restoreNow(
                        context,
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
                if (needHz) {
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
                    ShizukuManager.cancelRestoreNotification(context)
                }
            } finally {
                pending.finish()
            }
        }
    }
}
