package com.example.reminders

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.MainActivity
import com.example.R
import com.example.data.AccountGroup
import com.example.data.AccountRecord
import com.example.data.DebtDirection
import com.example.data.DebtRecord
import com.example.data.InstallmentHelper
import com.example.data.RecurringRuleRecord
import com.example.data.TransactionType
import com.example.util.formatCurrency
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

private data class ScheduledDueItem(
    val id: String,
    val title: String,
    val body: String,
    val triggerAtMillis: Long,
    val requestCode: Int,
)

object DueReminderScheduler {
    const val CHANNEL_ID = "due_date_reminders"
    const val EXTRA_DUE_ID = "extra_due_id"
    const val EXTRA_DUE_TITLE = "extra_due_title"
    const val EXTRA_DUE_BODY = "extra_due_body"

    private const val PREFS_NAME = "cuzdanim_due_reminders_prefs"
    private const val KEY_ITEMS_JSON = "scheduled_items_json"
    private const val BASE_REQUEST_CODE = 6100
    private const val MAX_SCHEDULED_ITEMS = 40
    private const val DAY_MILLIS = 24L * 60L * 60L * 1000L

    fun createNotificationChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.due_reminder_channel_name),
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = context.getString(R.string.due_reminder_channel_desc)
            }
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    fun sync(
        context: Context,
        debts: List<DebtRecord>,
        recurringRules: List<RecurringRuleRecord>,
        accounts: List<AccountRecord>,
    ) {
        val now = System.currentTimeMillis()
        val items = mutableListOf<ScheduledDueItem>()

        // 1. Recurring rules (bills / subscriptions) -> 1 day before nextRunAt at 09:00
        recurringRules
            .filter { it.isActive && it.nextRunAt != null }
            .forEach { rule ->
                val dueMillis = rule.nextRunAt!!.toDate().time
                val triggerMillis = computeDayBeforeTrigger(dueMillis, now) ?: return@forEach
                val label = if (rule.parsedType == TransactionType.EXPENSE) "ödeme" else "gelir"
                val amountText = formatCurrency(rule.amount, rule.parsedCurrency)
                items += ScheduledDueItem(
                    id = "rec_${rule.id}",
                    title = "Yarın Tekrarlayan Kayıt: ${rule.merchant.ifBlank { rule.category }}",
                    body = "$amountText tutarındaki planlı $label yarın işlenecek.",
                    triggerAtMillis = triggerMillis,
                    requestCode = stableRequestCode("rec_${rule.id}"),
                )
            }

        // 2. Unsettled debts -> 1 day before dueDate at 09:00
        debts
            .filter { !it.isSettled && it.dueDate != null }
            .forEach { debt ->
                val dueMillis = debt.dueDate!!.toDate().time
                val triggerMillis = computeDayBeforeTrigger(dueMillis, now) ?: return@forEach
                val amountText = formatCurrency(debt.amount, debt.parsedCurrency)
                val title = if (debt.parsedDirection == DebtDirection.MY_DEBT) {
                    "Yarın Borç Vadesi: ${debt.personName}"
                } else {
                    "Yarın Alacak Vadesi: ${debt.personName}"
                }
                val body = if (debt.parsedDirection == DebtDirection.MY_DEBT) {
                    "$amountText tutarındaki borç ödemenizin vadesi yarın."
                } else {
                    "${debt.personName} kişisinden $amountText alacak vadeniz yarın."
                }
                items += ScheduledDueItem(
                    id = "debt_${debt.id}",
                    title = title,
                    body = body,
                    triggerAtMillis = triggerMillis,
                    requestCode = stableRequestCode("debt_${debt.id}"),
                )
            }

        // 3. Credit card due day -> 1 day before next due date at 09:00
        accounts
            .filter { it.parsedGroup == AccountGroup.CREDIT_CARD && it.dueDay != null && it.dueDay in 1..31 }
            .forEach { card ->
                val dueMillis = InstallmentHelper.nextDueDateMillis(card.dueDay!!, now)
                val triggerMillis = computeDayBeforeTrigger(dueMillis, now) ?: return@forEach
                items += ScheduledDueItem(
                    id = "cc_${card.id}",
                    title = "Kart Son Ödeme Yarın: ${card.name}",
                    body = "${card.name} kredi kartınızın son ödeme günü yarın (${card.dueDay}).",
                    triggerAtMillis = triggerMillis,
                    requestCode = stableRequestCode("cc_${card.id}"),
                )
            }

        val trimmed = items
            .sortedBy { it.triggerAtMillis }
            .take(MAX_SCHEDULED_ITEMS)

        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val previous = loadItems(prefs.getString(KEY_ITEMS_JSON, null))
        cancelItems(context, previous)
        saveItems(context, trimmed)
        scheduleItems(context, trimmed)
    }

    fun restoreAll(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val items = loadItems(prefs.getString(KEY_ITEMS_JSON, null))
        val now = System.currentTimeMillis()
        val future = items.filter { it.triggerAtMillis > now }
        scheduleItems(context, future)
    }

    fun showDueNotification(context: Context, id: String, title: String, body: String) {
        if (!ReminderScheduler.hasNotificationPermission(context)) return
        createNotificationChannel(context)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            stableRequestCode(id),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val logoBitmap = try {
            BitmapFactory.decodeResource(context.resources, R.mipmap.ic_launcher_round)
        } catch (_: Exception) {
            null
        }

        val builder = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_cuzdanim)
            .setColor(0xFF23427E.toInt())
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)

        if (logoBitmap != null) {
            builder.setLargeIcon(logoBitmap)
        }

        NotificationManagerCompat.from(context).notify(stableRequestCode(id), builder.build())
    }

    private fun computeDayBeforeTrigger(dueMillis: Long, nowMillis: Long): Long? {
        val cal = Calendar.getInstance().apply {
            timeInMillis = dueMillis
            add(Calendar.DAY_OF_YEAR, -1)
            set(Calendar.HOUR_OF_DAY, 9)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val trigger = cal.timeInMillis
        if (trigger > nowMillis) return trigger
        // If we're already inside the 24h window before due date and due date hasn't passed,
        // schedule a short-delay notification isn't spammy — skip if already past 09:00 day-before
        // except when due date is tomorrow/today in future.
        return if (dueMillis > nowMillis && (dueMillis - nowMillis) <= DAY_MILLIS) {
            null
        } else {
            null
        }
    }

    private fun stableRequestCode(id: String): Int {
        return BASE_REQUEST_CODE + ((id.hashCode() and 0x7FFFFFFF) % 3000)
    }

    private fun alarmPendingIntent(context: Context, item: ScheduledDueItem): PendingIntent {
        val intent = Intent(context, DueReminderReceiver::class.java).apply {
            putExtra(EXTRA_DUE_ID, item.id)
            putExtra(EXTRA_DUE_TITLE, item.title)
            putExtra(EXTRA_DUE_BODY, item.body)
        }
        return PendingIntent.getBroadcast(
            context,
            item.requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun scheduleItems(context: Context, items: List<ScheduledDueItem>) {
        if (items.isEmpty()) return
        createNotificationChannel(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val now = System.currentTimeMillis()
        items.forEach { item ->
            if (item.triggerAtMillis > now) {
                alarmManager.set(
                    AlarmManager.RTC_WAKEUP,
                    item.triggerAtMillis,
                    alarmPendingIntent(context, item),
                )
            }
        }
    }

    private fun cancelItems(context: Context, items: List<ScheduledDueItem>) {
        if (items.isEmpty()) return
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        items.forEach { item ->
            alarmManager.cancel(alarmPendingIntent(context, item))
        }
    }

    private fun saveItems(context: Context, items: List<ScheduledDueItem>) {
        val array = JSONArray()
        items.forEach { item ->
            array.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("title", item.title)
                    put("body", item.body)
                    put("triggerAtMillis", item.triggerAtMillis)
                    put("requestCode", item.requestCode)
                }
            )
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ITEMS_JSON, array.toString())
            .apply()
    }

    private fun loadItems(raw: String?): List<ScheduledDueItem> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    add(
                        ScheduledDueItem(
                            id = obj.optString("id"),
                            title = obj.optString("title"),
                            body = obj.optString("body"),
                            triggerAtMillis = obj.optLong("triggerAtMillis"),
                            requestCode = obj.optInt("requestCode"),
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}

class DueReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getStringExtra(DueReminderScheduler.EXTRA_DUE_ID) ?: return
        val title = intent.getStringExtra(DueReminderScheduler.EXTRA_DUE_TITLE) ?: return
        val body = intent.getStringExtra(DueReminderScheduler.EXTRA_DUE_BODY) ?: return
        DueReminderScheduler.showDueNotification(context, id, title, body)
    }
}
