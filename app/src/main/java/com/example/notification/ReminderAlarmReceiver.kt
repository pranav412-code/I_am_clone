package com.example.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.data.AuraDatabase
import com.example.data.AuraRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ReminderAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val reminderId = intent.getIntExtra(EXTRA_REMINDER_ID, -1)
        val hour = intent.getIntExtra(EXTRA_HOUR, -1)
        val minute = intent.getIntExtra(EXTRA_MINUTE, -1)
        val category = intent.getStringExtra(EXTRA_CATEGORY) ?: "Any"

        Log.i(TAG, "Alarm fired id=$reminderId at $hour:$minute cat=$category")

        if (reminderId < 0 || hour < 0 || minute < 0) return

        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val db = AuraDatabase.getDatabase(context)
                val repo = AuraRepository(db.dao)

                val reminder = repo.getReminderById(reminderId)
                if (reminder == null) {
                    Log.w(TAG, "Reminder $reminderId no longer exists — skip")
                    return@launch
                }
                if (!reminder.enabled) {
                    Log.i(TAG, "Reminder $reminderId disabled — skip")
                    return@launch
                }

                val userName = repo.getSetting("user_name") ?: "Aura Soul"
                val notifier = AffirmationNotifier(context)
                val pick = notifier.pickAffirmation(reminder.category, userName)
                notifier.show(reminderId, pick, userName)

                // Re-arm for tomorrow same time
                val scheduler = NotificationScheduler(context)
                scheduler.schedule(reminderId, reminder.hour, reminder.minute, reminder.category)
            } catch (t: Throwable) {
                Log.e(TAG, "Alarm handler failed: ${t.message}", t)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        private const val TAG = "ReminderAlarmReceiver"
        const val ACTION_FIRE = "com.example.notification.FIRE_REMINDER"
        const val EXTRA_REMINDER_ID = "reminder_id"
        const val EXTRA_HOUR = "hour"
        const val EXTRA_MINUTE = "minute"
        const val EXTRA_CATEGORY = "category"
    }
}
