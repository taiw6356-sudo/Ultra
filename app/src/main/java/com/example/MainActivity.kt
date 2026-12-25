package com.example

import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.DiagnosticCatalog
import com.example.core.SystemHelpers
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.LocalStrings
import com.example.core.i18n.stringsFor
import com.example.shizuku.ResolutionPolicy
import com.example.shizuku.ShizukuManager
import com.example.ui.MainViewModel
import com.example.ui.components.LocalEffectsConfig
import com.example.ui.components.ThemeBackdrop
import com.example.ui.components.UltraDangerButton
import com.example.ui.components.UltraPrimaryButton
import com.example.ui.components.resolveEffectsConfig
import com.example.ui.screens.BenchmarkScreen
import com.example.ui.screens.CrosshairScreen
import com.example.ui.screens.DiagnosticsHomeScreen
import com.example.ui.screens.GameZoneHomeScreen
import com.example.ui.screens.GfxToolScreen
import com.example.ui.screens.OnboardingFlow
import com.example.ui.screens.PhoneBoostScreen
import com.example.ui.screens.ReportScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TestHostScreen
import com.example.ui.screens.TopSideSwitcher
import com.example.ui.screens.TouchLabScreen
import com.example.ui.theme.LocalUltraPalette
import com.example.ui.theme.UltraBoosterTheme
import com.example.ui.theme.UltraThemeMode
import kotlinx.coroutines.delay

sealed class AppRoute {
    data object Home : AppRoute()
    data class Test(val testId: String, val guidedIndex: Int? = null) : AppRoute()
    data object Report : AppRoute()
    data object Benchmark : AppRoute()
    data object Settings : AppRoute()
    data object PhoneBoost : AppRoute()
    data class GfxTool(val packageName: String?) : AppRoute()
    data object TouchLab : AppRoute()
    data object Crosshair : AppRoute()
}

class MainActivity : FragmentActivity() {
    private val vm: MainViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (intent?.getBooleanExtra(ShizukuManager.EXTRA_OPEN_HALF_RES_CONFIRM, false) == true) {
            vm.showPendingHalfResConfirmation()
            intent.removeExtra(ShizukuManager.EXTRA_OPEN_HALF_RES_CONFIRM)
        }
        setContent {
            val prefs by vm.prefs.collectAsStateWithLifecycle()
            LaunchedEffect(prefs.fullScreen) {
                val controller = WindowCompat.getInsetsController(window, window.decorView)
                controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                if (prefs.fullScreen) {
                    controller.hide(WindowInsetsCompat.Type.systemBars())
                } else {
                    controller.show(WindowInsetsCompat.Type.systemBars())
                }
            }
            val lang = AppLanguage.fromCode(prefs.languageCode)
            val powerSaveOn = remember(prefs.effectsLevel) { SystemHelpers.isBatterySaverOn(this@MainActivity) }
            val ramSnap by vm.ram.collectAsStateWithLifecycle()
            val effectsConfig = remember(prefs.effectsLevel, powerSaveOn, ramSnap.lowMemory) {
                resolveEffectsConfig(prefs.effectsLevel, powerSaveOn, ramSnap.lowMemory)
            }
            CompositionLocalProvider(
                LocalStrings provides stringsFor(lang),
                LocalEffectsConfig provides effectsConfig
            ) {
                UltraBoosterRoot(vm = vm)
            }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.getBooleanExtra(ShizukuManager.EXTRA_OPEN_HALF_RES_CONFIRM, false)) {
            vm.showPendingHalfResConfirmation()
            intent.removeExtra(ShizukuManager.EXTRA_OPEN_HALF_RES_CONFIRM)
        }
    }

    override fun onResume() {
        super.onResume()
        vm.onAppResumedFromBackground()
    }

    override fun onDestroy() {
        if (isFinishing) ShizukuManager.cleanup()
        super.onDestroy()
    }
}

