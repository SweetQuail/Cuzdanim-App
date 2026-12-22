package com.example.data

import com.example.util.formatFullMonthLabel
import com.example.util.isInMonth
import java.util.Calendar
import java.util.concurrent.TimeUnit
import kotlin.math.max
import kotlin.math.roundToInt

data class SubscriptionCostItem(
    val rule: RecurringRuleRecord,
    val monthlyEquivalent: Double,
    val yearlyEquivalent: Double,
    val daysUntilNext: Int?,
)

data class InstallmentPlanSummary(
    val groupId: String,
    val nextInstallment: TransactionRecord,
    val totalCount: Int,
    val remainingCount: Int,
    val nextIndex: Int,
    val remainingAmount: Double,
    val accountName: String,
    val daysUntilNext: Int,
)

data class SubscriptionAnalytics(
    val activeCount: Int,
    val pausedCount: Int,
    val monthlyExpenseTotal: Double,
    val yearlyExpenseTotal: Double,
    val monthlyIncomeTotal: Double,
    val yearlyIncomeTotal: Double,
    val netMonthly: Double,
    val netYearly: Double,
    val expenseByCategory: List<Pair<String, Double>>,
    val upcomingRenewals: List<SubscriptionCostItem>,
    val allActiveItems: List<SubscriptionCostItem>,
    val installments: List<InstallmentPlanSummary> = emptyList(),
)

data class SpendingTrendForecast(
    val year: Int,
    val month: Int,
    val monthLabel: String,
    val dayOfMonth: Int,
    val daysInMonth: Int,
    val spentSoFar: Double,
    val dailyAverage: Double,
    val projectedMonthEnd: Double,
    val lastMonthTotal: Double,
    val lastMonthSameDayPace: Double,
    val deltaVsLastMonthAmount: Double,
    val deltaVsLastMonthPercent: Double?,
    val monthlyBudget: Double,
    val projectedVsBudgetDelta: Double?,
    val budgetWillExceed: Boolean,
    val isEarlyMonth: Boolean,
)

data class ReportCategoryRow(
    val category: String,
    val amount: Double,
    val count: Int,
    val sharePercent: Double,
)

data class MonthlyReportSummary(
    val year: Int,
    val month: Int,
    val monthLabel: String,
    val prevMonthLabel: String,
    val income: Double,
    val expense: Double,
    val net: Double,
    val prevIncome: Double,
    val prevExpense: Double,
    val prevNet: Double,
    val incomeDeltaPercent: Double?,
    val expenseDeltaPercent: Double?,
    val netDeltaPercent: Double?,
    val expenseByCategory: List<ReportCategoryRow>,
    val incomeByCategory: List<ReportCategoryRow>,
    val transactions: List<TransactionRecord>,
    val currency: CurrencyOption,
    val exchangeRates: ExchangeRates,
)

fun monthlyFactorForRule(rule: RecurringRuleRecord): Double {
    val step = (rule.customIntervalValue ?: 1).coerceIn(1, 365).toDouble()
    return when (rule.parsedPeriod) {
        RecurrencePeriod.NONE -> 0.0
        RecurrencePeriod.DAILY -> 30.4375
        RecurrencePeriod.WEEKLY -> 52.0 / 12.0
        RecurrencePeriod.MONTHLY -> 1.0
        RecurrencePeriod.YEARLY -> 1.0 / 12.0
        RecurrencePeriod.CUSTOM -> when (rule.parsedCustomUnit) {
            RecurrenceUnit.DAY -> 30.4375 / step
            RecurrenceUnit.WEEK -> (52.0 / 12.0) / step
            RecurrenceUnit.MONTH -> 1.0 / step
            RecurrenceUnit.YEAR -> (1.0 / 12.0) / step
        }
    }
}

