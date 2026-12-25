package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.DiagnosticCatalog
import com.example.core.SystemHelpers
import com.example.core.i18n.tr
import com.example.data.DiagnosticResultEntity
import com.example.ui.components.BottomActionBar
import com.example.ui.components.ProgressRing
import com.example.ui.components.SectionLabel
import com.example.ui.components.SegmentedBarGauge
import com.example.ui.components.TestPageHeader
import com.example.ui.components.ThemeBackdrop
import com.example.ui.components.UltraCard
import com.example.ui.components.UltraPrimaryButton
import com.example.ui.components.UltraSecondaryButton
import com.example.ui.theme.LocalUltraPalette
import com.example.ui.theme.UltraThemeMode

@Composable
fun ReportScreen(
    results: Map<String, DiagnosticResultEntity>,
    onBack: () -> Unit
) {
    val s = tr()
    val pal = LocalUltraPalette.current
    val ctx = LocalContext.current
    val total = DiagnosticCatalog.tests.size
    val passed = results.values.count { it.status == "PASS" }
    val failed = results.values.count { it.status == "FAIL" }
    val tested = passed + failed
    val score = if (tested == 0) 0 else ((passed * 100f) / tested).toInt()
    val scoreColor = when {
        tested == 0 -> pal.textSecondary
        score >= 85 -> pal.pass
        score >= 60 -> pal.warn
        else -> pal.fail
    }

    val fullText = buildString {
        appendLine("Ultra booster — Diagnostic Report")
        appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE})")
        appendLine("Health Score: $score / 100 ($passed passed, $failed failed, ${total - tested} remaining)")
        appendLine("---------------------------------")
        DiagnosticCatalog.tests.forEach { spec ->
            val r = results[spec.id]
            val st = r?.status ?: "PENDING"
            val sum = r?.summary?.takeIf { it.isNotBlank() }?.let { " — $it" } ?: ""
            appendLine("[${st.padEnd(7)}] ${spec.title}$sum")
        }
    }

    fun shareReportImage() {
        val h = 260 + total * 50
        val bmp = Bitmap.createBitmap(960, h, Bitmap.Config.ARGB_8888)
        val c = AndroidCanvas(bmp)
        c.drawColor(android.graphics.Color.parseColor("#0A1020"))
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        p.color = android.graphics.Color.parseColor("#9BE7F5")
        p.textSize = 44f
        c.drawText("Ultra booster — Ice Lab Report", 48f, 76f, p)
        p.color = android.graphics.Color.parseColor("#EEF2FF")
        p.textSize = 32f
        c.drawText("${Build.MANUFACTURER} ${Build.MODEL} · Health $score/100", 48f, 128f, p)
        p.textSize = 26f
        DiagnosticCatalog.tests.forEachIndexed { idx, spec ->
            val r = results[spec.id]
            val st = r?.status ?: "PENDING"
            p.color = when (st) {
                "PASS" -> android.graphics.Color.parseColor("#4ED6A3")
                "FAIL" -> android.graphics.Color.parseColor("#E85467")
                else -> android.graphics.Color.parseColor("#A7B6D1")
            }
            val line = "${st.padEnd(8)} ${spec.title} ${r?.summary.orEmpty()}"
            c.drawText(line, 48f, 200f + idx * 48f, p)
        }
        SystemHelpers.shareBitmap(ctx, "Diagnostic Report", bmp, "diagnostic_report.png")
    }

    ThemeBackdrop(mode = UltraThemeMode.ICE_LAB) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            TestPageHeader(title = s.viewReport, onBack = onBack)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                UltraCard(modifier = Modifier.fillMaxWidth(), elevated = true, doubleBorder = true) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        ProgressRing(progress = score / 100f, color = scoreColor, size = 94.dp) {
                            Text("$score", style = MaterialTheme.typography.headlineLarge, color = scoreColor)
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                "${s.healthScore}: $score / 100",
                                style = MaterialTheme.typography.titleLarge,
                                color = pal.text,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "$passed passed · $failed failed · ${total - tested} pending",
                                style = MaterialTheme.typography.bodyMedium,
                                color = pal.textSecondary
                            )
                            Text(
                                "Computed solely from your PASS/FAIL results.",
                                style = MaterialTheme.typography.labelSmall,
                                color = pal.textMuted
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    SegmentedBarGauge(passed = passed, failed = failed, total = total)
                }

                SectionLabel("Test Breakdown")
                DiagnosticCatalog.tests.forEach { spec ->
                    val r = results[spec.id]
                    val st = r?.status ?: "PENDING"
                    val icon = when (st) {
                        "PASS" -> Icons.Rounded.CheckCircle
                        "FAIL" -> Icons.Rounded.Cancel
                        else -> Icons.Rounded.RadioButtonUnchecked
                    }
                    val color = when (st) {
                        "PASS" -> pal.pass
                        "FAIL" -> pal.fail
                        else -> pal.textSecondary
                    }
                    UltraCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(icon, contentDescription = st, tint = color)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(spec.title, style = MaterialTheme.typography.titleMedium, color = pal.text, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    r?.summary?.takeIf { it.isNotBlank() } ?: st,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = color,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
            BottomActionBar {
                UltraSecondaryButton(
                    text = "Share Image",
                    icon = Icons.Outlined.Image,
                    onClick = { shareReportImage() },
                    modifier = Modifier.weight(1f)
                )
                UltraPrimaryButton(
                    text = "Share Text",
                    icon = Icons.Outlined.Share,
                    onClick = { SystemHelpers.shareText(ctx, "Ultra booster Report", fullText) },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
