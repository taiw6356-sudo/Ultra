package com.example.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "diagnostic_results")
data class DiagnosticResultEntity(
    @PrimaryKey val testId: String,
    val status: String, // "PASS", "FAIL", "PENDING"
    val summary: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "benchmark_runs")
data class BenchmarkRunEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val cpuSingle: Int,
    val cpuMulti: Int,
    val memoryScore: Int,
    val gpuScore: Int,
    val storageScore: Int,
    val totalScore: Int,
    val stabilityMinPct: Float = 0f,
    val notes: String = ""
)

@Entity(tableName = "games")
data class GameEntity(
    @PrimaryKey val packageName: String,
    val label: String,
    val addedAt: Long = System.currentTimeMillis(),
    val lastPlayedAt: Long = 0L,
    val totalPlayMs: Long = 0L,
    val stepFreeRam: Boolean = true,
    val stepDnd: Boolean = false,
    val stepNetworkCheck: Boolean = true,
    val stepBoostService: Boolean = true,
    val autoHalfRes: Boolean = false,
    val crosshairEnabled: Boolean = false,
    val gfxQuality: String = "Balanced",
    val gfxFps: Int = 60,
    val gfxScalePct: Int = 85,
    val gfxShadows: Boolean = true,
    val gfxAa: Boolean = false,
    val gfxTextures: String = "High",
    val gfxEffects: String = "Medium",
    val gfxStyle: String = "Classic",
    val gfxHdr: Boolean = false,
    val targetRefreshRateHz: Int = 0 // 0 = Default / leave unchanged
)

@Entity(tableName = "play_sessions")
data class PlaySessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val packageName: String,
    val gameLabel: String,
    val startedAt: Long = System.currentTimeMillis(),
    val durationMs: Long = 0L,
    val ramFreeMbStart: Long = 0L,
    val batteryPctStart: Int = 0
)

@Entity(tableName = "touch_lab_runs")
data class TouchLabRunEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestamp: Long = System.currentTimeMillis(),
    val mode: String, // "Calibrate", "Swipe", "Flick", "Tracking", "TapSpeed"
    val scoreText: String,
    val avgOffsetPx: Float = 0f,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f
)
