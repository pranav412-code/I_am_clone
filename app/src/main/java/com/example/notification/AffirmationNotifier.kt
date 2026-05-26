package com.example.notification

import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.ActivityCompat
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.Affirmation
import com.example.data.AffirmationLibrary
import kotlin.random.Random

class AffirmationNotifier(private val context: Context) {

    fun pickAffirmation(category: String, userName: String): Affirmation {
        val pool = if (category == "Any" || category.isBlank()) {
            AffirmationLibrary.affirmations
        } else {
            AffirmationLibrary.affirmations.filter { it.category == category }
                .ifEmpty { AffirmationLibrary.affirmations }
        }
        val chosen = pool[Random.nextInt(pool.size)]
        return chosen.copy(text = chosen.text.replace("[Name]", userName))
    }

    fun show(reminderId: Int, affirmation: Affirmation, userName: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ActivityCompat.checkSelfPermission(
                context,
                android.Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                Log.w(TAG, "POST_NOTIFICATIONS not granted — skip notify id=$reminderId")
                return
            }
        }

        val tapIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("route", "home")
            putExtra("notif_text", affirmation.text)
            putExtra("notif_category", affirmation.category)
            // Unique per fire — MainActivity dedups on this token across same Intent reference
            putExtra("notif_token", System.currentTimeMillis())
        }
        val pending = PendingIntent.getActivity(
            context,
            reminderId,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = "Good vibes, $userName"
        val builder = NotificationCompat.Builder(context, NotificationChannels.DAILY_AFFIRMATION)
            .setSmallIcon(R.drawable.ic_notification)
            .setColor(0xFFE8C97A.toInt())
            .setContentTitle(title)
            .setContentText(affirmation.text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(affirmation.text))
            .setSubText(affirmation.category)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setAutoCancel(true)
            .setContentIntent(pending)

        val mgr = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        try {
            mgr.notify(reminderId, builder.build())
            Log.i(TAG, "Notified id=$reminderId cat=${affirmation.category}")
        } catch (t: Throwable) {
            Log.e(TAG, "Notify failed id=$reminderId: ${t.message}", t)
        }
    }

    companion object {
        private const val TAG = "AffirmationNotifier"
    }
}
