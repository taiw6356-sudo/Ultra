package com.example.ui.screens

import android.os.Build
import android.webkit.WebView
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.tr
import com.example.data.AppPrefs
import com.example.ui.components.SectionLabel
import com.example.ui.components.TestPageHeader
import com.example.ui.components.ThemeBackdrop
import com.example.ui.components.UltraCard
import com.example.ui.components.UltraDangerButton
import com.example.ui.theme.DangerOutlineRed
import com.example.ui.theme.LocalUltraPalette
import com.example.ui.theme.UltraThemeMode

@Composable
fun SettingsScreen(
    prefs: AppPrefs,
    onBack: () -> Unit,
    onToggleFullScreen: (Boolean) -> Unit,
    onEffectsLevel: (String) -> Unit,
    onSelectLanguage: (String) -> Unit,
    onReplayTour: () -> Unit,
    onResetAll: () -> Unit
) {
    val s = tr()
    val pal = LocalUltraPalette.current
    var showLangDialog by remember { mutableStateOf(false) }
    var showResetDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    val currentLang = AppLanguage.fromCode(prefs.languageCode)
    val webViewInfo = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                val p = WebView.getCurrentWebViewPackage()
                if (p != null) "${p.packageName} v${p.versionName}" else "Not installed"
            } catch (_: Throwable) { "Unavailable" }
        } else "System default"
    }

    ThemeBackdrop(mode = UltraThemeMode.ICE_LAB) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            TestPageHeader(title = s.settings, onBack = onBack)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                SectionLabel(s.displayAndMotion)
                UltraCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Icon(Icons.Outlined.Fullscreen, contentDescription = null, tint = pal.secondary)
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(s.fullScreen, style = MaterialTheme.typography.titleMedium, color = pal.text)
                                Text(s.fullScreenSubtitle, style = MaterialTheme.typography.bodyMedium, color = pal.textSecondary)
                            }
                        }
                        Switch(
                            checked = prefs.fullScreen,
                            onCheckedChange = onToggleFullScreen,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = pal.onPrimary,
                                checkedTrackColor = pal.primary,
                                uncheckedThumbColor = pal.textSecondary,
                                uncheckedTrackColor = pal.background,
                                uncheckedBorderColor = pal.border
                            ),
                            modifier = Modifier.testTag("settings_fullscreen_switch")
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = pal.secondary)
                        Spacer(Modifier.width(12.dp))
                        Text(s.effectsLevel, style = MaterialTheme.typography.titleMedium, color = pal.text)
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("Auto", "Light", "Balanced", "Full").forEach { lvl ->
                            FilterChip(
                                selected = prefs.effectsLevel == lvl,
                                onClick = { onEffectsLevel(lvl) },
                                label = { Text(lvl, style = MaterialTheme.typography.labelSmall, maxLines = 1) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = pal.primaryDim,
                                    selectedLabelColor = pal.secondary
                                ),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("effects_${lvl.lowercase()}")
                            )
                        }
                    }
                }

                SectionLabel(s.preferences)
                UltraCard(modifier = Modifier.fillMaxWidth(), onClick = { showLangDialog = true }) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Icon(Icons.Outlined.Language, contentDescription = null, tint = pal.secondary)
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(s.languageLabel, style = MaterialTheme.typography.titleMedium, color = pal.text)
                                Text(currentLang.nativeName, style = MaterialTheme.typography.bodyMedium, color = pal.textSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        Text(s.change, style = MaterialTheme.typography.labelLarge, color = pal.primary)
                    }
                }

                UltraCard(modifier = Modifier.fillMaxWidth(), onClick = onReplayTour) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.PlayCircleOutline, contentDescription = null, tint = pal.secondary)
                        Spacer(Modifier.width(12.dp))
                        Text(s.replayTour, style = MaterialTheme.typography.titleMedium, color = pal.text)
                    }
                }

                SectionLabel(s.systemNotice)
                UltraCard(modifier = Modifier.fillMaxWidth()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.SystemUpdate, contentDescription = null, tint = pal.secondary)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(s.systemNotice, style = MaterialTheme.typography.titleMedium, color = pal.text)
                            Text(
                                "Detected: $webViewInfo. Ultra booster runs natively in Jetpack Compose, so it does not require WebView updates to stay fast or secure.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = pal.textSecondary
                            )
                        }
                    }
                }

                SectionLabel(s.dataAndPrivacy)
                UltraCard(modifier = Modifier.fillMaxWidth(), onClick = { showAboutDialog = true }) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Info, contentDescription = null, tint = pal.secondary)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(s.aboutPrivacy, style = MaterialTheme.typography.titleMedium, color = pal.text)
                            Text("v${BuildConfig.VERSION_NAME} · Offline · No ads or tracking", style = MaterialTheme.typography.bodyMedium, color = pal.textSecondary)
                        }
                    }
                }

                UltraDangerButton(
                    text = s.resetData,
                    icon = Icons.Outlined.DeleteForever,
                    onClick = { showResetDialog = true },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "settings_reset_button"
                )
                Text(
                    "Clears diagnostics, benchmark runs, games, Touch Lab history & settings",
                    style = MaterialTheme.typography.labelSmall,
                    color = pal.textMuted,
                    modifier = Modifier.padding(horizontal = 4.dp)
                )
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    if (showLangDialog) {
        AlertDialog(
            onDismissRequest = { showLangDialog = false },
            containerColor = pal.cardRaised,
            title = { Text(s.languageLabel, style = MaterialTheme.typography.headlineMedium, color = pal.text) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    AppLanguage.entries.forEach { lang ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clickable { onSelectLanguage(lang.code); showLangDialog = false }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = lang == currentLang,
                                onClick = { onSelectLanguage(lang.code); showLangDialog = false },
                                colors = RadioButtonDefaults.colors(selectedColor = pal.primary)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(lang.nativeName, color = pal.text)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = { showLangDialog = false },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text(s.close, color = pal.primary) }
            }
        )
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            containerColor = pal.cardRaised,
            title = { Text(s.resetData, style = MaterialTheme.typography.headlineMedium, color = pal.text) },
            text = {
                Text(
                    "This deletes all saved test results, benchmark history, Touch Lab history, added games, sessions, and settings on this device.",
                    color = pal.textSecondary
                )
            },
            confirmButton = {
                UltraDangerButton(
                    text = s.resetData,
                    onClick = { onResetAll(); showResetDialog = false }
                )
            },
            dismissButton = {
                TextButton(
                    onClick = { showResetDialog = false },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text(s.cancel, color = pal.textSecondary) }
            }
        )
    }

    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            containerColor = pal.cardRaised,
            title = { Text("${s.appName} v${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.headlineMedium, color = pal.text) },
            text = {
                Text(
                    "Built offline with Kotlin and Jetpack Compose.\n\n" +
                        "• Zero accounts, ads, or analytics\n" +
                        "• All measurements come directly from Android APIs\n" +
                        "• Benchmark uses the app's own internal scale\n" +
                        "• GFX Tool is a visual simulation and does not alter game files\n" +
                        "• Recovery if resolution is ever stuck:\n  adb shell wm size reset\n  adb shell wm density reset",
                    color = pal.textSecondary,
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.verticalScroll(rememberScrollState())
                )
            },
            confirmButton = {
                TextButton(
                    onClick = { showAboutDialog = false },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) { Text("OK", color = DangerOutlineRed.takeIf { false } ?: pal.primary) }
            }
        )
    }
}
