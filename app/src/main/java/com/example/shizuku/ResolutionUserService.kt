package com.example.shizuku

import androidx.annotation.Keep
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledFuture
import java.util.concurrent.TimeUnit
import java.util.regex.Pattern
import kotlin.system.exitProcess

@Keep
class ResolutionUserService() : IResolutionService.Stub() {
    private val scheduler = Executors.newSingleThreadScheduledExecutor()
    private val pkgPattern = Pattern.compile("([a-zA-Z][a-zA-Z0-9_]*(?:\\.[a-zA-Z0-9_]+)+)/")

    @Volatile
    private var restoreTask: ScheduledFuture<*>? = null

    @Volatile
    private var timerExpiresAtMs: Long = 0L

    override fun destroy() {
        cancelAutoRestore()
        scheduler.shutdownNow()
        exitProcess(0)
    }

    override fun execCommand(cmd: String): String {
        return try {
            val proc = Runtime.getRuntime().exec(arrayOf("sh", "-c", cmd))
            val out = BufferedReader(InputStreamReader(proc.inputStream)).readText()
            val err = BufferedReader(InputStreamReader(proc.errorStream)).readText()
            val code = proc.waitFor()
            if (code != 0) "ERR($code): ${err.ifBlank { out }}" else out.trim()
        } catch (t: Throwable) {
            "ERR: ${t.message}"
        }
    }

    override fun applyHalfResolutionWithTimer(
        targetSize: String,
        targetDensity: String,
        restoreSize: String,
        restoreDensity: String,
        timeoutSeconds: Int
    ): String {
        val res = applyHalfResolutionImmediate(targetSize, targetDensity, restoreSize, restoreDensity)
        if (res != "OK") return res
        val seconds = timeoutSeconds.coerceIn(5, 60)
        timerExpiresAtMs = System.currentTimeMillis() + seconds * 1000L
        restoreTask = scheduler.schedule({
            timerExpiresAtMs = 0L
            restoreNow(restoreSize, restoreDensity)
        }, seconds.toLong(), TimeUnit.SECONDS)
        return "OK"
    }

    override fun applyHalfResolutionImmediate(
        targetSize: String,
        targetDensity: String,
        restoreSize: String,
        restoreDensity: String
    ): String {
        cancelAutoRestore()
        val r1 = execCommand("wm size $targetSize")
        if (r1.startsWith("ERR")) return r1
        val r2 = execCommand("wm density $targetDensity")
        if (r2.startsWith("ERR")) {
            restoreNow(restoreSize, restoreDensity)
            return r2
        }
        return "OK"
    }

    override fun getForegroundPackage(): String {
        val out = execCommand(
            "dumpsys window | grep -E 'mCurrentFocus|mFocusedApp' | head -n 4"
        )
        extractPkg(out)?.let { return it }
        val fallback = execCommand(
            "dumpsys activity activities | grep -E 'topResumedActivity|mResumedActivity' | head -n 2"
        )
        return extractPkg(fallback) ?: ""
    }

    private fun extractPkg(text: String): String? {
        if (text.isBlank() || text.startsWith("ERR")) return null
        val matcher = pkgPattern.matcher(text)
        var found: String? = null
        while (matcher.find()) {
            val candidate = matcher.group(1)
            if (!candidate.isNullOrBlank()) {
                found = candidate
                break
            }
        }
        return found
    }

    override fun cancelAutoRestore() {
        restoreTask?.cancel(false)
        restoreTask = null
        timerExpiresAtMs = 0L
    }

    override fun restoreNow(restoreSize: String, restoreDensity: String): String {
        cancelAutoRestore()
        val sizeCmd = if (restoreSize.isNotBlank()) "wm size $restoreSize" else "wm size reset"
        val densityCmd = if (restoreDensity.isNotBlank()) "wm density $restoreDensity" else "wm density reset"
        val r1 = execCommand(sizeCmd)
        val r2 = execCommand(densityCmd)
        return when {
            r1.startsWith("ERR") -> r1
            r2.startsWith("ERR") -> r2
            else -> "OK"
        }
    }

    override fun isTimerActive(): Boolean {
        val task = restoreTask ?: return false
        return !task.isDone && !task.isCancelled
    }

    override fun getTimerRemainingSeconds(): Int {
        if (!isTimerActive()) return 0
        val remMs = timerExpiresAtMs - System.currentTimeMillis()
        if (remMs <= 0L) return 0
        return ((remMs + 999L) / 1000L).toInt().coerceIn(0, 60)
    }

    override fun readSystemRefreshRate(key: String): String {
        if (key != "peak_refresh_rate" && key != "min_refresh_rate") return "ERR: invalid key"
        val out = execCommand("settings get system $key")
        if (out.startsWith("ERR")) return out
        val trimmed = out.trim()
        return if (trimmed.isEmpty() || trimmed.equals("null", ignoreCase = true)) {
            UNSET_SENTINEL
        } else {
            trimmed
        }
    }

    override fun applyRefreshRate(hz: Int): String {
        if (hz < 20 || hz > 240) return "ERR: invalid refresh rate $hz"
        val r1 = execCommand("settings put system peak_refresh_rate $hz")
        if (r1.startsWith("ERR")) return r1
        val r2 = execCommand("settings put system min_refresh_rate $hz")
        if (r2.startsWith("ERR")) return r2
        return "OK"
    }

    override fun restoreRefreshRate(savedPeak: String, savedMin: String): String {
        val r1 = restoreSingleKey("peak_refresh_rate", savedPeak)
        val r2 = restoreSingleKey("min_refresh_rate", savedMin)
        return when {
            r1.startsWith("ERR") -> r1
            r2.startsWith("ERR") -> r2
            else -> "OK"
        }
    }

    private fun restoreSingleKey(key: String, rawValue: String): String {
        if (key != "peak_refresh_rate" && key != "min_refresh_rate") return "ERR: invalid key"
        val v = rawValue.trim()
        return if (v.isEmpty() || v == UNSET_SENTINEL || v.equals("null", ignoreCase = true)) {
            execCommand("settings delete system $key")
        } else if (numberPattern.matcher(v).matches()) {
            execCommand("settings put system $key $v")
        } else {
            execCommand("settings delete system $key")
        }
    }

    companion object {
        const val UNSET_SENTINEL = "__UNSET__"
        private val numberPattern = Pattern.compile("^[0-9]+(?:\\.[0-9]+)?$")
    }
}