fun computeCreditCardInstallments(
    transactions: List<TransactionRecord>,
    nowMillis: Long = System.currentTimeMillis(),
): List<InstallmentPlanSummary> {
    if (transactions.isEmpty()) return emptyList()
    val todayStart = Calendar.getInstance().apply {
        timeInMillis = nowMillis
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    return transactions
        .filter { tx ->
            !tx.installmentGroupId.isNullOrBlank() &&
                (tx.installmentCount ?: 0) > 1 &&
                tx.parsedType == TransactionType.EXPENSE
        }
        .groupBy { it.installmentGroupId!! }
        .mapNotNull { (groupId, groupRows) ->
            val upcoming = groupRows
                .filter { it.effectiveDate.toDate().time > nowMillis }
                .sortedWith(
                    compareBy<TransactionRecord> { it.effectiveDate.toDate().time }
                        .thenBy { it.installmentIndex ?: Int.MAX_VALUE }
                )
            val next = upcoming.firstOrNull() ?: return@mapNotNull null
            val totalCount = groupRows
                .maxOfOrNull { it.installmentCount ?: 0 }
                ?.coerceAtLeast(groupRows.size)
                ?: groupRows.size
            val nextIdx = next.installmentIndex ?: ((totalCount - upcoming.size) + 1)
            val nextStart = Calendar.getInstance().apply {
                time = next.effectiveDate.toDate()
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
            InstallmentPlanSummary(
                groupId = groupId,
                nextInstallment = next,
                totalCount = totalCount,
                remainingCount = upcoming.size,
                nextIndex = nextIdx,
                remainingAmount = upcoming.sumOf { it.amount },
                accountName = next.accountName?.takeIf { it.isNotBlank() } ?: next.paymentMethod,
                daysUntilNext = TimeUnit.MILLISECONDS.toDays(nextStart - todayStart).toInt().coerceAtLeast(0),
            )
        }
        .sortedBy { it.nextInstallment.effectiveDate.toDate().time }
}

fun computeSubscriptionAnalytics(
    rules: List<RecurringRuleRecord>,
    currency: CurrencyOption,
    exchangeRates: ExchangeRates,
    nowMillis: Long = System.currentTimeMillis(),
    transactions: List<TransactionRecord> = emptyList(),
): SubscriptionAnalytics {
    val activeRules = rules.filter { it.isActive }
    val pausedCount = rules.size - activeRules.size

    val todayStart = Calendar.getInstance().apply {
        timeInMillis = nowMillis
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    val items = activeRules.map { rule ->
        val convertedAmount = exchangeRates.convert(rule.amount, rule.parsedCurrency, currency)
        val factor = monthlyFactorForRule(rule)
        val monthlyEq = convertedAmount * factor
        val yearlyEq = monthlyEq * 12.0
        val daysUntil = rule.nextRunAt?.let { nextTs ->
            val targetStart = Calendar.getInstance().apply {
                time = nextTs.toDate()
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
            TimeUnit.MILLISECONDS.toDays(targetStart - todayStart).toInt()
        }
        SubscriptionCostItem(
            rule = rule,
            monthlyEquivalent = monthlyEq,
            yearlyEquivalent = yearlyEq,
            daysUntilNext = daysUntil,
        )
    }

    val expenseItems = items.filter { it.rule.parsedType == TransactionType.EXPENSE }
    val incomeItems = items.filter { it.rule.parsedType == TransactionType.INCOME }

    val monthlyExpense = expenseItems.sumOf { it.monthlyEquivalent }
    val monthlyIncome = incomeItems.sumOf { it.monthlyEquivalent }

    val expenseByCategory = expenseItems
        .groupBy { it.rule.category.ifBlank { "Diğer" } }
        .mapValues { (_, list) -> list.sumOf { it.monthlyEquivalent } }
        .entries
        .sortedByDescending { it.value }
        .map { it.key to it.value }

    val upcoming = items
        .filter { it.rule.nextRunAt != null }
        .sortedBy { it.rule.nextRunAt!!.toDate().time }

    val installmentPlans = computeCreditCardInstallments(transactions, nowMillis)

    return SubscriptionAnalytics(
        activeCount = activeRules.size,
        pausedCount = pausedCount,
        monthlyExpenseTotal = monthlyExpense,
        yearlyExpenseTotal = monthlyExpense * 12.0,
        monthlyIncomeTotal = monthlyIncome,
        yearlyIncomeTotal = monthlyIncome * 12.0,
        netMonthly = monthlyIncome - monthlyExpense,
        netYearly = (monthlyIncome - monthlyExpense) * 12.0,
        expenseByCategory = expenseByCategory,
        upcomingRenewals = upcoming,
        allActiveItems = items.sortedByDescending { it.yearlyEquivalent },
        installments = installmentPlans,
    )
}

fun computeSpendingTrendForecast(
    records: List<TransactionRecord>,
    currency: CurrencyOption,
    exchangeRates: ExchangeRates,
    monthlyBudget: Double,
    now: Calendar = Calendar.getInstance(),
): SpendingTrendForecast {
    val year = now.get(Calendar.YEAR)
    val month = now.get(Calendar.MONTH)
    val dayOfMonth = now.get(Calendar.DAY_OF_MONTH).coerceAtLeast(1)
    val daysInMonth = now.getActualMaximum(Calendar.DAY_OF_MONTH).coerceAtLeast(28)

    val prevCal = (now.clone() as Calendar).apply { add(Calendar.MONTH, -1) }
    val prevYear = prevCal.get(Calendar.YEAR)
    val prevMonth = prevCal.get(Calendar.MONTH)
    val prevDaysInMonth = prevCal.getActualMaximum(Calendar.DAY_OF_MONTH).coerceAtLeast(28)

    val cashExpenses = records.filter { it.isCashExpense && !it.isBistAsset }

    val spentSoFar = cashExpenses
        .filter { isInMonth(it.effectiveDate, year, month) }
        .sumOf { exchangeRates.convert(it.amount, it.parsedCurrency, currency) }

    val lastMonthTotal = cashExpenses
        .filter { isInMonth(it.effectiveDate, prevYear, prevMonth) }
        .sumOf { exchangeRates.convert(it.amount, it.parsedCurrency, currency) }

    val dailyAverage = spentSoFar / dayOfMonth.toDouble()
    val projectedMonthEnd = dailyAverage * daysInMonth.toDouble()
    val lastMonthSameDayPace = (lastMonthTotal / prevDaysInMonth.toDouble()) * dayOfMonth.toDouble()

    val deltaAmount = projectedMonthEnd - lastMonthTotal
    val deltaPercent = if (lastMonthTotal > 0.01) {
        ((projectedMonthEnd - lastMonthTotal) / lastMonthTotal) * 100.0
    } else {
        null
    }

    val budgetDelta = if (monthlyBudget > 0.0) projectedMonthEnd - monthlyBudget else null
    val willExceed = monthlyBudget > 0.0 && projectedMonthEnd > monthlyBudget

    return SpendingTrendForecast(
        year = year,
        month = month,
        monthLabel = formatFullMonthLabel(year, month),
        dayOfMonth = dayOfMonth,
        daysInMonth = daysInMonth,
        spentSoFar = spentSoFar,
        dailyAverage = dailyAverage,
        projectedMonthEnd = projectedMonthEnd,
        lastMonthTotal = lastMonthTotal,
        lastMonthSameDayPace = lastMonthSameDayPace,
        deltaVsLastMonthAmount = deltaAmount,
        deltaVsLastMonthPercent = deltaPercent,
        monthlyBudget = monthlyBudget,
        projectedVsBudgetDelta = budgetDelta,
        budgetWillExceed = willExceed,
        isEarlyMonth = dayOfMonth < 3,
    )
}

fun computeMonthlyReportSummary(
    records: List<TransactionRecord>,
    year: Int,
    month: Int,
    currency: CurrencyOption,
    exchangeRates: ExchangeRates,
): MonthlyReportSummary {
    val prevCal = Calendar.getInstance().apply {
        set(Calendar.YEAR, year)
        set(Calendar.MONTH, month)
        set(Calendar.DAY_OF_MONTH, 1)
        add(Calendar.MONTH, -1)
    }
    val prevYear = prevCal.get(Calendar.YEAR)
    val prevMonth = prevCal.get(Calendar.MONTH)

    val monthRecords = records
        .filter { isInMonth(it.effectiveDate, year, month) }
        .sortedByDescending { it.effectiveDate.toDate().time }

    val nonTransferMonth = monthRecords.filter { it.parsedType != TransactionType.TRANSFER && !it.isBistAsset }
    val nonTransferPrev = records.filter {
        it.parsedType != TransactionType.TRANSFER && !it.isBistAsset && isInMonth(it.effectiveDate, prevYear, prevMonth)
    }

    val income = nonTransferMonth
        .filter { it.isCashIncome }
        .sumOf { exchangeRates.convert(it.amount, it.parsedCurrency, currency) }
    val expense = nonTransferMonth
        .filter { it.isCashExpense }
        .sumOf { exchangeRates.convert(it.amount, it.parsedCurrency, currency) }
    val net = income - expense

    val prevIncome = nonTransferPrev
        .filter { it.isCashIncome }
        .sumOf { exchangeRates.convert(it.amount, it.parsedCurrency, currency) }
    val prevExpense = nonTransferPrev
        .filter { it.isCashExpense }
        .sumOf { exchangeRates.convert(it.amount, it.parsedCurrency, currency) }
    val prevNet = prevIncome - prevExpense

    fun pctDelta(current: Double, previous: Double): Double? {
        if (kotlin.math.abs(previous) < 0.01) return null
        return ((current - previous) / kotlin.math.abs(previous)) * 100.0
    }

    fun groupRows(items: List<TransactionRecord>, total: Double): List<ReportCategoryRow> {
        val denom = max(total, 0.0001)
        return items
            .groupBy { it.category.ifBlank { "Diğer" } }
            .map { (cat, list) ->
                val sum = list.sumOf { exchangeRates.convert(it.amount, it.parsedCurrency, currency) }
                ReportCategoryRow(
                    category = cat,
                    amount = sum,
                    count = list.size,
                    sharePercent = if (total > 0.0) (sum / denom) * 100.0 else 0.0,
                )
            }
            .sortedByDescending { it.amount }
    }

    return MonthlyReportSummary(
        year = year,
        month = month,
        monthLabel = formatFullMonthLabel(year, month),
        prevMonthLabel = "Önceki Ay",
        income = income,
        expense = expense,
        net = net,
        prevIncome = prevIncome,
        prevExpense = prevExpense,
        prevNet = prevNet,
        incomeDeltaPercent = pctDelta(income, prevIncome),
        expenseDeltaPercent = pctDelta(expense, prevExpense),
        netDeltaPercent = pctDelta(net, prevNet),
        expenseByCategory = groupRows(nonTransferMonth.filter { it.isCashExpense }, expense),
        incomeByCategory = groupRows(nonTransferMonth.filter { it.isCashIncome }, income),
        transactions = monthRecords,
        currency = currency,
        exchangeRates = exchangeRates,
    )
}

fun formatSignedPercent(value: Double): String {
    val rounded = value.roundToInt()
    return if (rounded > 0) "+%$rounded" else "%$rounded"
}
