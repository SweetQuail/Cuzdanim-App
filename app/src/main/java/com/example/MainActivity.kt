package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.app.NotificationManagerCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import com.example.auth.configureAppCheck
import com.example.data.TransactionType
import com.example.reminders.ReminderScheduler
import com.example.ui.CuzdanimApp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

data class LaunchQuickAction(
    val seq: Int,
    val initialType: TransactionType = TransactionType.EXPENSE,
    val openScanner: Boolean = false,
    val openVoice: Boolean = false,
)

class MainActivity : FragmentActivity() {
    private var actionSeq = 0
    private var launchQuickAction by mutableStateOf<LaunchQuickAction?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Must run before any Firebase AI Logic or Firestore calls in Compose/ViewModels
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        handleIntent(intent)
        setContent {
            CuzdanimApp(
                launchQuickAction = launchQuickAction,
                onLaunchQuickActionConsumed = { launchQuickAction = null },
            )
        }
        // Defer notification channel IPC off the initial frame so SurfaceSyncGroup commits promptly
        lifecycleScope.launch(Dispatchers.IO) {
            ReminderScheduler.createNotificationChannel(applicationContext)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        val dismissId = intent?.getIntExtra(ReminderScheduler.EXTRA_DISMISS_NOTIFICATION_ID, -1) ?: -1
        if (dismissId != -1) {
            NotificationManagerCompat.from(this).cancel(dismissId)
            intent?.removeExtra(ReminderScheduler.EXTRA_DISMISS_NOTIFICATION_ID)
        }
        val openVoice = intent?.getBooleanExtra(ReminderScheduler.EXTRA_OPEN_VOICE, false) == true
        val openQuick = intent?.getBooleanExtra(ReminderScheduler.EXTRA_OPEN_QUICK_ENTRY, false) == true
        if (openVoice || openQuick) {
            val rawType = intent?.getStringExtra(ReminderScheduler.EXTRA_INITIAL_TYPE)
            val openScanner = intent?.getBooleanExtra(ReminderScheduler.EXTRA_OPEN_SCANNER, false) == true
            intent?.removeExtra(ReminderScheduler.EXTRA_OPEN_QUICK_ENTRY)
            intent?.removeExtra(ReminderScheduler.EXTRA_INITIAL_TYPE)
            intent?.removeExtra(ReminderScheduler.EXTRA_OPEN_SCANNER)
            intent?.removeExtra(ReminderScheduler.EXTRA_OPEN_VOICE)
            actionSeq++
            launchQuickAction = LaunchQuickAction(
                seq = actionSeq,
                initialType = TransactionType.fromRaw(rawType),
                openScanner = openScanner,
                openVoice = openVoice,
            )
        }
    }
}
