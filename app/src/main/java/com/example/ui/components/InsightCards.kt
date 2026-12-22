package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CurrencyOption
import com.example.data.CustomCategory
import com.example.data.LedgerDefaults
import com.example.data.MonthlyReportSummary
import com.example.data.RecurringRuleRecord
import com.example.data.SpendingTrendForecast
import com.example.data.SubscriptionAnalytics
import com.example.data.TransactionRecord
import com.example.data.TransactionType
import com.example.data.formatSignedPercent
import com.example.ui.theme.LedgerTheme
import com.example.util.formatCurrency
import com.example.util.formatDateTime
import com.example.util.formatSignedAmount
import kotlin.math.abs

@Composable
fun SpendingTrendCard(
    forecast: SpendingTrendForecast,
    currency: CurrencyOption,
    compact: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val extended = LedgerTheme.extended
    val isIncreasing = (forecast.deltaVsLastMonthPercent ?: 0.0) > 2.0
    val isDecreasing = (forecast.deltaVsLastMonthPercent ?: 0.0) < -2.0
    val trendColor = when {
        isIncreasing -> extended.expense
        isDecreasing -> extended.income
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val trendBg = when {
        isIncreasing -> extended.expenseContainer
        isDecreasing -> extended.incomeContainer
        else -> MaterialTheme.colorScheme.surfaceVariant
    }

    val denom = maxOf(forecast.projectedMonthEnd, forecast.lastMonthTotal, forecast.monthlyBudget, 1.0)
    val spentFrac by animateFloatAsState(
        targetValue = (forecast.spentSoFar / denom).toFloat().coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 550),
        label = "trend_spent_frac",
    )
    val projectedFrac by animateFloatAsState(
        targetValue = (forecast.projectedMonthEnd / denom).toFloat().coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 650),
        label = "trend_projected_frac",
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp))
            .testTag("spending_trend_card"),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(trendBg),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = if (isDecreasing) {
                                Icons.AutoMirrored.Rounded.TrendingDown
                            } else {
                                Icons.AutoMirrored.Rounded.TrendingUp
                            },
                            contentDescription = null,
                            tint = trendColor,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Column {
                        Text(
                            text = "Harcama Trend Tahmini",
                            style = MaterialTheme.typography.titleMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${forecast.dayOfMonth}. gün / ${forecast.daysInMonth} gün • Günlük ort. ${formatCurrency(forecast.dailyAverage, currency)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                forecast.deltaVsLastMonthPercent?.let { pct ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = trendBg,
                    ) {
                        Text(
                            text = formatSignedPercent(pct),
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = trendColor,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .padding(12.dp),
                ) {
                    Text(
                        text = "Ay Sonu Tahmini",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = formatCurrency(forecast.projectedMonthEnd, currency),
                        style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .padding(12.dp),
                ) {
                    Text(
                        text = "Geçen Ay Toplam",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = formatCurrency(forecast.lastMonthTotal, currency),
                        style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Dual-layer bar: projected faint track + actual spent solid track
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(projectedFrac)
                        .height(10.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(trendColor.copy(alpha = 0.28f)),
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth(spentFrac)
                        .height(10.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(trendColor),
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            val deltaSummary = when {
                forecast.lastMonthTotal <= 0.01 -> "Karşılaştırma için geçen aya ait gider kaydı henüz yok."
                forecast.deltaVsLastMonthAmount > 0.5 -> "Bu hızla ay sonunda geçen aya göre ${formatCurrency(abs(forecast.deltaVsLastMonthAmount), currency)} fazla harcama bekleniyor."
                forecast.deltaVsLastMonthAmount < -0.5 -> "Bu hızla ay sonunda geçen aya göre ${formatCurrency(abs(forecast.deltaVsLastMonthAmount), currency)} tasarruf bekleniyor."
                else -> "Harcama hızınız geçen ay ile neredeyse aynı."
            }
            Text(
                text = deltaSummary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (!compact && forecast.budgetWillExceed && forecast.projectedVsBudgetDelta != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(extended.expenseContainer.copy(alpha = 0.7f))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        tint = extended.expense,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "Aylık hedefiniz ${formatCurrency(forecast.projectedVsBudgetDelta, currency)} aşılabilir.",
                        style = MaterialTheme.typography.labelMedium,
                        color = extended.onExpenseContainer,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
fun SubscriptionAnalyticsCard(
    analytics: SubscriptionAnalytics,
    currency: CurrencyOption,
    customCategories: List<CustomCategory>,
    onExecuteNow: ((RecurringRuleRecord) -> Unit)? = null,
    onPayInstallmentNow: ((TransactionRecord) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp))
            .testTag("subscription_analytics_card"),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Repeat,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Column {
                        Text(
                            text = "Tekrarlanan İşlemler ve Taksitler",
                            style = MaterialTheme.typography.titleMedium,
                        )
                        val subtitleParts = buildList {
                            if (analytics.activeCount > 0) {
                                add("${analytics.activeCount} aktif düzenli")
                            }
                            if (analytics.pausedCount > 0) {
                                add("${analytics.pausedCount} duraklatılmış")
                            }
                            if (analytics.installments.isNotEmpty()) {
                                add("${analytics.installments.size} taksit planı")
                            }
                        }
                        if (subtitleParts.isNotEmpty()) {
                            Text(
                                text = subtitleParts.joinToString(" • "),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            SubscriptionAnalyticsContent(
                analytics = analytics,
                currency = currency,
                customCategories = customCategories,
                onExecuteNow = onExecuteNow,
                onPayInstallmentNow = onPayInstallmentNow,
            )
        }
    }
}

@Composable
fun SubscriptionAnalyticsContent(
    analytics: SubscriptionAnalytics,
    currency: CurrencyOption,
    customCategories: List<CustomCategory>,
    onExecuteNow: ((RecurringRuleRecord) -> Unit)? = null,
    onPayInstallmentNow: ((TransactionRecord) -> Unit)? = null,
) {
    val extended = LedgerTheme.extended
    val expSign = if (abs(analytics.monthlyExpenseTotal) < 0.005) "" else "-"
    val yrSign = if (abs(analytics.yearlyExpenseTotal) < 0.005) "" else "-"
    val incSign = if (abs(analytics.monthlyIncomeTotal) < 0.005) "" else "+"

    Column {
        if (analytics.activeCount > 0) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                MiniMetricBox(
                    label = "Aylık Gider Yükü",
                    value = "$expSign${formatCurrency(analytics.monthlyExpenseTotal, currency)}",
                    color = extended.expense,
                    modifier = Modifier.weight(1f),
                )
                MiniMetricBox(
                    label = "Yıllık Maliyet",
                    value = "$yrSign${formatCurrency(analytics.yearlyExpenseTotal, currency)}",
                    color = extended.expense,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        if (analytics.monthlyIncomeTotal > 0.005) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                MiniMetricBox(
                    label = "Düzenli Aylık Gelir",
                    value = "$incSign${formatCurrency(analytics.monthlyIncomeTotal, currency)}",
                    color = extended.income,
                    modifier = Modifier.weight(1f),
                )
                MiniMetricBox(
                    label = "Yıllık Net Etki",
                    value = formatSignedAmount(
                        analytics.netYearly,
                        if (analytics.netYearly >= 0) TransactionType.INCOME else TransactionType.EXPENSE,
                        currency,
                    ),
                    color = if (analytics.netYearly >= 0) extended.income else extended.expense,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        if (analytics.upcomingRenewals.isNotEmpty()) {
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.CalendarMonth,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = "Yaklaşan Yenilemeler",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                analytics.upcomingRenewals.take(5).forEach { item ->
                    val isIncome = item.rule.parsedType == TransactionType.INCOME
                    val accent = if (isIncome) extended.income else extended.expense
                    val dayBadge = when {
                        item.daysUntilNext == null -> ""
                        item.daysUntilNext < 0 -> "Gecikti"
                        item.daysUntilNext == 0 -> "Bugün"
                        item.daysUntilNext == 1 -> "Yarın"
                        else -> "${item.daysUntilNext} gün"
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .padding(horizontal = 10.dp, vertical = 9.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = LedgerDefaults.iconForCategoryName(item.rule.category, customCategories),
                                contentDescription = item.rule.category,
                                tint = accent,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.rule.merchant.ifBlank { item.rule.category },
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = buildString {
                                        append(item.rule.displayPeriodLabel)
                                        item.rule.nextRunAt?.let {
                                            append(" • ")
                                            append(formatDateTime(it).substringBefore(","))
                                        }
                                        append(" • Yıllık ${formatCurrency(item.yearlyEquivalent, currency)}")
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = formatSignedAmount(item.rule.amount, item.rule.parsedType, item.rule.parsedCurrency),
                                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                    color = accent,
                                    fontWeight = FontWeight.Bold,
                                )
                                if (dayBadge.isNotEmpty()) {
                                    Text(
                                        text = dayBadge,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (item.daysUntilNext != null && item.daysUntilNext <= 1) {
                                            extended.expense
                                        } else {
                                            MaterialTheme.colorScheme.primary
                                        },
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }
                        }
                        if (onExecuteNow != null) {
                            OutlinedButton(
                                onClick = { onExecuteNow(item.rule) },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("recurring_execute_now_${item.rule.id}"),
                            ) {
                                Text(
                                    text = if (isIncome) "Sonraki Ödemeyi Al" else "Sonraki Ödemeyi Yap",
                                    color = accent,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }
            }
        }

        if (analytics.installments.isNotEmpty()) {
            if (analytics.activeCount > 0 || analytics.upcomingRenewals.isNotEmpty()) {
                Spacer(modifier = Modifier.height(14.dp))
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.CalendarMonth,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = "Kredi Kartı Taksitleri",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                analytics.installments.forEach { plan ->
                    val nextTx = plan.nextInstallment
                    val dateLabel = formatDateTime(nextTx.effectiveDate).substringBefore(",")
                    val dayBadge = when {
                        plan.daysUntilNext == 0 -> "Bugün"
                        plan.daysUntilNext == 1 -> "Yarın"
                        else -> "${plan.daysUntilNext} gün"
                    }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerLow)
                            .padding(horizontal = 10.dp, vertical = 9.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = LedgerDefaults.iconForCategoryName(nextTx.category, customCategories),
                                contentDescription = nextTx.category,
                                tint = extended.expense,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${nextTx.merchant.ifBlank { nextTx.category }} (${plan.nextIndex}/${plan.totalCount})",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${plan.accountName} • $dateLabel • Kalan: ${plan.remainingCount} taksit (${formatCurrency(plan.remainingAmount, nextTx.parsedCurrency)})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "-${formatCurrency(nextTx.amount, nextTx.parsedCurrency)}",
                                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                    color = extended.expense,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = dayBadge,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                        if (onPayInstallmentNow != null) {
                            OutlinedButton(
                                onClick = { onPayInstallmentNow(nextTx) },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("installment_pay_now_${plan.groupId}"),
                            ) {
                                Text(
                                    text = "Sonraki Taksiti Şimdi Öde",
                                    color = extended.expense,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MonthlyReportExportCard(
    summary: MonthlyReportSummary,
    currency: CurrencyOption,
    canGoNextMonth: Boolean,
    onPrevMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onExportPdf: () -> Unit,
    onExportExcel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LedgerTheme.extended
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp))
            .testTag("monthly_report_export_card"),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(MaterialTheme.colorScheme.secondaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Description,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Aylık Özet Raporu",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = "Grafikli PDF veya çok sayfalı Excel (.xlsx) paylaş",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Month Stepper
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLow)
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                IconButton(
                    onClick = onPrevMonth,
                    modifier = Modifier.testTag("report_prev_month"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = "Önceki ay",
                    )
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = summary.monthLabel,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "${summary.transactions.size} kayıt",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(
                    onClick = onNextMonth,
                    enabled = canGoNextMonth,
                    modifier = Modifier.testTag("report_next_month"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = "Sonraki ay",
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Previous-month comparison preview
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ComparisonChip(
                    label = "Gelir",
                    value = formatCurrency(summary.income, currency),
                    delta = summary.incomeDeltaPercent,
                    valueColor = extended.income,
                    modifier = Modifier.weight(1f),
                )
                ComparisonChip(
                    label = "Gider",
                    value = formatCurrency(summary.expense, currency),
                    delta = summary.expenseDeltaPercent,
                    valueColor = extended.expense,
                    modifier = Modifier.weight(1f),
                )
                ComparisonChip(
                    label = "Net",
                    value = formatCurrency(summary.net, currency),
                    delta = summary.netDeltaPercent,
                    valueColor = if (summary.net >= 0) extended.income else extended.expense,
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = onExportPdf,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("export_monthly_pdf_button"),
                ) {
                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("PDF Paylaş", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onExportExcel,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("export_monthly_excel_button"),
                ) {
                    Icon(Icons.Rounded.TableChart, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Excel (.xlsx)", maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun MiniMetricBox(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(11.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(modifier = Modifier.height(3.dp))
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

@Composable
private fun ComparisonChip(
    label: String,
    value: String,
    delta: Double?,
    valueColor: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(horizontal = 8.dp, vertical = 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
            color = valueColor,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = delta?.let { formatSignedPercent(it) } ?: "—",
            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
