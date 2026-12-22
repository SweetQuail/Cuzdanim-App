package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CurrencyOption
import com.example.data.CustomCategory
import com.example.data.ExchangeRates
import com.example.data.LedgerDefaults
import com.example.data.MonthlyReportSummary
import com.example.data.PaymentMethod
import com.example.data.TransactionRecord
import com.example.data.TransactionType
import com.example.data.UiState
import com.example.data.computeMonthlyReportSummary
import com.example.data.computeSpendingTrendForecast
import com.example.ui.PeriodFilter
import com.example.ui.components.EmptyLedgerState
import com.example.ui.components.MonthlyReportExportCard
import com.example.ui.components.SpendingTrendCard
import com.example.ui.theme.ChartPalette
import com.example.ui.theme.LedgerTheme
import com.example.util.formatCompactAmount
import com.example.util.formatCurrency
import com.example.util.formatMonthLabel
import com.example.util.isInMonth
import java.util.Calendar
import kotlin.math.abs

private enum class AnalyticsScope {
    NET_ALL,
    EXPENSE,
    INCOME,
}

private data class MonthCashflow(
    val label: String,
    val income: Double,
    val expense: Double,
)

@Composable
fun AnalyticsScreen(
    transactionsState: UiState<List<TransactionRecord>>,
    currency: CurrencyOption,
    exchangeRates: ExchangeRates,
    customCategories: List<CustomCategory>,
    categoryBudgets: Map<String, Double> = emptyMap(),
    monthlyBudget: Double = 0.0,
    onExportMonthlyPdf: (MonthlyReportSummary) -> Unit = {},
    onExportMonthlyExcel: (MonthlyReportSummary) -> Unit = {},
    showHeader: Boolean = true,
    hasMoreTransactions: Boolean = false,
    isLoadingMoreTransactions: Boolean = false,
    onLoadMoreTransactions: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var scopeFilter by remember { mutableStateOf(AnalyticsScope.NET_ALL) }
    var period by remember { mutableStateOf(PeriodFilter.THIS_MONTH) }
    var reportMonthOffset by remember { mutableStateOf(0) }

    when (transactionsState) {
        is UiState.Loading -> {
            Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator()
            }
        }

        is UiState.Error -> {
            Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                EmptyLedgerState(
                    title = "Bağlantı Sorunu",
                    subtitle = transactionsState.message,
                    showIllustration = false,
                )
            }
        }

        is UiState.Success -> {
            val allRecords = remember(transactionsState.data) {
                transactionsState.data.filter { it.parsedType != TransactionType.TRANSFER && !it.isBistAsset }
            }
            val scopedRecords = remember(allRecords, period) {
                val now = Calendar.getInstance()
                when (period) {
                    PeriodFilter.THIS_MONTH -> allRecords.filter {
                        isInMonth(it.effectiveDate, now.get(Calendar.YEAR), now.get(Calendar.MONTH))
                    }
                    PeriodFilter.LAST_MONTH -> {
                        now.add(Calendar.MONTH, -1)
                        allRecords.filter {
                            isInMonth(it.effectiveDate, now.get(Calendar.YEAR), now.get(Calendar.MONTH))
                        }
                    }
                    PeriodFilter.ALL_TIME -> allRecords
                }
            }

            val periodIncome = remember(scopedRecords, currency, exchangeRates) {
                scopedRecords
                    .filter { it.isCashIncome }
                    .sumOf { exchangeRates.convert(it.amount, it.parsedCurrency, currency) }
            }
            val periodExpense = remember(scopedRecords, currency, exchangeRates) {
                scopedRecords
                    .filter { it.isCashExpense }
                    .sumOf { exchangeRates.convert(it.amount, it.parsedCurrency, currency) }
            }
            val periodNet = periodIncome - periodExpense

            val filteredRecords = remember(scopedRecords, scopeFilter) {
                when (scopeFilter) {
                    AnalyticsScope.NET_ALL -> scopedRecords
                    AnalyticsScope.EXPENSE -> scopedRecords.filter { it.isCashExpense }
                    AnalyticsScope.INCOME -> scopedRecords.filter { it.isCashIncome }
                }
            }
            val signedAmountForScope: (TransactionRecord) -> Double = { rec ->
                val converted = exchangeRates.convert(rec.amount, rec.parsedCurrency, currency)
                when (scopeFilter) {
                    AnalyticsScope.NET_ALL -> if (rec.isCashIncome) converted else -converted
                    AnalyticsScope.EXPENSE, AnalyticsScope.INCOME -> converted
                }
            }
            val centerTotal = when (scopeFilter) {
                AnalyticsScope.NET_ALL -> periodNet
                AnalyticsScope.EXPENSE -> periodExpense
                AnalyticsScope.INCOME -> periodIncome
            }
            val byCategory = remember(filteredRecords, scopeFilter, currency, exchangeRates) {
                filteredRecords
                    .groupBy { it.category }
                    .mapValues { (_, items) -> items.sumOf { signedAmountForScope(it) } }
                    .entries
                    .sortedByDescending { abs(it.value) }
            }
            val categoryMagSum = remember(byCategory) {
                byCategory.sumOf { abs(it.value) }.coerceAtLeast(1.0)
            }
            val byPayment = remember(filteredRecords, scopeFilter, currency, exchangeRates) {
                filteredRecords
                    .groupBy { it.paymentMethod }
                    .mapValues { (_, items) -> items.sumOf { signedAmountForScope(it) } }
                    .entries
                    .sortedByDescending { abs(it.value) }
            }
            val paymentMagSum = remember(byPayment) {
                byPayment.sumOf { abs(it.value) }.coerceAtLeast(1.0)
            }
            val byMerchant = remember(filteredRecords, scopeFilter, currency, exchangeRates) {
                filteredRecords
                    .groupBy { it.merchant.trim().ifEmpty { it.category } }
                    .mapValues { (_, items) -> items.sumOf { signedAmountForScope(it) } to items.size }
                    .entries
                    .sortedByDescending { abs(it.value.first) }
                    .take(6)
            }
            val sixMonthCashflow = remember(allRecords, currency, exchangeRates) {
                val cal = Calendar.getInstance()
                (5 downTo 0).map { offset ->
                    val target = (cal.clone() as Calendar).apply { add(Calendar.MONTH, -offset) }
                    val y = target.get(Calendar.YEAR)
                    val m = target.get(Calendar.MONTH)
                    val recs = allRecords.filter { isInMonth(it.effectiveDate, y, m) }
                    MonthCashflow(
                        label = formatMonthLabel(y, m),
                        income = recs
                            .filter { it.isCashIncome }
                            .sumOf { exchangeRates.convert(it.amount, it.parsedCurrency, currency) },
                        expense = recs
                            .filter { it.isCashExpense }
                            .sumOf { exchangeRates.convert(it.amount, it.parsedCurrency, currency) },
                    )
                }
            }

            val trendForecast = remember(transactionsState.data, currency, exchangeRates, monthlyBudget) {
                computeSpendingTrendForecast(
                    records = transactionsState.data,
                    currency = currency,
                    exchangeRates = exchangeRates,
                    monthlyBudget = monthlyBudget,
                )
            }
            val reportTargetCal = remember(reportMonthOffset) {
                Calendar.getInstance().apply { add(Calendar.MONTH, reportMonthOffset) }
            }
            val reportSummary = remember(transactionsState.data, reportTargetCal, currency, exchangeRates) {
                computeMonthlyReportSummary(
                    records = transactionsState.data,
                    year = reportTargetCal.get(Calendar.YEAR),
                    month = reportTargetCal.get(Calendar.MONTH),
                    currency = currency,
                    exchangeRates = exchangeRates,
                )
            }

            BoxWithConstraints(
                modifier = modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter,
            ) {
                val isWide = maxWidth >= 840.dp

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = if (isWide) 1280.dp else 760.dp),
                    contentPadding = PaddingValues(
                        start = if (isWide) 24.dp else 16.dp,
                        end = if (isWide) 24.dp else 16.dp,
                        top = 12.dp,
                        bottom = if (isWide) 28.dp else 104.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    if (showHeader) {
                        item {
                            Text(
                                text = stringResource(R.string.nav_analytics),
                                style = MaterialTheme.typography.headlineLarge,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                        }
                    }

                    // Filter chips (side-by-side on wide tablet screens)
                    item {
                        if (isWide) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilterChip(
                                        selected = scopeFilter == AnalyticsScope.NET_ALL,
                                        onClick = { scopeFilter = AnalyticsScope.NET_ALL },
                                        label = { Text(stringResource(R.string.label_net_all)) },
                                        shape = RoundedCornerShape(12.dp),
                                    )
                                    FilterChip(
                                        selected = scopeFilter == AnalyticsScope.EXPENSE,
                                        onClick = { scopeFilter = AnalyticsScope.EXPENSE },
                                        label = { Text(stringResource(R.string.label_expense)) },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = LedgerTheme.extended.expenseContainer,
                                            selectedLabelColor = LedgerTheme.extended.onExpenseContainer,
                                        ),
                                    )
                                    FilterChip(
                                        selected = scopeFilter == AnalyticsScope.INCOME,
                                        onClick = { scopeFilter = AnalyticsScope.INCOME },
                                        label = { Text(stringResource(R.string.label_income)) },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = LedgerTheme.extended.incomeContainer,
                                            selectedLabelColor = LedgerTheme.extended.onIncomeContainer,
                                        ),
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    PeriodFilter.entries.forEach { p ->
                                        FilterChip(
                                            selected = period == p,
                                            onClick = { period = p },
                                            label = { Text(p.label) },
                                            shape = RoundedCornerShape(12.dp),
                                        )
                                    }
                                }
                            }
                        } else {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    FilterChip(
                                        selected = scopeFilter == AnalyticsScope.NET_ALL,
                                        onClick = { scopeFilter = AnalyticsScope.NET_ALL },
                                        label = { Text(stringResource(R.string.label_net_all)) },
                                        shape = RoundedCornerShape(12.dp),
                                    )
                                    FilterChip(
                                        selected = scopeFilter == AnalyticsScope.EXPENSE,
                                        onClick = { scopeFilter = AnalyticsScope.EXPENSE },
                                        label = { Text(stringResource(R.string.label_expense)) },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = LedgerTheme.extended.expenseContainer,
                                            selectedLabelColor = LedgerTheme.extended.onExpenseContainer,
                                        ),
                                    )
                                    FilterChip(
                                        selected = scopeFilter == AnalyticsScope.INCOME,
                                        onClick = { scopeFilter = AnalyticsScope.INCOME },
                                        label = { Text(stringResource(R.string.label_income)) },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = LedgerTheme.extended.incomeContainer,
                                            selectedLabelColor = LedgerTheme.extended.onIncomeContainer,
                                        ),
                                    )
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    PeriodFilter.entries.forEach { p ->
                                        FilterChip(
                                            selected = period == p,
                                            onClick = { period = p },
                                            label = { Text(p.label) },
                                            shape = RoundedCornerShape(12.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (scopeFilter == AnalyticsScope.NET_ALL && scopedRecords.isNotEmpty()) {
                        item {
                            NetSummaryCard(
                                income = periodIncome,
                                expense = periodExpense,
                                net = periodNet,
                                currency = currency,
                            )
                        }
                    }

                    val showTrend = period == PeriodFilter.THIS_MONTH && scopeFilter != AnalyticsScope.INCOME && allRecords.isNotEmpty()

                    if (isWide) {
                        item(key = "analytics_insights_report_row") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(18.dp),
                            ) {
                                if (showTrend) {
                                    Box(modifier = Modifier.weight(1f)) {
                                        SpendingTrendCard(
                                            forecast = trendForecast,
                                            currency = currency,
                                        )
                                    }
                                }
                                Box(modifier = Modifier.weight(1f)) {
                                    MonthlyReportExportCard(
                                        summary = reportSummary,
                                        currency = currency,
                                        canGoNextMonth = reportMonthOffset < 0,
                                        onPrevMonth = { reportMonthOffset -= 1 },
                                        onNextMonth = { if (reportMonthOffset < 0) reportMonthOffset += 1 },
                                        onExportPdf = { onExportMonthlyPdf(reportSummary) },
                                        onExportExcel = { onExportMonthlyExcel(reportSummary) },
                                    )
                                }
                            }
                        }
                    } else {
                        if (showTrend) {
                            item(key = "analytics_trend_forecast") {
                                SpendingTrendCard(
                                    forecast = trendForecast,
                                    currency = currency,
                                )
                            }
                        }
                        item(key = "analytics_monthly_report_export") {
                            MonthlyReportExportCard(
                                summary = reportSummary,
                                currency = currency,
                                canGoNextMonth = reportMonthOffset < 0,
                                onPrevMonth = { reportMonthOffset -= 1 },
                                onNextMonth = { if (reportMonthOffset < 0) reportMonthOffset += 1 },
                                onExportPdf = { onExportMonthlyPdf(reportSummary) },
                                onExportExcel = { onExportMonthlyExcel(reportSummary) },
                            )
                        }
                    }

                    if (filteredRecords.isEmpty()) {
                        item {
                            EmptyLedgerState(
                                title = "Bu dönemde veri yok",
                                subtitle = "Farklı bir dönem seçin veya yeni gelir/gider kaydı ekleyin.",
                            )
                        }
                    } else if (isWide) {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(18.dp),
                            ) {
                                CategoryDonutCard(
                                    byCategory = byCategory,
                                    totalMag = categoryMagSum,
                                    centerValue = centerTotal,
                                    scope = scopeFilter,
                                    currency = currency,
                                    customCategories = customCategories,
                                    categoryBudgets = if (period == PeriodFilter.THIS_MONTH && scopeFilter != AnalyticsScope.INCOME) categoryBudgets else emptyMap(),
                                    modifier = Modifier.weight(1f),
                                )
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(18.dp),
                                ) {
                                    PaymentBreakdownCard(
                                        byPayment = byPayment,
                                        totalMag = paymentMagSum,
                                        currency = currency,
                                    )
                                    TopMerchantsCard(
                                        byMerchant = byMerchant,
                                        currency = currency,
                                        scope = scopeFilter,
                                    )
                                }
                            }
                        }
                    } else {
                        item {
                            CategoryDonutCard(
                                byCategory = byCategory,
                                totalMag = categoryMagSum,
                                centerValue = centerTotal,
                                scope = scopeFilter,
                                currency = currency,
                                customCategories = customCategories,
                                categoryBudgets = if (period == PeriodFilter.THIS_MONTH && scopeFilter != AnalyticsScope.INCOME) categoryBudgets else emptyMap(),
                            )
                        }
                        item {
                            PaymentBreakdownCard(
                                byPayment = byPayment,
                                totalMag = paymentMagSum,
                                currency = currency,
                            )
                        }
                        item {
                            TopMerchantsCard(
                                byMerchant = byMerchant,
                                currency = currency,
                                scope = scopeFilter,
                            )
                        }
                    }

                    if (allRecords.isNotEmpty()) {
                        item {
                            MonthlyCashflowCard(
                                months = sixMonthCashflow,
                                currency = currency,
                            )
                        }
                    }

                    if (hasMoreTransactions) {
                        item(key = "analytics_load_more") {
                            OutlinedButton(
                                onClick = onLoadMoreTransactions,
                                enabled = !isLoadingMoreTransactions,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("analytics_load_more_button"),
                            ) {
                                if (isLoadingMoreTransactions) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                }
                                Text(stringResource(R.string.action_load_older_records))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NetSummaryCard(
    income: Double,
    expense: Double,
    net: Double,
    currency: CurrencyOption,
) {
    val extended = LedgerTheme.extended
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp)),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SummaryStatBlock(
                label = "Gelir",
                value = "+${formatCurrency(income, currency)}",
                color = extended.income,
                modifier = Modifier.weight(1f),
            )
            SummaryStatBlock(
                label = "Gider",
                value = "-${formatCurrency(expense, currency)}",
                color = extended.expense,
                modifier = Modifier.weight(1f),
            )
            SummaryStatBlock(
                label = "Net",
                value = formatCurrency(net, currency),
                color = if (net >= 0) extended.income else extended.expense,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun SummaryStatBlock(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                color = color,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun CategoryDonutCard(
    byCategory: List<Map.Entry<String, Double>>,
    totalMag: Double,
    centerValue: Double,
    scope: AnalyticsScope,
    currency: CurrencyOption,
    customCategories: List<CustomCategory>,
    categoryBudgets: Map<String, Double> = emptyMap(),
    modifier: Modifier = Modifier,
) {
    val extended = LedgerTheme.extended
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp)),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(
                text = stringResource(R.string.label_category_summary),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(modifier = Modifier.height(16.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(190.dp),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.size(176.dp)) {
                    val strokeWidth = 26.dp.toPx()
                    val diameter = size.minDimension - strokeWidth
                    val topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)
                    drawArc(
                        color = trackColor,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = Size(diameter, diameter),
                        style = Stroke(width = strokeWidth),
                    )
                    var startAngle = -90f
                    byCategory.forEachIndexed { index, entry ->
                        val sweep = if (totalMag > 0) ((abs(entry.value) / totalMag) * 360f).toFloat() else 0f
                        if (sweep > 0.5f) {
                            drawArc(
                                color = ChartPalette[index % ChartPalette.size],
                                startAngle = startAngle,
                                sweepAngle = (sweep - 2f).coerceAtLeast(1f),
                                useCenter = false,
                                topLeft = topLeft,
                                size = Size(diameter, diameter),
                                style = Stroke(width = strokeWidth, cap = StrokeCap.Butt),
                            )
                            startAngle += sweep
                        }
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = when (scope) {
                            AnalyticsScope.NET_ALL -> "Net Durum"
                            AnalyticsScope.EXPENSE -> "Toplam Gider"
                            AnalyticsScope.INCOME -> "Toplam Gelir"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = formatCompactAmount(centerValue, currency),
                        style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                byCategory.forEachIndexed { index, entry ->
                    val color = ChartPalette[index % ChartPalette.size]
                    val pct = if (totalMag > 0) ((abs(entry.value) / totalMag) * 100).toInt() else 0
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(color),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Icon(
                            imageVector = LedgerDefaults.iconForCategoryName(entry.key, customCategories),
                            contentDescription = null,
                            tint = color,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = entry.key,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = formatCurrency(entry.value, currency),
                            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "%$pct",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    val limit = categoryBudgets[entry.key]?.takeIf { it > 0.0 }
                    if (limit != null && entry.value < 0.0 || (limit != null && scope == AnalyticsScope.EXPENSE)) {
                        val spentAbs = abs(entry.value)
                        val ratio = spentAbs / limit
                        val ratioPct = (ratio * 100).toInt()
                        val isExceeded = ratio >= 1.0
                        val isWarning = !isExceeded && ratio >= 0.8
                        val barColor = when {
                            isExceeded -> extended.expense
                            isWarning -> extended.accentGold
                            else -> MaterialTheme.colorScheme.primary
                        }
                        val animatedRatio by animateFloatAsState(
                            targetValue = ratio.toFloat().coerceIn(0f, 1f),
                            animationSpec = tween(durationMillis = 480),
                            label = "analytics_budget_${entry.key}",
                        )
                        Column(
                            modifier = Modifier.padding(start = 20.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp),
                        ) {
                            LinearProgressIndicator(
                                progress = { animatedRatio },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(50)),
                                color = barColor,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                strokeCap = StrokeCap.Round,
                            )
                            Text(
                                text = when {
                                    isExceeded -> "Limit aşıldı • ${formatCurrency(spentAbs, currency)} / ${formatCurrency(limit, currency)} (%$ratioPct)"
                                    isWarning -> "Limitin %$ratioPct'i doldu • ${formatCurrency(limit, currency)}"
                                    else -> "Limit: ${formatCurrency(spentAbs, currency)} / ${formatCurrency(limit, currency)}"
                                },
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = if (isExceeded) extended.expense else if (isWarning) extended.onGoldContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = if (isExceeded || isWarning) FontWeight.SemiBold else FontWeight.Normal,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PaymentBreakdownCard(
    byPayment: List<Map.Entry<String, Double>>,
    totalMag: Double,
    currency: CurrencyOption,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp)),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.label_payment_breakdown),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            byPayment.forEachIndexed { index, entry ->
                val method = PaymentMethod.fromLabel(entry.key)
                val fraction = if (totalMag > 0) (abs(entry.value) / totalMag).toFloat() else 0f
                val color = ChartPalette[index % ChartPalette.size]
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = method.icon,
                            contentDescription = null,
                            tint = color,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = entry.key,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            text = "${formatCurrency(entry.value, currency)}  (%${(fraction * 100).toInt()})",
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    val animatedPayFrac by animateFloatAsState(
                        targetValue = fraction.coerceIn(0f, 1f),
                        animationSpec = tween(durationMillis = 480),
                        label = "pay_frac_${entry.key}",
                    )
                    LinearProgressIndicator(
                        progress = { animatedPayFrac },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(50)),
                        color = color,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        strokeCap = StrokeCap.Round,
                    )
                }
            }
        }
    }
}

@Composable
private fun TopMerchantsCard(
    byMerchant: List<Map.Entry<String, Pair<Double, Int>>>,
    currency: CurrencyOption,
    scope: AnalyticsScope,
) {
    val extended = LedgerTheme.extended
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp)),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringResource(R.string.label_top_merchants),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            byMerchant.forEach { (merchant, data) ->
                val (sum, count) = data
                val accent = when (scope) {
                    AnalyticsScope.EXPENSE -> extended.expense
                    AnalyticsScope.INCOME -> extended.income
                    AnalyticsScope.NET_ALL -> if (sum >= 0) extended.income else extended.expense
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Storefront,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = merchant,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "$count işlem",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Text(
                        text = formatCurrency(sum, currency),
                        style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                        color = accent,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
private fun MonthlyCashflowCard(
    months: List<MonthCashflow>,
    currency: CurrencyOption,
) {
    val extended = LedgerTheme.extended
    val maxVal = months.maxOfOrNull { maxOf(it.income, it.expense) }?.coerceAtLeast(1.0) ?: 1.0

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp)),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.label_monthly_trend),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    LegendDot("Gelir", extended.income)
                    LegendDot("Gider", extended.expense)
                }
            }
            Spacer(modifier = Modifier.height(18.dp))

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp),
            ) {
                val groupWidth = size.width / months.size.coerceAtLeast(1)
                val barWidth = (groupWidth * 0.28f).coerceAtMost(28.dp.toPx())
                val gap = 4.dp.toPx()

                months.forEachIndexed { index, month ->
                    val centerX = groupWidth * index + groupWidth / 2f
                    val incomeH = ((month.income / maxVal) * (size.height - 8.dp.toPx())).toFloat()
                    val expenseH = ((month.expense / maxVal) * (size.height - 8.dp.toPx())).toFloat()

                    if (incomeH > 1f) {
                        drawRoundRect(
                            color = extended.income,
                            topLeft = Offset(centerX - barWidth - gap / 2f, size.height - incomeH),
                            size = Size(barWidth, incomeH),
                            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                        )
                    }
                    if (expenseH > 1f) {
                        drawRoundRect(
                            color = extended.expense,
                            topLeft = Offset(centerX + gap / 2f, size.height - expenseH),
                            size = Size(barWidth, expenseH),
                            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth()) {
                months.forEach { month ->
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = month.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            text = formatCompactAmount(month.income - month.expense, currency),
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color),
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
