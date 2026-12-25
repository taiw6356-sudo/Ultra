package com.example

import android.app.NotificationManager
import com.example.core.DndPolicy
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Verifies Game Boost NEVER loosens an existing stricter DND mode (Rule 7).
 */
class DndPolicyTest {

    @Test
    fun `applies priority DND only when notifications are currently unrestricted`() {
        assertTrue(DndPolicy.shouldApplyPriorityDnd(NotificationManager.INTERRUPTION_FILTER_ALL))
    }

    @Test
    fun `never loosens priority, alarms-only, or total silence DND`() {
        assertFalse(DndPolicy.shouldApplyPriorityDnd(NotificationManager.INTERRUPTION_FILTER_PRIORITY))
        assertFalse(DndPolicy.shouldApplyPriorityDnd(NotificationManager.INTERRUPTION_FILTER_ALARMS))
        assertFalse(DndPolicy.shouldApplyPriorityDnd(NotificationManager.INTERRUPTION_FILTER_NONE))
    }

    @Test
    fun `only restores DND when we previously changed it`() {
        assertFalse(DndPolicy.shouldRestoreDnd(-1))
        assertTrue(DndPolicy.shouldRestoreDnd(NotificationManager.INTERRUPTION_FILTER_ALL))
    }
}
