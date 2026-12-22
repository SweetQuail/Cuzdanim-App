package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AccountRecord
import com.example.data.BistPortfolioSummary
import com.example.data.CurrencyOption
import com.example.data.CustomCategory
import com.example.data.DebtDirection
import com.example.data.DebtRecord
import com.example.data.ExchangeRates
import com.example.data.LedgerDefaults
import com.example.data.QuickTemplate
import com.example.data.SyncNetworkMode
import com.example.data.TransactionRecord
import com.example.data.TransactionType
import com.example.data.UiState
import com.example.data.UserSettings
import com.example.data.computeNetBalance
import com.example.data.computeSpendingTrendForecast
import com.example.ui.QuickEntryRequest
import com.example.ui.components.EmptyLedgerState
import com.example.ui.components.SpendingCalendarCard
import com.example.ui.components.SpendingTrendCard
import com.example.ui.components.SyncStatusPill
import com.example.ui.components.TransactionRowCard
import com.example.ui.theme.ChartPalette
import com.example.ui.theme.LedgerTheme
import com.example.util.formatCurrency
import com.example.util.isInMonth
import java.util.Calendar

@Composable
fun DashboardScreen(
    transactionsState: UiState<List<TransactionRecord>>,
    accounts: List<AccountRecord>,
    debts: List<DebtRecord>,
    bistPortfolio: BistPortfolioSummary,
    settings: UserSettings,
    customCategories: List<CustomCategory>,
    userDisplayName: String?,
    isSignedIn: Boolean,
    exchangeRates: ExchangeRates,
    isOnline: Boolean,
    isSyncing: Boolean,
    hasPendingWrites: Boolean,
    isSyncAllowedByPreference: Boolean,
    syncNetworkMode: SyncNetworkMode,
    onManualSync: () -> Unit,
    onQuickAdd: (QuickEntryRequest) -> Unit,
    onVoiceAdd: () -> Unit,
    onTransactionClick: (TransactionRecord) -> Unit,
    onSeeAllTransactions: () -> Unit,
    onOpenDebts: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val currency = remember(settings.currency) { CurrencyOption.fromCode(settings.currency) }

    when (transactionsState) {
        is UiState.Loading -> {
            Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator()
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.msg_loading),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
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
            val allRecords = transactionsState.data
            val now = remember { Calendar.getInstance() }
            val currentYear = now.get(Calendar.YEAR)
            val currentMonth = now.get(Calendar.MONTH)

            val monthlyRecords = remember(allRecords, currentYear, currentMonth) {
                allRecords.filter { isInMonth(it.effectiveDate, currentYear, currentMonth) }
            }
            val monthlyIncome = remember(monthlyRecords, currency, exchangeRates) {
                monthlyRecords
                    .filter { it.isCashIncome }
                    .sumOf { exchangeRates.convert(it.amount, it.parsedCurrency, currency) }
            }
            val monthlyExpense = remember(monthlyRecords, currency, exchangeRates) {
                monthlyRecords
                    .filter { it.isCashExpense }
                    .sumOf { exchangeRates.convert(it.amount, it.parsedCurrency, currency) }
            }
            val totalBalance = remember(accounts, allRecords, bistPortfolio.borsaCashBalanceTry, currency, exchangeRates) {
                computeNetBalance(
                    accounts = accounts,
                    transactions = allRecords,
                    borsaCashBalanceTry = bistPortfolio.borsaCashBalanceTry,
                    currency = currency,
                    exchangeRates = exchangeRates,
                )
            }
            val openMyDebts = remember(debts, currency, exchangeRates) {
                debts.filter { !it.isSettled && it.parsedDirection == DebtDirection.MY_DEBT }
                    .sumOf { exchangeRates.convert(it.amount, it.parsedCurrency, currency) }
            }
            val openOwedToMe = remember(debts, currency, exchangeRates) {
                debts.filter { !it.isSettled && it.parsedDirection == DebtDirection.OWED_TO_ME }
                    .sumOf { exchangeRates.convert(it.amount, it.parsedCurrency, currency) }
            }
            val allCategorySpendMap = remember(monthlyRecords, currency, exchangeRates) {
                monthlyRecords
                    .filter { it.isCashExpense }
                    .groupBy { it.category }
                    .mapValues { (_, items) ->
                        items.sumOf { exchangeRates.convert(it.amount, it.parsedCurrency, currency) }
                    }
            }
            val categoryTotals = remember(allCategorySpendMap) {
                allCategorySpendMap.entries
                    .sortedByDescending { it.value }
                    .take(4)
            }
            val activeCategoryBudgets = remember(settings.categoryBudgets) {
                settings.categoryBudgets.filterValues { it > 0.0 }.entries.sortedBy { it.key }
            }
            val trendForecast = remember(allRecords, currency, exchangeRates, settings.monthlyBudget, now) {
                computeSpendingTrendForecast(
                    records = allRecords,
                    currency = currency,
                    exchangeRates = exchangeRates,
                    monthlyBudget = settings.monthlyBudget,
                    now = now,
                )
            }
            val recent = remember(allRecords) { allRecords.take(6) }

            BoxWithConstraints(
                modifier = modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter,
            ) {
                val isTabletWide = maxWidth >= 840.dp

                if (isTabletWide) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 1160.dp),
                        contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 14.dp, bottom = 104.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        item(key = "dash_wide_header") {
                            DashboardHeader(
                                userDisplayName = userDisplayName,
                                isSignedIn = isSignedIn,
                                isOnline = isOnline,
                                isSyncing = isSyncing,
                                hasPendingWrites = hasPendingWrites,
                                isSyncAllowedByPreference = isSyncAllowedByPreference,
                                syncNetworkMode = syncNetworkMode,
                                onManualSync = onManualSync,
                            )
                        }
                        item(key = "dash_wide_hero_row") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                                verticalAlignment = Alignment.Top,
                            ) {
                                Column(
                                    modifier = Modifier.weight(1.05f),
                                    verticalArrangement = Arrangement.spacedBy(14.dp),
                                ) {
                                    HeroBalanceCard(
                                        netBalance = totalBalance,
                                        monthlyIncome = monthlyIncome,
                                        monthlyExpense = monthlyExpense,
                                        bistPortfolio = bistPortfolio,
                                        currency = currency,
                                        exchangeRates = exchangeRates,
                                        monthlyBudget = settings.monthlyBudget,
                                    )
                                    QuickActionStrip(
                                        onAddExpense = {
                                            onQuickAdd(QuickEntryRequest(initialType = TransactionType.EXPENSE))
                                        },
                                        onAddIncome = {
                                            onQuickAdd(QuickEntryRequest(initialType = TransactionType.INCOME))
                                        },
                                        onAddTransfer = {
                                            onQuickAdd(QuickEntryRequest(initialType = TransactionType.TRANSFER))
                                        },
                                        onVoiceAdd = onVoiceAdd,
                                    )
                                }
                                Column(
                                    modifier = Modifier.weight(0.95f),
                                    verticalArrangement = Arrangement.spacedBy(14.dp),
                                ) {
                                    if (openMyDebts > 0.0 || openOwedToMe > 0.0) {
                                        DebtsShortcutBanner(
                                            myDebts = openMyDebts,
                                            owedToMe = openOwedToMe,
                                            currency = currency,
                                            onClick = onOpenDebts,
                                        )
                                    }
                                    if (allRecords.isNotEmpty() && (trendForecast.spentSoFar > 0.0 || trendForecast.lastMonthTotal > 0.0)) {
                                        SpendingTrendCard(
                                            forecast = trendForecast,
                                            currency = currency,
                                            compact = true,
                                        )
                                    }
                                    if (activeCategoryBudgets.isNotEmpty()) {
                                        CategoryBudgetLimitsCard(
                                            budgetEntries = activeCategoryBudgets,
                                            spendByCategory = allCategorySpendMap,
                                            currency = currency,
                                            customCategories = customCategories,
                                        )
                                    }
                                    if (categoryTotals.isNotEmpty()) {
                                        CategoryMiniSummaryCard(
                                            totals = categoryTotals,
                                            totalExpense = monthlyExpense,
                                            currency = currency,
                                            customCategories = customCategories,
                                        )
                                    }
                                }
                            }
                        }
                        item(key = "dash_wide_templates") {
                            QuickTemplatesRow(
                                templates = LedgerDefaults.quickTemplates,
                                onTemplateClick = { template ->
                                    onQuickAdd(
                                        QuickEntryRequest(
                                            initialType = template.type,
                                            initialCategory = template.category,
                                            initialMerchant = template.merchant,
                                            initialPaymentMethod = template.paymentMethod,
                                        )
                                    )
                                },
                            )
                        }
                        item(key = "dash_wide_calendar_recent") {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                                verticalAlignment = Alignment.Top,
                            ) {
                                Box(modifier = Modifier.weight(1.05f)) {
                                    SpendingCalendarCard(
                                        allRecords = allRecords,
                                        currency = currency,
                                        exchangeRates = exchangeRates,
                                        customCategories = customCategories,
                                        onTransactionClick = onTransactionClick,
                                    )
                                }
                                Column(
                                    modifier = Modifier.weight(0.95f),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = stringResource(R.string.label_recent_entries),
                                            style = MaterialTheme.typography.titleLarge,
                                            color = MaterialTheme.colorScheme.onBackground,
                                        )
                                        if (allRecords.size > recent.size) {
                                            TextButton(onClick = onSeeAllTransactions) {
                                                Text(stringResource(R.string.action_see_all))
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Icon(
                                                    Icons.AutoMirrored.Rounded.ArrowForward,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                            }
                                        }
                                    }
                                    if (recent.isEmpty()) {
                                        EmptyLedgerState(
                                            title = stringResource(R.string.empty_title),
                                            subtitle = stringResource(R.string.empty_subtitle),
                                            actionLabel = stringResource(R.string.action_quick_add),
                                            onAction = { onQuickAdd(QuickEntryRequest()) },
                                        )
                                    } else {
                                        recent.forEach { record ->
                                            TransactionRowCard(
                                                record = record,
                                                exchangeRates = exchangeRates,
                                                customCategories = customCategories,
                                                onClick = { onTransactionClick(record) },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 760.dp),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 12.dp,
                            bottom = 104.dp,
                        ),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        item {
                            DashboardHeader(
                                userDisplayName = userDisplayName,
                                isSignedIn = isSignedIn,
                                isOnline = isOnline,
                                isSyncing = isSyncing,
                                hasPendingWrites = hasPendingWrites,
                                isSyncAllowedByPreference = isSyncAllowedByPreference,
                                syncNetworkMode = syncNetworkMode,
                                onManualSync = onManualSync,
                            )
                        }
                        item {
                            HeroBalanceCard(
                                netBalance = totalBalance,
                                monthlyIncome = monthlyIncome,
                                monthlyExpense = monthlyExpense,
                                bistPortfolio = bistPortfolio,
                                currency = currency,
                                exchangeRates = exchangeRates,
                                monthlyBudget = settings.monthlyBudget,
                            )
                        }
                        item {
                            QuickActionStrip(
                                onAddExpense = {
                                    onQuickAdd(QuickEntryRequest(initialType = TransactionType.EXPENSE))
                                },
                                onAddIncome = {
                                    onQuickAdd(QuickEntryRequest(initialType = TransactionType.INCOME))
                                },
                                onAddTransfer = {
                                    onQuickAdd(QuickEntryRequest(initialType = TransactionType.TRANSFER))
                                },
                                onVoiceAdd = onVoiceAdd,
                            )
                        }
                        if (openMyDebts > 0.0 || openOwedToMe > 0.0) {
                            item {
                                DebtsShortcutBanner(
                                    myDebts = openMyDebts,
                                    owedToMe = openOwedToMe,
                                    currency = currency,
                                    onClick = onOpenDebts,
                                )
                            }
                        }
                        item {
                            QuickTemplatesRow(
                                templates = LedgerDefaults.quickTemplates,
                                onTemplateClick = { template ->
                                    onQuickAdd(
                                        QuickEntryRequest(
                                            initialType = template.type,
                                            initialCategory = template.category,
                                            initialMerchant = template.merchant,
                                            initialPaymentMethod = template.paymentMethod,
                                        )
                                    )
                                },
                            )
                        }
                        if (allRecords.isNotEmpty() && (trendForecast.spentSoFar > 0.0 || trendForecast.lastMonthTotal > 0.0)) {
                            item(key = "dashboard_trend_forecast") {
                                SpendingTrendCard(
                                    forecast = trendForecast,
                                    currency = currency,
                                    compact = true,
                                )
                            }
                        }
                        if (activeCategoryBudgets.isNotEmpty()) {
                            item(key = "category_budgets_card") {
                                CategoryBudgetLimitsCard(
                                    budgetEntries = activeCategoryBudgets,
                                    spendByCategory = allCategorySpendMap,
                                    currency = currency,
                                    customCategories = customCategories,
                                )
                            }
                        }
                        if (categoryTotals.isNotEmpty()) {
                            item {
                                CategoryMiniSummaryCard(
                                    totals = categoryTotals,
                                    totalExpense = monthlyExpense,
                                    currency = currency,
                                    customCategories = customCategories,
                                )
                            }
                        }
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = stringResource(R.string.label_recent_entries),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onBackground,
                                )
                                if (allRecords.isNotEmpty()) {
                                    TextButton(onClick = onSeeAllTransactions) {
                                        Text(stringResource(R.string.action_see_all))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Icon(
                                            Icons.AutoMirrored.Rounded.ArrowForward,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                }
                            }
                        }
                        if (recent.isEmpty()) {
                            item {
                                EmptyLedgerState(
                                    title = stringResource(R.string.empty_title),
                                    subtitle = stringResource(R.string.empty_subtitle),
                                    actionLabel = stringResource(R.string.action_quick_add),
                                    onAction = { onQuickAdd(QuickEntryRequest()) },
                                )
                            }
                        } else {
                            items(recent, key = { it.id.ifBlank { it.hashCode().toString() } }) { record ->
                                TransactionRowCard(
                                    record = record,
                                    exchangeRates = exchangeRates,
                                    customCategories = customCategories,
                                    onClick = { onTransactionClick(record) },
                                )
                            }
                        }
                        item(key = "dashboard_spending_calendar") {
                            SpendingCalendarCard(
                                allRecords = allRecords,
                                currency = currency,
                                exchangeRates = exchangeRates,
                                customCategories = customCategories,
                                onTransactionClick = onTransactionClick,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DashboardHeader(
    userDisplayName: String?,
    isSignedIn: Boolean,
    isOnline: Boolean,
    isSyncing: Boolean,
    hasPendingWrites: Boolean,
    isSyncAllowedByPreference: Boolean,
    syncNetworkMode: SyncNetworkMode,
    onManualSync: () -> Unit,
) {
    val firstName = userDisplayName?.trim()?.substringBefore(" ")?.takeIf { it.isNotEmpty() }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (firstName != null) "Merhaba, $firstName" else stringResource(R.string.app_name),
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = stringResource(R.string.app_tagline),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(modifier = Modifier.width(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            SyncStatusPill(
                isSignedIn = isSignedIn,
                isOnline = isOnline,
                isSyncing = isSyncing,
                hasPendingWrites = hasPendingWrites,
                isSyncAllowedByPreference = isSyncAllowedByPreference,
                syncNetworkMode = syncNetworkMode,
                onClick = onManualSync,
            )
            IconButton(
                onClick = onManualSync,
                enabled = !isSyncing,
                modifier = Modifier.testTag("dashboard_manual_sync_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Sync,
                    contentDescription = stringResource(R.string.cd_manual_sync),
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun HeroBalanceCard(
    netBalance: Double,
    monthlyIncome: Double,
    monthlyExpense: Double,
    bistPortfolio: BistPortfolioSummary,
    currency: CurrencyOption,
    exchangeRates: ExchangeRates,
    monthlyBudget: Double,
) {
    val extended = LedgerTheme.extended
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(extended.heroStart, extended.heroEnd)
                )
            ),
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            drawCircle(
                color = Color.White.copy(alpha = 0.08f),
                radius = size.maxDimension * 0.42f,
                center = Offset(size.width * 0.96f, size.height * 0.08f),
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.05f),
                radius = size.maxDimension * 0.28f,
                center = Offset(size.width * 0.04f, size.height * 0.95f),
            )
        }

        Column(modifier = Modifier.padding(22.dp)) {
            Text(
                text = stringResource(R.string.label_net_balance),
                style = MaterialTheme.typography.labelLarge,
                color = extended.onHeroMuted,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = formatCurrency(netBalance, currency),
                style = MaterialTheme.typography.displayLarge.copy(
                    fontFeatureSettings = "tnum"
                ),
                color = extended.onHero,
            )
            if (currency != CurrencyOption.TRY) {
                val tryVal = exchangeRates.toTry(netBalance, currency)
                if (tryVal != null) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "≈ ${formatCurrency(tryVal, CurrencyOption.TRY)}",
                        style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                        color = extended.onHeroMuted,
                    )
                }
            }
            if (bistPortfolio.holdings.isNotEmpty()) {
                val pnlAbs = kotlin.math.abs(bistPortfolio.unrealizedProfitLossTry)
                val sign = when {
                    pnlAbs < 0.005 -> ""
                    bistPortfolio.unrealizedProfitLossTry > 0 -> "+"
                    else -> ""
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "BIST: ${formatCurrency(bistPortfolio.totalCurrentValueTry, CurrencyOption.TRY)} (Maliyet ${formatCurrency(bistPortfolio.totalCostTry, CurrencyOption.TRY)} • $sign${formatCurrency(bistPortfolio.unrealizedProfitLossTry, CurrencyOption.TRY)})",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = extended.onHeroMuted,
                )
            }
            if (bistPortfolio.borsaCashBalanceTry > 0.01) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Borsa Nakit: ${formatCurrency(bistPortfolio.borsaCashBalanceTry, CurrencyOption.TRY)}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = extended.onHeroMuted,
                )
            }
            if (bistPortfolio.pendingSettlementTry > 0.01) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Takas Bekleyen (T+2): ${formatCurrency(bistPortfolio.pendingSettlementTry, CurrencyOption.TRY)}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = extended.onHeroMuted,
                )
            }
            if (bistPortfolio.holdings.isEmpty() && bistPortfolio.closedTrades.isNotEmpty()) {
                val sign = if (bistPortfolio.realizedProfitLossTry >= 0) "+" else ""
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "BIST Gerçekleşen K/Z: $sign${formatCurrency(bistPortfolio.realizedProfitLossTry, CurrencyOption.TRY)}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = extended.onHeroMuted,
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                HeroStatPill(
                    label = "Bu Ay Gelir",
                    amount = formatCurrency(monthlyIncome, currency),
                    icon = Icons.Rounded.ArrowDownward,
                    iconTint = Color(0xFF7BE8B8),
                    modifier = Modifier.weight(1f),
                )
                HeroStatPill(
                    label = "Bu Ay Gider",
                    amount = formatCurrency(monthlyExpense, currency),
                    icon = Icons.Rounded.ArrowUpward,
                    iconTint = Color(0xFFFFAEA4),
                    modifier = Modifier.weight(1f),
                )
            }

            if (monthlyBudget > 0.0) {
                Spacer(modifier = Modifier.height(16.dp))
                val progress = (monthlyExpense / monthlyBudget).toFloat().coerceIn(0f, 1f)
                val exceeded = monthlyExpense > monthlyBudget
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = stringResource(R.string.label_monthly_budget),
                        style = MaterialTheme.typography.labelSmall,
                        color = extended.onHeroMuted,
                    )
                    Text(
                        text = if (exceeded) {
                            stringResource(
                                R.string.label_budget_exceeded,
                                formatCurrency(monthlyExpense - monthlyBudget, currency)
                            )
                        } else {
                            stringResource(
                                R.string.label_budget_remaining,
                                formatCurrency(monthlyBudget - monthlyExpense, currency)
                            )
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (exceeded) Color(0xFFFFC1BA) else extended.onHero,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                val animatedBudgetProgress by animateFloatAsState(
                    targetValue = progress,
                    animationSpec = tween(durationMillis = 550),
                    label = "hero_budget_progress",
                )
                LinearProgressIndicator(
                    progress = { animatedBudgetProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(RoundedCornerShape(50)),
                    color = if (exceeded) Color(0xFFFF9A8E) else Color(0xFF7BE8B8),
                    trackColor = Color.White.copy(alpha = 0.22f),
                    strokeCap = StrokeCap.Round,
                )
            }
        }
    }
}

