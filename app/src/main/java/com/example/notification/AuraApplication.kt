package com.example.notification

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import com.example.data.AuraDatabase
import com.example.data.AuraRepository

class AuraApplication : Application() {

    val database by lazy { AuraDatabase.getDatabase(this) }
    val repository by lazy { AuraRepository(database.dao) }
    val scheduler by lazy { NotificationScheduler(this) }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                NotificationChannels.DAILY_AFFIRMATION,
                "Daily Affirmations",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Personalized daily affirmation reminders"
                enableVibration(true)
                enableLights(true)
                setShowBadge(true)
            }
            val mgr = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            // Drop legacy DEFAULT-importance channel so new HIGH channel governs.
            try { mgr.deleteNotificationChannel("daily_affirmation") } catch (_: Throwable) {}
            mgr.createNotificationChannel(channel)
        }
    }
}
