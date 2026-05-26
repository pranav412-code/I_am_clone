package com.example.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.AuraDatabase
import com.example.data.AuraRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class BootRescheduleReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED &&
            action != Intent.ACTION_MY_PACKAGE_REPLACED &&
            action != "android.intent.action.LOCKED_BOOT_COMPLETED"
        ) return

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val db = AuraDatabase.getDatabase(context)
                val repo = AuraRepository(db.dao)
                val scheduler = NotificationScheduler(context)

                val reminders = repo.reminders.first()
                for (r in reminders) {
                    if (r.enabled) {
                        scheduler.schedule(r.id, r.hour, r.minute, r.category)
                    } else {
                        scheduler.cancel(r.id)
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
