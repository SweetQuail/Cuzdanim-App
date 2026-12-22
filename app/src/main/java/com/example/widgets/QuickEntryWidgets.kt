package com.example.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.data.TransactionType
import com.example.reminders.ReminderScheduler

object WidgetStateStore {
    private const val PREFS_NAME = "cuzdanim_widget_prefs"
    private const val KEY_BALANCE = "balance_label"
    private const val KEY_MONTH_INCOME = "month_income_label"
    private const val KEY_MONTH_EXPENSE = "month_expense_label"
    private const val KEY_TODAY_EXPENSE = "today_expense_label"

    private const val KEY_TX_TITLE_PREFIX = "tx_title_"
    private const val KEY_TX_AMOUNT_PREFIX = "tx_amount_"
    private const val KEY_TX_TYPE_PREFIX = "tx_type_"

    fun updateSummary(
        context: Context,
        balanceLabel: String,
        monthlyIncomeLabel: String,
        monthlyExpenseLabel: String,
        todayExpenseLabel: String,
        recentItems: List<Triple<String, String, String>> = emptyList(),
    ) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val editor = prefs.edit()
            .putString(KEY_BALANCE, balanceLabel)
            .putString(KEY_MONTH_INCOME, monthlyIncomeLabel)
            .putString(KEY_MONTH_EXPENSE, monthlyExpenseLabel)
            .putString(KEY_TODAY_EXPENSE, todayExpenseLabel)

