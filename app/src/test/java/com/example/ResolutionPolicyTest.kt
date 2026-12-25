package com.example

import com.example.shizuku.ResolutionPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests verifying Rules 1, 2, and 4 from the user specification:
 * 1. Never save an app-applied half size/density as the original.
 * 2. Auto mode must not undo a manual or tile-applied Half Resolution.
 * 4. Quick Settings tile uses the exact same 15s confirmation & approval rules.
 */
class ResolutionPolicyTest {

    @Test
    fun `never saves halved size or density as original when already applied`() {
        val (savedSize, savedDensity) = ResolutionPolicy.resolveOriginalOverrides(
            alreadyApplied = true,
            currentOverrideSize = "540x1200",
            currentOverrideDensity = "210",
            physicalSize = "1080x2400",
            physicalDensity = "420",
            targetHalfSize = "540x1200",
            targetHalfDensity = "210",
            existingSavedSize = "",
            existingSavedDensity = ""
        )
        assertEquals("", savedSize)
        assertEquals("", savedDensity)
    }

    @Test
    fun `preserves non-half original overrides when already applied`() {
        val (savedSize, savedDensity) = ResolutionPolicy.resolveOriginalOverrides(
            alreadyApplied = true,
            currentOverrideSize = "540x1200",
            currentOverrideDensity = "210",
            physicalSize = "1080x2400",
            physicalDensity = "420",
            targetHalfSize = "540x1200",
            targetHalfDensity = "210",
            existingSavedSize = "900x2000",
            existingSavedDensity = "360"
        )
        assertEquals("900x2000", savedSize)
        assertEquals("360", savedDensity)
    }

    @Test
    fun `sanitizes corrupted half override stored as existing original`() {
        val (savedSize, savedDensity) = ResolutionPolicy.resolveOriginalOverrides(
            alreadyApplied = true,
            currentOverrideSize = "540x1200",
            currentOverrideDensity = "210",
            physicalSize = "1080x2400",
            physicalDensity = "420",
            targetHalfSize = "540x1200",
            targetHalfDensity = "210",
            existingSavedSize = "540x1200",
            existingSavedDensity = "210"
        )
        assertEquals("", savedSize)
        assertEquals("", savedDensity)
    }

    @Test
    fun `never saves halved current override even if alreadyApplied flag is false`() {
        val (savedSize, savedDensity) = ResolutionPolicy.resolveOriginalOverrides(
            alreadyApplied = false,
            currentOverrideSize = "540x1200",
            currentOverrideDensity = "210",
            physicalSize = "1080x2400",
            physicalDensity = "420",
            targetHalfSize = "540x1200",
            targetHalfDensity = "210",
            existingSavedSize = "",
            existingSavedDensity = ""
        )
        assertEquals("", savedSize)
        assertEquals("", savedDensity)
    }

    @Test
    fun `saves genuine custom non-half override when not yet applied`() {
        val (savedSize, savedDensity) = ResolutionPolicy.resolveOriginalOverrides(
            alreadyApplied = false,
            currentOverrideSize = "900x2000",
            currentOverrideDensity = "360",
            physicalSize = "1080x2400",
            physicalDensity = "420",
            targetHalfSize = "540x1200",
            targetHalfDensity = "210",
            existingSavedSize = "",
            existingSavedDensity = ""
        )
        assertEquals("900x2000", savedSize)
        assertEquals("360", savedDensity)
    }

    @Test
    fun `sanitizeRestoreTarget resets to empty when stored value is halved`() {
        val (safeSize, safeDensity) = ResolutionPolicy.sanitizeRestoreTarget(
            savedSize = "540x1200",
            savedDensity = "209",
            physicalSize = "1080x2400",
            physicalDensity = "420",
            targetHalfSize = "540x1200",
            targetHalfDensity = "210"
        )
        assertEquals("", safeSize)
        assertEquals("", safeDensity)
    }

    @Test
    fun `auto mode never undoes manual or tile half resolution`() {
        assertFalse(
            ResolutionPolicy.shouldAutoRestoreResolution(
                currentAppliedByAuto = false,
                halfResActive = true,
                autoResRestorePending = true,
                halfResSource = ResolutionPolicy.SOURCE_MANUAL
            )
        )
        assertFalse(
            ResolutionPolicy.shouldAutoRestoreResolution(
                currentAppliedByAuto = false,
                halfResActive = true,
                autoResRestorePending = true,
                halfResSource = ResolutionPolicy.SOURCE_TILE
            )
        )
        assertTrue(ResolutionPolicy.isManualOrTileOwned(true, ResolutionPolicy.SOURCE_MANUAL))
        assertTrue(ResolutionPolicy.isManualOrTileOwned(true, ResolutionPolicy.SOURCE_TILE))
        assertFalse(ResolutionPolicy.isManualOrTileOwned(true, ResolutionPolicy.SOURCE_AUTO))
    }

    @Test
    fun `auto mode does restore its own auto-applied half resolution`() {
        assertTrue(
            ResolutionPolicy.shouldAutoRestoreResolution(
                currentAppliedByAuto = true,
                halfResActive = true,
                autoResRestorePending = true,
                halfResSource = ResolutionPolicy.SOURCE_AUTO
            )
        )
        assertTrue(
            ResolutionPolicy.shouldAutoRestoreResolution(
                currentAppliedByAuto = false,
                halfResActive = true,
                autoResRestorePending = true,
                halfResSource = ResolutionPolicy.SOURCE_AUTO
            )
        )
    }

    @Test
    fun `tile enforces 15s confirmation until approved once`() {
        assertEquals(
            ResolutionPolicy.TileApplyMode.TIMED_CONFIRM_15S,
            ResolutionPolicy.tileApplyMode(halfResApproved = false)
        )
        assertEquals(
            ResolutionPolicy.TileApplyMode.IMMEDIATE,
            ResolutionPolicy.tileApplyMode(halfResApproved = true)
        )
        assertEquals(15, ResolutionPolicy.CONFIRM_TIMEOUT_SECONDS)
    }
}
