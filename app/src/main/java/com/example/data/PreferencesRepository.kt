package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "ultra_booster_prefs")

data class CrosshairConfig(
    val style: String = "Cross", // Dot, Cross, Circle, T-Shape, Diamond
    val colorHex: Long = 0xFFC9A45CL,
    val sizeDp: Float = 26f,
    val thicknessDp: Float = 2.5f,
    val opacity: Float = 0.9f,
    val outline: Boolean = true,
    val glow: Boolean = false,
    val offsetX: Float = 0f,
    val offsetY: Float = 0f,
    val enabled: Boolean = false,
    val onlyChosenGames: Boolean = false
)

data class AppPrefs(
    val onboardingDone: Boolean = false,
    val languageCode: String = "en",
    val fullScreen: Boolean = false,
    val effectsLevel: String = "Balanced", // Auto, Light, Balanced, Full
    val ratedBatteryMah: Int = 5000,
    val touchCalibHits: Int = 0,
    val touchCalibOffsetPx: Float = 0f,
    val crosshair: CrosshairConfig = CrosshairConfig(),
    val savedSizeOverride: String = "",
    val savedDensityOverride: String = "",
    val halfResActive: Boolean = false,
    val halfResSource: String = "",
    val autoGameResEnabled: Boolean = false,
    val halfResApproved: Boolean = false,
    val autoResRestorePending: Boolean = false,
    val savedPeakRefreshRate: String = "",
    val savedMinRefreshRate: String = "",
    val refreshRateActive: Boolean = false,
    val refreshRateRestorePending: Boolean = false,
    val activeRefreshRateTarget: Int = 0,
    val activeGamePkg: String = "",
    val activeSessionStartMs: Long = 0L,
    val previousDndFilter: Int = -1,
    val protectedPackages: Set<String> = emptySet()
)

class PreferencesRepository(private val context: Context) {
    private object Keys {
        val ONBOARDING_DONE = booleanPreferencesKey("onboarding_done")
        val LANGUAGE = stringPreferencesKey("language_code")
        val FULL_SCREEN = booleanPreferencesKey("full_screen")
        val EFFECTS_LEVEL = stringPreferencesKey("effects_level")
        val RATED_BATTERY_MAH = intPreferencesKey("rated_battery_mah")
        val TOUCH_CALIB_HITS = intPreferencesKey("touch_calib_hits")
        val TOUCH_CALIB_OFFSET = floatPreferencesKey("touch_calib_offset")
        val CH_STYLE = stringPreferencesKey("ch_style")
        val CH_COLOR = longPreferencesKey("ch_color")
        val CH_SIZE = floatPreferencesKey("ch_size")
        val CH_THICKNESS = floatPreferencesKey("ch_thickness")
        val CH_OPACITY = floatPreferencesKey("ch_opacity")
        val CH_OUTLINE = booleanPreferencesKey("ch_outline")
        val CH_GLOW = booleanPreferencesKey("ch_glow")
        val CH_OX = floatPreferencesKey("ch_ox")
        val CH_OY = floatPreferencesKey("ch_oy")
        val CH_ENABLED = booleanPreferencesKey("ch_enabled")
        val CH_ONLY_CHOSEN = booleanPreferencesKey("ch_only_chosen")
        val SAVED_SIZE = stringPreferencesKey("saved_size_override")
        val SAVED_DENSITY = stringPreferencesKey("saved_density_override")
        val HALF_RES_ACTIVE = booleanPreferencesKey("half_res_active")
        val HALF_RES_SOURCE = stringPreferencesKey("half_res_source")
        val AUTO_GAME_RES_ENABLED = booleanPreferencesKey("auto_game_res_enabled")
        val HALF_RES_APPROVED = booleanPreferencesKey("half_res_approved")
        val AUTO_RES_RESTORE_PENDING = booleanPreferencesKey("auto_res_restore_pending")
        val SAVED_PEAK_HZ = stringPreferencesKey("saved_peak_refresh_rate")
        val SAVED_MIN_HZ = stringPreferencesKey("saved_min_refresh_rate")
        val REFRESH_RATE_ACTIVE = booleanPreferencesKey("refresh_rate_active")
        val REFRESH_RATE_RESTORE_PENDING = booleanPreferencesKey("refresh_rate_restore_pending")
        val ACTIVE_REFRESH_RATE_TARGET = intPreferencesKey("active_refresh_rate_target")
        val ACTIVE_GAME_PKG = stringPreferencesKey("active_game_pkg")
        val ACTIVE_SESSION_START = longPreferencesKey("active_session_start")
        val PREV_DND_FILTER = intPreferencesKey("prev_dnd_filter")
        val PROTECTED_PACKAGES = stringSetPreferencesKey("protected_packages")
    }

