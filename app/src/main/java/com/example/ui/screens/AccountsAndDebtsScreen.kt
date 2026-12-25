package com.example.ui.screens

import android.app.DatePickerDialog
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import kotlinx.coroutines.flow.distinctUntilChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.R
import com.example.data.AccountGroup
import com.example.data.AccountRecord
import com.example.data.BistOpeningHolding
import com.example.data.BistPortfolioSummary
import com.example.data.CurrencyOption
import com.example.data.DebtDirection
import com.example.data.DebtRecord
import com.example.data.ExchangeRates
import com.example.data.InstallmentHelper
import com.example.data.TransactionRecord
import com.example.data.TransactionType
import com.example.data.UiState
import com.example.data.applyAccountGroupOrder
import com.example.ui.AccountsSubTab
import com.example.ui.components.AccountEditorDialog
import com.example.ui.components.BistPortfolioCard
import com.example.ui.components.BistPortfolioDetailSheet
import com.example.ui.components.EmptyLedgerState
import com.example.ui.components.SlidingSegmentedTabBar
import com.example.ui.theme.LedgerTheme
import com.example.util.formatCurrency
import com.example.util.formatDateTime
import com.example.util.isInMonth
import com.example.util.parseLocalizedAmount
import com.google.firebase.Timestamp
import java.util.Calendar
import java.util.Date
import kotlin.math.abs

private data class AccountComputed(
    val account: AccountRecord,
    val currentBalance: Double,
    val monthlySpent: Double,
)