@Composable
private fun UltraBoosterRoot(vm: MainViewModel) {
    val prefs by vm.prefs.collectAsStateWithLifecycle()
    val results by vm.diagnosticResults.collectAsStateWithLifecycle()
    val runs by vm.benchmarkRuns.collectAsStateWithLifecycle()
    val games by vm.games.collectAsStateWithLifecycle()
    val sessions by vm.sessions.collectAsStateWithLifecycle()
    val touchLabRuns by vm.touchLabRuns.collectAsStateWithLifecycle()
    val ram by vm.ram.collectAsStateWithLifecycle()
    val activeSide by vm.activeSide.collectAsStateWithLifecycle()
    val shizukuStatus by vm.shizukuStatus.collectAsStateWithLifecycle()
    val resInfo by vm.resolutionInfo.collectAsStateWithLifecycle()
    val showKeepRes by vm.showKeepResDialog.collectAsStateWithLifecycle()
    val showUnexpectedHalf by vm.unexpectedHalfResDialog.collectAsStateWithLifecycle()
    val boostMessage by vm.boostMessage.collectAsStateWithLifecycle()
    val shizukuWarningGame by vm.shizukuWarningGame.collectAsStateWithLifecycle()
    val refreshRateState by vm.refreshRateState.collectAsStateWithLifecycle()
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val fx = LocalEffectsConfig.current

    var route by remember { mutableStateOf<AppRoute>(AppRoute.Home) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(boostMessage) {
        val msg = boostMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            vm.clearBoostMessage()
        }
    }

    val currentThemeMode = when (route) {
        is AppRoute.PhoneBoost,
        is AppRoute.GfxTool,
        is AppRoute.TouchLab,
        is AppRoute.Crosshair -> UltraThemeMode.OBSIDIAN_CITADEL
        is AppRoute.Home -> if (activeSide == 1) UltraThemeMode.OBSIDIAN_CITADEL else UltraThemeMode.ICE_LAB
        else -> UltraThemeMode.ICE_LAB
    }

    UltraBoosterTheme(mode = currentThemeMode) {
        val pal = LocalUltraPalette.current

        if (!prefs.onboardingDone) {
            OnboardingFlow(
                selectedLang = AppLanguage.fromCode(prefs.languageCode),
                onSelectLang = { vm.setLanguage(it.code) },
                onComplete = { vm.completeOnboarding() }
            )
            return@UltraBoosterTheme
        }

        BackHandler(enabled = route !is AppRoute.Home) {
            route = AppRoute.Home
        }

        ThemeBackdrop(mode = currentThemeMode) {
            Crossfade(
                targetState = route,
                animationSpec = tween(fx.crossfadeDurationMs),
                label = "route_crossfade"
            ) { r ->
                when (r) {
                    is AppRoute.Home -> {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .windowInsetsPadding(WindowInsets.safeDrawing)
                        ) {
                            TopSideSwitcher(
                                activeSide = activeSide,
                                onSelectSide = vm::setSide,
                                onOpenSettings = { route = AppRoute.Settings }
                            )
                            Crossfade(
                                targetState = activeSide,
                                animationSpec = tween(fx.crossfadeDurationMs),
                                label = "side_switch",
                                modifier = Modifier.weight(1f)
                            ) { side ->
                                if (side == 0) {
                                    UltraBoosterTheme(mode = UltraThemeMode.ICE_LAB) {
                                        ThemeBackdrop(mode = UltraThemeMode.ICE_LAB) {
                                            DiagnosticsHomeScreen(
                                                results = results,
                                                onOpenTest = { id -> route = AppRoute.Test(id, null) },
                                                onStartGuided = {
                                                    route = AppRoute.Test(DiagnosticCatalog.tests.first().id, 0)
                                                },
                                                onOpenReport = { route = AppRoute.Report },
                                                onOpenBenchmark = { route = AppRoute.Benchmark },
                                                onOpenSettings = { route = AppRoute.Settings }
                                            )
                                        }
                                    }
                                } else {
                                    UltraBoosterTheme(mode = UltraThemeMode.OBSIDIAN_CITADEL) {
                                        ThemeBackdrop(mode = UltraThemeMode.OBSIDIAN_CITADEL) {
                                            GameZoneHomeScreen(
                                                ram = ram,
                                                games = games,
                                                sessions = sessions,
                                                prefs = prefs,
                                                shizukuStatus = shizukuStatus,
                                                resInfo = resInfo,
                                                refreshRateState = refreshRateState,
                                                onBoostRam = vm::runQuickRamBoost,
                                                onAddGame = vm::addGame,
                                                onUpdateGame = vm::updateGame,
                                                onRemoveGame = vm::removeGame,
                                                onLaunchGame = vm::launchGame,
                                                onOpenPhoneBoost = { route = AppRoute.PhoneBoost },
                                                onOpenGfx = { pkg -> route = AppRoute.GfxTool(pkg) },
                                                onOpenNetworkTest = { route = AppRoute.Test("network", null) },
                                                onOpenTouchLab = { route = AppRoute.TouchLab },
                                                onOpenCrosshair = { route = AppRoute.Crosshair },
                                                onOpenBenchmark = { route = AppRoute.Benchmark },
                                                onApplyHalfRes = vm::triggerHalfResolution,
                                                onRestoreRes = vm::restoreResolution,
                                                onToggleAutoGameRes = vm::setAutoGameResEnabled,
                                                onToggleGameAutoHalfRes = vm::toggleGameAutoHalfRes,
                                                onSetGameRefreshRate = vm::setGameRefreshRate,
                                                onApplyRefreshRate = vm::applyManualRefreshRate,
                                                onRestoreRefreshRate = vm::restoreRefreshRateDefault,
                                                onRefreshHzInfo = { vm.refreshScreenHzInfo(measureFrames = true) }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    is AppRoute.Test -> TestHostScreen(
                        testId = r.testId,
                        guidedStep = r.guidedIndex,
                        currentResult = results[r.testId],
                        ratedBatteryMah = prefs.ratedBatteryMah,
                        onUpdateRatedBatteryMah = vm::setRatedBatteryMah,
                        onMark = { status, summary ->
                            vm.markDiagnostic(r.testId, status, summary)
                            val gi = r.guidedIndex
                            if (gi != null && gi + 1 < DiagnosticCatalog.tests.size) {
                                route = AppRoute.Test(DiagnosticCatalog.tests[gi + 1].id, gi + 1)
                            } else {
                                route = if (gi != null) AppRoute.Report else AppRoute.Home
                            }
                        },
                        onBack = { route = AppRoute.Home }
                    )

                    is AppRoute.Report -> ReportScreen(
                        results = results,
                        onBack = { route = AppRoute.Home }
                    )

                    is AppRoute.Benchmark -> BenchmarkScreen(
                        runs = runs,
                        appStartTimeMs = vm.appStartTimeMs,
                        onSaveRun = vm::saveBenchmark,
                        onBack = { route = AppRoute.Home }
                    )

                    is AppRoute.Settings -> SettingsScreen(
                        prefs = prefs,
                        onBack = { route = AppRoute.Home },
                        onToggleFullScreen = vm::setFullScreen,
                        onEffectsLevel = vm::setEffectsLevel,
                        onSelectLanguage = vm::setLanguage,
                        onReplayTour = vm::replayTour,
                        onResetAll = vm::resetAllData
                    )

                    is AppRoute.PhoneBoost -> PhoneBoostScreen(
                        protectedPackages = prefs.protectedPackages,
                        onToggleProtected = vm::toggleProtectedPackage,
                        onBoostRam = vm::runQuickRamBoost,
                        onBack = { route = AppRoute.Home }
                    )

                    is AppRoute.GfxTool -> GfxToolScreen(
                        games = games,
                        initialGamePkg = r.packageName,
                        onSaveProfile = vm::updateGame,
                        onBack = { route = AppRoute.Home }
                    )

                    is AppRoute.TouchLab -> TouchLabScreen(
                        runs = touchLabRuns,
                        onSaveCalibration = vm::saveTouchCalibration,
                        onSaveRun = vm::saveTouchLabRun,
                        onApplyOffsetToCrosshair = vm::applyTouchOffsetToCrosshair,
                        onBack = { route = AppRoute.Home }
                    )

                    is AppRoute.Crosshair -> CrosshairScreen(
                        config = prefs.crosshair,
                        onSave = vm::saveCrosshair,
                        onToggleOverlay = vm::setCrosshairOverlayRunning,
                        onBack = { route = AppRoute.Home }
                    )
                }
            }

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
            )
        }

        // 15-second "Keep this resolution?" safety dialog
        if (showKeepRes) {
            var secondsLeft by remember {
                val live = ShizukuManager.getTimerRemainingSeconds()
                mutableIntStateOf(if (live > 0) live else ResolutionPolicy.CONFIRM_TIMEOUT_SECONDS)
            }
            LaunchedEffect(Unit) {
                while (secondsLeft > 0) {
                    delay(1000L)
                    val live = ShizukuManager.getTimerRemainingSeconds()
                    secondsLeft = if (live > 0) live else (secondsLeft - 1).coerceAtLeast(0)
                }
                vm.restoreResolution()
            }
            AlertDialog(
                onDismissRequest = { vm.restoreResolution() },
                containerColor = pal.cardRaised,
                title = { Text("Keep this resolution?", style = MaterialTheme.typography.headlineMedium, color = pal.text) },
                text = {
                    Text(
                        "Display will automatically revert in ${secondsLeft}s (safety timer runs inside the Shizuku service even if this app closes).",
                        color = pal.textSecondary
                    )
                },
                confirmButton = {
                    UltraPrimaryButton(
                        text = "Keep (${secondsLeft}s)",
                        onClick = vm::keepHalfResolution
                    )
                },
                dismissButton = {
                    UltraDangerButton(
                        text = "Restore now",
                        onClick = vm::restoreResolution
                    )
                }
            )
        }

        // Unexpected halved resolution recovery dialog on launch
        if (showUnexpectedHalf) {
            AlertDialog(
                onDismissRequest = vm::dismissUnexpectedHalfResDialog,
                containerColor = pal.cardRaised,
                title = { Text("Resolution still halved?", style = MaterialTheme.typography.headlineMedium, color = pal.text) },
                text = {
                    Text(
                        "Ultra booster noticed Half Resolution was left active. Would you like to restore your display now?\n\nADB recovery: adb shell wm size reset && adb shell wm density reset",
                        color = pal.textSecondary,
                        style = MaterialTheme.typography.bodyMedium
                    )
                },
                confirmButton = {
                    UltraDangerButton(
                        text = "Restore",
                        onClick = vm::restoreResolution
                    )
                },
                dismissButton = {
                    TextButton(
                        onClick = vm::dismissUnexpectedHalfResDialog,
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text("Keep", color = pal.textSecondary)
                    }
                }
            )
        }

        // Shizuku not ready warning before launching an Auto Half Resolution game
        shizukuWarningGame?.let { (game, _) ->
            AlertDialog(
                onDismissRequest = vm::dismissShizukuWarning,
                containerColor = pal.cardRaised,
                title = { Text("Shizuku is not running", style = MaterialTheme.typography.headlineMedium, color = pal.text) },
                text = {
                    Text(
                        "${game.label} uses Shizuku display controls (Auto Half Resolution or fixed Refresh Rate), but Shizuku is not running or permission has not been granted. Start Shizuku and refresh to apply them before launch.",
                        color = pal.textSecondary,
                        style = MaterialTheme.typography.bodyMedium
                    )
                },
                confirmButton = {
                    UltraPrimaryButton(
                        text = "Refresh Shizuku",
                        onClick = {
                            ShizukuManager.refreshStatus(ctx)
                            vm.dismissShizukuWarning()
                        }
                    )
                },
                dismissButton = {
                    UltraDangerButton(
                        text = "Launch anyway",
                        onClick = vm::forceLaunchWithoutShizuku
                    )
                }
            )
        }
    }
}
