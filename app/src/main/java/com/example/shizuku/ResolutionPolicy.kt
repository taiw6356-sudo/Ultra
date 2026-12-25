package com.example.shizuku

import kotlin.math.abs

/**
 * Pure, testable rules for Half Resolution ownership, original-value safety,
 * Auto mode isolation, and Quick Settings tile approval/confirmation flow.
 */
object ResolutionPolicy {
    const val SOURCE_NONE = ""
    const val SOURCE_MANUAL = "MANUAL"
    const val SOURCE_AUTO = "AUTO"
    const val SOURCE_TILE = "TILE"

    const val CONFIRM_TIMEOUT_SECONDS = 15

    enum class TileApplyMode {
        IMMEDIATE,
        TIMED_CONFIRM_15S
    }

    /** Returns true if [overrideSize] is already the halved resolution target. */
    fun isSizeHalf(
        overrideSize: String,
        physicalSize: String,
        targetHalfSize: String
    ): Boolean {
        val ovr = overrideSize.trim().lowercase()
        if (ovr.isEmpty()) return false
        val target = targetHalfSize.trim().lowercase()
        if (target.isNotEmpty() && ovr == target) return true

        val op = parseSize(ovr) ?: return false
        val pp = parseSize(physicalSize) ?: return false
        val expectedW = (pp.first / 2).coerceAtLeast(240)
        val expectedH = (pp.second / 2).coerceAtLeast(240)
        return abs(op.first - expectedW) <= 2 && abs(op.second - expectedH) <= 2
    }

    /** Returns true if [overrideDensity] is already the halved display density. */
    fun isDensityHalf(
        overrideDensity: String,
        physicalDensity: String,
        targetHalfDensity: String
    ): Boolean {
        val ovr = overrideDensity.trim()
        if (ovr.isEmpty()) return false
        val target = targetHalfDensity.trim()
        if (target.isNotEmpty() && ovr == target) return true

        val od = ovr.toIntOrNull() ?: return false
        val pd = physicalDensity.trim().toIntOrNull() ?: return false
        val expectedD = (pd / 2).coerceAtLeast(100)
        return abs(od - expectedD) <= 2
    }

    /**
     * Computes the safe original override values to persist BEFORE applying half resolution.
     *
     * Rules:
     * - Never save an app-applied half size/density as the original.
     * - When half resolution is already active/pending, preserve the previously saved originals
     *   (sanitizing them to "" if they somehow look halved, so restore runs `wm size/density reset`).
     * - When not yet active, only save the current override if it is non-blank and NOT halved.
     */
    fun resolveOriginalOverrides(
        alreadyApplied: Boolean,
        currentOverrideSize: String,
        currentOverrideDensity: String,
        physicalSize: String,
        physicalDensity: String,
        targetHalfSize: String,
        targetHalfDensity: String,
        existingSavedSize: String,
        existingSavedDensity: String
    ): Pair<String, String> {
        val safeExistingSize = if (isSizeHalf(existingSavedSize, physicalSize, targetHalfSize)) {
            ""
        } else {
            existingSavedSize.trim()
        }
        val safeExistingDensity = if (isDensityHalf(existingSavedDensity, physicalDensity, targetHalfDensity)) {
            ""
        } else {
            existingSavedDensity.trim()
        }

        val resolvedSize = if (alreadyApplied) {
            safeExistingSize
        } else if (currentOverrideSize.isNotBlank() &&
            !isSizeHalf(currentOverrideSize, physicalSize, targetHalfSize)
        ) {
            currentOverrideSize.trim()
        } else {
            ""
        }

        val resolvedDensity = if (alreadyApplied) {
            safeExistingDensity
        } else if (currentOverrideDensity.isNotBlank() &&
            !isDensityHalf(currentOverrideDensity, physicalDensity, targetHalfDensity)
        ) {
            currentOverrideDensity.trim()
        } else {
            ""
        }

        return resolvedSize to resolvedDensity
    }

    /**
     * Sanitizes a stored restore target before passing it to `wm size`/`wm density`.
     * If a stored value looks halved, returns "" so the service runs `wm size/density reset`
     * instead of restoring back to half resolution.
     */
    fun sanitizeRestoreTarget(
        savedSize: String,
        savedDensity: String,
        physicalSize: String,
        physicalDensity: String,
        targetHalfSize: String,
        targetHalfDensity: String
    ): Pair<String, String> {
        val safeSize = if (isSizeHalf(savedSize, physicalSize, targetHalfSize)) "" else savedSize.trim()
        val safeDensity = if (isDensityHalf(savedDensity, physicalDensity, targetHalfDensity)) "" else savedDensity.trim()
        return safeSize to safeDensity
    }

    /**
     * Returns true if Auto Game Resolution is allowed to restore the current Half Resolution.
     * Manual (`MANUAL`) and Quick Settings tile (`TILE`) Half Resolution must NEVER be undone by Auto mode.
     */
    fun shouldAutoRestoreResolution(
        currentAppliedByAuto: Boolean,
        halfResActive: Boolean,
        autoResRestorePending: Boolean,
        halfResSource: String
    ): Boolean {
        if (halfResSource == SOURCE_MANUAL || halfResSource == SOURCE_TILE) return false
        if (currentAppliedByAuto) return true
        return (halfResActive || autoResRestorePending) &&
            (halfResSource == SOURCE_AUTO || halfResSource == SOURCE_NONE)
    }

    /**
     * Returns true if Auto mode should skip modifying or taking ownership of an active Half Resolution.
     */
    fun isManualOrTileOwned(halfResActive: Boolean, halfResSource: String): Boolean {
        return halfResActive && (halfResSource == SOURCE_MANUAL || halfResSource == SOURCE_TILE)
    }

    /**
     * Determines whether the Quick Settings tile must run the 15s timed confirmation flow
     * or can apply immediately.
     */
    fun tileApplyMode(halfResApproved: Boolean): TileApplyMode {
        return if (halfResApproved) TileApplyMode.IMMEDIATE else TileApplyMode.TIMED_CONFIRM_15S
    }

    private fun parseSize(raw: String): Pair<Int, Int>? {
        val parts = raw.trim().lowercase().split("x")
        if (parts.size != 2) return null
        val w = parts[0].trim().toIntOrNull() ?: return null
        val h = parts[1].trim().toIntOrNull() ?: return null
        if (w <= 0 || h <= 0) return null
        return w to h
    }
}