        for (i in 0 until 3) {
            val item = recentItems.getOrNull(i)
            editor.putString("$KEY_TX_TITLE_PREFIX$i", item?.first.orEmpty())
            editor.putString("$KEY_TX_AMOUNT_PREFIX$i", item?.second.orEmpty())
            editor.putString("$KEY_TX_TYPE_PREFIX$i", item?.third.orEmpty())
        }
        editor.apply()
        refreshAllWidgets(context)
    }

    fun getBalanceLabel(context: Context): String =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_BALANCE, "0₺") ?: "0₺"

    fun getMonthIncomeLabel(context: Context): String =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_MONTH_INCOME, "0₺") ?: "0₺"

    fun getMonthExpenseLabel(context: Context): String =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_MONTH_EXPENSE, "0₺") ?: "0₺"

    fun getTodayExpenseLabel(context: Context): String =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_TODAY_EXPENSE, "0₺") ?: "0₺"

    private fun getRecentItem(context: Context, index: Int): Triple<String, String, String> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return Triple(
            prefs.getString("$KEY_TX_TITLE_PREFIX$index", "").orEmpty(),
            prefs.getString("$KEY_TX_AMOUNT_PREFIX$index", "").orEmpty(),
            prefs.getString("$KEY_TX_TYPE_PREFIX$index", "").orEmpty(),
        )
    }

    fun refreshAllWidgets(context: Context) {
        val manager = AppWidgetManager.getInstance(context)
        val providers = listOf(
            QuickCardWidgetProvider::class.java,
            QuickBarWidgetProvider::class.java,
            QuickSquareWidgetProvider::class.java,
            QuickMiniWidgetProvider::class.java,
            QuickLargeWidgetProvider::class.java,
        )
        providers.forEach { clazz ->
            val ids = manager.getAppWidgetIds(ComponentName(context, clazz))
            ids.forEach { id -> updateAdaptiveWidget(context, manager, id) }
        }
    }

    internal fun buildActionPendingIntent(
        context: Context,
        requestCode: Int,
        initialType: TransactionType? = null,
        openVoice: Boolean = false,
    ): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            if (openVoice) {
                putExtra(ReminderScheduler.EXTRA_OPEN_VOICE, true)
            } else {
                putExtra(ReminderScheduler.EXTRA_OPEN_QUICK_ENTRY, true)
                if (initialType != null) {
                    putExtra(ReminderScheduler.EXTRA_INITIAL_TYPE, initialType.name)
                }
            }
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun buildHomePendingIntent(context: Context, requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun build1x1(context: Context): RemoteViews =
        RemoteViews(context.packageName, R.layout.widget_size_1x1).apply {
            setTextViewText(R.id.widget_mini_balance_text, getBalanceLabel(context))
            setOnClickPendingIntent(R.id.widget_mini_root, buildHomePendingIntent(context, 3400))
            setOnClickPendingIntent(
                R.id.widget_mini_btn_expense,
                buildActionPendingIntent(context, 3401, TransactionType.EXPENSE),
            )
        }

    private fun build2x1(context: Context): RemoteViews =
        RemoteViews(context.packageName, R.layout.widget_size_2x1).apply {
            setTextViewText(R.id.widget_small_balance_text, getBalanceLabel(context))
            setOnClickPendingIntent(R.id.widget_small_root, buildHomePendingIntent(context, 3410))
            setOnClickPendingIntent(
                R.id.widget_small_btn_expense,
                buildActionPendingIntent(context, 3411, TransactionType.EXPENSE),
            )
            setOnClickPendingIntent(
                R.id.widget_small_btn_income,
                buildActionPendingIntent(context, 3412, TransactionType.INCOME),
            )
        }

    private fun build2x2(context: Context): RemoteViews =
        RemoteViews(context.packageName, R.layout.widget_size_2x2).apply {
            setTextViewText(R.id.widget_square_balance_text, getBalanceLabel(context))
            setTextViewText(R.id.widget_square_income_text, "Aylık Gelir: ${getMonthIncomeLabel(context)}")
            setTextViewText(R.id.widget_square_expense_text, "Aylık Gider: ${getMonthExpenseLabel(context)}")
            setOnClickPendingIntent(R.id.widget_square_root, buildHomePendingIntent(context, 3420))
            setOnClickPendingIntent(
                R.id.widget_square_btn_expense,
                buildActionPendingIntent(context, 3421, TransactionType.EXPENSE),
            )
            setOnClickPendingIntent(
                R.id.widget_square_btn_income,
                buildActionPendingIntent(context, 3422, TransactionType.INCOME),
            )
            setOnClickPendingIntent(
                R.id.widget_square_btn_transfer,
                buildActionPendingIntent(context, 3423, TransactionType.TRANSFER),
            )
            setOnClickPendingIntent(
                R.id.widget_square_btn_voice,
                buildActionPendingIntent(context, 3424, openVoice = true),
            )
        }

    private fun build4x1(context: Context): RemoteViews =
        RemoteViews(context.packageName, R.layout.widget_quick_bar).apply {
            setTextViewText(
                R.id.widget_bar_balance_text,
                "Net Bakiye: ${getBalanceLabel(context)}",
            )
            setTextViewText(
                R.id.widget_bar_month_expense_text,
                "Aylık Gider: ${getMonthExpenseLabel(context)}",
            )
            setOnClickPendingIntent(R.id.widget_bar_root, buildHomePendingIntent(context, 3200))
            setOnClickPendingIntent(
                R.id.widget_bar_btn_expense,
                buildActionPendingIntent(context, 3201, TransactionType.EXPENSE),
            )
            setOnClickPendingIntent(
                R.id.widget_bar_btn_income,
                buildActionPendingIntent(context, 3202, TransactionType.INCOME),
            )
            setOnClickPendingIntent(
                R.id.widget_bar_btn_transfer,
                buildActionPendingIntent(context, 3203, TransactionType.TRANSFER),
            )
            setOnClickPendingIntent(
                R.id.widget_bar_btn_voice,
                buildActionPendingIntent(context, 3204, openVoice = true),
            )
        }

    private fun build4x2(context: Context): RemoteViews =
        RemoteViews(context.packageName, R.layout.widget_quick_card).apply {
            setTextViewText(R.id.widget_balance_text, getBalanceLabel(context))
            setTextViewText(R.id.widget_month_income_text, "Aylık Gelir: ${getMonthIncomeLabel(context)}")
            setTextViewText(R.id.widget_month_expense_text, "Aylık Gider: ${getMonthExpenseLabel(context)}")
            setTextViewText(R.id.widget_today_expense_text, "Bugün: ${getTodayExpenseLabel(context)}")
            setOnClickPendingIntent(R.id.widget_root, buildHomePendingIntent(context, 3100))
            setOnClickPendingIntent(
                R.id.widget_btn_expense,
                buildActionPendingIntent(context, 3101, TransactionType.EXPENSE),
            )
            setOnClickPendingIntent(
                R.id.widget_btn_income,
                buildActionPendingIntent(context, 3102, TransactionType.INCOME),
            )
            setOnClickPendingIntent(
                R.id.widget_btn_transfer,
                buildActionPendingIntent(context, 3103, TransactionType.TRANSFER),
            )
            setOnClickPendingIntent(
                R.id.widget_btn_voice,
                buildActionPendingIntent(context, 3104, openVoice = true),
            )
        }

    private fun build4x4(context: Context): RemoteViews =
        RemoteViews(context.packageName, R.layout.widget_size_4x4).apply {
            setTextViewText(R.id.widget_large_balance_text, getBalanceLabel(context))
            setTextViewText(R.id.widget_large_income_text, getMonthIncomeLabel(context))
            setTextViewText(R.id.widget_large_expense_text, getMonthExpenseLabel(context))
            setTextViewText(R.id.widget_large_today_text, getTodayExpenseLabel(context))

            val rowIds = listOf(
                Triple(R.id.widget_large_tx1_title, R.id.widget_large_tx1_amount, 0),
                Triple(R.id.widget_large_tx2_title, R.id.widget_large_tx2_amount, 1),
                Triple(R.id.widget_large_tx3_title, R.id.widget_large_tx3_amount, 2),
            )
            var anyTx = false
            rowIds.forEach { (titleId, amtId, idx) ->
                val (title, amt, typeRaw) = getRecentItem(context, idx)
                if (title.isNotBlank()) anyTx = true
                setTextViewText(titleId, title)
                setTextViewText(amtId, amt)
                val colorHex = when (typeRaw) {
                    TransactionType.INCOME.name -> "#FF7BE8B8"
                    TransactionType.EXPENSE.name -> "#FFFFC1BA"
                    else -> "#FFD0E8F5"
                }
                setTextColor(amtId, Color.parseColor(colorHex))
            }
            if (!anyTx) {
                setTextViewText(R.id.widget_large_tx1_title, "Henüz kayıt yok")
                setTextViewText(R.id.widget_large_tx1_amount, "")
            }

            setOnClickPendingIntent(R.id.widget_large_root, buildHomePendingIntent(context, 3500))
            setOnClickPendingIntent(
                R.id.widget_large_btn_expense,
                buildActionPendingIntent(context, 3501, TransactionType.EXPENSE),
            )
            setOnClickPendingIntent(
                R.id.widget_large_btn_income,
                buildActionPendingIntent(context, 3502, TransactionType.INCOME),
            )
            setOnClickPendingIntent(
                R.id.widget_large_btn_transfer,
                buildActionPendingIntent(context, 3503, TransactionType.TRANSFER),
            )
            setOnClickPendingIntent(
                R.id.widget_large_btn_voice,
                buildActionPendingIntent(context, 3504, openVoice = true),
            )
        }

    /**
     * Publishes a responsive SizeF map on Android 12+ (API 31+, Samsung One UI) so ANY placed
     * widget automatically reflows seamlessly from 1x1 up to 4x4 as the user resizes it.
     * Falls back to choosing the best layout by minWidth/minHeight on older Android versions.
     */
    fun updateAdaptiveWidget(context: Context, manager: AppWidgetManager, widgetId: Int) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val viewMapping: Map<SizeF, RemoteViews> = mapOf(
                SizeF(60f, 60f) to build1x1(context),
                SizeF(120f, 60f) to build2x1(context),
                SizeF(120f, 120f) to build2x2(context),
                SizeF(230f, 60f) to build4x1(context),
                SizeF(230f, 120f) to build4x2(context),
                SizeF(230f, 220f) to build4x4(context),
            )
            manager.updateAppWidget(widgetId, RemoteViews(viewMapping))
        } else {
            val options = manager.getAppWidgetOptions(widgetId)
            val minW = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 240)
            val minH = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 120)
            val views = when {
                minW < 110 -> build1x1(context)
                minW < 210 && minH < 110 -> build2x1(context)
                minW < 210 -> build2x2(context)
                minH < 110 -> build4x1(context)
                minH < 210 -> build4x2(context)
                else -> build4x4(context)
            }
            manager.updateAppWidget(widgetId, views)
        }
    }
}

abstract class BaseAdaptiveLedgerWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        appWidgetIds.forEach { WidgetStateStore.updateAdaptiveWidget(context, appWidgetManager, it) }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        WidgetStateStore.updateAdaptiveWidget(context, appWidgetManager, appWidgetId)
    }
}

class QuickCardWidgetProvider : BaseAdaptiveLedgerWidgetProvider()
class QuickBarWidgetProvider : BaseAdaptiveLedgerWidgetProvider()
class QuickSquareWidgetProvider : BaseAdaptiveLedgerWidgetProvider()
class QuickMiniWidgetProvider : BaseAdaptiveLedgerWidgetProvider()
class QuickLargeWidgetProvider : BaseAdaptiveLedgerWidgetProvider()