@Composable
private fun HeroStatPill(
    label: String,
    amount: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconTint: Color,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = Color.White.copy(alpha = 0.13f),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(16.dp),
                )
            }
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.8f),
                )
                Text(
                    text = amount,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFeatureSettings = "tnum"
                    ),
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun QuickActionStrip(
    onAddExpense: () -> Unit,
    onAddIncome: () -> Unit,
    onAddTransfer: () -> Unit,
    onVoiceAdd: () -> Unit,
) {
    val extended = LedgerTheme.extended
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            onClick = onAddExpense,
            shape = RoundedCornerShape(16.dp),
            color = extended.expenseContainer,
            modifier = Modifier
                .weight(1f)
                .border(1.dp, extended.expense.copy(alpha = 0.2f), RoundedCornerShape(16.dp))
                .testTag("dashboard_add_expense_button"),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.ArrowUpward,
                    contentDescription = null,
                    tint = extended.expense,
                    modifier = Modifier.size(17.dp),
                )
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                    text = stringResource(R.string.label_expense),
                    style = MaterialTheme.typography.labelLarge,
                    color = extended.onExpenseContainer,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        Surface(
            onClick = onAddIncome,
            shape = RoundedCornerShape(16.dp),
            color = extended.incomeContainer,
            modifier = Modifier
                .weight(1f)
                .border(1.dp, extended.income.copy(alpha = 0.2f), RoundedCornerShape(16.dp))
                .testTag("dashboard_add_income_button"),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.ArrowDownward,
                    contentDescription = null,
                    tint = extended.income,
                    modifier = Modifier.size(17.dp),
                )
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                    text = stringResource(R.string.label_income),
                    style = MaterialTheme.typography.labelLarge,
                    color = extended.onIncomeContainer,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        Surface(
            onClick = onAddTransfer,
            shape = RoundedCornerShape(16.dp),
            color = extended.transferContainer,
            modifier = Modifier
                .weight(1f)
                .border(1.dp, extended.transfer.copy(alpha = 0.2f), RoundedCornerShape(16.dp))
                .testTag("dashboard_add_transfer_button"),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.SwapHoriz,
                    contentDescription = null,
                    tint = extended.transfer,
                    modifier = Modifier.size(17.dp),
                )
                Spacer(modifier = Modifier.width(3.dp))
                Text(
                    text = stringResource(R.string.label_transfer),
                    style = MaterialTheme.typography.labelLarge,
                    color = extended.onTransferContainer,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        Surface(
            onClick = onVoiceAdd,
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier
                .size(48.dp)
                .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f), RoundedCornerShape(16.dp))
                .testTag("dashboard_voice_entry_button"),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.Mic,
                    contentDescription = stringResource(R.string.cd_voice_entry),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(21.dp),
                )
            }
        }
    }
}

