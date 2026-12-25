package com.example.ui.screens

import android.app.usage.UsageStatsManager
import android.content.pm.ApplicationInfo
import android.provider.Settings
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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.SystemHelpers
import com.example.core.i18n.tr
import com.example.ui.components.BottomActionBar
import com.example.ui.components.ProgressRing
import com.example.ui.components.SectionLabel
import com.example.ui.components.TestPageHeader
import com.example.ui.components.ThemeBackdrop
import com.example.ui.components.UltraCard
import com.example.ui.components.UltraPrimaryButton
import com.example.ui.components.UltraSecondaryButton
import com.example.ui.theme.LocalUltraPalette
import com.example.ui.theme.UltraThemeMode
import java.io.File

@Composable
fun PhoneBoostScreen(
    protectedPackages: Set<String>,
    onToggleProtected: (String, Boolean) -> Unit,
    onBoostRam: () -> Unit,
    onBack: () -> Unit
) {
    val s = tr()
    val pal = LocalUltraPalette.current
    val ctx = LocalContext.current
    val ram = remember { SystemHelpers.getRamSnapshot(ctx) }
    val storage = remember { SystemHelpers.getStorageSnapshot() }
    val hasUsage = remember { SystemHelpers.hasUsageStatsPermission(ctx) }

    val healthScore = remember(ram, storage) {
        val ramPart = ((1f - ram.usedFraction) * 55f).toInt()
        val stPart = ((1f - storage.usedFraction) * 45f).toInt()
        (ramPart + stPart).coerceIn(10, 100)
    }

    val bigApps = remember {
        try {
            val pm = ctx.packageManager
            pm.getInstalledApplications(0)
                .filter { (it.flags and ApplicationInfo.FLAG_SYSTEM) == 0 }
                .map { app ->
                    val sizeMb = try { File(app.sourceDir).length() / (1024f * 1024f) } catch (_: Throwable) { 0f }
                    Triple(app.packageName, pm.getApplicationLabel(app).toString(), sizeMb)
                }
                .sortedByDescending { it.third }
                .take(8)
        } catch (_: Throwable) { emptyList() }
    }

    val screenTimeTop = remember(hasUsage) {
        if (!hasUsage) emptyList() else try {
            val usm = ctx.getSystemService(UsageStatsManager::class.java)
            val end = System.currentTimeMillis()
            val start = end - 24L * 60 * 60 * 1000L
            val pm = ctx.packageManager
            usm?.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, start, end)
                ?.filter { it.totalTimeInForeground > 60_000L }
                ?.sortedByDescending { it.totalTimeInForeground }
                ?.take(6)
                ?.map { st ->
                    val name = try { pm.getApplicationLabel(pm.getApplicationInfo(st.packageName, 0)).toString() } catch (_: Throwable) { st.packageName }
                    name to (st.totalTimeInForeground / 60_000L)
                } ?: emptyList()
        } catch (_: Throwable) { emptyList() }
    }

    val unusedApps = remember(hasUsage) {
        if (!hasUsage) emptyList() else try {
            val usm = ctx.getSystemService(UsageStatsManager::class.java)
            val now = System.currentTimeMillis()
            val monthAgo = now - 30L * 24 * 60 * 60 * 1000L
            val recent = usm?.queryUsageStats(UsageStatsManager.INTERVAL_MONTHLY, monthAgo, now)
                ?.associate { it.packageName to it.lastTimeUsed } ?: emptyMap()
            val pm = ctx.packageManager
            pm.getInstalledApplications(0)
                .filter { (it.flags and ApplicationInfo.FLAG_SYSTEM) == 0 && it.packageName != ctx.packageName }
                .filter { app ->
                    val last = recent[app.packageName] ?: 0L
                    last < monthAgo
                }
                .take(6)
                .map { app -> app.packageName to pm.getApplicationLabel(app).toString() }
        } catch (_: Throwable) { emptyList() }
    }

    ThemeBackdrop(mode = UltraThemeMode.OBSIDIAN_CITADEL) {
        Column(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            TestPageHeader(title = s.phoneBoost, onBack = onBack)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                UltraCard(modifier = Modifier.fillMaxWidth(), elevated = true, archTop = true) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        ProgressRing(
                            progress = healthScore / 100f,
                            color = if (healthScore >= 60) pal.pass else pal.warn,
                            size = 90.dp
                        ) {
                            Text("$healthScore", style = MaterialTheme.typography.headlineMedium, color = pal.text)
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Health Score: $healthScore/100", style = MaterialTheme.typography.titleLarge, color = pal.text)
                            Text("Based on live free RAM (${ram.availMb} MB) and storage (${"%.1f".format(storage.freeGb)} GB).", style = MaterialTheme.typography.bodyMedium, color = pal.textSecondary)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Android does not allow apps to clear other apps' cache automatically. Open Storage Settings to manage cache safely.",
                        style = MaterialTheme.typography.labelSmall,
                        color = pal.textMuted
                    )
                }

                SectionLabel("Screen Time (24 Hours)")
                UltraCard(modifier = Modifier.fillMaxWidth()) {
                    if (!hasUsage) {
                        Text("Usage Access permission lets Ultra booster read screen time and unused apps locally.", style = MaterialTheme.typography.bodyMedium, color = pal.textSecondary)
                        Spacer(Modifier.height(10.dp))
                        UltraSecondaryButton(
                            text = "Open Usage Access Settings",
                            onClick = { SystemHelpers.openSystemSettings(ctx, Settings.ACTION_USAGE_ACCESS_SETTINGS) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    } else if (screenTimeTop.isEmpty()) {
                        Text("No heavy foreground usage recorded in the last 24h.", color = pal.textSecondary)
                    } else {
                        screenTimeTop.forEach { (name, min) ->
                            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(name, color = pal.text, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("$min min", color = pal.secondary)
                            }
                        }
                    }
                }

                SectionLabel("Unused Apps (30 Days)")
                UltraCard(modifier = Modifier.fillMaxWidth()) {
                    if (!hasUsage) {
                        Text("Grant Usage Access above to inspect apps unused for 30+ days.", color = pal.textSecondary)
                    } else if (unusedApps.isEmpty()) {
                        Text("All user apps appear active within the last 30 days.", color = pal.textSecondary)
                    } else {
                        unusedApps.forEach { (pkg, name) ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(name, color = pal.text, modifier = Modifier.weight(1f).padding(end = 8.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                UltraSecondaryButton(
                                    text = "Manage",
                                    onClick = { SystemHelpers.openAppInfo(ctx, pkg) }
                                )
                            }
                        }
                    }
                }

                SectionLabel("Largest User Apps (APK Size)")
                if (bigApps.isEmpty()) {
                    UltraCard(modifier = Modifier.fillMaxWidth()) { Text("No user-installed apps detected.", color = pal.textSecondary) }
                } else {
                    bigApps.forEach { (pkg, name, sizeMb) ->
                        UltraCard(modifier = Modifier.fillMaxWidth(), onClick = { SystemHelpers.openAppInfo(ctx, pkg) }) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                    Text(name, color = pal.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("Tap to manage cache & storage", style = MaterialTheme.typography.labelSmall, color = pal.textSecondary)
                                }
                                Text("${"%.1f".format(sizeMb)} MB", color = pal.secondary, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }

                SectionLabel("Protected Apps (Skipped by Boost)")
                UltraCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "Protected apps (${protectedPackages.size}) are skipped when Free RAM / Turbo Boost runs. Added games are always protected automatically.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = pal.textSecondary
                    )
                    if (bigApps.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        bigApps.forEach { (pkg, name, _) ->
                            val isProt = pkg in protectedPackages
                            Row(
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(vertical = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(name, color = pal.text, modifier = Modifier.weight(1f).padding(end = 8.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Switch(
                                    checked = isProt,
                                    onCheckedChange = { onToggleProtected(pkg, it) },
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
                    }
                }

                SectionLabel("Startup Apps")
                UltraCard(modifier = Modifier.fillMaxWidth(), onClick = { SystemHelpers.openSystemSettings(ctx, Settings.ACTION_APPLICATION_SETTINGS) }) {
                    Text("Android restricts third-party apps from blocking boot receivers. Tap to review app background/battery settings directly.", style = MaterialTheme.typography.bodyMedium, color = pal.textSecondary)
                }
                Spacer(Modifier.height(8.dp))
            }

            BottomActionBar {
                UltraSecondaryButton(
                    text = "Storage",
                    icon = Icons.Outlined.CleaningServices,
                    onClick = { SystemHelpers.openSystemSettings(ctx, Settings.ACTION_INTERNAL_STORAGE_SETTINGS) },
                    modifier = Modifier.weight(0.45f)
                )
                UltraPrimaryButton(
                    text = "Free RAM",
                    icon = Icons.Outlined.Bolt,
                    onClick = onBoostRam,
                    modifier = Modifier.weight(0.55f)
                )
            }
        }
    }
}
