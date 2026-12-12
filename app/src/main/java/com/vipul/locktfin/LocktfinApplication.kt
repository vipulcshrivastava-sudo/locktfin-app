package com.vipul.locktfin

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.vipul.locktfin.data.LocktfinPreferences

class LocktfinApplication : Application() {

    override fun onCreate() {
        super.onCreate()
        LocktfinPreferences.init(this)
        createNotificationChannels()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java) ?: return

            val pomodoroChannel = NotificationChannel(
                CHANNEL_POMODORO,
                "Focus Timer & Ambient Audio",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Persistent focus countdown and synthesized ambient noise playback."
                setShowBadge(false)
            }

            val guardChannel = NotificationChannel(
                CHANNEL_GUARD,
                "Focus & Blocker Alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alerts for blocked distractions and focus milestones."
            }

            manager.createNotificationChannel(pomodoroChannel)
            manager.createNotificationChannel(guardChannel)
        }
    }

    companion object {
        const val CHANNEL_POMODORO = "locktfin_pomodoro"
        const val CHANNEL_GUARD = "locktfin_guard"
    }
}