    val prefs: Flow<AppPrefs> = context.dataStore.data.map { p ->
        AppPrefs(
            onboardingDone = p[Keys.ONBOARDING_DONE] ?: false,
            languageCode = p[Keys.LANGUAGE] ?: "en",
            fullScreen = p[Keys.FULL_SCREEN] ?: false,
            effectsLevel = p[Keys.EFFECTS_LEVEL] ?: "Balanced",
            ratedBatteryMah = p[Keys.RATED_BATTERY_MAH] ?: 5000,
            touchCalibHits = p[Keys.TOUCH_CALIB_HITS] ?: 0,
            touchCalibOffsetPx = p[Keys.TOUCH_CALIB_OFFSET] ?: 0f,
            crosshair = CrosshairConfig(
                style = p[Keys.CH_STYLE] ?: "Cross",
                colorHex = p[Keys.CH_COLOR] ?: 0xFFC9A45CL,
                sizeDp = p[Keys.CH_SIZE] ?: 26f,
                thicknessDp = p[Keys.CH_THICKNESS] ?: 2.5f,
                opacity = p[Keys.CH_OPACITY] ?: 0.9f,
                outline = p[Keys.CH_OUTLINE] ?: true,
                glow = p[Keys.CH_GLOW] ?: false,
                offsetX = p[Keys.CH_OX] ?: 0f,
                offsetY = p[Keys.CH_OY] ?: 0f,
                enabled = p[Keys.CH_ENABLED] ?: false,
                onlyChosenGames = p[Keys.CH_ONLY_CHOSEN] ?: false
            ),
            savedSizeOverride = p[Keys.SAVED_SIZE] ?: "",
            savedDensityOverride = p[Keys.SAVED_DENSITY] ?: "",
            halfResActive = p[Keys.HALF_RES_ACTIVE] ?: false,
            halfResSource = p[Keys.HALF_RES_SOURCE] ?: "",
            autoGameResEnabled = p[Keys.AUTO_GAME_RES_ENABLED] ?: false,
            halfResApproved = p[Keys.HALF_RES_APPROVED] ?: false,
            autoResRestorePending = p[Keys.AUTO_RES_RESTORE_PENDING] ?: false,
            savedPeakRefreshRate = p[Keys.SAVED_PEAK_HZ] ?: "",
            savedMinRefreshRate = p[Keys.SAVED_MIN_HZ] ?: "",
            refreshRateActive = p[Keys.REFRESH_RATE_ACTIVE] ?: false,
            refreshRateRestorePending = p[Keys.REFRESH_RATE_RESTORE_PENDING] ?: false,
            activeRefreshRateTarget = p[Keys.ACTIVE_REFRESH_RATE_TARGET] ?: 0,
            activeGamePkg = p[Keys.ACTIVE_GAME_PKG] ?: "",
            activeSessionStartMs = p[Keys.ACTIVE_SESSION_START] ?: 0L,
            previousDndFilter = p[Keys.PREV_DND_FILTER] ?: -1,
            protectedPackages = p[Keys.PROTECTED_PACKAGES] ?: emptySet()
        )
    }

    suspend fun setLanguage(code: String) {
        context.dataStore.edit { it[Keys.LANGUAGE] = code }
    }

