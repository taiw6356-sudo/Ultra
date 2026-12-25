package com.example

import com.example.shizuku.ResolutionUserService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Robolectric tests covering daemon timer lifecycle and Shizuku UserService behavior (Rule 3)
 * plus safe refresh rate restore guards.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ShizukuTimerRobolectricTest {

    @Test
    fun `timer starts inactive and reports zero remaining seconds`() {
        val svc = ResolutionUserService()
        assertFalse(svc.isTimerActive)
        assertEquals(0, svc.timerRemainingSeconds)
    }

    @Test
    fun `cancelAutoRestore safely clears timer state`() {
        val svc = ResolutionUserService()
        svc.cancelAutoRestore()
        assertFalse(svc.isTimerActive)
        assertEquals(0, svc.timerRemainingSeconds)
    }

    @Test
    fun `readSystemRefreshRate rejects invalid setting keys`() {
        val svc = ResolutionUserService()
        val res = svc.readSystemRefreshRate("screen_brightness; rm -rf /")
        assertTrue(res.startsWith("ERR"))
    }

    @Test
    fun `applyRefreshRate rejects out of range values`() {
        val svc = ResolutionUserService()
        assertTrue(svc.applyRefreshRate(5).startsWith("ERR"))
        assertTrue(svc.applyRefreshRate(500).startsWith("ERR"))
    }
}
