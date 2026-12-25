package com.example.core

import android.app.NotificationManager

/**
 * Pure DND strictness helper ensuring Game Boost NEVER loosens an already stricter DND mode.
 *
 * Strictness order:
 * - INTERRUPTION_FILTER_ALL (1)      -> rank 0 (no DND)
 * - INTERRUPTION_FILTER_PRIORITY (2) -> rank 1 (Priority only)
 * - INTERRUPTION_FILTER_ALARMS (4)   -> rank 2 (Alarms only)
 * - INTERRUPTION_FILTER_NONE (3)     -> rank 3 (Total Silence)
 */
object DndPolicy {
    fun strictnessRank(filter: Int): Int = when (filter) {
        NotificationManager.INTERRUPTION_FILTER_ALL -> 0
        NotificationManager.INTERRUPTION_FILTER_PRIORITY -> 1
        NotificationManager.INTERRUPTION_FILTER_ALARMS -> 2
        NotificationManager.INTERRUPTION_FILTER_NONE -> 3
        else -> 0
    }

    /**
     * Returns true ONLY if setting Priority DND would make notifications quieter,
     * never looser than the user's current setting.
     */
    fun shouldApplyPriorityDnd(currentFilter: Int): Boolean {
        return strictnessRank(currentFilter) < strictnessRank(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
    }

    /**
     * Returns true if restoring [prevFilter] is safe (we actually changed DND ourselves).
     */
    fun shouldRestoreDnd(savedPrevFilter: Int): Boolean = savedPrevFilter >= 0
}
