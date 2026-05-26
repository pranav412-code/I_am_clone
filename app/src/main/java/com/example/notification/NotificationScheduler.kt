package com.example.notification

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import java.util.Calendar

class NotificationScheduler(private val context: Context) {

    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    fun schedule(reminderId: Int, hour: Int, minute: Int, category: String) {
        val triggerAtMs = computeNextTriggerMs(hour, minute)
        val pi = buildPendingIntent(reminderId, hour, minute, category, mutable = false)
            ?: return Unit.also { Log.e(TAG, "PendingIntent null id=$reminderId — skip") }

        val canExact = canScheduleExact()
        try {
            if (canExact) {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMs,
                    pi
                )
                Log.i(TAG, "Exact alarm set id=$reminderId at=$hour:$minute (in ${(triggerAtMs - System.currentTimeMillis()) / 1000}s) cat=$category")
            } else {
                alarmManager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMs,
                    pi
                )
                Log.w(TAG, "Inexact alarm set (exact denied) id=$reminderId at=$hour:$minute cat=$category")
            }
        } catch (sec: SecurityException) {
            Log.e(TAG, "Scheduling failed: ${sec.message}", sec)
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMs,
                pi
            )
        }
    }

    fun cancel(reminderId: Int) {
        val pi = buildPendingIntent(reminderId, 0, 0, "", mutable = false, noCreate = true)
        if (pi != null) {
            alarmManager.cancel(pi)
            pi.cancel()
            Log.i(TAG, "Alarm cancelled id=$reminderId")
        }
    }

    fun cancelAll() { /* no-op — reminders enumerated and cancelled individually elsewhere */ }

    private fun canScheduleExact(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else true
    }

    private fun buildPendingIntent(
        reminderId: Int,
        hour: Int,
        minute: Int,
        category: String,
        mutable: Boolean,
        noCreate: Boolean = false
    ): PendingIntent? {
        val intent = Intent(context, ReminderAlarmReceiver::class.java).apply {
            action = ReminderAlarmReceiver.ACTION_FIRE
            putExtra(ReminderAlarmReceiver.EXTRA_REMINDER_ID, reminderId)
            putExtra(ReminderAlarmReceiver.EXTRA_HOUR, hour)
            putExtra(ReminderAlarmReceiver.EXTRA_MINUTE, minute)
            putExtra(ReminderAlarmReceiver.EXTRA_CATEGORY, category)
            // unique data URI keeps PendingIntents distinct per id
            data = android.net.Uri.parse("aura://reminder/$reminderId")
        }
        val baseFlags = if (mutable) PendingIntent.FLAG_MUTABLE else PendingIntent.FLAG_IMMUTABLE
        val flags = if (noCreate) baseFlags or PendingIntent.FLAG_NO_CREATE
        else baseFlags or PendingIntent.FLAG_UPDATE_CURRENT
        return PendingIntent.getBroadcast(context, reminderId, intent, flags)
    }

    private fun computeNextTriggerMs(hour: Int, minute: Int): Long {
        val now = Calendar.getInstance()
        val target = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (!target.after(now)) {
            target.add(Calendar.DAY_OF_YEAR, 1)
        }
        return target.timeInMillis
    }

    companion object {
        private const val TAG = "NotificationScheduler"
    }
}
