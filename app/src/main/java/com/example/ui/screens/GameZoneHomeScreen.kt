package com.example.ui.screens

import android.content.Intent
import android.content.pm.ApplicationInfo
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.AutoGraph
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.GpsFixed
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.NetworkCheck
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.RocketLaunch
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.RamSnapshot
import com.example.core.SystemHelpers
import com.example.core.i18n.tr
import com.example.data.AppPrefs
import com.example.data.GameEntity
import com.example.data.PlaySessionEntity
import com.example.shizuku.ResolutionInfo
import com.example.shizuku.ShizukuManager
import com.example.shizuku.ShizukuStatus
import com.example.ui.RefreshRateUiState
import com.example.ui.components.BottomActionBar
import com.example.ui.components.MetricChip
import com.example.ui.components.SectionLabel
import com.example.ui.components.SegmentedMeterBar
import com.example.ui.components.StatusPill
import com.example.ui.components.UltraCard
import com.example.ui.components.UltraDangerButton
import com.example.ui.components.UltraPrimaryButton
import com.example.ui.components.UltraSecondaryButton
import com.example.ui.theme.DangerOutlineRed
import com.example.ui.theme.LocalUltraPalette
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GameZoneHomeScreen(
    ram: RamSnapshot,
    games: List<GameEntity>,
    sessions: List<PlaySessionEntity>,
    prefs: AppPrefs,
    shizukuStatus: ShizukuStatus,
    resInfo: ResolutionInfo,
    refreshRateState: RefreshRateUiState,
    onBoostRam: () -> Unit,
    onAddGame: (String, String) -> Unit,
    onUpdateGame: (GameEntity) -> Unit,
    onRemoveGame: (String) -> Unit,
    onLaunchGame: (GameEntity, Boolean) -> Unit,
    onOpenPhoneBoost: () -> Unit,
    onOpenGfx: (String?) -> Unit,
    onOpenNetworkTest: () -> Unit,
    onOpenTouchLab: () -> Unit,
    onOpenCrosshair: () -> Unit,
    onOpenBenchmark: () -> Unit,
    onApplyHalfRes: () -> Unit,
    onRestoreRes: () -> Unit,
    onToggleAutoGameRes: (Boolean) -> Unit,
    onToggleGameAutoHalfRes: (String, String, Boolean) -> Unit,
    onSetGameRefreshRate: (String, String, Int) -> Unit,
    onApplyRefreshRate: (Int) -> Unit,
    onRestoreRefreshRate: () -> Unit,
    onRefreshHzInfo: () -> Unit
) {
    val s = tr()
    val pal = LocalUltraPalette.current
    val ctx = LocalContext.current
    val disp = remember { SystemHelpers.getDisplaySnapshot(ctx) }
    val net = remember { SystemHelpers.getNetworkStatus(ctx) }
    val bat = remember { SystemHelpers.getBatterySnapshot(ctx) }
    val saverOn = remember { SystemHelpers.isBatterySaverOn(ctx) }
    val gameMode = remember { SystemHelpers.getGameModeStatus(ctx) }

    var selectedGame by remember { mutableStateOf<GameEntity?>(null) }
    var launchStepsGame by remember { mutableStateOf<GameEntity?>(null) }
    var showAddGameDialog by remember { mutableStateOf(false) }
    var showSessionHistory by remember { mutableStateOf(false) }

    val lastSession = sessions.firstOrNull()
    val weekCutoff = System.currentTimeMillis() - 7L * 24 * 60 * 60 * 1000L
    val weekSessions = sessions.filter { it.startedAt >= weekCutoff }
    val weekMinutes = weekSessions.sumOf { it.durationMs } / 60000L

    val primaryGame = remember(games, lastSession) {
        lastSession?.let { ls -> games.firstOrNull { it.packageName == ls.packageName } } ?: games.firstOrNull()
    }

    Column(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // 1. Live RAM Card — Obsidian Citadel gothic pointed-arch crest + segmented gold meter
            item {
                UltraCard(modifier = Modifier.fillMaxWidth(), elevated = true, archTop = true) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text("LIVE MEMORY", style = MaterialTheme.typography.labelSmall, color = pal.secondary, maxLines = 1)
                            Text(
                                "${ram.availMb} MB free",
                                style = MaterialTheme.typography.headlineLarge,
                                color = pal.text,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            "${(ram.usedFraction * 100).toInt()}%",
                            style = MaterialTheme.typography.displayMedium,
                            color = if (ram.usedFraction > 0.85f) pal.warn else pal.secondary,
                            maxLines = 1
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    SegmentedMeterBar(
                        fraction = ram.usedFraction,
                        accentColor = if (ram.usedFraction > 0.85f) pal.warn else pal.secondary,
                        segments = 20
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "${ram.usedMb} / ${ram.totalMb} MB used",
                            style = MaterialTheme.typography.bodyMedium,
                            color = pal.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        TextButton(
                            onClick = onBoostRam,
                            modifier = Modifier.heightIn(min = 48.dp).testTag("turbo_boost_button")
                        ) {
                            Icon(Icons.Outlined.Bolt, contentDescription = null, tint = pal.secondary, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(s.turboBoost, color = pal.secondary, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }

            // 2. Half Resolution & Hz cards DIRECTLY BELOW the RAM card
            item {
                ShizukuHalfResCard(
                    status = shizukuStatus,
                    info = resInfo,
                    halfResActive = prefs.halfResActive,
                    autoGameResEnabled = prefs.autoGameResEnabled,
                    halfResApproved = prefs.halfResApproved,
                    games = games,
                    supportedHz = refreshRateState.supportedHz,
                    onRefresh = { ShizukuManager.refreshStatus(ctx) },
                    onRequestPerm = { ShizukuManager.requestPermission() },
                    onApply = onApplyHalfRes,
                    onRestore = onRestoreRes,
                    onToggleAutoGameRes = onToggleAutoGameRes,
                    onToggleGameAutoHalfRes = onToggleGameAutoHalfRes,
                    onSetGameRefreshRate = onSetGameRefreshRate
                )
            }

            item {
                ScreenRefreshRateCard(
                    status = shizukuStatus,
                    state = refreshRateState,
                    activeTargetHz = prefs.activeRefreshRateTarget,
                    refreshRateActive = prefs.refreshRateActive,
                    onRefresh = {
                        ShizukuManager.refreshStatus(ctx)
                        onRefreshHzInfo()
                    },
                    onRequestPerm = { ShizukuManager.requestPermission() },
                    onApplyHz = onApplyRefreshRate,
                    onRestoreDefault = onRestoreRefreshRate
                )
            }

            // 3. Status Chips
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatusPill("${disp.refreshHz.toInt()} Hz", pal.secondary, pal.card, modifier = Modifier.weight(1f))
                    StatusPill(
                        net.type,
                        if (net.connected) pal.pass else pal.fail,
                        if (net.connected) pal.passDim else pal.card,
                        modifier = Modifier.weight(1f)
                    )
                    StatusPill(
                        if (saverOn) "Saver ON" else "Saver OFF",
                        if (saverOn) pal.warn else pal.textSecondary,
                        if (saverOn) pal.warnDim else pal.card,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // 4. My Games Grid (above fixed Boost & Play button)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        SectionLabel("${s.myGames} (${games.size})")
                    }
                    TextButton(
                        onClick = { showAddGameDialog = true },
                        modifier = Modifier.heightIn(min = 48.dp).testTag("add_game_button")
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, tint = pal.secondary, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(s.addGame, color = pal.secondary, maxLines = 1)
                    }
                }
                if (games.isEmpty()) {
                    UltraCard(modifier = Modifier.fillMaxWidth(), onClick = { showAddGameDialog = true }) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Icon(Icons.Outlined.SportsEsports, contentDescription = null, tint = pal.secondary)
                            Column {
                                Text("No games added yet", style = MaterialTheme.typography.titleMedium, color = pal.text)
                                Text("Tap Add Game to pick installed apps for Launch Steps & GFX.", style = MaterialTheme.typography.bodyMedium, color = pal.textSecondary)
                            }
                        }
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        games.chunked(2).forEach { pair ->
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                pair.forEach { game ->
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 104.dp)
                                            .clickable { selectedGame = game }
                                            .testTag("game_card_${game.packageName}"),
                                        color = pal.cardRaised,
                                        shape = pal.cardShape,
                                        border = BorderStroke(
                                            1.dp,
                                            if (game.packageName == primaryGame?.packageName) pal.secondary.copy(alpha = 0.72f) else pal.border
                                        )
                                    ) {
                                        Column(modifier = Modifier.padding(12.dp)) {
                                            Box(
                                                modifier = Modifier
                                                    .size(36.dp)
                                                    .clip(pal.smallShape)
                                                    .background(pal.primaryDim),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    Icons.Outlined.SportsEsports,
                                                    contentDescription = game.label,
                                                    tint = pal.secondary,
                                                    modifier = Modifier.size(19.dp)
                                                )
                                            }
                                            Spacer(Modifier.height(10.dp))
                                            Text(
                                                game.label,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = pal.text,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            val hzBadge = if (game.targetRefreshRateHz > 0) " · ${game.targetRefreshRateHz}Hz" else ""
                                            Text(
                                                "${game.gfxQuality} · ${game.gfxFps} FPS$hzBadge",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = pal.secondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            // 5. Phone Boost Card
            item {
                UltraCard(modifier = Modifier.fillMaxWidth(), elevated = true, onClick = onOpenPhoneBoost) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(pal.smallShape)
                                    .background(pal.primaryDim),
                                contentAlignment = Alignment.Center
                            ) { Icon(Icons.Outlined.RocketLaunch, contentDescription = null, tint = pal.secondary) }
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(s.phoneBoost, style = MaterialTheme.typography.titleMedium, color = pal.text, maxLines = 1)
                                Text(
                                    "Protected apps, unused, big apps & screen time",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = pal.textSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Text(s.open, style = MaterialTheme.typography.labelLarge, color = pal.secondary)
                    }
                }
            }

            // 6. Last Session & Pre-Match Check
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    UltraCard(modifier = Modifier.weight(1f), onClick = { showSessionHistory = true }) {
                        Text(s.lastSession.uppercase(), style = MaterialTheme.typography.labelSmall, color = pal.secondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.height(6.dp))
                        if (lastSession != null) {
                            val fmt = remember { SimpleDateFormat("MMM d", Locale.getDefault()) }
                            Text(lastSession.gameLabel, style = MaterialTheme.typography.titleMedium, color = pal.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                "${(lastSession.durationMs / 60000L).coerceAtLeast(1)} min · ${fmt.format(Date(lastSession.startedAt))}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = pal.secondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        } else {
                            Text("No sessions yet", style = MaterialTheme.typography.bodyMedium, color = pal.textSecondary, maxLines = 2)
                        }
                    }
                    UltraCard(modifier = Modifier.weight(1f)) {
                        Text(s.preMatchCheck.uppercase(), style = MaterialTheme.typography.labelSmall, color = pal.secondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.height(6.dp))
                        val ready = bat.levelPct >= 25 && ram.availMb > 800
                        Text(
                            "Bat ${bat.levelPct}% · ${ram.availMb}MB",
                            style = MaterialTheme.typography.titleMedium,
                            color = if (ready) pal.pass else pal.warn,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            "${net.type} · ${if (net.connected) "Online" else "Offline"}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = pal.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            // 7. Tool Buttons Grid (6 tools)
            item {
                SectionLabel(s.quickTools)
                Spacer(Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GameToolButton(s.boostRam, Icons.Outlined.Memory, onBoostRam, Modifier.weight(1f))
                        GameToolButton(s.gfxTool, Icons.Outlined.Tune, { onOpenGfx(games.firstOrNull()?.packageName) }, Modifier.weight(1f))
                        GameToolButton(s.networkCheck, Icons.Outlined.NetworkCheck, onOpenNetworkTest, Modifier.weight(1f))
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        GameToolButton(s.touchLab, Icons.Outlined.TouchApp, onOpenTouchLab, Modifier.weight(1f))
                        GameToolButton(s.clearCache, Icons.Outlined.CleaningServices, {
                            SystemHelpers.openSystemSettings(ctx, Settings.ACTION_INTERNAL_STORAGE_SETTINGS)
                        }, Modifier.weight(1f))
                        GameToolButton(s.crosshair, Icons.Outlined.GpsFixed, onOpenCrosshair, Modifier.weight(1f))
                    }
                }
            }

            // 8. GFX profile, Benchmark, Weekly Stats, Android Game Mode rows
            item {
                UltraCard(modifier = Modifier.fillMaxWidth(), onClick = { onOpenGfx(games.firstOrNull()?.packageName) }) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(s.gfxProfile, style = MaterialTheme.typography.titleMedium, color = pal.text, modifier = Modifier.weight(1f))
                        Text(s.simulationLabel, style = MaterialTheme.typography.labelMedium, color = pal.secondary, maxLines = 1)
                    }
                }
            }
            item {
                UltraCard(modifier = Modifier.fillMaxWidth(), onClick = onOpenBenchmark) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(s.benchmark, style = MaterialTheme.typography.titleMedium, color = pal.text, modifier = Modifier.weight(1f))
                        Text("CPU · Mem · GPU · IO", style = MaterialTheme.typography.labelMedium, color = pal.secondary, maxLines = 1)
                    }
                }
            }
            item {
                UltraCard(modifier = Modifier.fillMaxWidth(), onClick = { showSessionHistory = true }) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text(s.weeklyStats, style = MaterialTheme.typography.titleMedium, color = pal.text)
                            Text("${weekSessions.size} sessions · $weekMinutes min", style = MaterialTheme.typography.bodyMedium, color = pal.textSecondary)
                        }
                        Icon(Icons.Outlined.AutoGraph, contentDescription = null, tint = pal.secondary)
                    }
                }
            }
            item {
                UltraCard(modifier = Modifier.fillMaxWidth(), onClick = {
                    SystemHelpers.openSystemSettings(ctx, Settings.ACTION_SETTINGS)
                }) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Text("Android Game Mode", style = MaterialTheme.typography.titleMedium, color = pal.text)
                            Text(gameMode, style = MaterialTheme.typography.bodyMedium, color = pal.textSecondary)
                        }
                        Text("System", style = MaterialTheme.typography.labelMedium, color = pal.secondary)
                    }
                }
                Spacer(Modifier.height(6.dp))
            }
        }

        // Fixed bottom primary button: Boost & Play (dark crimson fill, ivory text)
        BottomActionBar {
            UltraPrimaryButton(
                text = if (primaryGame != null) "${s.boostAndPlay} · ${primaryGame.label}" else s.boostAndPlay,
                icon = Icons.Outlined.PlayArrow,
                onClick = {
                    if (primaryGame != null) {
                        onLaunchGame(primaryGame, true)
                    } else {
                        showAddGameDialog = true
                    }
                },
                testTag = "boost_and_play_bottom_button",
                modifier = Modifier.fillMaxWidth()
            )
        }
    }

    // Session history dialog
    if (showSessionHistory) {
        val fmt = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }
        AlertDialog(
            onDismissRequest = { showSessionHistory = false },
            containerColor = pal.cardRaised,
            title = { Text("Session History", style = MaterialTheme.typography.headlineMedium, color = pal.text) },
            text = {
                if (sessions.isEmpty()) {
                    Text("Launch a game via Ultra booster to record real play sessions.", color = pal.textSecondary)
                } else {
                    Column(modifier = Modifier.height(260.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        sessions.take(25).forEach { ses ->
                            Column {
                                Text(ses.gameLabel, color = pal.text, fontWeight = FontWeight.SemiBold)
                                Text("${fmt.format(Date(ses.startedAt))} · ${(ses.durationMs / 60000L).coerceAtLeast(1)} min · Bat ${ses.batteryPctStart}%", style = MaterialTheme.typography.bodyMedium, color = pal.textSecondary)
                                HorizontalDivider(thickness = 0.6.dp, color = pal.hairline, modifier = Modifier.padding(top = 6.dp))
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { showSessionHistory = false },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text(s.close, color = pal.secondary) }
            }
        )
    }

    // Game options bottom sheet
    selectedGame?.let { game ->
        ModalBottomSheet(
            onDismissRequest = { selectedGame = null },
            containerColor = pal.cardRaised
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(game.label, style = MaterialTheme.typography.headlineMedium, color = pal.text)
                Text(game.packageName, style = MaterialTheme.typography.bodyMedium, color = pal.textSecondary)
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    UltraPrimaryButton(
                        text = s.boostAndPlay,
                        onClick = { selectedGame = null; onLaunchGame(game, true) },
                        modifier = Modifier.weight(1f)
                    )
                    UltraSecondaryButton(
                        text = s.openOnly,
                        onClick = { selectedGame = null; onLaunchGame(game, false) },
                        modifier = Modifier.weight(1f)
                    )
                }
                SheetActionRow(s.launchSteps, Icons.Outlined.RocketLaunch, pal.secondary) {
                    launchStepsGame = game; selectedGame = null
                }
                SheetActionRow(s.gfxProfile, Icons.Outlined.Tune, pal.secondary) {
                    selectedGame = null; onOpenGfx(game.packageName)
                }
                SheetActionRow(s.appInfo, Icons.Outlined.Info, pal.textSecondary) {
                    selectedGame = null; SystemHelpers.openAppInfo(ctx, game.packageName)
                }
                UltraDangerButton(
                    text = s.remove,
                    icon = Icons.Outlined.Delete,
                    onClick = { selectedGame = null; onRemoveGame(game.packageName) },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(22.dp))
            }
        }
    }

    launchStepsGame?.let { g ->
        var stepRam by remember(g.packageName) { mutableStateOf(g.stepFreeRam) }
        var stepDnd by remember(g.packageName) { mutableStateOf(g.stepDnd) }
        var stepNet by remember(g.packageName) { mutableStateOf(g.stepNetworkCheck) }
        var stepSvc by remember(g.packageName) { mutableStateOf(g.stepBoostService) }
        var autoHalf by remember(g.packageName) { mutableStateOf(g.autoHalfRes) }
        var ch by remember(g.packageName) { mutableStateOf(g.crosshairEnabled) }
        var gameHz by remember(g.packageName) { mutableStateOf(g.targetRefreshRateHz) }

        AlertDialog(
            onDismissRequest = { launchStepsGame = null },
            containerColor = pal.cardRaised,
            title = { Text("${s.launchSteps} · ${g.label}", style = MaterialTheme.typography.headlineMedium, color = pal.text) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StepSwitchRow("Free background RAM", stepRam) { stepRam = it }
                    StepSwitchRow("Do Not Disturb (restore on return)", stepDnd) { stepDnd = it }
                    StepSwitchRow("Network pre-check", stepNet) { stepNet = it }
                    StepSwitchRow("Game Boost foreground service", stepSvc) { stepSvc = it }
                    StepSwitchRow("Auto Half Resolution (Shizuku)", autoHalf) { autoHalf = it }
                    StepSwitchRow("Enable Crosshair overlay", ch) { ch = it }
                    Spacer(Modifier.height(4.dp))
                    Text("SCREEN REFRESH RATE (SHIZUKU)", style = MaterialTheme.typography.labelSmall, color = pal.textSecondary)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val hzChoices = listOf(0) + refreshRateState.supportedHz
                        hzChoices.forEach { hz ->
                            FilterChip(
                                selected = gameHz == hz,
                                onClick = { gameHz = hz },
                                label = { Text(if (hz == 0) s.defaultLabel else "$hz Hz") },
                                modifier = Modifier.heightIn(min = 48.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = pal.primaryDim,
                                    selectedLabelColor = pal.secondary
                                )
                            )
                        }
                    }
                    if (stepDnd && !SystemHelpers.canControlDnd(ctx)) {
                        TextButton(
                            onClick = { SystemHelpers.openSystemSettings(ctx, Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Grant DND Access in Settings", color = pal.warn)
                        }
                    }
                }
            },
            confirmButton = {
                UltraPrimaryButton(
                    text = s.save,
                    onClick = {
                        onUpdateGame(
                            g.copy(
                                stepFreeRam = stepRam,
                                stepDnd = stepDnd,
                                stepNetworkCheck = stepNet,
                                stepBoostService = stepSvc,
                                autoHalfRes = autoHalf,
                                crosshairEnabled = ch,
                                targetRefreshRateHz = gameHz
                            )
                        )
                        launchStepsGame = null
                    }
                )
            },
            dismissButton = {
                TextButton(
                    onClick = { launchStepsGame = null },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text(s.cancel, color = pal.textSecondary) }
            }
        )
    }

    if (showAddGameDialog) {
        val installed = remember {
            val pm = ctx.packageManager
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            pm.queryIntentActivities(intent, 0)
                .mapNotNull { ri ->
                    val pkg = ri.activityInfo?.packageName ?: return@mapNotNull null
                    if (pkg == ctx.packageName) return@mapNotNull null
                    val label = ri.loadLabel(pm).toString()
                    val isGame = (ri.activityInfo.applicationInfo.category == ApplicationInfo.CATEGORY_GAME)
                    Triple(pkg, label, isGame)
                }
                .distinctBy { it.first }
                .sortedWith(compareByDescending<Triple<String, String, Boolean>> { it.third }.thenBy { it.second.lowercase() })
        }
        AlertDialog(
            onDismissRequest = { showAddGameDialog = false },
            containerColor = pal.cardRaised,
            title = { Text(s.addGame, style = MaterialTheme.typography.headlineMedium, color = pal.text) },
            text = {
                Column(modifier = Modifier.height(320.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    installed.forEach { (pkg, label, isGame) ->
                        Surface(
                            color = pal.card,
                            shape = pal.smallShape,
                            border = BorderStroke(0.8.dp, pal.hairline),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .clickable {
                                    onAddGame(pkg, label); showAddGameDialog = false
                                }
                        ) {
                            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                                Column(modifier = Modifier.weight(1f).padding(end = 6.dp)) {
                                    Text(label, color = pal.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(pkg, style = MaterialTheme.typography.labelSmall, color = pal.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                if (isGame) Text("GAME", style = MaterialTheme.typography.labelSmall, color = pal.secondary)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { showAddGameDialog = false },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text(s.close, color = pal.secondary) }
            }
        )
    }
}

@Composable
private fun GameToolButton(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pal = LocalUltraPalette.current
    Surface(
        modifier = modifier
            .heightIn(min = 72.dp)
            .clickable(onClick = onClick),
        color = pal.cardDeep,
        shape = pal.cardShape,
        border = BorderStroke(0.9.dp, pal.border)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, contentDescription = label, tint = pal.secondary, modifier = Modifier.size(20.dp))
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                color = pal.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ShizukuHalfResCard(
    status: ShizukuStatus,
    info: ResolutionInfo,
    halfResActive: Boolean,
    autoGameResEnabled: Boolean,
    halfResApproved: Boolean,
    games: List<GameEntity>,
    supportedHz: List<Int>,
    onRefresh: () -> Unit,
    onRequestPerm: () -> Unit,
    onApply: () -> Unit,
    onRestore: () -> Unit,
    onToggleAutoGameRes: (Boolean) -> Unit,
    onToggleGameAutoHalfRes: (String, String, Boolean) -> Unit,
    onSetGameRefreshRate: (String, String, Int) -> Unit
) {
    val s = tr()
    val pal = LocalUltraPalette.current
    val ctx = LocalContext.current
    var showChooseGames by remember { mutableStateOf(false) }
    val chosenCount = games.count { it.autoHalfRes || it.targetRefreshRateHz > 0 }

    val badgeColor = when (status) {
        ShizukuStatus.READY -> pal.pass
        ShizukuStatus.PERMISSION_NEEDED -> pal.warn
        else -> pal.fail
    }
    val statusText = when (status) {
        ShizukuStatus.NOT_INSTALLED -> "Shizuku not installed"
        ShizukuStatus.NOT_RUNNING -> "Shizuku not running"
        ShizukuStatus.PERMISSION_NEEDED -> "Permission needed"
        ShizukuStatus.READY -> "Ready via UserService"
    }
    UltraCard(modifier = Modifier.fillMaxWidth(), elevated = true, archTop = true) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Outlined.AspectRatio, contentDescription = null, tint = pal.secondary)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        s.halfResolution,
                        style = MaterialTheme.typography.titleMedium,
                        color = pal.text,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(statusText, style = MaterialTheme.typography.labelMedium, color = badgeColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            TextButton(onClick = onRefresh, modifier = Modifier.heightIn(min = 48.dp)) {
                Text("Refresh", color = pal.secondary, maxLines = 1)
            }
        }
        Spacer(Modifier.height(6.dp))
        when (status) {
            ShizukuStatus.NOT_INSTALLED -> Text("Install the Shizuku app to enable wm size/density commands without root.", style = MaterialTheme.typography.bodyMedium, color = pal.textSecondary)
            ShizukuStatus.NOT_RUNNING -> Text("Open Shizuku and start it via Wireless Debugging or ADB, then tap Refresh.", style = MaterialTheme.typography.bodyMedium, color = pal.textSecondary)
            ShizukuStatus.PERMISSION_NEEDED -> UltraPrimaryButton(
                text = "Grant Shizuku Permission",
                onClick = onRequestPerm,
                modifier = Modifier.fillMaxWidth()
            )
            ShizukuStatus.READY -> {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MetricChip("Physical", info.physicalSize.ifBlank { "Reading…" } + " @ ${info.physicalDensity.ifBlank { "—" }}", pal.text, Modifier.weight(1f))
                    MetricChip("Half Target", info.targetHalfSize.ifBlank { "—" } + " @ ${info.targetHalfDensity.ifBlank { "—" }}", pal.secondary, Modifier.weight(1f))
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    UltraSecondaryButton(
                        text = "Apply Half Res",
                        onClick = onApply,
                        modifier = Modifier.weight(1f)
                    )
                    UltraDangerButton(
                        text = s.restore,
                        active = halfResActive || info.isHalfOrOverridden,
                        onClick = onRestore,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        HorizontalDivider(thickness = 0.8.dp, color = pal.hairline)
        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(s.autoGameResolution, style = MaterialTheme.typography.titleMedium, color = pal.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val approvalLabel = if (halfResApproved) "Approved · no prompt" else "Test once to approve"
                Text(
                    "$chosenCount game(s) · $approvalLabel",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (autoGameResEnabled && halfResApproved) pal.pass else pal.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Switch(
                checked = autoGameResEnabled,
                onCheckedChange = onToggleAutoGameRes,
                modifier = Modifier.testTag("auto_game_res_switch"),
                colors = SwitchDefaults.colors(
                    checkedThumbColor = pal.onPrimary,
                    checkedTrackColor = pal.primary,
                    uncheckedThumbColor = pal.textSecondary,
                    uncheckedTrackColor = pal.background,
                    uncheckedBorderColor = pal.border
                )
            )
        }
        Spacer(Modifier.height(6.dp))
        UltraSecondaryButton(
            text = "${s.chooseGames} ($chosenCount)",
            onClick = { showChooseGames = true },
            testTag = "choose_auto_res_games_button",
            modifier = Modifier.fillMaxWidth()
        )

        if (info.lastError.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text("Error: ${info.lastError}", style = MaterialTheme.typography.bodyMedium, color = DangerOutlineRed)
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "Recovery: adb shell wm size reset && adb shell wm density reset",
            style = MaterialTheme.typography.labelSmall,
            color = pal.textMuted
        )
    }

    if (showChooseGames) {
        val installed = remember {
            val pm = ctx.packageManager
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            pm.queryIntentActivities(intent, 0)
                .mapNotNull { ri ->
                    val pkg = ri.activityInfo?.packageName ?: return@mapNotNull null
                    if (pkg == ctx.packageName) return@mapNotNull null
                    val label = ri.loadLabel(pm).toString()
                    val isGame = (ri.activityInfo.applicationInfo.category == ApplicationInfo.CATEGORY_GAME)
                    Triple(pkg, label, isGame)
                }
                .distinctBy { it.first }
                .sortedWith(
                    compareByDescending<Triple<String, String, Boolean>> { g ->
                        games.any { it.packageName == g.first && (it.autoHalfRes || it.targetRefreshRateHz > 0) }
                    }.thenByDescending { it.third }.thenBy { it.second.lowercase() }
                )
        }
        AlertDialog(
            onDismissRequest = { showChooseGames = false },
            containerColor = pal.cardRaised,
            title = { Text(s.chooseGames, style = MaterialTheme.typography.headlineMedium, color = pal.text) },
            text = {
                Column(
                    modifier = Modifier.height(320.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "Half Resolution and per-game Refresh Rate apply automatically when these apps open and restore ~2s after leaving.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = pal.textSecondary
                    )
                    installed.forEach { (pkg, label, isGame) ->
                        val existing = games.firstOrNull { it.packageName == pkg }
                        val enabled = existing?.autoHalfRes == true
                        val gameHz = existing?.targetRefreshRateHz ?: 0
                        Surface(
                            color = pal.card,
                            shape = pal.smallShape,
                            border = BorderStroke(0.8.dp, if (enabled || gameHz > 0) pal.secondary.copy(alpha = 0.72f) else pal.hairline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(label, color = pal.text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                                            if (isGame) Text("GAME", style = MaterialTheme.typography.labelSmall, color = pal.secondary)
                                        }
                                        Text(pkg, style = MaterialTheme.typography.labelSmall, color = pal.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    Switch(
                                        checked = enabled,
                                        onCheckedChange = { checked -> onToggleGameAutoHalfRes(pkg, label, checked) },
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = pal.onPrimary,
                                            checkedTrackColor = pal.primary,
                                            uncheckedThumbColor = pal.textSecondary,
                                            uncheckedTrackColor = pal.background,
                                            uncheckedBorderColor = pal.border
                                        )
                                    )
                                }
                                if (supportedHz.isNotEmpty() && (enabled || gameHz > 0 || isGame)) {
                                    Row(
                                        modifier = Modifier.horizontalScroll(rememberScrollState()).padding(top = 4.dp),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        (listOf(0) + supportedHz).forEach { hz ->
                                            FilterChip(
                                                selected = gameHz == hz,
                                                onClick = { onSetGameRefreshRate(pkg, label, hz) },
                                                label = { Text(if (hz == 0) "Default Hz" else "${hz}Hz", style = MaterialTheme.typography.labelSmall) },
                                                modifier = Modifier.heightIn(min = 48.dp),
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = pal.primaryDim,
                                                    selectedLabelColor = pal.secondary
                                                )
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { showChooseGames = false },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text(s.done, color = pal.secondary) }
            }
        )
    }
}

@Composable
private fun ScreenRefreshRateCard(
    status: ShizukuStatus,
    state: RefreshRateUiState,
    activeTargetHz: Int,
    refreshRateActive: Boolean,
    onRefresh: () -> Unit,
    onRequestPerm: () -> Unit,
    onApplyHz: (Int) -> Unit,
    onRestoreDefault: () -> Unit
) {
    val s = tr()
    val pal = LocalUltraPalette.current
    var selectedHz by remember(activeTargetHz, state.supportedHz) {
        mutableStateOf(
            if (activeTargetHz > 0 && activeTargetHz in state.supportedHz) activeTargetHz else 0
        )
    }
    val badgeColor = when (status) {
        ShizukuStatus.READY -> pal.pass
        ShizukuStatus.PERMISSION_NEEDED -> pal.warn
        else -> pal.fail
    }
    val statusText = when (status) {
        ShizukuStatus.NOT_INSTALLED -> "Shizuku not installed"
        ShizukuStatus.NOT_RUNNING -> "Shizuku not running"
        ShizukuStatus.PERMISSION_NEEDED -> "Permission needed"
        ShizukuStatus.READY -> "Ready via UserService"
    }
    UltraCard(modifier = Modifier.fillMaxWidth(), elevated = true) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                Icon(Icons.Outlined.Speed, contentDescription = null, tint = pal.secondary)
                Column(modifier = Modifier.weight(1f)) {
                    Text(s.screenRefreshRate, style = MaterialTheme.typography.titleMedium, color = pal.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(statusText, style = MaterialTheme.typography.labelMedium, color = badgeColor, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            TextButton(onClick = onRefresh, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(if (state.measuring) "…" else s.measure, color = pal.secondary, maxLines = 1)
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MetricChip(
                "Display Hz",
                if (state.displayHz > 0f) "${state.displayHz.roundToInt()} Hz" else "—",
                pal.text,
                Modifier.weight(1f)
            )
            MetricChip(
                "Measured Hz",
                when {
                    state.measuring -> "Measuring…"
                    state.measuredHz > 0f -> "${state.measuredHz.roundToInt()} Hz"
                    else -> "Tap Measure"
                },
                if (state.isIgnoredWarning) pal.warn else pal.secondary,
                Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(8.dp))
        Text("SUPPORTED RATES", style = MaterialTheme.typography.labelSmall, color = pal.textSecondary)
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = selectedHz == 0,
                onClick = { selectedHz = 0 },
                label = { Text(s.defaultLabel) },
                modifier = Modifier.heightIn(min = 48.dp),
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = pal.primaryDim,
                    selectedLabelColor = pal.secondary
                )
            )
            state.supportedHz.forEach { hz ->
                FilterChip(
                    selected = selectedHz == hz,
                    onClick = { selectedHz = hz },
                    label = { Text("$hz Hz") },
                    modifier = Modifier.heightIn(min = 48.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = pal.primaryDim,
                        selectedLabelColor = pal.secondary
                    )
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        when (status) {
            ShizukuStatus.NOT_INSTALLED -> Text("Install Shizuku to apply system peak/min refresh rate without root.", style = MaterialTheme.typography.bodyMedium, color = pal.textSecondary)
            ShizukuStatus.NOT_RUNNING -> Text("Start Shizuku via Wireless Debugging or ADB, then tap Measure.", style = MaterialTheme.typography.bodyMedium, color = pal.textSecondary)
            ShizukuStatus.PERMISSION_NEEDED -> UltraPrimaryButton(
                text = "Grant Shizuku Permission",
                onClick = onRequestPerm,
                modifier = Modifier.fillMaxWidth()
            )
            ShizukuStatus.READY -> {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    UltraSecondaryButton(
                        text = if (selectedHz == 0) "${s.apply} ${s.defaultLabel}" else "${s.apply} $selectedHz Hz",
                        enabled = !state.measuring,
                        onClick = { onApplyHz(selectedHz) },
                        testTag = "apply_refresh_rate_button",
                        modifier = Modifier.weight(1f)
                    )
                    UltraDangerButton(
                        text = s.restore,
                        active = refreshRateActive,
                        enabled = !state.measuring,
                        onClick = onRestoreDefault,
                        testTag = "restore_refresh_rate_button",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
        if (state.statusMessage.isNotBlank()) {
            Spacer(Modifier.height(6.dp))
            Text(
                state.statusMessage,
                style = MaterialTheme.typography.bodyMedium,
                color = when {
                    state.isError -> DangerOutlineRed
                    state.isIgnoredWarning -> pal.warn
                    else -> pal.pass
                }
            )
        }
        if (state.peakSettingRaw.isNotBlank() || state.minSettingRaw.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            val peakLabel = if (state.peakSettingRaw == "__UNSET__") "unset" else state.peakSettingRaw.ifBlank { "—" }
            val minLabel = if (state.minSettingRaw == "__UNSET__") "unset" else state.minSettingRaw.ifBlank { "—" }
            Text("System keys: peak=$peakLabel · min=$minLabel", style = MaterialTheme.typography.labelSmall, color = pal.textSecondary)
        }
        Spacer(Modifier.height(4.dp))
        Text(
            "Per-game rates apply automatically with Auto Game Resolution and restore on exit.",
            style = MaterialTheme.typography.labelSmall,
            color = pal.textMuted
        )
    }
}

@Composable
private fun SheetActionRow(label: String, icon: ImageVector, tint: Color, onClick: () -> Unit) {
    val pal = LocalUltraPalette.current
    Surface(
        color = pal.background,
        shape = pal.smallShape,
        border = BorderStroke(0.8.dp, pal.border),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .clickable(onClick = onClick)
    ) {
        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(icon, contentDescription = null, tint = tint)
            Text(label, style = MaterialTheme.typography.titleMedium, color = pal.text)
        }
    }
}

@Composable
private fun StepSwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val pal = LocalUltraPalette.current
    Row(
        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = pal.text, modifier = Modifier.weight(1f).padding(end = 8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = pal.onPrimary,
                checkedTrackColor = pal.primary,
                uncheckedThumbColor = pal.textSecondary,
                uncheckedTrackColor = pal.background,
                uncheckedBorderColor = pal.border
            )
        )
    }
}
