package com.example.ui

import android.app.Application
import android.content.Intent
import android.os.Build
import android.widget.Toast
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.UltraBoosterApp
import com.example.core.RamSnapshot
import com.example.core.SystemHelpers
import com.example.data.AppPrefs
import com.example.data.BenchmarkRunEntity
import com.example.data.CrosshairConfig
import com.example.data.DiagnosticResultEntity
import com.example.data.GameEntity
import com.example.data.PlaySessionEntity
import com.example.service.CrosshairOverlayService
import com.example.service.GameBoostService
import com.example.shizuku.AutoResolutionService
import com.example.shizuku.ResolutionInfo
import com.example.shizuku.ResolutionPolicy
import com.example.shizuku.ShizukuManager
import com.example.shizuku.ShizukuStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

data class RefreshRateUiState(
    val supportedHz: List<Int> = emptyList(),
    val displayHz: Float = 0f,
    val measuredHz: Float = 0f,
    val peakSettingRaw: String = "",
    val minSettingRaw: String = "",
    val statusMessage: String = "",
    val isIgnoredWarning: Boolean = false,
    val isError: Boolean = false,
    val measuring: Boolean = false
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as UltraBoosterApp
    val repo = app.repository

    val prefs: StateFlow<AppPrefs> = repo.prefs.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        AppPrefs()
    )

    val diagnosticResults: StateFlow<Map<String, DiagnosticResultEntity>> = repo.diagnostics
        .map { list -> list.associateBy { it.testId } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    val benchmarkRuns: StateFlow<List<BenchmarkRunEntity>> = repo.benchmarks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val games: StateFlow<List<GameEntity>> = repo.games
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val sessions: StateFlow<List<PlaySessionEntity>> = repo.sessions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val touchLabRuns: StateFlow<List<com.example.data.TouchLabRunEntity>> = repo.touchLabRuns
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _ram = MutableStateFlow(SystemHelpers.getRamSnapshot(application))
    val ram: StateFlow<RamSnapshot> = _ram.asStateFlow()

    val shizukuStatus: StateFlow<ShizukuStatus> = ShizukuManager.status
    val resolutionInfo: StateFlow<ResolutionInfo> = ShizukuManager.info
    val shizukuBound: StateFlow<Boolean> = ShizukuManager.serviceBound

    private val _activeSide = MutableStateFlow(0) // 0 = Diagnostics, 1 = Game Zone
    val activeSide: StateFlow<Int> = _activeSide.asStateFlow()

    private val _showKeepResDialog = MutableStateFlow(false)
    val showKeepResDialog: StateFlow<Boolean> = _showKeepResDialog.asStateFlow()

    private val _unexpectedHalfResDialog = MutableStateFlow(false)
    val unexpectedHalfResDialog: StateFlow<Boolean> = _unexpectedHalfResDialog.asStateFlow()

    private val _pendingSavedSize = MutableStateFlow("")
    private val _pendingSavedDensity = MutableStateFlow("")

    private val _boostMessage = MutableStateFlow<String?>(null)
    val boostMessage: StateFlow<String?> = _boostMessage.asStateFlow()

    private val _shizukuWarningGame = MutableStateFlow<Pair<GameEntity, Boolean>?>(null)
    val shizukuWarningGame: StateFlow<Pair<GameEntity, Boolean>?> = _shizukuWarningGame.asStateFlow()

    private val _refreshRateState = MutableStateFlow(
        RefreshRateUiState(
            supportedHz = SystemHelpers.getSupportedRefreshRatesHz(application),
            displayHz = SystemHelpers.getCurrentDisplayHz(application)
        )
    )
    val refreshRateState: StateFlow<RefreshRateUiState> = _refreshRateState.asStateFlow()

    val appStartTimeMs: Long = app.startTimeMs

    init {
        ShizukuManager.onServiceReadyListener = {
            viewModelScope.launch(Dispatchers.IO) {
                val p = repo.prefs.first()
                val chosen = repo.games.first()
                    .filter { it.autoHalfRes || it.targetRefreshRateHz > 0 }
                    .map { it.packageName }.toSet()
                val fg = ShizukuManager.getForegroundPackage()
                val recovered = mutableListOf<String>()

                val canRecoverRes = ResolutionPolicy.shouldAutoRestoreResolution(
                    currentAppliedByAuto = false,
                    halfResActive = p.halfResActive,
                    autoResRestorePending = p.autoResRestorePending,
                    halfResSource = p.halfResSource
                )
                if (canRecoverRes && fg !in chosen && p.activeGamePkg.isBlank()) {
                    val res = ShizukuManager.restoreNow(
                        getApplication(),
                        p.savedSizeOverride,
                        p.savedDensityOverride
                    )
                    if (res == "OK") {
                        repo.prefsRepo.saveHalfResState(false, "", "", false, ResolutionPolicy.SOURCE_NONE)
                        _unexpectedHalfResDialog.value = false
                        recovered.add("resolution")
                    }
                }
                if ((p.refreshRateRestorePending || p.refreshRateActive) && fg !in chosen && p.activeGamePkg.isBlank()) {
                    val hzRes = ShizukuManager.restoreRefreshRate(p.savedPeakRefreshRate, p.savedMinRefreshRate)
                    if (hzRes == "OK") {
                        repo.prefsRepo.saveRefreshRateState(false, 0, "", "", false)
                        recovered.add("refresh rate")
                    }
                }
                if (recovered.isNotEmpty()) {
                    _boostMessage.value = "Display ${recovered.joinToString(" & ")} recovered after restart."
                }
                refreshScreenHzInfo(measureFrames = false)
            }
        }
        ShizukuManager.init(application)
        viewModelScope.launch {
            while (isActive) {
                _ram.value = SystemHelpers.getRamSnapshot(getApplication())
                delay(2500L)
            }
        }
        viewModelScope.launch {
            val p = repo.prefs.first()
            if (p.autoGameResEnabled || p.autoResRestorePending || p.refreshRateRestorePending) {
                AutoResolutionService.start(getApplication())
            }
            delay(800L)
            val latest = repo.prefs.first()
            if (latest.halfResActive && latest.activeGamePkg.isBlank() &&
                latest.halfResSource != ResolutionPolicy.SOURCE_MANUAL &&
                latest.halfResSource != ResolutionPolicy.SOURCE_TILE &&
                ShizukuManager.status.value != ShizukuStatus.READY
            ) {
                _unexpectedHalfResDialog.value = true
            }
        }
    }

    fun showPendingHalfResConfirmation() {
        viewModelScope.launch {
            val p = repo.prefs.first()
            _pendingSavedSize.value = p.savedSizeOverride
            _pendingSavedDensity.value = p.savedDensityOverride
            _showKeepResDialog.value = true
        }
    }

    fun setSide(side: Int) {
        _activeSide.value = side
    }

    fun clearBoostMessage() {
        _boostMessage.value = null
    }

    fun setLanguage(code: String) = viewModelScope.launch { repo.prefsRepo.setLanguage(code) }
    fun completeOnboarding() = viewModelScope.launch { repo.prefsRepo.setOnboardingDone(true) }
    fun replayTour() = viewModelScope.launch { repo.prefsRepo.setOnboardingDone(false) }
    fun setFullScreen(enabled: Boolean) = viewModelScope.launch { repo.prefsRepo.setFullScreen(enabled) }
    fun setEffectsLevel(level: String) = viewModelScope.launch { repo.prefsRepo.setEffectsLevel(level) }
    fun setRatedBatteryMah(mah: Int) = viewModelScope.launch { repo.prefsRepo.setRatedBatteryMah(mah) }
    fun saveTouchCalibration(hits: Int, offsetPx: Float) = viewModelScope.launch {
        repo.prefsRepo.saveTouchCalibration(hits, offsetPx)
    }

    fun saveTouchLabRun(mode: String, scoreText: String, avgOffsetPx: Float = 0f, offsetX: Float = 0f, offsetY: Float = 0f) = viewModelScope.launch {
        repo.insertTouchLabRun(
            com.example.data.TouchLabRunEntity(
                mode = mode,
                scoreText = scoreText,
                avgOffsetPx = avgOffsetPx,
                offsetX = offsetX,
                offsetY = offsetY
            )
        )
    }

    fun toggleProtectedPackage(pkg: String, protect: Boolean) = viewModelScope.launch {
        repo.prefsRepo.toggleProtectedPackage(pkg, protect)
    }

    fun applyTouchOffsetToCrosshair(dxPx: Float, dyPx: Float) = viewModelScope.launch {
        val density = getApplication<Application>().resources.displayMetrics.density.coerceAtLeast(1f)
        val p = repo.prefs.first()
        val dxDp = (dxPx / density).coerceIn(-80f, 80f)
        val dyDp = (dyPx / density).coerceIn(-80f, 80f)
        repo.prefsRepo.saveCrosshair(p.crosshair.copy(offsetX = dxDp, offsetY = dyDp))
        _boostMessage.value = "Crosshair offset fix applied (ΔX ${"%.1f".format(dxDp)} dp, ΔY ${"%.1f".format(dyDp)} dp)."
    }

    fun saveCrosshair(cfg: CrosshairConfig) = viewModelScope.launch {
        repo.prefsRepo.saveCrosshair(cfg)
    }

    fun setCrosshairOverlayRunning(running: Boolean) {
        val ctx = getApplication<Application>()
        val intent = Intent(ctx, CrosshairOverlayService::class.java)
        if (running) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                ctx.startForegroundService(intent)
            } else {
                ctx.startService(intent)
            }
        } else {
            intent.action = CrosshairOverlayService.ACTION_STOP
            ctx.startService(intent)
        }
    }

    fun markDiagnostic(testId: String, status: String, summary: String = "") {
        viewModelScope.launch {
            repo.saveDiagnostic(testId, status, summary)
        }
    }

    fun saveBenchmark(run: BenchmarkRunEntity) {
        viewModelScope.launch { repo.insertBenchmark(run) }
    }

    fun addGame(packageName: String, label: String) {
        viewModelScope.launch {
            if (repo.getGame(packageName) == null) {
                repo.upsertGame(GameEntity(packageName = packageName, label = label))
            }
        }
    }

    fun updateGame(game: GameEntity) {
        viewModelScope.launch { repo.upsertGame(game) }
    }

    fun removeGame(pkg: String) {
        viewModelScope.launch { repo.removeGame(pkg) }
    }

    fun setAutoGameResEnabled(enabled: Boolean) {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            repo.prefsRepo.setAutoGameResEnabled(enabled)
            if (enabled) {
                AutoResolutionService.start(ctx)
                if (ShizukuManager.status.value != ShizukuStatus.READY) {
                    _boostMessage.value = "Auto Game Resolution enabled. Start Shizuku and grant permission to activate monitoring."
                } else {
                    _boostMessage.value = "Auto Game Resolution monitoring started."
                }
            } else {
                AutoResolutionService.stop(ctx)
                _boostMessage.value = "Auto Game Resolution stopped."
            }
        }
    }

    fun toggleGameAutoHalfRes(pkg: String, label: String, enabled: Boolean) {
        viewModelScope.launch {
            val existing = repo.getGame(pkg)
            if (existing != null) {
                repo.upsertGame(existing.copy(autoHalfRes = enabled))
            } else if (enabled) {
                repo.upsertGame(GameEntity(packageName = pkg, label = label, autoHalfRes = true))
            }
        }
    }

    fun setGameRefreshRate(pkg: String, label: String, hz: Int) {
        val ctx = getApplication<Application>()
        viewModelScope.launch {
            val existing = repo.getGame(pkg)
            if (existing != null) {
                repo.upsertGame(existing.copy(targetRefreshRateHz = hz))
            } else if (hz > 0) {
                repo.upsertGame(GameEntity(packageName = pkg, label = label, targetRefreshRateHz = hz))
            }
            if (hz > 0 && prefs.value.autoGameResEnabled) {
                AutoResolutionService.start(ctx)
            }
        }
    }

    fun refreshScreenHzInfo(measureFrames: Boolean = true) {
        val ctx = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) {
            val supported = SystemHelpers.getSupportedRefreshRatesHz(ctx)
            val dispHz = SystemHelpers.getCurrentDisplayHz(ctx)
            val peakRaw = if (ShizukuManager.status.value == ShizukuStatus.READY) {
                ShizukuManager.readRefreshRateSetting("peak_refresh_rate")
            } else ""
            val minRaw = if (ShizukuManager.status.value == ShizukuStatus.READY) {
                ShizukuManager.readRefreshRateSetting("min_refresh_rate")
            } else ""
            _refreshRateState.value = _refreshRateState.value.copy(
                supportedHz = supported,
                displayHz = dispHz,
                peakSettingRaw = if (peakRaw.startsWith("ERR")) "" else peakRaw,
                minSettingRaw = if (minRaw.startsWith("ERR")) "" else minRaw,
                measuring = measureFrames
            )
            if (measureFrames) {
                val measured = try {
                    SystemHelpers.measureActualRefreshRateHz(650L)
                } catch (_: Throwable) { dispHz }
                _refreshRateState.value = _refreshRateState.value.copy(
                    displayHz = SystemHelpers.getCurrentDisplayHz(ctx),
                    measuredHz = measured,
                    measuring = false
                )
            }
        }
    }

    fun applyManualRefreshRate(targetHz: Int) {
        if (targetHz <= 0) {
            restoreRefreshRateDefault()
            return
        }
        val ctx = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) {
            if (ShizukuManager.status.value != ShizukuStatus.READY) {
                _refreshRateState.value = _refreshRateState.value.copy(
                    statusMessage = "Shizuku is not running or permission has not been granted.",
                    isError = true,
                    isIgnoredWarning = false
                )
                return@launch
            }
            val p = repo.prefs.first()
            _refreshRateState.value = _refreshRateState.value.copy(
                measuring = true,
                statusMessage = "Applying ${targetHz} Hz…",
                isError = false,
                isIgnoredWarning = false
            )
            val (result, originals) = ShizukuManager.applyRefreshRate(
                targetHz = targetHz,
                alreadyPending = p.refreshRateRestorePending,
                existingSavedPeak = p.savedPeakRefreshRate,
                existingSavedMin = p.savedMinRefreshRate
            )
            if (!result.first) {
                _refreshRateState.value = _refreshRateState.value.copy(
                    measuring = false,
                    statusMessage = result.second.ifBlank { "Failed to apply ${targetHz} Hz." },
                    isError = true,
                    isIgnoredWarning = false
                )
                return@launch
            }
            repo.prefsRepo.saveRefreshRateState(
                active = true,
                targetHz = targetHz,
                savedPeak = originals.first,
                savedMin = originals.second,
                restorePending = true
            )
            delay(400L)
            val dispHz = SystemHelpers.getCurrentDisplayHz(ctx)
            val measured = try {
                SystemHelpers.measureActualRefreshRateHz(700L)
            } catch (_: Throwable) { dispHz }
            val peakRead = ShizukuManager.readRefreshRateSetting("peak_refresh_rate")
            val minRead = ShizukuManager.readRefreshRateSetting("min_refresh_rate")
            val peakNum = peakRead.toFloatOrNull()
            val minNum = minRead.toFloatOrNull()
            val settingsIgnored = (peakNum != null && abs(peakNum - targetHz) > 1.5f) ||
                (minNum != null && abs(minNum - targetHz) > 1.5f)
            val displayIgnored = abs(dispHz - targetHz) > 3f && abs(measured - targetHz) > 3f
            val ignored = settingsIgnored || displayIgnored

            _refreshRateState.value = _refreshRateState.value.copy(
                displayHz = dispHz,
                measuredHz = measured,
                peakSettingRaw = if (peakRead.startsWith("ERR")) "" else peakRead,
                minSettingRaw = if (minRead.startsWith("ERR")) "" else minRead,
                measuring = false,
                isError = false,
                isIgnoredWarning = ignored,
                statusMessage = if (ignored) {
                    "This phone appears to ignore the ${targetHz} Hz setting (display reports ${dispHz.roundToInt()} Hz, measured ${measured.roundToInt()} Hz)."
                } else {
                    "Locked to ${targetHz} Hz · Measured ${measured.roundToInt()} Hz (display ${dispHz.roundToInt()} Hz)."
                }
            )
        }
    }

    fun restoreRefreshRateDefault() {
        val ctx = getApplication<Application>()
        viewModelScope.launch(Dispatchers.IO) {
            if (ShizukuManager.status.value != ShizukuStatus.READY) {
                _refreshRateState.value = _refreshRateState.value.copy(
                    statusMessage = "Start Shizuku to restore original refresh rate settings.",
                    isError = true,
                    isIgnoredWarning = false
                )
                return@launch
            }
            val p = repo.prefs.first()
            _refreshRateState.value = _refreshRateState.value.copy(
                measuring = true,
                statusMessage = "Restoring default refresh rate…",
                isError = false,
                isIgnoredWarning = false
            )
            val res = ShizukuManager.restoreRefreshRate(p.savedPeakRefreshRate, p.savedMinRefreshRate)
            if (res == "OK") {
                repo.prefsRepo.saveRefreshRateState(false, 0, "", "", false)
                delay(400L)
                val dispHz = SystemHelpers.getCurrentDisplayHz(ctx)
                val measured = try {
                    SystemHelpers.measureActualRefreshRateHz(650L)
                } catch (_: Throwable) { dispHz }
                val peakRead = ShizukuManager.readRefreshRateSetting("peak_refresh_rate")
                val minRead = ShizukuManager.readRefreshRateSetting("min_refresh_rate")
                _refreshRateState.value = _refreshRateState.value.copy(
                    displayHz = dispHz,
                    measuredHz = measured,
                    peakSettingRaw = if (peakRead.startsWith("ERR")) "" else peakRead,
                    minSettingRaw = if (minRead.startsWith("ERR")) "" else minRead,
                    measuring = false,
                    isError = false,
                    isIgnoredWarning = false,
                    statusMessage = "Restored default · Measured ${measured.roundToInt()} Hz (display ${dispHz.roundToInt()} Hz)."
                )
            } else {
                _refreshRateState.value = _refreshRateState.value.copy(
                    measuring = false,
                    statusMessage = res,
                    isError = true,
                    isIgnoredWarning = false
                )
            }
        }
    }

    fun dismissShizukuWarning() {
        _shizukuWarningGame.value = null
    }

    fun forceLaunchWithoutShizuku() {
        val pending = _shizukuWarningGame.value ?: return
        _shizukuWarningGame.value = null
        launchGame(pending.first, pending.second, ignoreShizukuWarning = true)
    }

    fun runQuickRamBoost() {
        viewModelScope.launch(Dispatchers.IO) {
            val protected = repo.prefs.first().protectedPackages + repo.games.first().map { it.packageName }
            val freed = SystemHelpers.tryFreeBackgroundRam(getApplication(), protectedPackages = protected)
            val snap = SystemHelpers.getRamSnapshot(getApplication())
            _ram.value = snap
            _boostMessage.value = if (freed > 0) {
                "Freed $freed MB (real delta, ${protected.size} protected). ${snap.availMb} MB free."
            } else {
                "No additional reclaimable RAM reported (${protected.size} protected). ${snap.availMb} MB free."
            }
        }
    }

    fun launchGame(game: GameEntity, boost: Boolean, ignoreShizukuWarning: Boolean = false) {
        val ctx = getApplication<Application>()
        val needsShizuku = game.autoHalfRes || game.targetRefreshRateHz > 0
        if (!ignoreShizukuWarning && needsShizuku && ShizukuManager.status.value != ShizukuStatus.READY) {
            _shizukuWarningGame.value = game to boost
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val p = repo.prefs.first()
            var prevDnd = -1

            // Apply half resolution BEFORE starting the game so it does not reload.
            if (game.autoHalfRes && ShizukuManager.status.value == ShizukuStatus.READY) {
                val manualOwned = ResolutionPolicy.isManualOrTileOwned(p.halfResActive, p.halfResSource)
                if (!manualOwned) {
                    if (p.halfResApproved) {
                        val (ok, err, prev) = ShizukuManager.applyHalfResolutionImmediate(
                            ctx,
                            p.savedSizeOverride,
                            p.savedDensityOverride,
                            alreadyApplied = p.halfResActive || p.autoResRestorePending
                        )
                        if (ok) {
                            repo.prefsRepo.saveHalfResState(
                                active = true,
                                sizeOverride = prev.first,
                                densityOverride = prev.second,
                                restorePending = true,
                                source = ResolutionPolicy.SOURCE_AUTO
                            )
                            delay(150L)
                        } else if (err.isNotBlank()) {
                            _boostMessage.value = "Half Resolution failed: $err"
                        }
                    } else {
                        ShizukuManager.applyHalfResolution(
                            ctx,
                            p.savedSizeOverride,
                            p.savedDensityOverride,
                            alreadyApplied = p.halfResActive || p.autoResRestorePending
                        ) { ok, err, prevS, prevD ->
                            if (ok) {
                                _pendingSavedSize.value = prevS
                                _pendingSavedDensity.value = prevD
                                _showKeepResDialog.value = true
                                _boostMessage.value = "Test once and tap Keep to approve Auto Game Resolution."
                                viewModelScope.launch {
                                    repo.prefsRepo.saveHalfResState(
                                        active = true,
                                        sizeOverride = prevS,
                                        densityOverride = prevD,
                                        restorePending = true,
                                        source = ResolutionPolicy.SOURCE_AUTO
                                    )
                                }
                            } else if (err.isNotBlank()) {
                                _boostMessage.value = err
                            }
                        }
                        return@launch
                    }
                }
            }

            // Apply per-game fixed screen refresh rate BEFORE starting the game.
            if (game.targetRefreshRateHz > 0 && ShizukuManager.status.value == ShizukuStatus.READY) {
                val latestPrefs = repo.prefs.first()
                val (hzResult, originals) = ShizukuManager.applyRefreshRate(
                    targetHz = game.targetRefreshRateHz,
                    alreadyPending = latestPrefs.refreshRateRestorePending,
                    existingSavedPeak = latestPrefs.savedPeakRefreshRate,
                    existingSavedMin = latestPrefs.savedMinRefreshRate
                )
                if (hzResult.first) {
                    repo.prefsRepo.saveRefreshRateState(
                        active = true,
                        targetHz = game.targetRefreshRateHz,
                        savedPeak = originals.first,
                        savedMin = originals.second,
                        restorePending = true
                    )
                } else if (hzResult.second.isNotBlank()) {
                    _boostMessage.value = "Refresh rate failed: ${hzResult.second}"
                }
            }

            if (boost) {
                if (game.stepFreeRam) {
                    val protected = p.protectedPackages + repo.games.first().map { it.packageName }
                    SystemHelpers.tryFreeBackgroundRam(ctx, skipPackage = game.packageName, protectedPackages = protected)
                }
                if (game.stepDnd && SystemHelpers.canControlDnd(ctx)) {
                    prevDnd = SystemHelpers.enableDnd(ctx)
                }
                if (game.stepBoostService || prevDnd >= 0) {
                    val svcIntent = Intent(ctx, GameBoostService::class.java).apply {
                        putExtra(GameBoostService.EXTRA_GAME_PKG, game.packageName)
                        putExtra(GameBoostService.EXTRA_GAME_NAME, game.label)
                        putExtra(GameBoostService.EXTRA_PREV_DND, prevDnd)
                    }
                    try {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            ctx.startForegroundService(svcIntent)
                        } else {
                            ctx.startService(svcIntent)
                        }
                    } catch (_: Throwable) {}
                }
                if (game.crosshairEnabled && android.provider.Settings.canDrawOverlays(ctx)) {
                    setCrosshairOverlayRunning(true)
                }
            }
            val startMs = System.currentTimeMillis()
            repo.prefsRepo.setActiveSession(game.packageName, startMs, prevDnd)
            val launchIntent = ctx.packageManager.getLaunchIntentForPackage(game.packageName)
            launchIntent?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            viewModelScope.launch(Dispatchers.Main) {
                if (launchIntent != null) {
                    ctx.startActivity(launchIntent)
                } else {
                    Toast.makeText(ctx, "Cannot launch ${game.label}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    fun onAppResumedFromBackground() {
        val ctx = getApplication<Application>()
        ShizukuManager.refreshStatus(ctx)
        viewModelScope.launch(Dispatchers.IO) {
            val p = repo.prefs.first()
            if (p.activeGamePkg.isNotBlank() && p.activeSessionStartMs > 0L) {
                val now = System.currentTimeMillis()
                val game = repo.getGame(p.activeGamePkg)
                val label = game?.label ?: p.activeGamePkg
                // Count real foreground play time only (via UsageStatsManager when available);
                // if GameBoostService is tracking the session, let it finalize the exact play time.
                if (SystemHelpers.hasUsageStatsPermission(ctx)) {
                    val fgDurationMs = computeRealForegroundPlayMs(ctx, p.activeGamePkg, p.activeSessionStartMs, now)
                    if (fgDurationMs >= 4000L) {
                        val ramNow = SystemHelpers.getRamSnapshot(ctx)
                        val batNow = SystemHelpers.getBatterySnapshot(ctx)
                        repo.recordSession(
                            PlaySessionEntity(
                                packageName = p.activeGamePkg,
                                gameLabel = label,
                                startedAt = p.activeSessionStartMs,
                                durationMs = fgDurationMs,
                                ramFreeMbStart = ramNow.availMb,
                                batteryPctStart = batNow.levelPct
                            )
                        )
                    }
                }
                if (p.previousDndFilter >= 0) {
                    SystemHelpers.restoreDnd(ctx, p.previousDndFilter)
                }
                if (game?.autoHalfRes == true &&
                    ResolutionPolicy.shouldAutoRestoreResolution(
                        currentAppliedByAuto = false,
                        halfResActive = p.halfResActive,
                        autoResRestorePending = p.autoResRestorePending,
                        halfResSource = p.halfResSource
                    )
                ) {
                    val r = ShizukuManager.restoreNow(ctx, p.savedSizeOverride, p.savedDensityOverride)
                    if (r == "OK") repo.prefsRepo.saveHalfResState(false, "", "", false, ResolutionPolicy.SOURCE_NONE)
                }
                if (game != null && game.targetRefreshRateHz > 0 && p.refreshRateActive) {
                    val hzRes = ShizukuManager.restoreRefreshRate(p.savedPeakRefreshRate, p.savedMinRefreshRate)
                    if (hzRes == "OK") repo.prefsRepo.saveRefreshRateState(false, 0, "", "", false)
                }
                ShizukuManager.pausedAutoPackage = ""
                if (game?.crosshairEnabled == true && prefs.value.crosshair.onlyChosenGames) {
                    setCrosshairOverlayRunning(false)
                }
                try {
                    val stopIntent = Intent(ctx, GameBoostService::class.java).apply {
                        action = GameBoostService.ACTION_STOP
                    }
                    ctx.startService(stopIntent)
                } catch (_: Throwable) {}
                repo.prefsRepo.setActiveSession("", 0L, -1)
            }
        }
    }

    fun triggerHalfResolution() {
        val ctx = getApplication<Application>()
        val p = prefs.value
        ShizukuManager.applyHalfResolution(
            ctx,
            p.savedSizeOverride,
            p.savedDensityOverride,
            alreadyApplied = p.halfResActive || p.autoResRestorePending
        ) { ok, err, prevS, prevD ->
            if (ok) {
                _pendingSavedSize.value = prevS
                _pendingSavedDensity.value = prevD
                _showKeepResDialog.value = true
                viewModelScope.launch {
                    repo.prefsRepo.saveHalfResState(
                        active = true,
                        sizeOverride = prevS,
                        densityOverride = prevD,
                        restorePending = true,
                        source = ResolutionPolicy.SOURCE_MANUAL
                    )
                }
            } else if (err.isNotBlank()) {
                _boostMessage.value = err
            }
        }
    }

    fun keepHalfResolution() {
        ShizukuManager.confirmKeep()
        _showKeepResDialog.value = false
        viewModelScope.launch {
            repo.prefsRepo.setHalfResApproved(true)
            _boostMessage.value = "Half Resolution approved. Future game launches will skip confirmation."
        }
    }

    fun restoreResolution() {
        val ctx = getApplication<Application>()
        _showKeepResDialog.value = false
        _unexpectedHalfResDialog.value = false
        viewModelScope.launch(Dispatchers.IO) {
            ShizukuManager.awaitServiceReady(ctx, 5000L)
            val p = repo.prefs.first()
            val prevS = _pendingSavedSize.value.ifBlank { p.savedSizeOverride }
            val prevD = _pendingSavedDensity.value.ifBlank { p.savedDensityOverride }
            val res = ShizukuManager.restoreNow(ctx, prevS, prevD)
            if (res == "OK") {
                repo.prefsRepo.saveHalfResState(false, "", "", false, ResolutionPolicy.SOURCE_NONE)
                _boostMessage.value = "Display resolution restored."
            } else {
                _boostMessage.value = res
            }
        }
    }

    fun dismissUnexpectedHalfResDialog() {
        _unexpectedHalfResDialog.value = false
    }

    fun resetAllData() {
        viewModelScope.launch { repo.resetAll() }
    }

    private fun computeRealForegroundPlayMs(
        ctx: Application,
        pkg: String,
        startMs: Long,
        endMs: Long
    ): Long {
        if (endMs <= startMs) return 0L
        return try {
            val usm = ctx.getSystemService(android.app.usage.UsageStatsManager::class.java) ?: return 0L
            val events = usm.queryEvents(startMs, endMs) ?: return 0L
            val ev = android.app.usage.UsageEvents.Event()
            var totalMs = 0L
            var resumedAt = 0L
            while (events.hasNextEvent()) {
                events.getNextEvent(ev)
                if (ev.packageName != pkg) continue
                when (ev.eventType) {
                    android.app.usage.UsageEvents.Event.ACTIVITY_RESUMED -> {
                        if (resumedAt == 0L) resumedAt = ev.timeStamp
                    }
                    android.app.usage.UsageEvents.Event.ACTIVITY_PAUSED,
                    android.app.usage.UsageEvents.Event.ACTIVITY_STOPPED -> {
                        if (resumedAt > 0L && ev.timeStamp > resumedAt) {
                            totalMs += (ev.timeStamp - resumedAt)
                        }
                        resumedAt = 0L
                    }
                }
            }
            if (resumedAt > 0L && endMs > resumedAt) {
                totalMs += (endMs - resumedAt)
            }
            totalMs
        } catch (_: Throwable) {
            0L
        }
    }
}
