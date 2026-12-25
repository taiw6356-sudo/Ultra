package com.example.shizuku

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.UltraBoosterApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class BootRecoveryReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_BOOT_COMPLETED) return
        val app = context.applicationContext as? UltraBoosterApp ?: return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val prefs = app.repository.prefs.first()
                val needAutoResRecovery = ResolutionPolicy.shouldAutoRestoreResolution(
                    currentAppliedByAuto = false,
                    halfResActive = prefs.halfResActive,
                    autoResRestorePending = prefs.autoResRestorePending,
                    halfResSource = prefs.halfResSource
                )
                val needHzRecovery = prefs.refreshRateRestorePending || prefs.refreshRateActive
                if (needAutoResRecovery || needHzRecovery || prefs.autoGameResEnabled) {
                    val ready = ShizukuManager.awaitServiceReady(context, timeoutMs = 4000L)
                    if (ready) {
                        if (needAutoResRecovery) {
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
                            }
                        }
                        if (needHzRecovery) {
                            val hzRes = ShizukuManager.restoreRefreshRate(
                                prefs.savedPeakRefreshRate,
                                prefs.savedMinRefreshRate
                            )
                            if (hzRes == "OK") {
                                app.repository.prefsRepo.saveRefreshRateState(false, 0, "", "", false)
                            }
                        }
                    }
                    if (prefs.autoGameResEnabled || needAutoResRecovery || needHzRecovery) {
                        AutoResolutionService.start(context)
                    }
                }
            } finally {
                pending.finish()
            }
        }
    }
}