@Composable
private fun DebtsShortcutBanner(
    myDebts: Double,
    owedToMe: Double,
    currency: CurrencyOption,
    onClick: () -> Unit,
) {
    val extended = LedgerTheme.extended
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Handshake,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = "Borç: ${formatCurrency(myDebts, currency)}  •  Alacak: ${formatCurrency(owedToMe, currency)}",
                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "Borçlar",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun QuickTemplatesRow(
    templates: List<QuickTemplate>,
    onTemplateClick: (QuickTemplate) -> Unit,
) {
    Column {
        Text(
            text = stringResource(R.string.label_quick_templates),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            templates.forEach { template ->
                Surface(
                    onClick = { onTemplateClick(template) },
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.border(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant,
                        RoundedCornerShape(14.dp),
                    ),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = LedgerDefaults.iconForKey(template.iconKey),
                            contentDescription = template.label,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(17.dp),
                        )
                        Text(
                            text = template.label,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryMiniSummaryCard(
    totals: List<Map.Entry<String, Double>>,
    totalExpense: Double,
    currency: CurrencyOption,
    customCategories: List<CustomCategory>,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp)),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Bu Ay • Konu Dağılımı",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            totals.forEachIndexed { index, entry ->
                val color = ChartPalette[index % ChartPalette.size]
                val fraction = if (totalExpense > 0) (entry.value / totalExpense).toFloat() else 0f
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = LedgerDefaults.iconForCategoryName(entry.key, customCategories),
                                contentDescription = null,
                                tint = color,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = entry.key,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Text(
                            text = "${formatCurrency(entry.value, currency)}  •  %${(fraction * 100).toInt()}",
                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    val animatedFrac by animateFloatAsState(
                        targetValue = fraction.coerceIn(0f, 1f),
                        animationSpec = tween(durationMillis = 500),
                        label = "cat_mini_${entry.key}",
                    )
                    LinearProgressIndicator(
                        progress = { animatedFrac },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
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
private fun CategoryBudgetLimitsCard(
    budgetEntries: List<Map.Entry<String, Double>>,
    spendByCategory: Map<String, Double>,
    currency: CurrencyOption,
    customCategories: List<CustomCategory>,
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
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = "Kategori Bütçe Limitleri",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            budgetEntries.forEach { (category, limit) ->
                val spent = spendByCategory[category] ?: 0.0
                val ratio = if (limit > 0.0) (spent / limit) else 0.0
                val pct = (ratio * 100).toInt()
                val isExceeded = ratio >= 1.0
                val isWarning = !isExceeded && ratio >= 0.8
                val barColor = when {
                    isExceeded -> extended.expense
                    isWarning -> extended.accentGold
                    else -> MaterialTheme.colorScheme.primary
                }
                val animatedRatio by animateFloatAsState(
                    targetValue = ratio.toFloat().coerceIn(0f, 1f),
                    animationSpec = tween(durationMillis = 550),
                    label = "cat_budget_$category",
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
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
                            Icon(
                                imageVector = LedgerDefaults.iconForCategoryName(category, customCategories),
                                contentDescription = null,
                                tint = barColor,
                                modifier = Modifier.size(17.dp),
                            )
                            Text(
                                text = category,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                            )
                        }
                        if (isExceeded || isWarning) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (isExceeded) extended.expenseContainer else extended.goldContainer,
                            ) {
                                Text(
                                    text = if (isExceeded) "Limit aşıldı (%$pct)" else "Uyarı (%$pct)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isExceeded) extended.expense else extended.onGoldContainer,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                )
                            }
                        } else {
                            Text(
                                text = "%$pct",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                    LinearProgressIndicator(
                        progress = { animatedRatio },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(50)),
                        color = barColor,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                        strokeCap = StrokeCap.Round,
                    )
                    Text(
                        text = "${formatCurrency(spent, currency)} / ${formatCurrency(limit, currency)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}