    suspend fun setOnboardingDone(done: Boolean) {
        context.dataStore.edit { it[Keys.ONBOARDING_DONE] = done }
    }

    suspend fun setFullScreen(enabled: Boolean) {
        context.dataStore.edit { it[Keys.FULL_SCREEN] = enabled }
    }

    suspend fun setEffectsLevel(level: String) {
        context.dataStore.edit { it[Keys.EFFECTS_LEVEL] = level }
    }

    suspend fun setRatedBatteryMah(mah: Int) {
        context.dataStore.edit { it[Keys.RATED_BATTERY_MAH] = mah.coerceIn(500, 30000) }
    }

    suspend fun saveTouchCalibration(hits: Int, avgOffsetPx: Float) {
        context.dataStore.edit {
            it[Keys.TOUCH_CALIB_HITS] = hits
            it[Keys.TOUCH_CALIB_OFFSET] = avgOffsetPx
        }
    }

    suspend fun saveCrosshair(cfg: CrosshairConfig) {
        context.dataStore.edit {
            it[Keys.CH_STYLE] = cfg.style
            it[Keys.CH_COLOR] = cfg.colorHex
            it[Keys.CH_SIZE] = cfg.sizeDp
            it[Keys.CH_THICKNESS] = cfg.thicknessDp
            it[Keys.CH_OPACITY] = cfg.opacity
            it[Keys.CH_OUTLINE] = cfg.outline
            it[Keys.CH_GLOW] = cfg.glow
            it[Keys.CH_OX] = cfg.offsetX
            it[Keys.CH_OY] = cfg.offsetY
            it[Keys.CH_ENABLED] = cfg.enabled
            it[Keys.CH_ONLY_CHOSEN] = cfg.onlyChosenGames
        }
    }

    suspend fun saveHalfResState(
        active: Boolean,
        sizeOverride: String,
        densityOverride: String,
        restorePending: Boolean = active,
        source: String = if (active) "" else ""
    ) {
        context.dataStore.edit {
            it[Keys.HALF_RES_ACTIVE] = active
            it[Keys.AUTO_RES_RESTORE_PENDING] = restorePending
            it[Keys.SAVED_SIZE] = sizeOverride
            it[Keys.SAVED_DENSITY] = densityOverride
            it[Keys.HALF_RES_SOURCE] = if (active) source else ""
        }
    }

    suspend fun setAutoGameResEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_GAME_RES_ENABLED] = enabled }
    }

    suspend fun setHalfResApproved(approved: Boolean) {
        context.dataStore.edit { it[Keys.HALF_RES_APPROVED] = approved }
    }

    suspend fun saveRefreshRateState(
        active: Boolean,
        targetHz: Int,
        savedPeak: String,
        savedMin: String,
        restorePending: Boolean = active
    ) {
        context.dataStore.edit {
            it[Keys.REFRESH_RATE_ACTIVE] = active
            it[Keys.ACTIVE_REFRESH_RATE_TARGET] = targetHz
            it[Keys.SAVED_PEAK_HZ] = savedPeak
            it[Keys.SAVED_MIN_HZ] = savedMin
            it[Keys.REFRESH_RATE_RESTORE_PENDING] = restorePending
        }
    }

    suspend fun setActiveSession(pkg: String, startMs: Long, prevDnd: Int) {
        context.dataStore.edit {
            it[Keys.ACTIVE_GAME_PKG] = pkg
            it[Keys.ACTIVE_SESSION_START] = startMs
            it[Keys.PREV_DND_FILTER] = prevDnd
        }
    }

    suspend fun toggleProtectedPackage(pkg: String, protect: Boolean) {
        context.dataStore.edit { p ->
            val current = (p[Keys.PROTECTED_PACKAGES] ?: emptySet()).toMutableSet()
            if (protect) current.add(pkg) else current.remove(pkg)
            p[Keys.PROTECTED_PACKAGES] = current
        }
    }

    suspend fun clearAll() {
        context.dataStore.edit { it.clear() }
    }
}
