package com.example.core

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.DisplaySettings
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.NetworkCheck
import androidx.compose.material.icons.outlined.Sensors
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.ui.graphics.vector.ImageVector

data class DiagnosticTestSpec(
    val id: String,
    val title: String,
    val shortTitle: String,
    val helpText: String,
    val icon: ImageVector
)

object DiagnosticCatalog {
    val tests: List<DiagnosticTestSpec> = listOf(
        DiagnosticTestSpec(
            id = "display",
            title = "Display",
            shortTitle = "Display",
            helpText = "Inspect resolution, HDR, refresh rate, solid dead-pixel colors, and gradient banding.",
            icon = Icons.Outlined.DisplaySettings
        ),
        DiagnosticTestSpec(
            id = "refresh_rate",
            title = "Refresh Rate",
            shortTitle = "Refresh",
            helpText = "Observe live measured Hz, frame-time jitter graph, skipped frames, and motion clarity.",
            icon = Icons.Outlined.Speed
        ),
        DiagnosticTestSpec(
            id = "touch",
            title = "Touch",
            shortTitle = "Touch",
            helpText = "Trace every tile in the dead-zone grid, test multi-touch fingers, pressure, and check ghost touches.",
            icon = Icons.Outlined.TouchApp
        ),
        DiagnosticTestSpec(
            id = "speakers",
            title = "Speakers",
            shortTitle = "Speakers",
            helpText = "Test left, right, and stereo channels with pure tones or a 20 Hz–20 kHz sweep.",
            icon = Icons.Outlined.VolumeUp
        ),
        DiagnosticTestSpec(
            id = "microphone",
            title = "Microphone",
            shortTitle = "Mic",
            helpText = "Monitor live dB level, waveform, clipping events, or record a 4-second clip and play it back.",
            icon = Icons.Outlined.Mic
        ),
        DiagnosticTestSpec(
            id = "sensors",
            title = "Sensors",
            shortTitle = "Sensors",
            helpText = "View real-time readings from every onboard sensor and verify bubble tilt alignment.",
            icon = Icons.Outlined.Sensors
        ),
        DiagnosticTestSpec(
            id = "camera",
            title = "Camera",
            shortTitle = "Camera",
            helpText = "Switch front and back cameras, test zoom slider, flashlight torch, and tap-to-autofocus.",
            icon = Icons.Outlined.CameraAlt
        ),
        DiagnosticTestSpec(
            id = "vibration",
            title = "Vibration",
            shortTitle = "Vibration",
            helpText = "Feel short, long, pattern, SOS Morse, and stepped amplitude strength tests.",
            icon = Icons.Outlined.Vibration
        ),
        DiagnosticTestSpec(
            id = "battery",
            title = "Battery",
            shortTitle = "Battery",
            helpText = "Check live level, charging state, temperature, health, cycles, and rated capacity estimate.",
            icon = Icons.Outlined.BatteryChargingFull
        ),
        DiagnosticTestSpec(
            id = "network",
            title = "Network",
            shortTitle = "Network",
            helpText = "Run a real Cloudflare speed test for download, upload, ping, jitter, loss, and bufferbloat.",
            icon = Icons.Outlined.NetworkCheck
        ),
        DiagnosticTestSpec(
            id = "gps",
            title = "GPS",
            shortTitle = "GPS",
            helpText = "Verify satellite coordinates, accuracy, altitude, speed, heading, and live track log.",
            icon = Icons.Outlined.LocationOn
        ),
        DiagnosticTestSpec(
            id = "storage_ram",
            title = "Storage & RAM",
            shortTitle = "Storage",
            helpText = "Measure used/free storage and RAM, plus a 48 MB sequential write test that deletes its file.",
            icon = Icons.Outlined.Memory
        ),
        DiagnosticTestSpec(
            id = "bluetooth",
            title = "Bluetooth",
            shortTitle = "Bluetooth",
            helpText = "Check adapter state and scan for nearby discoverable Bluetooth devices.",
            icon = Icons.Outlined.Bluetooth
        ),
        DiagnosticTestSpec(
            id = "fingerprint",
            title = "Fingerprint",
            shortTitle = "Biometric",
            helpText = "Verify biometric hardware availability and run a real system authentication prompt.",
            icon = Icons.Outlined.Fingerprint
        )
    )

    fun byId(id: String): DiagnosticTestSpec = tests.firstOrNull { it.id == id } ?: tests.first()
}
