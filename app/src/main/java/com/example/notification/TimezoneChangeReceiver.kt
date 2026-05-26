package com.example.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.data.AuraDatabase
import com.example.data.AuraRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Re-arms all enabled reminders when the device timezone or locale changes.
 * Without this, alarms scheduled in old TZ fire at old local time until reboot.
 */
class TimezoneChangeReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_TIMEZONE_CHANGED &&
            action != Intent.ACTION_LOCALE_CHANGED
        ) return

        Log.i(TAG, "TZ/locale change detected ($action) — reconciling reminders")

        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val db = AuraDatabase.getDatabase(context)
                val repo = AuraRepository(db.dao)
                val scheduler = NotificationScheduler(context)

                val reminders = repo.reminders.first()
                for (r in reminders) {
                    scheduler.cancel(r.id)
                    if (r.enabled) {
                        scheduler.schedule(r.id, r.hour, r.minute, r.category)
                    }
                }
            } catch (t: Throwable) {
                Log.e(TAG, "TZ reconcile failed: ${t.message}", t)
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        private const val TAG = "TimezoneChangeReceiver"
    }
}
