package com.example

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.example.data.AppDatabase
import com.example.data.PreferencesRepository
import com.example.data.UltraRepository

class UltraBoosterApp : Application() {
    val startTimeMs: Long = System.currentTimeMillis()

    lateinit var repository: UltraRepository
        private set

    override fun onCreate() {
        super.onCreate()
        val db = AppDatabase.getInstance(this)
        val prefs = PreferencesRepository(this)
        repository = UltraRepository(db, prefs)
        createNotificationChannels()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java) ?: return
            nm.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_BOOST,
                    getString(R.string.notif_channel_boost),
                    NotificationManager.IMPORTANCE_LOW
                ).apply { setShowBadge(false) }
            )
            nm.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_RES,
                    getString(R.string.notif_channel_res),
                    NotificationManager.IMPORTANCE_HIGH
                )
            )
            nm.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_CROSSHAIR,
                    getString(R.string.notif_channel_crosshair),
                    NotificationManager.IMPORTANCE_LOW
                ).apply { setShowBadge(false) }
            )
        }
    }

    companion object {
        const val CHANNEL_BOOST = "ultra_boost_session"
        const val CHANNEL_RES = "ultra_resolution_guard"
        const val CHANNEL_CROSSHAIR = "ultra_crosshair_overlay"
    }
}
