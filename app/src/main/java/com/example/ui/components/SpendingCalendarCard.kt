package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CurrencyOption
import com.example.data.CustomCategory
import com.example.data.ExchangeRates
import com.example.data.TransactionRecord
import com.example.data.TransactionType
import com.example.ui.theme.LedgerTheme
import com.example.util.formatCurrency
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs

private val TurkishWeekdays = listOf("Pzt", "Sal", "Çar", "Per", "Cum", "Cmt", "Paz")
private val TurkishMonths = listOf(
    "Ocak", "Şubat", "Mart", "Nisan", "Mayıs", "Haziran",
    "Temmuz", "Ağustos", "Eylül", "Ekim", "Kasım", "Aralık",
)

private data class DayAggregate(
    val expense: Double = 0.0,
    val income: Double = 0.0,
    val records: List<TransactionRecord> = emptyList(),
)

private data class YearMonthKey(val year: Int, val month: Int) : Comparable<YearMonthKey> {
    override fun compareTo(other: YearMonthKey): Int {
        val y = year.compareTo(other.year)
        return if (y != 0) y else month.compareTo(other.month)
    }
}

@Composable
fun SpendingCalendarCard(
    allRecords: List<TransactionRecord>,
    currency: CurrencyOption,
    exchangeRates: ExchangeRates,
    customCategories: List<CustomCategory>,
    onTransactionClick: (TransactionRecord) -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LedgerTheme.extended
    val today = remember { Calendar.getInstance() }
    val todayYear = today.get(Calendar.YEAR)
    val todayMonth = today.get(Calendar.MONTH)
    val todayDay = today.get(Calendar.DAY_OF_MONTH)

    var displayYear by remember { mutableIntStateOf(todayYear) }
    var displayMonth by remember { mutableIntStateOf(todayMonth) }
    var selectedDay by remember { mutableStateOf<Int?>(todayDay) }

    val monthKey = YearMonthKey(displayYear, displayMonth)

    val monthData = remember(allRecords, displayYear, displayMonth, currency, exchangeRates) {
        val byDay = mutableMapOf<Int, MutableList<TransactionRecord>>()
        val expByDay = mutableMapOf<Int, Double>()
        val incByDay = mutableMapOf<Int, Double>()
        var totalMonthExp = 0.0
        var totalMonthInc = 0.0

        val cal = Calendar.getInstance()
        allRecords.forEach { rec ->
            cal.time = rec.effectiveDate.toDate()
            if (cal.get(Calendar.YEAR) == displayYear && cal.get(Calendar.MONTH) == displayMonth) {
                val day = cal.get(Calendar.DAY_OF_MONTH)
                byDay.getOrPut(day) { mutableListOf() }.add(rec)
                val converted = exchangeRates.convert(rec.amount, rec.parsedCurrency, currency)
                when {
                    rec.isCashExpense -> {
                        expByDay[day] = (expByDay[day] ?: 0.0) + converted
                        totalMonthExp += converted
                    }
                    rec.parsedType == TransactionType.INCOME -> {
                        incByDay[day] = (incByDay[day] ?: 0.0) + converted
                        totalMonthInc += converted
                    }
                }
            }
        }

        val aggregated = byDay.mapValues { (day, list) ->
            DayAggregate(
                expense = expByDay[day] ?: 0.0,
                income = incByDay[day] ?: 0.0,
                records = list.sortedByDescending { it.effectiveDate.toDate().time },
            )
        }
        Triple(aggregated, totalMonthExp, totalMonthInc)
    }

    val dayMap = monthData.first
    val monthTotalExpense = monthData.second
    val monthTotalIncome = monthData.third

    val moveMonth: (Int) -> Unit = { delta ->
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, displayYear)
            set(Calendar.MONTH, displayMonth)
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, delta)
        }
        displayYear = cal.get(Calendar.YEAR)
        displayMonth = cal.get(Calendar.MONTH)
        selectedDay = if (displayYear == todayYear && displayMonth == todayMonth) todayDay else 1
    }

    val activeSelectedDay = selectedDay?.coerceIn(
        1,
        Calendar.getInstance().apply {
            set(Calendar.YEAR, displayYear)
            set(Calendar.MONTH, displayMonth)
            set(Calendar.DAY_OF_MONTH, 1)
        }.getActualMaximum(Calendar.DAY_OF_MONTH)
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp))
            .testTag("spending_calendar_card"),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Card title & month navigator
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CalendarMonth,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                    Column {
                        Text(
                            text = "Harcama Takvimi",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "${TurkishMonths[displayMonth]} $displayYear",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { moveMonth(-1) },
                        modifier = Modifier.testTag("calendar_prev_month"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ChevronLeft,
                            contentDescription = "Önceki ay",
                        )
                    }
                    IconButton(
                        onClick = { moveMonth(1) },
                        modifier = Modifier.testTag("calendar_next_month"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = "Sonraki ay",
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Compact monthly totals strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = extended.expenseContainer.copy(alpha = 0.65f),
                    modifier = Modifier.weight(1f),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Gider",
                            style = MaterialTheme.typography.labelSmall,
                            color = extended.onExpenseContainer,
                        )
                        Text(
                            text = "-${formatCurrency(monthTotalExpense, currency)}",
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = extended.expense,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = extended.incomeContainer.copy(alpha = 0.65f),
                    modifier = Modifier.weight(1f),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Gelir",
                            style = MaterialTheme.typography.labelSmall,
                            color = extended.onIncomeContainer,
                        )
                        Text(
                            text = "+${formatCurrency(monthTotalIncome, currency)}",
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = extended.income,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Weekday header row (Monday first)
            Row(modifier = Modifier.fillMaxWidth()) {
                TurkishWeekdays.forEach { dayName ->
                    Text(
                        text = dayName,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Month grid with smooth horizontal transition when switching months
            AnimatedContent(
                targetState = monthKey,
                transitionSpec = {
                    val dir = if (targetState >= initialState) 1 else -1
                    (slideInHorizontally { it / 4 * dir } + fadeIn()) togetherWith
                        (slideOutHorizontally { -it / 4 * dir } + fadeOut())
                },
                label = "calendar_month_anim",
            ) { key ->
                val gridCells = remember(key.year, key.month) {
                    buildMonthGridCells(key.year, key.month)
                }
                val weeks = remember(gridCells) { gridCells.chunked(7) }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    weeks.forEach { week ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            week.forEach { day ->
                                if (day == null) {
                                    Spacer(
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                    )
                                } else {
                                    val agg = dayMap[day]
                                    val isToday = key.year == todayYear &&
                                        key.month == todayMonth &&
                                        day == todayDay
                                    val isSelected = activeSelectedDay == day &&
                                        key.year == displayYear &&
                                        key.month == displayMonth

                                    CalendarDayCell(
                                        day = day,
                                        expense = agg?.expense ?: 0.0,
                                        income = agg?.income ?: 0.0,
                                        currency = currency,
                                        isToday = isToday,
                                        isSelected = isSelected,
                                        onClick = { selectedDay = day },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("calendar_day_${key.month + 1}_$day"),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Selected day details below calendar grid
            if (activeSelectedDay != null) {
                val dayAgg = dayMap[activeSelectedDay]
                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "$activeSelectedDay ${TurkishMonths[displayMonth]} $displayYear",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (dayAgg != null && (dayAgg.expense > 0.0 || dayAgg.income > 0.0)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (dayAgg.income > 0.0) {
                                Text(
                                    text = "+${formatCurrency(dayAgg.income, currency)}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = extended.income,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            if (dayAgg.expense > 0.0) {
                                Text(
                                    text = "-${formatCurrency(dayAgg.expense, currency)}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = extended.expense,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                if (dayAgg == null || dayAgg.records.isEmpty()) {
                    Text(
                        text = "Bu günde kayıtlı hareket yok.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        dayAgg.records.forEach { rec ->
                            TransactionRowCard(
                                record = rec,
                                exchangeRates = exchangeRates,
                                customCategories = customCategories,
                                onClick = { onTransactionClick(rec) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarDayCell(
    day: Int,
    expense: Double,
    income: Double,
    currency: CurrencyOption,
    isToday: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LedgerTheme.extended
    val bgColor = when {
        isSelected -> MaterialTheme.colorScheme.primaryContainer
        expense > 0.0 -> extended.expenseContainer.copy(alpha = 0.28f)
        income > 0.0 -> extended.incomeContainer.copy(alpha = 0.25f)
        else -> Color.Transparent
    }
    val borderColor = when {
        isSelected -> MaterialTheme.colorScheme.primary
        isToday -> MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
        else -> Color.Transparent
    }
    val borderWidth = if (isSelected || isToday) 1.5.dp else 0.dp

    Column(
        modifier = modifier
            .height(50.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bgColor)
            .then(
                if (borderWidth > 0.dp) Modifier.border(borderWidth, borderColor, RoundedCornerShape(10.dp))
                else Modifier
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 2.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = day.toString(),
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                fontWeight = if (isToday || isSelected) FontWeight.Bold else FontWeight.Medium,
                color = if (isSelected) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
            )
            if (income > 0.0) {
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .clip(CircleShape)
                        .background(extended.income)
                )
            }
        }

        if (expense > 0.0) {
            Text(
                text = "-${formatCompactAmount(expense, currency)}",
                fontSize = 9.sp,
                lineHeight = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = extended.expense,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
            )
        } else if (income > 0.0) {
            Text(
                text = "+${formatCompactAmount(income, currency)}",
                fontSize = 9.sp,
                lineHeight = 10.sp,
                fontWeight = FontWeight.SemiBold,
                color = extended.income,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Clip,
            )
        } else {
            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

private fun buildMonthGridCells(year: Int, month: Int): List<Int?> {
    val cal = Calendar.getInstance().apply {
        set(Calendar.YEAR, year)
        set(Calendar.MONTH, month)
        set(Calendar.DAY_OF_MONTH, 1)
    }
    val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    // Convert Sunday=1..Saturday=7 into Monday=0..Sunday=6
    val firstDayOffset = (cal.get(Calendar.DAY_OF_WEEK) + 5) % 7
    val cells = mutableListOf<Int?>()
    repeat(firstDayOffset) { cells += null }
    for (d in 1..daysInMonth) {
        cells += d
    }
    while (cells.size % 7 != 0) {
        cells += null
    }
    return cells
}

private fun formatCompactAmount(value: Double, currency: CurrencyOption): String {
    val absVal = abs(value)
    val tr = Locale("tr", "TR")
    return when {
        absVal >= 1_000_000.0 -> String.format(tr, "%.1fM", absVal / 1_000_000.0)
        absVal >= 10_000.0 -> "${(absVal / 1_000.0).toInt()}B"
        absVal >= 1_000.0 -> String.format(tr, "%.1fB", absVal / 1_000.0)
        absVal >= 100.0 -> "${absVal.toInt()}"
        absVal == absVal.toLong().toDouble() -> "${absVal.toLong()}"
        else -> String.format(tr, "%.0f", absVal)
    }
}
