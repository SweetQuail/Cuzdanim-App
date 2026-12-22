package com.example.reminders

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.os.Build
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.TransactionType
import java.util.Calendar

object ReminderScheduler {
    const val CHANNEL_ID = "daily_ledger_reminder"
    const val NOTIFICATION_ID = 4102
    const val EXTRA_OPEN_QUICK_ENTRY = "extra_open_quick_entry"
    const val EXTRA_INITIAL_TYPE = "extra_initial_type"
    const val EXTRA_OPEN_SCANNER = "extra_open_scanner"
    const val EXTRA_OPEN_VOICE = "extra_open_voice"
    const val EXTRA_DISMISS_NOTIFICATION_ID = "extra_dismiss_notification_id"

    private const val PREFS_NAME = "cuzdanim_reminder_prefs"
    private const val KEY_ENABLED = "reminder_enabled"
    private const val KEY_HOUR = "reminder_hour"
    private const val KEY_MINUTE = "reminder_minute"
    private const val REQUEST_CODE = 2049

    fun createNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.reminder_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = context.getString(R.string.reminder_channel_desc)
            }
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                android.Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun saveAndApply(context: Context, enabled: Boolean, hour: Int, minute: Int) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putBoolean(KEY_ENABLED, enabled)
            .putInt(KEY_HOUR, hour.coerceIn(0, 23))
            .putInt(KEY_MINUTE, minute.coerceIn(0, 59))
            .apply()

        if (enabled) {
            scheduleDailyReminder(context, hour.coerceIn(0, 23), minute.coerceIn(0, 59))
        } else {
            cancelDailyReminder(context)
        }
    }

    fun restoreIfEnabled(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (prefs.getBoolean(KEY_ENABLED, false)) {
            scheduleDailyReminder(context, prefs.getInt(KEY_HOUR, 21), prefs.getInt(KEY_MINUTE, 0))
        }
    }

    private fun reminderPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, DailyReminderReceiver::class.java)
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    fun scheduleDailyReminder(context: Context, hour: Int, minute: Int) {
        createNotificationChannel(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val triggerCalendar = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) {
                add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        alarmManager.setInexactRepeating(
            AlarmManager.RTC_WAKEUP,
            triggerCalendar.timeInMillis,
            AlarmManager.INTERVAL_DAY,
            reminderPendingIntent(context),
        )
    }

    fun cancelDailyReminder(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarmManager.cancel(reminderPendingIntent(context))
    }

    private fun quickActionPendingIntent(
        context: Context,
        requestCode: Int,
        type: TransactionType? = null,
    ): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_OPEN_QUICK_ENTRY, true)
            putExtra(EXTRA_DISMISS_NOTIFICATION_ID, NOTIFICATION_ID)
            if (type != null) putExtra(EXTRA_INITIAL_TYPE, type.name)
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun voicePendingIntent(context: Context, requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_OPEN_VOICE, true)
            putExtra(EXTRA_DISMISS_NOTIFICATION_ID, NOTIFICATION_ID)
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    fun showReminderNotification(context: Context) {
        if (!hasNotificationPermission(context)) return
        createNotificationChannel(context)

        val expenseIntent = quickActionPendingIntent(context, REQUEST_CODE + 1, TransactionType.EXPENSE)
        val incomeIntent = quickActionPendingIntent(context, REQUEST_CODE + 2, TransactionType.INCOME)
        val transferIntent = quickActionPendingIntent(context, REQUEST_CODE + 3, TransactionType.TRANSFER)
        val voiceIntent = voicePendingIntent(context, REQUEST_CODE + 4)

        val logoBitmap = try {
            BitmapFactory.decodeResource(context.resources, R.mipmap.ic_launcher_round)
        } catch (_: Exception) {
            null
        }

        val bigViews = RemoteViews(context.packageName, R.layout.notification_quick_actions).apply {
            setTextViewText(R.id.notif_title, context.getString(R.string.reminder_notif_title))
            setOnClickPendingIntent(R.id.notif_btn_expense, expenseIntent)
            setOnClickPendingIntent(R.id.notif_btn_income, incomeIntent)
            setOnClickPendingIntent(R.id.notif_btn_transfer, transferIntent)
            setOnClickPendingIntent(R.id.notif_btn_voice, voiceIntent)
        }

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_cuzdanim)
            .setColor(0xFF23427E.toInt())
            .setContentTitle(context.getString(R.string.reminder_notif_title))
            .setContentText(context.getString(R.string.reminder_notif_body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(expenseIntent)
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setCustomBigContentView(bigViews)

        if (logoBitmap != null) {
            builder.setLargeIcon(logoBitmap)
        }

        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, builder.build())
    }
}
