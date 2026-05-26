package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.example.notification.AuraApplication
import com.example.ui.AuraApp
import com.example.ui.theme.MyApplicationTheme
import com.example.viewmodel.AuraViewModel
import com.example.viewmodel.AuraViewModelFactory

class MainActivity : ComponentActivity() {

    private val viewModel: AuraViewModel by viewModels {
        val app = applicationContext as AuraApplication
        AuraViewModelFactory(app.repository, applicationContext, app.scheduler)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Notification perm is requested from Onboarding (first install) and Settings (on-demand).
        // No auto-prompt here — OS caps prompts at 2 per app, must be user-initiated.

        handleNotificationIntent()

        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                AuraApp(viewModel)
            }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleNotificationIntent()
    }

    private var lastHandledNotifToken: Long = 0L

    private fun handleNotificationIntent() {
        val i = intent ?: return
        val route = i.getStringExtra("route")
        val notifText = i.getStringExtra("notif_text")
        val notifCat = i.getStringExtra("notif_category")
        val token = i.getLongExtra("notif_token", 0L)

        if (!notifText.isNullOrBlank() && token != 0L && token != lastHandledNotifToken) {
            lastHandledNotifToken = token
            viewModel.pinAffirmation(notifText, notifCat ?: "Any")
        } else if (!route.isNullOrBlank() && notifText.isNullOrBlank()) {
            viewModel.currentRoute.value = route
        }
    }
}
