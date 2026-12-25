package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CurrencyOption
import com.example.data.CustomCategory
import com.example.data.ExchangeRates
import com.example.data.MonthlyReportSummary
import com.example.data.PaymentMethod
import com.example.data.TransactionRecord
import com.example.data.TransactionType
import com.example.data.UiState
import com.example.ui.TransactionsSubTab
import com.example.ui.components.EmptyLedgerState
import com.example.ui.components.SlidingSegmentedTabBar
import com.example.ui.components.TransactionDetailPane
import com.example.ui.components.TransactionRowCard
import com.example.ui.theme.LedgerTheme
import com.example.util.formatCurrency
import com.example.util.formatDayHeader
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlin.math.abs

@Composable
fun TransactionsScreen(
    activeSubTab: TransactionsSubTab,
    subTabProgress: Float = activeSubTab.ordinal.toFloat(),
    onSelectSubTab: (TransactionsSubTab) -> Unit,
    transactionsState: UiState<List<TransactionRecord>>,
    currency: CurrencyOption,
    exchangeRates: ExchangeRates,
    customCategories: List<CustomCategory>,
    categoryBudgets: Map<String, Double> = emptyMap(),
    monthlyBudget: Double = 0.0,
    onExportMonthlyPdf: (MonthlyReportSummary) -> Unit = {},
    onExportMonthlyExcel: (MonthlyReportSummary) -> Unit = {},
    selectedTransaction: TransactionRecord?,
    onSelectTransaction: (TransactionRecord) -> Unit,
    onEditTransaction: (TransactionRecord) -> Unit,
    onDeleteTransaction: (TransactionRecord) -> Unit,
    onQuickAdd: () -> Unit,
    hasMoreTransactions: Boolean = false,
    isLoadingMoreTransactions: Boolean = false,
    onLoadMoreTransactions: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var typeFilterName by rememberSaveable { mutableStateOf<String?>(null) }
    val typeFilter = typeFilterName?.let { raw -> TransactionType.entries.find { it.name == raw } }
    val setTypeFilter: (TransactionType?) -> Unit = { typeFilterName = it?.name }
    var paymentFilter by rememberSaveable { mutableStateOf<String?>(null) }

    val subTabs = TransactionsSubTab.entries
    val subPagerState = rememberPagerState(
        initialPage = activeSubTab.ordinal.coerceIn(0, subTabs.lastIndex),
        pageCount = { subTabs.size },
    )
    val currentActiveSubTab by rememberUpdatedState(activeSubTab)
    LaunchedEffect(activeSubTab) {
        val target = activeSubTab.ordinal
        if (!subPagerState.isScrollInProgress && subPagerState.settledPage != target) {
            subPagerState.animateScrollToPage(target, animationSpec = tween(220))
        }
    }
    LaunchedEffect(subPagerState) {
        snapshotFlow { subPagerState.settledPage }
            .distinctUntilChanged()
            .collect { page ->
                val tab = subTabs.getOrNull(page) ?: return@collect
                if (tab != currentActiveSubTab) {
                    onSelectSubTab(tab)
                }
            }
    }
    val liveSubProgress = (subPagerState.currentPage + subPagerState.currentPageOffsetFraction)
        .coerceIn(0f, subTabs.lastIndex.toFloat())

    Column(modifier = modifier.fillMaxSize()) {
        BoxWithConstraints(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.TopCenter,
        ) {
            val isWideHeader = maxWidth >= 840.dp
            if (isWideHeader) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 1280.dp)
                        .padding(horizontal = 24.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    AnimatedContent(
                        targetState = activeSubTab,
                        transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                        label = "transactions_subtab_title",
                    ) { tab ->
                        Text(
                            text = if (tab == TransactionsSubTab.LIST) {
                                stringResource(R.string.nav_transactions)
                            } else {
                                stringResource(R.string.nav_analytics)
                            },
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                    Box(modifier = Modifier.widthIn(max = 360.dp)) {
                        SlidingSegmentedTabBar(
                            labels = subTabs.map { it.label },
                            pagerProgress = liveSubProgress,
                            onSelectIndex = { idx -> subTabs.getOrNull(idx)?.let(onSelectSubTab) },
                            testTagPrefix = "transactions_subtab",
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 760.dp)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                ) {
                    AnimatedContent(
                        targetState = activeSubTab,
                        transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                        label = "transactions_subtab_title",
                    ) { tab ->
                        Text(
                            text = if (tab == TransactionsSubTab.LIST) {
                                stringResource(R.string.nav_transactions)
                            } else {
                                stringResource(R.string.nav_analytics)
                            },
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    SlidingSegmentedTabBar(
                        labels = subTabs.map { it.label },
                        pagerProgress = liveSubProgress,
                        onSelectIndex = { idx -> subTabs.getOrNull(idx)?.let(onSelectSubTab) },
                        testTagPrefix = "transactions_subtab",
                    )
                }
            }
        }

        HorizontalPager(
            state = subPagerState,
            beyondViewportPageCount = 1,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clipToBounds()
                .testTag("transactions_subtab_pager"),
        ) { page ->
            val currentSubTab = subTabs[page]
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val pageOffset = (subPagerState.currentPage - page) + subPagerState.currentPageOffsetFraction
                        val distance = abs(pageOffset).coerceIn(0f, 1f)
                        alpha = (1f - distance * 1.15f).coerceIn(0f, 1f)
                        val scale = 1f - distance * 0.03f
                        scaleX = scale
                        scaleY = scale
                    },
            ) {
            if (currentSubTab == TransactionsSubTab.ANALYTICS) {
                AnalyticsScreen(
                    transactionsState = transactionsState,
                    currency = currency,
                    exchangeRates = exchangeRates,
                    customCategories = customCategories,
                    categoryBudgets = categoryBudgets,
                    monthlyBudget = monthlyBudget,
                    onExportMonthlyPdf = onExportMonthlyPdf,
                    onExportMonthlyExcel = onExportMonthlyExcel,
                    showHeader = false,
                    hasMoreTransactions = hasMoreTransactions,
                    isLoadingMoreTransactions = isLoadingMoreTransactions,
                    onLoadMoreTransactions = onLoadMoreTransactions,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                when (transactionsState) {
            is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }

            is UiState.Error -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    EmptyLedgerState(
                        title = "Bağlantı Sorunu",
                        subtitle = transactionsState.message,
                        showIllustration = false,
                    )
                }
            }

            is UiState.Success -> {
                val all = transactionsState.data
                val filtered = remember(all, searchQuery, typeFilter, paymentFilter) {
                    val query = searchQuery.trim().lowercase()
                    all.filter { item ->
                        val matchesType = typeFilter == null || item.parsedType == typeFilter
                        val matchesPayment = paymentFilter == null || item.paymentMethod.equals(paymentFilter, ignoreCase = true)
                        val matchesQuery = query.isEmpty() ||
                            item.merchant.lowercase().contains(query) ||
                            item.category.lowercase().contains(query) ||
                            item.paymentMethod.lowercase().contains(query) ||
                            (item.accountName?.lowercase()?.contains(query) == true) ||
                            (item.toAccountName?.lowercase()?.contains(query) == true) ||
                            (item.stockTicker?.lowercase()?.contains(query) == true) ||
                            (item.note?.lowercase()?.contains(query) == true)
                        matchesType && matchesPayment && matchesQuery
                    }
                }
                val grouped = remember(filtered) {
                    filtered.groupBy { formatDayHeader(it.effectiveDate) }
                }
                val filteredIncome = remember(filtered, currency, exchangeRates) {
                    filtered
                        .filter { it.isCashIncome }
                        .sumOf { exchangeRates.convert(it.amount, it.parsedCurrency, currency) }
                }
                val filteredExpense = remember(filtered, currency, exchangeRates) {
                    filtered
                        .filter { it.isCashExpense }
                        .sumOf { exchangeRates.convert(it.amount, it.parsedCurrency, currency) }
                }

                BoxWithConstraints(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter,
                ) {
                    val isTwoPane = maxWidth >= 840.dp

                    if (isTwoPane) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .widthIn(max = 1280.dp)
                                .padding(horizontal = 24.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(24.dp),
                        ) {
                            Column(modifier = Modifier.weight(1.05f)) {
                                TransactionsListContent(
                                    allEmpty = all.isEmpty(),
                                    grouped = grouped,
                                    searchQuery = searchQuery,
                                    onSearchChange = { searchQuery = it },
                                    typeFilter = typeFilter,
                                    onTypeFilterChange = setTypeFilter,
                                    paymentFilter = paymentFilter,
                                    onPaymentFilterChange = { paymentFilter = it },
                                    filteredIncome = filteredIncome,
                                    filteredExpense = filteredExpense,
                                    currency = currency,
                                    exchangeRates = exchangeRates,
                                    customCategories = customCategories,
                                    selectedId = selectedTransaction?.id,
                                    onTransactionClick = onSelectTransaction,
                                    onQuickAdd = onQuickAdd,
                                    hasMoreTransactions = hasMoreTransactions,
                                    isLoadingMoreTransactions = isLoadingMoreTransactions,
                                    onLoadMoreTransactions = onLoadMoreTransactions,
                                    bottomPadding = 28.dp,
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .weight(0.95f)
                                    .verticalScroll(rememberScrollState())
                                    .padding(top = 4.dp, bottom = 28.dp),
                            ) {
                                if (selectedTransaction != null) {
                                    TransactionDetailPane(
                                        record = selectedTransaction,
                                        exchangeRates = exchangeRates,
                                        customCategories = customCategories,
                                        onEdit = { onEditTransaction(selectedTransaction) },
                                        onDelete = { onDeleteTransaction(selectedTransaction) },
                                    )
                                } else {
                                    Surface(
                                        shape = RoundedCornerShape(24.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .border(
                                                1.dp,
                                                MaterialTheme.colorScheme.outlineVariant,
                                                RoundedCornerShape(24.dp),
                                            ),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.detail_select_prompt),
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(40.dp),
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        TransactionsListContent(
                            allEmpty = all.isEmpty(),
                            grouped = grouped,
                            searchQuery = searchQuery,
                            onSearchChange = { searchQuery = it },
                            typeFilter = typeFilter,
                            onTypeFilterChange = setTypeFilter,
                            paymentFilter = paymentFilter,
                            onPaymentFilterChange = { paymentFilter = it },
                            filteredIncome = filteredIncome,
                            filteredExpense = filteredExpense,
                            currency = currency,
                            exchangeRates = exchangeRates,
                            customCategories = customCategories,
                            selectedId = null,
                            onTransactionClick = onEditTransaction,
                            onQuickAdd = onQuickAdd,
                            hasMoreTransactions = hasMoreTransactions,
                            isLoadingMoreTransactions = isLoadingMoreTransactions,
                            onLoadMoreTransactions = onLoadMoreTransactions,
                            bottomPadding = 104.dp,
                            modifier = Modifier
                                .widthIn(max = 760.dp)
                                .padding(horizontal = 16.dp),
                        )
                    }
                }
            }
            }
        }
    }
        }
    }
}

@Composable
private fun TransactionsListContent(
    allEmpty: Boolean,
    grouped: Map<String, List<TransactionRecord>>,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    typeFilter: TransactionType?,
    onTypeFilterChange: (TransactionType?) -> Unit,
    paymentFilter: String?,
    onPaymentFilterChange: (String?) -> Unit,
    filteredIncome: Double,
    filteredExpense: Double,
    currency: CurrencyOption,
    exchangeRates: ExchangeRates,
    customCategories: List<CustomCategory>,
    selectedId: String?,
    onTransactionClick: (TransactionRecord) -> Unit,
    onQuickAdd: () -> Unit,
    hasMoreTransactions: Boolean,
    isLoadingMoreTransactions: Boolean,
    onLoadMoreTransactions: () -> Unit,
    bottomPadding: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchChange,
            placeholder = { Text(stringResource(R.string.search_hint)) },
            leadingIcon = {
                Icon(Icons.Rounded.Search, contentDescription = null)
            },
            trailingIcon = if (searchQuery.isNotEmpty()) {
                {
                    IconButton(onClick = { onSearchChange("") }) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.cd_clear_search),
                        )
                    }
                }
            } else {
                null
            },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("transactions_search_input"),
        )

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(
                selected = typeFilter == null,
                onClick = { onTypeFilterChange(null) },
                label = { Text(stringResource(R.string.label_all)) },
                shape = RoundedCornerShape(12.dp),
            )
            FilterChip(
                selected = typeFilter == TransactionType.EXPENSE,
                onClick = {
                    onTypeFilterChange(if (typeFilter == TransactionType.EXPENSE) null else TransactionType.EXPENSE)
                },
                label = { Text(stringResource(R.string.label_expense)) },
                shape = RoundedCornerShape(12.dp),
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = LedgerTheme.extended.expenseContainer,
                    selectedLabelColor = LedgerTheme.extended.onExpenseContainer,
                ),
            )
            FilterChip(
                selected = typeFilter == TransactionType.INCOME,
                onClick = {
                    onTypeFilterChange(if (typeFilter == TransactionType.INCOME) null else TransactionType.INCOME)
                },
                label = { Text(stringResource(R.string.label_income)) },
                shape = RoundedCornerShape(12.dp),
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = LedgerTheme.extended.incomeContainer,
                    selectedLabelColor = LedgerTheme.extended.onIncomeContainer,
                ),
            )
            FilterChip(
                selected = typeFilter == TransactionType.TRANSFER,
                onClick = {
                    onTypeFilterChange(if (typeFilter == TransactionType.TRANSFER) null else TransactionType.TRANSFER)
                },
                label = { Text(stringResource(R.string.label_transfer)) },
                shape = RoundedCornerShape(12.dp),
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = LedgerTheme.extended.transferContainer,
                    selectedLabelColor = LedgerTheme.extended.onTransferContainer,
                ),
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PaymentMethod.entries.forEach { method ->
                val isSelected = paymentFilter == method.label
                FilterChip(
                    selected = isSelected,
                    onClick = { onPaymentFilterChange(if (isSelected) null else method.label) },
                    label = { Text(method.label) },
                    shape = RoundedCornerShape(12.dp),
                )
            }
        }

        if (grouped.isNotEmpty() && typeFilter != TransactionType.TRANSFER) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = LedgerTheme.extended.incomeContainer.copy(alpha = 0.65f),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = "+${formatCurrency(filteredIncome, currency)}",
                        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                        color = LedgerTheme.extended.income,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(vertical = 8.dp, horizontal = 10.dp),
                    )
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = LedgerTheme.extended.expenseContainer.copy(alpha = 0.65f),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = "-${formatCurrency(filteredExpense, currency)}",
                        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                        color = LedgerTheme.extended.expense,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(vertical = 8.dp, horizontal = 10.dp),
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (grouped.isEmpty()) {
            EmptyLedgerState(
                title = if (allEmpty) {
                    stringResource(R.string.empty_title)
                } else {
                    stringResource(R.string.empty_search_title)
                },
                subtitle = if (allEmpty) {
                    stringResource(R.string.empty_subtitle)
                } else {
                    stringResource(R.string.empty_search_subtitle)
                },
                actionLabel = when {
                    allEmpty -> stringResource(R.string.action_quick_add)
                    hasMoreTransactions -> stringResource(R.string.action_load_older_records)
                    else -> null
                },
                onAction = when {
                    allEmpty -> onQuickAdd
                    hasMoreTransactions -> onLoadMoreTransactions
                    else -> null
                },
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = bottomPadding),
            ) {
                grouped.forEach { (dayLabel, dayRecords) ->
                    item(key = "header_$dayLabel") {
                        val dayTotal = dayRecords.sumOf {
                            val converted = exchangeRates.convert(it.amount, it.parsedCurrency, currency)
                            when (it.parsedType) {
                                TransactionType.INCOME -> converted
                                TransactionType.EXPENSE -> -converted
                                TransactionType.TRANSFER -> -exchangeRates.convert(it.commission ?: 0.0, it.parsedCurrency, currency)
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp, bottom = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = dayLabel,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = formatCurrency(dayTotal, currency),
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                    items(dayRecords, key = { it.id.ifBlank { it.hashCode().toString() } }) { record ->
                        TransactionRowCard(
                            record = record,
                            exchangeRates = exchangeRates,
                            customCategories = customCategories,
                            isSelected = selectedId != null && selectedId == record.id,
                            onClick = { onTransactionClick(record) },
                        )
                    }
                }
                if (hasMoreTransactions) {
                    item(key = "transactions_load_more") {
                        OutlinedButton(
                            onClick = onLoadMoreTransactions,
                            enabled = !isLoadingMoreTransactions,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp)
                                .heightIn(min = 48.dp)
                                .testTag("transactions_load_more_button"),
                        ) {
                            if (isLoadingMoreTransactions) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                            }
                            Text(stringResource(R.string.action_load_more))
                        }
                    }
                }
            }
        }
    }
}
