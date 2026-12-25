package com.example.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.core.DiagnosticCatalog
import com.example.data.DiagnosticResultEntity
import com.example.ui.components.PassFailBar
import com.example.ui.components.TestPageHeader
import com.example.ui.components.ThemeBackdrop
import com.example.ui.screens.tests.BatteryTestContent
import com.example.ui.screens.tests.BluetoothTestContent
import com.example.ui.screens.tests.CameraTestContent
import com.example.ui.screens.tests.DisplayTestContent
import com.example.ui.screens.tests.FingerprintTestContent
import com.example.ui.screens.tests.GpsTestContent
import com.example.ui.screens.tests.MicrophoneTestContent
import com.example.ui.screens.tests.NetworkTestContent
import com.example.ui.screens.tests.RefreshRateTestContent
import com.example.ui.screens.tests.SensorsTestContent
import com.example.ui.screens.tests.SpeakersTestContent
import com.example.ui.screens.tests.StorageRamTestContent
import com.example.ui.screens.tests.TouchTestContent
import com.example.ui.screens.tests.VibrationTestContent
import com.example.ui.theme.LocalUltraPalette
import com.example.ui.theme.UltraThemeMode

@Composable
fun TestHostScreen(
    testId: String,
    guidedStep: Int?, // null if opened individually, 0..13 if guided
    currentResult: DiagnosticResultEntity?,
    ratedBatteryMah: Int,
    onUpdateRatedBatteryMah: (Int) -> Unit,
    onMark: (status: String, summary: String) -> Unit,
    onBack: () -> Unit
) {
    val pal = LocalUltraPalette.current
    val spec = DiagnosticCatalog.byId(testId)
    var latestSummary by remember(testId) { mutableStateOf(currentResult?.summary ?: "") }

    ThemeBackdrop(mode = UltraThemeMode.ICE_LAB) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            TestPageHeader(
                title = spec.title,
                onBack = onBack,
                trailing = if (guidedStep != null) {
                    {
                        Text(
                            text = "${guidedStep + 1}/${DiagnosticCatalog.tests.size}",
                            style = MaterialTheme.typography.labelLarge,
                            color = pal.secondary,
                            modifier = Modifier.padding(end = 12.dp)
                        )
                    }
                } else null
            )
            Text(
                text = spec.helpText,
                style = MaterialTheme.typography.bodyMedium,
                color = pal.textSecondary,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
            )
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when (testId) {
                    "display" -> DisplayTestContent { latestSummary = it }
                    "refresh_rate" -> RefreshRateTestContent { latestSummary = it }
                    "touch" -> TouchTestContent { latestSummary = it }
                    "speakers" -> SpeakersTestContent { latestSummary = it }
                    "microphone" -> MicrophoneTestContent { latestSummary = it }
                    "sensors" -> SensorsTestContent { latestSummary = it }
                    "camera" -> CameraTestContent { latestSummary = it }
                    "vibration" -> VibrationTestContent { latestSummary = it }
                    "battery" -> BatteryTestContent(ratedBatteryMah, onUpdateRatedBatteryMah) { latestSummary = it }
                    "network" -> NetworkTestContent { latestSummary = it }
                    "gps" -> GpsTestContent { latestSummary = it }
                    "storage_ram" -> StorageRamTestContent { latestSummary = it }
                    "bluetooth" -> BluetoothTestContent { latestSummary = it }
                    "fingerprint" -> FingerprintTestContent { latestSummary = it }
                }
            }
            PassFailBar(
                currentStatus = currentResult?.status,
                onPass = { onMark("PASS", latestSummary) },
                onFail = { onMark("FAIL", latestSummary) }
            )
        }
    }
}