@Composable
fun AccountsAndDebtsScreen(
    activeSubTab: AccountsSubTab,
    subTabProgress: Float = activeSubTab.ordinal.toFloat(),
    onSelectSubTab: (AccountsSubTab) -> Unit,
    accounts: List<AccountRecord>,
    debts: List<DebtRecord>,
    bistPortfolio: BistPortfolioSummary,
    openingHoldings: List<BistOpeningHolding> = emptyList(),
    accountGroupOrder: List<String> = emptyList(),
    isRefreshingPortfolio: Boolean,
    transactionsState: UiState<List<TransactionRecord>>,
    defaultCurrency: CurrencyOption,
    exchangeRates: ExchangeRates,
    onAddAccount: (name: String, group: AccountGroup, initialBalance: Double, currency: CurrencyOption, statementDay: Int?, dueDay: Int?, allowNegativeBalance: Boolean) -> Unit,
    onUpdateAccount: (id: String, name: String, group: AccountGroup, initialBalance: Double, currency: CurrencyOption, statementDay: Int?, dueDay: Int?, allowNegativeBalance: Boolean) -> Unit,
    onDeleteAccount: (AccountRecord) -> Unit,
    onChangeAccountGroupOrder: (List<String>) -> Unit = {},
    onUpsertOpeningHolding: (holdingId: String?, ticker: String, lots: Double, avgCost: Double, accId: String?, accName: String?) -> Unit = { _, _, _, _, _, _ -> },
    onDeleteOpeningHolding: (BistOpeningHolding) -> Unit = {},
    onOpenTransfer: () -> Unit,
    onRefreshPortfolio: () -> Unit,
    onAddDebt: (personName: String, direction: DebtDirection, amount: Double, currency: CurrencyOption, note: String?, dueDate: Timestamp?) -> Unit,
    onUpdateDebt: (debtId: String, personName: String, direction: DebtDirection, amount: Double, currency: CurrencyOption, note: String?, dueDate: Timestamp?) -> Unit = { _, _, _, _, _, _, _ -> },
    onToggleDebtSettled: (DebtRecord) -> Unit,
    onDeleteDebt: (DebtRecord) -> Unit,
    addAccountTriggerSeq: Int = 0,
    addDebtTriggerSeq: Int = 0,
    modifier: Modifier = Modifier,
) {
    val transactions = (transactionsState as? UiState.Success)?.data ?: emptyList()

    var showAccountDialogForGroup by remember { mutableStateOf<AccountGroup?>(null) }
    var editingAccount by remember { mutableStateOf<AccountRecord?>(null) }
    var pendingDeleteAccount by remember { mutableStateOf<AccountRecord?>(null) }

    var activeDebtDirection by remember { mutableStateOf(DebtDirection.MY_DEBT) }
    var showAddDebtDialog by remember { mutableStateOf(false) }
    var editingDebt by remember { mutableStateOf<DebtRecord?>(null) }
    var showBistDetailSheet by remember { mutableStateOf(false) }
    var isReorderingGroups by remember { mutableStateOf(false) }

    val orderedGroups = remember(accountGroupOrder) {
        applyAccountGroupOrder(AccountGroup.managementGroups, accountGroupOrder)
    }
    var localGroupOrder by remember(orderedGroups) { mutableStateOf(orderedGroups) }

    var lastHandledAccountTrigger by remember { mutableStateOf(addAccountTriggerSeq) }
    var lastHandledDebtTrigger by remember { mutableStateOf(addDebtTriggerSeq) }
    LaunchedEffect(addAccountTriggerSeq) {
        if (activeSubTab == AccountsSubTab.ACCOUNTS && addAccountTriggerSeq > lastHandledAccountTrigger) {
            lastHandledAccountTrigger = addAccountTriggerSeq
            showAccountDialogForGroup = AccountGroup.BANK
        } else {
            lastHandledAccountTrigger = addAccountTriggerSeq
        }
    }
    LaunchedEffect(addDebtTriggerSeq) {
        if (activeSubTab == AccountsSubTab.DEBTS && addDebtTriggerSeq > lastHandledDebtTrigger) {
            lastHandledDebtTrigger = addDebtTriggerSeq
            editingDebt = null
            showAddDebtDialog = true
        } else {
            lastHandledDebtTrigger = addDebtTriggerSeq
        }
    }

    val now = remember { Calendar.getInstance() }
    val year = now.get(Calendar.YEAR)
    val month = now.get(Calendar.MONTH)

    val investmentAccounts = remember(accounts) {
        accounts.filter { it.parsedGroup == AccountGroup.INVESTMENT }
    }

    val computedAccounts = remember(accounts, transactions, exchangeRates, bistPortfolio, year, month) {
        accounts.map { acc ->
            val accCur = acc.parsedCurrency
            if (acc.parsedGroup == AccountGroup.INVESTMENT) {
                val cashTry = bistPortfolio.accountCashBalancesTry[acc.id] ?: acc.initialBalance
                val cashInCur = if (accCur == CurrencyOption.TRY) {
                    cashTry
                } else {
                    exchangeRates.convert(cashTry, CurrencyOption.TRY, accCur)
                }
                AccountComputed(
                    account = acc,
                    currentBalance = cashInCur,
                    monthlySpent = 0.0,
                )
            } else {
                var delta = 0.0
                var monthSpent = 0.0
                transactions.forEach { tx ->
                    val txCur = tx.parsedCurrency
                    when (tx.parsedType) {
                        TransactionType.INCOME -> {
                            if (tx.accountId == acc.id) {
                                delta += exchangeRates.convert(tx.amount, txCur, accCur)
                            }
                        }
                        TransactionType.EXPENSE -> {
                            if (tx.accountId == acc.id) {
                                val converted = exchangeRates.convert(tx.amount, txCur, accCur)
                                delta -= converted
                                if (tx.isCashExpense && isInMonth(tx.effectiveDate, year, month)) {
                                    monthSpent += converted
                                }
                            }
                        }
                        TransactionType.TRANSFER -> {
                            if (tx.accountId == acc.id) {
                                val outTotal = tx.amount + (tx.commission ?: 0.0)
                                delta -= exchangeRates.convert(outTotal, txCur, accCur)
                            }
                            if (tx.toAccountId == acc.id) {
                                delta += exchangeRates.convert(tx.amount, txCur, accCur)
                            }
                        }
                    }
                }
                AccountComputed(
                    account = acc,
                    currentBalance = acc.initialBalance + delta,
                    monthlySpent = monthSpent,
                )
            }
        }
    }

    val totalAccountsBalance = remember(computedAccounts, defaultCurrency, exchangeRates) {
        computedAccounts.sumOf {
            exchangeRates.convert(it.currentBalance, it.account.parsedCurrency, defaultCurrency)
        }
    }
    val totalMonthlySpentFromAccounts = remember(computedAccounts, defaultCurrency, exchangeRates) {
        computedAccounts.sumOf {
            exchangeRates.convert(it.monthlySpent, it.account.parsedCurrency, defaultCurrency)
        }
    }
    val showBistCard = bistPortfolio.hasActivity || openingHoldings.isNotEmpty() || investmentAccounts.isNotEmpty()

    val subTabs = AccountsSubTab.entries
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

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isTabletWide = maxWidth >= 840.dp

        Column(modifier = Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
            if (isTabletWide) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 1280.dp)
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    AnimatedContent(
                        targetState = activeSubTab,
                        transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(140)) },
                        label = "accounts_subtab_title",
                    ) { tab ->
                        Text(
                            text = if (tab == AccountsSubTab.ACCOUNTS) {
                                stringResource(R.string.nav_accounts)
                            } else {
                                stringResource(R.string.nav_debts)
                            },
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                    }
                    SlidingSegmentedTabBar(
                        labels = subTabs.map { it.label },
                        pagerProgress = liveSubProgress,
                        onSelectIndex = { idx -> subTabs.getOrNull(idx)?.let(onSelectSubTab) },
                        testTagPrefix = "accounts_subtab",
                        modifier = Modifier.widthIn(max = 360.dp),
                    )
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
                        label = "accounts_subtab_title",
                    ) { tab ->
                        Text(
                            text = if (tab == AccountsSubTab.ACCOUNTS) {
                                stringResource(R.string.nav_accounts)
                            } else {
                                stringResource(R.string.nav_debts)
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
                        testTagPrefix = "accounts_subtab",
                    )
                }
            }

            HorizontalPager(
                state = subPagerState,
                userScrollEnabled = !isReorderingGroups,
                beyondViewportPageCount = 1,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clipToBounds()
                    .testTag("accounts_subtab_pager"),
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
                    if (currentSubTab == AccountsSubTab.ACCOUNTS) {
                        val accountsByGroup = remember(computedAccounts) {
                            computedAccounts.groupBy { it.account.parsedGroup }
                        }

                        if (isReorderingGroups) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.TopCenter,
                            ) {
                                val rowHeights = remember { mutableStateMapOf<AccountGroup, Int>() }
                                var draggingGroup by remember { mutableStateOf<AccountGroup?>(null) }
                                var dragOffsetY by remember { mutableFloatStateOf(0f) }
                                val density = LocalDensity.current
                                val defaultRowHeightPx = remember(density) { with(density) { 64.dp.toPx() } }

                                LazyColumn(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .widthIn(max = 760.dp),
                                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 104.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    item(key = "accounts_summary_reorder") {
                                        AccountsSummaryCard(
                                            totalBalance = totalAccountsBalance,
                                            totalMonthlySpent = totalMonthlySpentFromAccounts,
                                            currency = defaultCurrency,
                                            accountCount = accounts.size,
                                            isReordering = true,
                                            onToggleReorder = {
                                                isReorderingGroups = false
                                                onChangeAccountGroupOrder(localGroupOrder.map { it.name })
                                            },
                                        )
                                    }
                                    item(key = "reorder_hint") {
                                        Text(
                                            text = "Grupların solundaki tutamaca basılı tutup sürükleyerek sıralamayı değiştirin.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                                        )
                                    }
                                    items(localGroupOrder, key = { "reorder_group_${it.name}" }) { group ->
                                        val isDragging = draggingGroup == group
                                        val count = accountsByGroup[group].orEmpty().size
                                        Surface(
                                            shape = RoundedCornerShape(16.dp),
                                            color = if (isDragging) {
                                                MaterialTheme.colorScheme.primaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.surface
                                            },
                                            shadowElevation = if (isDragging) 8.dp else 0.dp,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .zIndex(if (isDragging) 1f else 0f)
                                                .graphicsLayer {
                                                    translationY = if (isDragging) dragOffsetY else 0f
                                                }
                                                .onSizeChanged { rowHeights[group] = it.height }
                                                .border(
                                                    width = if (isDragging) 1.5.dp else 1.dp,
                                                    color = if (isDragging) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                                    shape = RoundedCornerShape(16.dp),
                                                )
                                                .testTag("account_group_reorder_item_${group.name.lowercase()}"),
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(horizontal = 6.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(48.dp)
                                                        .clip(RoundedCornerShape(12.dp))
                                                        .pointerInput(group) {
                                                            detectDragGestures(
                                                                onDragStart = {
                                                                    draggingGroup = group
                                                                    dragOffsetY = 0f
                                                                },
                                                                onDragEnd = {
                                                                    draggingGroup = null
                                                                    dragOffsetY = 0f
                                                                    onChangeAccountGroupOrder(localGroupOrder.map { it.name })
                                                                },
                                                                onDragCancel = {
                                                                    draggingGroup = null
                                                                    dragOffsetY = 0f
                                                                },
                                                                onDrag = { change, dragAmount ->
                                                                    change.consume()
                                                                    dragOffsetY += dragAmount.y
                                                                    val currentIdx = localGroupOrder.indexOf(group)
                                                                    val currentH = (rowHeights[group]?.toFloat() ?: defaultRowHeightPx)
                                                                    val threshold = currentH * 0.55f
                                                                    if (dragOffsetY > threshold && currentIdx in 0 until localGroupOrder.lastIndex) {
                                                                        val next = localGroupOrder.toMutableList()
                                                                        next.removeAt(currentIdx)
                                                                        next.add(currentIdx + 1, group)
                                                                        localGroupOrder = next
                                                                        dragOffsetY -= currentH
                                                                    } else if (dragOffsetY < -threshold && currentIdx > 0) {
                                                                        val next = localGroupOrder.toMutableList()
                                                                        next.removeAt(currentIdx)
                                                                        next.add(currentIdx - 1, group)
                                                                        localGroupOrder = next
                                                                        dragOffsetY += currentH
                                                                    }
                                                                },
                                                            )
                                                        }
                                                        .testTag("account_group_drag_handle_${group.name.lowercase()}"),
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.DragHandle,
                                                        contentDescription = "${group.label} sırasını değiştir",
                                                        tint = MaterialTheme.colorScheme.primary,
                                                    )
                                                }
                                                Icon(
                                                    imageVector = group.icon,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(20.dp),
                                                )
                                                Spacer(modifier = Modifier.width(10.dp))
                                                Text(
                                                    text = group.label,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.weight(1f),
                                                )
                                                Text(
                                                    text = "$count hesap",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.padding(end = 10.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        } else if (isTabletWide) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.TopCenter,
                            ) {
                                LazyColumn(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .widthIn(max = 1160.dp),
                                    contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 4.dp, bottom = 104.dp),
                                    verticalArrangement = Arrangement.spacedBy(16.dp),
                                ) {
                                    item(key = "accounts_top_row") {
                                        if (showBistCard) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                                                verticalAlignment = Alignment.Top,
                                            ) {
                                                Box(modifier = Modifier.weight(1f)) {
                                                    AccountsSummaryCard(
                                                        totalBalance = totalAccountsBalance,
                                                        totalMonthlySpent = totalMonthlySpentFromAccounts,
                                                        currency = defaultCurrency,
                                                        accountCount = accounts.size,
                                                        isReordering = false,
                                                        onToggleReorder = {
                                                            localGroupOrder = orderedGroups
                                                            isReorderingGroups = true
                                                        },
                                                    )
                                                }
                                                Box(modifier = Modifier.weight(1f)) {
                                                    BistPortfolioCard(
                                                        portfolio = bistPortfolio,
                                                        defaultCurrency = defaultCurrency,
                                                        exchangeRates = exchangeRates,
                                                        isRefreshing = isRefreshingPortfolio,
                                                        onRefreshQuotes = onRefreshPortfolio,
                                                        onClick = { showBistDetailSheet = true },
                                                    )
                                                }
                                            }
                                        } else {
                                            AccountsSummaryCard(
                                                totalBalance = totalAccountsBalance,
                                                totalMonthlySpent = totalMonthlySpentFromAccounts,
                                                currency = defaultCurrency,
                                                accountCount = accounts.size,
                                                isReordering = false,
                                                onToggleReorder = {
                                                    localGroupOrder = orderedGroups
                                                    isReorderingGroups = true
                                                },
                                            )
                                        }
                                    }

                                    val groupPairs = orderedGroups.chunked(2)
                                    items(groupPairs.size, key = { "group_pair_$it" }) { rowIdx ->
                                        val pair = groupPairs[rowIdx]
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                                            verticalAlignment = Alignment.Top,
                                        ) {
                                            pair.forEach { group ->
                                                val groupAccounts = accountsByGroup[group].orEmpty()
                                                Column(
                                                    modifier = Modifier.weight(1f),
                                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                                ) {
                                                    AccountGroupHeaderRow(
                                                        group = group,
                                                        onAddClick = { showAccountDialogForGroup = group },
                                                    )
                                                    if (groupAccounts.isEmpty()) {
                                                        EmptyGroupAccountCard(
                                                            onClick = { showAccountDialogForGroup = group },
                                                        )
                                                    } else {
                                                        groupAccounts.forEach { item ->
                                                            AccountItemCard(
                                                                item = item,
                                                                defaultCurrency = defaultCurrency,
                                                                exchangeRates = exchangeRates,
                                                                onEdit = { editingAccount = item.account },
                                                                onDelete = { pendingDeleteAccount = item.account },
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                            if (pair.size == 1) {
                                                Spacer(modifier = Modifier.weight(1f))
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.TopCenter,
                            ) {
                                LazyColumn(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .widthIn(max = 760.dp),
                                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 104.dp),
                                    verticalArrangement = Arrangement.spacedBy(14.dp),
                                ) {
                                    item {
                                        AccountsSummaryCard(
                                            totalBalance = totalAccountsBalance,
                                            totalMonthlySpent = totalMonthlySpentFromAccounts,
                                            currency = defaultCurrency,
                                            accountCount = accounts.size,
                                            isReordering = false,
                                            onToggleReorder = {
                                                localGroupOrder = orderedGroups
                                                isReorderingGroups = true
                                            },
                                        )
                                    }

                                    if (showBistCard) {
                                        item(key = "bist_portfolio_card") {
                                            BistPortfolioCard(
                                                portfolio = bistPortfolio,
                                                defaultCurrency = defaultCurrency,
                                                exchangeRates = exchangeRates,
                                                isRefreshing = isRefreshingPortfolio,
                                                onRefreshQuotes = onRefreshPortfolio,
                                                onClick = { showBistDetailSheet = true },
                                            )
                                        }
                                    }

                                    orderedGroups.forEach { group ->
                                        val groupAccounts = accountsByGroup[group].orEmpty()
                                        item(key = "group_header_${group.name}") {
                                            AccountGroupHeaderRow(
                                                group = group,
                                                onAddClick = { showAccountDialogForGroup = group },
                                            )
                                        }

                                        if (groupAccounts.isEmpty()) {
                                            item(key = "group_empty_${group.name}") {
                                                EmptyGroupAccountCard(
                                                    onClick = { showAccountDialogForGroup = group },
                                                )
                                            }
                                        } else {
                                            items(groupAccounts, key = { it.account.id }) { item ->
                                                AccountItemCard(
                                                    item = item,
                                                    defaultCurrency = defaultCurrency,
                                                    exchangeRates = exchangeRates,
                                                    onEdit = { editingAccount = item.account },
                                                    onDelete = { pendingDeleteAccount = item.account },
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                    val myDebtsTotal = remember(debts, defaultCurrency, exchangeRates) {
                        debts
                            .filter { !it.isSettled && it.parsedDirection == DebtDirection.MY_DEBT }
                            .sumOf { exchangeRates.convert(it.amount, it.parsedCurrency, defaultCurrency) }
                    }
                    val owedToMeTotal = remember(debts, defaultCurrency, exchangeRates) {
                        debts
                            .filter { !it.isSettled && it.parsedDirection == DebtDirection.OWED_TO_ME }
                            .sumOf { exchangeRates.convert(it.amount, it.parsedCurrency, defaultCurrency) }
                    }
                    val visibleDebts = remember(debts, activeDebtDirection) {
                        debts.filter { it.parsedDirection == activeDebtDirection }
                    }

                    if (isTabletWide) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.TopCenter,
                        ) {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .widthIn(max = 1160.dp),
                                contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 4.dp, bottom = 104.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                item(key = "debts_summary") {
                                    DebtsSummaryCard(
                                        myDebtsTotal = myDebtsTotal,
                                        owedToMeTotal = owedToMeTotal,
                                        currency = defaultCurrency,
                                        onAddDebtClick = { showAddDebtDialog = true },
                                    )
                                }

                                item(key = "debts_filter_row") {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        DebtDirection.entries.forEach { dir ->
                                            val selected = activeDebtDirection == dir
                                            FilterChip(
                                                selected = selected,
                                                onClick = { activeDebtDirection = dir },
                                                label = {
                                                    Text(
                                                        if (dir == DebtDirection.MY_DEBT) {
                                                            stringResource(R.string.label_my_debts)
                                                        } else {
                                                            stringResource(R.string.label_owed_to_me)
                                                        }
                                                    )
                                                },
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier.testTag("debt_tab_${dir.name.lowercase()}"),
                                            )
                                        }
                                    }
                                }

                                if (visibleDebts.isEmpty()) {
                                    item(key = "debts_empty") {
                                        EmptyLedgerState(
                                            title = if (activeDebtDirection == DebtDirection.MY_DEBT) {
                                                "Kayıtlı borcunuz yok"
                                            } else {
                                                "Alacak kaydı yok"
                                            },
                                            subtitle = "Doğrudan buradan ekleyebilir veya hareket eklerken “Borç” kategorisini seçebilirsiniz.",
                                            actionLabel = stringResource(R.string.action_add_debt),
                                            onAction = {
                                                editingDebt = null
                                                showAddDebtDialog = true
                                            },
                                            showIllustration = false,
                                        )
                                    }
                                } else {
                                    val debtPairs = visibleDebts.chunked(2)
                                    items(debtPairs.size, key = { "debt_pair_$it" }) { rowIdx ->
                                        val pair = debtPairs[rowIdx]
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                                            verticalAlignment = Alignment.Top,
                                        ) {
                                            pair.forEach { debt ->
                                                Box(modifier = Modifier.weight(1f)) {
                                                    DebtItemCard(
                                                        debt = debt,
                                                        exchangeRates = exchangeRates,
                                                        onToggleSettled = { onToggleDebtSettled(debt) },
                                                        onEdit = {
                                                            editingDebt = debt
                                                            showAddDebtDialog = false
                                                        },
                                                        onDelete = { onDeleteDebt(debt) },
                                                    )
                                                }
                                            }
                                            if (pair.size == 1) {
                                                Spacer(modifier = Modifier.weight(1f))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.TopCenter,
                        ) {
                            LazyColumn(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .widthIn(max = 760.dp),
                                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 104.dp),
                                verticalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                item {
                                    DebtsSummaryCard(
                                        myDebtsTotal = myDebtsTotal,
                                        owedToMeTotal = owedToMeTotal,
                                        currency = defaultCurrency,
                                        onAddDebtClick = { showAddDebtDialog = true },
                                    )
                                }

                                item {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        DebtDirection.entries.forEach { dir ->
                                            val selected = activeDebtDirection == dir
                                            FilterChip(
                                                selected = selected,
                                                onClick = { activeDebtDirection = dir },
                                                label = {
                                                    Text(
                                                        if (dir == DebtDirection.MY_DEBT) {
                                                            stringResource(R.string.label_my_debts)
                                                        } else {
                                                            stringResource(R.string.label_owed_to_me)
                                                        }
                                                    )
                                                },
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier.testTag("debt_tab_${dir.name.lowercase()}"),
                                            )
                                        }
                                    }
                                }

                                if (visibleDebts.isEmpty()) {
                                    item {
                                        EmptyLedgerState(
                                            title = if (activeDebtDirection == DebtDirection.MY_DEBT) {
                                                "Kayıtlı borcunuz yok"
                                            } else {
                                                "Alacak kaydı yok"
                                            },
                                            subtitle = "Doğrudan buradan ekleyebilir veya hareket eklerken “Borç” kategorisini seçebilirsiniz.",
                                            actionLabel = stringResource(R.string.action_add_debt),
                                            onAction = {
                                                editingDebt = null
                                                showAddDebtDialog = true
                                            },
                                            showIllustration = false,
                                        )
                                    }
                                } else {
                                    items(visibleDebts, key = { it.id }) { debt ->
                                        DebtItemCard(
                                            debt = debt,
                                            exchangeRates = exchangeRates,
                                            onToggleSettled = { onToggleDebtSettled(debt) },
                                            onEdit = {
                                                editingDebt = debt
                                                showAddDebtDialog = false
                                            },
                                            onDelete = { onDeleteDebt(debt) },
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
    }

    val createGroup = showAccountDialogForGroup
    if (createGroup != null) {
        AccountEditorDialog(
            initialGroup = createGroup,
            existingAccount = null,
            defaultCurrency = defaultCurrency,
            onDismiss = { showAccountDialogForGroup = null },
            onSave = { name, group, initialBal, cur, statementDay, dueDay, allowNegativeBalance ->
                onAddAccount(name, group, initialBal, cur, statementDay, dueDay, allowNegativeBalance)
                showAccountDialogForGroup = null
            },
        )
    }

    val editAcc = editingAccount
    if (editAcc != null) {
        AccountEditorDialog(
            initialGroup = editAcc.parsedGroup,
            existingAccount = editAcc,
            defaultCurrency = editAcc.parsedCurrency,
            onDismiss = { editingAccount = null },
            onSave = { name, group, initialBal, cur, statementDay, dueDay, allowNegativeBalance ->
                onUpdateAccount(editAcc.id, name, group, initialBal, cur, statementDay, dueDay, allowNegativeBalance)
                editingAccount = null
            },
        )
    }

    val delAcc = pendingDeleteAccount
    if (delAcc != null) {
        AlertDialog(
            onDismissRequest = { pendingDeleteAccount = null },
            title = { Text("Hesap Silinsin mi?") },
            text = { Text("“${delAcc.name}” hesabı silinecektir. Geçmiş hareketleriniz korunur.") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteAccount(delAcc)
                        pendingDeleteAccount = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = LedgerTheme.extended.expense),
                ) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteAccount = null }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    if (showAddDebtDialog) {
        AddDebtDialog(
            initialDirection = activeDebtDirection,
            defaultCurrency = defaultCurrency,
            existingDebt = null,
            onDismiss = { showAddDebtDialog = false },
            onSave = { person, dir, amt, cur, note, dueDate ->
                onAddDebt(person, dir, amt, cur, note, dueDate)
                activeDebtDirection = dir
                showAddDebtDialog = false
            },
        )
    }

    val debtToEdit = editingDebt
    if (debtToEdit != null) {
        AddDebtDialog(
            initialDirection = debtToEdit.parsedDirection,
            defaultCurrency = debtToEdit.parsedCurrency,
            existingDebt = debtToEdit,
            onDismiss = { editingDebt = null },
            onSave = { person, dir, amt, cur, note, dueDate ->
                onUpdateDebt(debtToEdit.id, person, dir, amt, cur, note, dueDate)
                activeDebtDirection = dir
                editingDebt = null
            },
        )
    }

    if (showBistDetailSheet) {
        BistPortfolioDetailSheet(
            portfolio = bistPortfolio,
            defaultCurrency = defaultCurrency,
            exchangeRates = exchangeRates,
            isRefreshing = isRefreshingPortfolio,
            onRefreshQuotes = onRefreshPortfolio,
            onOpenTransfer = onOpenTransfer,
            onDismiss = { showBistDetailSheet = false },
            openingHoldings = openingHoldings,
            investmentAccounts = investmentAccounts,
            onUpsertOpeningHolding = onUpsertOpeningHolding,
            onDeleteOpeningHolding = onDeleteOpeningHolding,
        )
    }
}

@Composable
private fun AccountsSummaryCard(
    totalBalance: Double,
    totalMonthlySpent: Double,
    currency: CurrencyOption,
    accountCount: Int,
    isReordering: Boolean,
    onToggleReorder: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp)),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Hesaplardaki Toplam ($accountCount)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = formatCurrency(totalBalance, currency),
                        style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Bold,
                    )
                }
                OutlinedButton(
                    onClick = onToggleReorder,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("accounts_sort_groups_button"),
                ) {
                    Icon(
                        imageVector = if (isReordering) Icons.Rounded.Check else Icons.Rounded.SwapVert,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isReordering) "Bitti" else "Sırala")
                }
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = LedgerTheme.extended.expenseContainer.copy(alpha = 0.6f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Bu Ay Hesaplardan Harcanan",
                        style = MaterialTheme.typography.labelMedium,
                        color = LedgerTheme.extended.onExpenseContainer,
                    )
                    val spentSign = if (abs(totalMonthlySpent) < 0.005) "" else "-"
                    Text(
                        text = "$spentSign${formatCurrency(totalMonthlySpent, currency)}",
                        style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                        color = LedgerTheme.extended.expense,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
private fun AccountGroupHeaderRow(
    group: AccountGroup,
    onAddClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            modifier = Modifier.weight(1f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = group.icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = group.label,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        TextButton(
            onClick = onAddClick,
            modifier = Modifier.testTag("add_account_${group.name.lowercase()}"),
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(stringResource(R.string.action_add))
        }
    }
}

@Composable
private fun EmptyGroupAccountCard(
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                MaterialTheme.colorScheme.outlineVariant,
                RoundedCornerShape(16.dp),
            ),
    ) {
        Text(
            text = "Bu grupta hesap yok. Eklemek için dokunun.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
        )
    }
}

@Composable
private fun AccountItemCard(
    item: AccountComputed,
    defaultCurrency: CurrencyOption,
    exchangeRates: ExchangeRates,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val acc = item.account
    val accCurrency = acc.parsedCurrency
    val extended = LedgerTheme.extended
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp)),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = acc.parsedGroup.icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = acc.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = acc.parsedGroup.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = formatCurrency(item.currentBalance, accCurrency),
                        style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                        color = if (item.currentBalance >= 0) extended.income else extended.expense,
                        fontWeight = FontWeight.Bold,
                    )
                    if (accCurrency != defaultCurrency) {
                        Text(
                            text = "≈ ${formatCurrency(exchangeRates.convert(item.currentBalance, accCurrency, defaultCurrency), defaultCurrency)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (acc.parsedGroup == AccountGroup.CREDIT_CARD && (acc.statementDay != null || acc.dueDay != null)) {
                val daysUntilDue = acc.dueDay?.let { InstallmentHelper.daysUntilDue(it) }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    acc.statementDay?.let { sd ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                        ) {
                            Text(
                                text = "Kesim: Ayın $sd’i",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }
                    acc.dueDay?.let { dd ->
                        val isSoon = daysUntilDue != null && daysUntilDue <= 3
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (isSoon) extended.goldContainer else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                        ) {
                            Text(
                                text = when (daysUntilDue) {
                                    0 -> "Son ödeme: BUGÜN ($dd)"
                                    1 -> "Son ödeme: YARIN ($dd)"
                                    null -> "Son ödeme: Ayın $dd’i"
                                    else -> "Son ödeme: Ayın $dd’i ($daysUntilDue gün)"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isSoon) extended.onGoldContainer else MaterialTheme.colorScheme.onPrimaryContainer,
                                fontWeight = if (isSoon) FontWeight.Bold else FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                ) {
                    Text(
                        text = "Bu ay harcama: ${formatCurrency(item.monthlySpent, accCurrency)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
                Row {
                    IconButton(onClick = onEdit) {
                        Icon(
                            Icons.Rounded.Edit,
                            contentDescription = "Hesabı düzenle",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = "Hesabı sil",
                            tint = extended.expense,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DebtsSummaryCard(
    myDebtsTotal: Double,
    owedToMeTotal: Double,
    currency: CurrencyOption,
    onAddDebtClick: () -> Unit,
) {
    val extended = LedgerTheme.extended
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp)),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = extended.expenseContainer.copy(alpha = 0.7f),
                    modifier = Modifier.weight(1f),
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = stringResource(R.string.label_my_debts),
                            style = MaterialTheme.typography.labelSmall,
                            color = extended.onExpenseContainer,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = formatCurrency(myDebtsTotal, currency),
                            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                            color = extended.expense,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = extended.incomeContainer.copy(alpha = 0.7f),
                    modifier = Modifier.weight(1f),
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = stringResource(R.string.label_owed_to_me),
                            style = MaterialTheme.typography.labelSmall,
                            color = extended.onIncomeContainer,
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = formatCurrency(owedToMeTotal, currency),
                            style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                            color = extended.income,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            Button(
                onClick = onAddDebtClick,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("add_debt_button"),
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.action_add_debt))
            }
        }
    }
}

@Composable
private fun DebtItemCard(
    debt: DebtRecord,
    exchangeRates: ExchangeRates,
    onToggleSettled: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val extended = LedgerTheme.extended
    val isMyDebt = debt.parsedDirection == DebtDirection.MY_DEBT
    val accent = if (debt.isSettled) {
        MaterialTheme.colorScheme.onSurfaceVariant
    } else if (isMyDebt) {
        extended.expense
    } else {
        extended.income
    }
    val debtCur = debt.parsedCurrency
    val tryEq = if (debtCur != CurrencyOption.TRY) exchangeRates.toTry(debt.amount, debtCur) else null

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp)),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onToggleSettled,
                modifier = Modifier.testTag("debt_toggle_${debt.id}"),
            ) {
                Icon(
                    imageVector = if (debt.isSettled) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                    contentDescription = if (debt.isSettled) "Ödenmedi olarak işaretle" else "Ödendi olarak işaretle",
                    tint = if (debt.isSettled) extended.income else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = debt.personName,
                    style = MaterialTheme.typography.titleMedium.copy(
                        textDecoration = if (debt.isSettled) TextDecoration.LineThrough else TextDecoration.None,
                    ),
                    color = if (debt.isSettled) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val subtitle = buildString {
                    if (debt.isSettled) append("Kapandı")
                    else if (!debt.note.isNullOrBlank()) append(debt.note)
                    else if (!debt.linkedTransactionId.isNullOrBlank()) append("Hareketten eklendi")
                    else append(debt.parsedDirection.label)
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (debt.dueDate != null && !debt.isSettled) {
                    val dueInfo = remember(debt.dueDate) {
                        val nowStart = Calendar.getInstance().apply {
                            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
                            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                        }.timeInMillis
                        val dueStart = Calendar.getInstance().apply {
                            time = debt.dueDate.toDate()
                            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
                            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                        }.timeInMillis
                        val days = ((dueStart - nowStart) / (24L * 60L * 60L * 1000L)).toInt()
                        days to formatDateTime(debt.dueDate).substringBefore(",")
                    }
                    val diffDays = dueInfo.first
                    val dateLabel = dueInfo.second
                    val isOverdue = diffDays < 0
                    val isUrgent = diffDays in 0..1
                    Spacer(modifier = Modifier.height(3.dp))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = when {
                            isOverdue -> extended.expenseContainer
                            isUrgent -> extended.goldContainer
                            else -> MaterialTheme.colorScheme.surfaceVariant
                        },
                    ) {
                        Text(
                            text = when {
                                isOverdue -> "Vadesi geçti • $dateLabel"
                                diffDays == 0 -> "Vade: Bugün"
                                diffDays == 1 -> "Vade: Yarın"
                                else -> "Vade: $dateLabel"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = when {
                                isOverdue -> extended.expense
                                isUrgent -> extended.onGoldContainer
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            fontWeight = if (isOverdue || isUrgent) FontWeight.Bold else FontWeight.Medium,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = formatCurrency(debt.amount, debtCur),
                    style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                    color = accent,
                    fontWeight = FontWeight.Bold,
                )
                if (tryEq != null) {
                    Text(
                        text = "≈ ${formatCurrency(tryEq, CurrencyOption.TRY)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            IconButton(
                onClick = onEdit,
                modifier = Modifier.testTag("debt_edit_${debt.id}"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = "Borcu düzenle",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.testTag("debt_delete_${debt.id}"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Borcu sil",
                    tint = extended.expense,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun AddDebtDialog(
    initialDirection: DebtDirection,
    defaultCurrency: CurrencyOption,
    existingDebt: DebtRecord? = null,
    onDismiss: () -> Unit,
    onSave: (person: String, direction: DebtDirection, amount: Double, currency: CurrencyOption, note: String?, dueDate: Timestamp?) -> Unit,
) {
    val context = LocalContext.current
    var direction by remember(existingDebt) { mutableStateOf(existingDebt?.parsedDirection ?: initialDirection) }
    var person by remember(existingDebt) { mutableStateOf(existingDebt?.personName.orEmpty()) }
    var amountRaw by remember(existingDebt) {
        mutableStateOf(
            existingDebt?.amount?.let { amt ->
                if (amt % 1.0 == 0.0) amt.toLong().toString()
                else amt.toString().replace('.', ',')
            }.orEmpty()
        )
    }
    var currency by remember(existingDebt) { mutableStateOf(existingDebt?.parsedCurrency ?: defaultCurrency) }
    var note by remember(existingDebt) { mutableStateOf(existingDebt?.note.orEmpty()) }
    var dueDateMillis by remember(existingDebt) { mutableStateOf(existingDebt?.dueDate?.toDate()?.time) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.Handshake, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
        },
        title = { Text(if (existingDebt == null) stringResource(R.string.action_add_debt) else "Borcu Düzenle") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DebtDirection.entries.forEach { dir ->
                        FilterChip(
                            selected = direction == dir,
                            onClick = { direction = dir },
                            label = { Text(dir.label) },
                        )
                    }
                }
                OutlinedTextField(
                    value = person,
                    onValueChange = { person = it; errorMsg = null },
                    label = { Text("Kişi veya Kurum") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = amountRaw,
                    onValueChange = { amountRaw = it; errorMsg = null },
                    label = { Text("Tutar") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CurrencyOption.entries.forEach { cur ->
                        FilterChip(
                            selected = currency == cur,
                            onClick = { currency = cur },
                            label = { Text(cur.symbol + " " + cur.code) },
                        )
                    }
                }
                Surface(
                    onClick = {
                        val cal = Calendar.getInstance().apply {
                            dueDateMillis?.let { timeInMillis = it }
                        }
                        DatePickerDialog(
                            context,
                            { _, y, m, d ->
                                cal.set(y, m, d, 12, 0, 0)
                                cal.set(Calendar.MILLISECOND, 0)
                                dueDateMillis = cal.timeInMillis
                            },
                            cal.get(Calendar.YEAR),
                            cal.get(Calendar.MONTH),
                            cal.get(Calendar.DAY_OF_MONTH),
                        ).show()
                    },
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("debt_dialog_due_date_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CalendarToday,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = dueDateMillis?.let {
                                "Vade: ${formatDateTime(Timestamp(Date(it))).substringBefore(",")}"
                            } ?: "Vade tarihi seç",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f),
                        )
                        if (dueDateMillis != null) {
                            IconButton(
                                onClick = { dueDateMillis = null },
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Vade tarihini temizle",
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Not") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (errorMsg != null) {
                    Text(errorMsg!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmedPerson = person.trim()
                    val parsedAmt = parseLocalizedAmount(amountRaw)
                    when {
                        trimmedPerson.isEmpty() -> errorMsg = "Lütfen kişi veya kurum adını girin."
                        parsedAmt == null || parsedAmt <= 0.0 -> errorMsg = "0'dan büyük bir tutar girin."
                        else -> onSave(
                            trimmedPerson,
                            direction,
                            parsedAmt,
                            currency,
                            note.trim().takeIf { it.isNotEmpty() },
                            dueDateMillis?.let { Timestamp(Date(it)) },
                        )
                    }
                }
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}
