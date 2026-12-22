package com.example.ui.components

import android.Manifest
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Drafts
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.R
import com.example.ai.ScannedReceiptResult
import com.example.data.AccountGroup
import com.example.data.AccountRecord
import com.example.data.BistHoldingPosition
import com.example.data.BistPortfolioSummary
import com.example.data.BistQuote
import com.example.data.BistSellAvailability
import com.example.data.BistSettlementMode
import com.example.data.CATEGORY_BIST_STOCK
import com.example.data.CATEGORY_DEBT
import com.example.data.CATEGORY_TRANSFER
import com.example.data.CategoryOption
import com.example.data.CurrencyOption
import com.example.data.DebtDirection
import com.example.data.ExchangeRates
import com.example.data.InstallmentHelper
import com.example.data.LedgerDefaults
import com.example.data.LedgerRepository
import com.example.data.PaymentMethod
import com.example.data.RecurrencePeriod
import com.example.data.RecurrenceUnit
import com.example.data.TransactionRecord
import com.example.data.TransactionType
import com.example.data.addBusinessDaysMillis
import com.example.data.computeAccountCurrentBalance
import com.example.data.computeBistSellAvailability
import com.example.data.findBistTimelineConflict
import com.example.ui.BistTradeBatchEntry
import com.example.ui.QuickEntryRequest
import com.example.ui.theme.LedgerTheme
import com.example.util.BistTradeDraftItem
import com.example.util.CalculatorEvaluator
import com.example.util.DraftPreferences
import com.example.util.EntryDraft
import com.example.util.detectDeviceLabel
import com.example.util.formatCurrency
import com.example.util.formatDateTime
import com.example.util.parseLocalizedAmount
import com.google.firebase.Timestamp
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID

private enum class PendingUnsavedAction {
    CLOSE,
    OPEN_DRAFTS,
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun QuickEntrySheet(
    request: QuickEntryRequest,
    defaultCurrency: CurrencyOption,
    exchangeRates: ExchangeRates,
    expenseCategories: List<CategoryOption>,
    incomeCategories: List<CategoryOption>,
    accounts: List<AccountRecord>,
    bistPortfolio: BistPortfolioSummary = BistPortfolioSummary(emptyList(), 0.0, 0.0, 0.0, 0.0),
    recentMerchants: List<String>,
    isSaving: Boolean,
    isScanningReceipt: Boolean,
    scanError: String?,
    latestScannedReceipt: Pair<Int, ScannedReceiptResult>?,
    isFetchingBistPrice: Boolean,
    bistError: String?,
    latestBistQuote: Pair<Int, BistQuote>?,
    onScanReceipt: (Uri) -> Unit,
    onClearScanError: () -> Unit,
    onRefreshRates: () -> Unit,
    onFetchBistPrice: (String) -> Unit,
    onClearBistError: () -> Unit,
    onLaunchExternalIntent: () -> Unit = {},
    onQuickCreateAccount: (
        name: String,
        group: AccountGroup,
        initialBalance: Double,
        currency: CurrencyOption,
        statementDay: Int?,
        dueDay: Int?,
        allowNegativeBalance: Boolean,
        onCreated: (AccountRecord) -> Unit,
    ) -> Unit = { _, _, _, _, _, _, _, _ -> },
    transactions: List<TransactionRecord> = emptyList(),
    onSaveBistTradesBatch: (
        entries: List<BistTradeBatchEntry>,
        note: String?,
        deviceLabel: String,
        date: Timestamp,
        onComplete: (Boolean) -> Unit,
    ) -> Unit = { _, _, _, _, onComplete -> onComplete(false) },
    onSave: (
        editingId: String?,
        type: TransactionType,
        amount: Double,
        currency: CurrencyOption,
        category: String,
        merchant: String,
        paymentMethod: String,
        note: String?,
        deviceLabel: String,
        transactionDate: Timestamp,
        stockTicker: String?,
        stockQuantity: Double?,
        stockUnitPrice: Double?,
        commission: Double?,
        accountId: String?,
        accountName: String?,
        toAccountId: String?,
        toAccountName: String?,
        debtDirection: DebtDirection?,
        debtDueDate: Timestamp?,
        recurrencePeriod: RecurrencePeriod,
        customIntervalValue: Int?,
        customIntervalUnit: RecurrenceUnit?,
        installmentCount: Int?,
        settlementDate: Timestamp?,
        fundingAccountId: String?,
        fundingAccountName: String?,
        fundingAmountTry: Double?,
    ) -> Unit,
    onDelete: ((TransactionRecord) -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val extended = LedgerTheme.extended
    val editing = request.editingRecord
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val coroutineScope = rememberCoroutineScope()

    val isEditingBist = editing != null &&
        (editing.isBistBuy || editing.isBistSell || editing.category.equals(CATEGORY_BIST_STOCK, ignoreCase = true))

    val investmentAccounts = remember(accounts) {
        accounts.filter { it.parsedGroup == AccountGroup.INVESTMENT }
    }
    val fundingAccounts = remember(accounts) {
        accounts.filter { it.parsedGroup != AccountGroup.INVESTMENT }
    }

    // Mutually exclusive mode: Normal entry ("Yeni Kayıt") vs Dedicated Borsa mode ("Borsa İşlemi")
    var isBorsaMode by remember(request) {
        mutableStateOf(
            request.initialBorsaMode ||
                isEditingBist ||
                request.initialCategory.equals(CATEGORY_BIST_STOCK, ignoreCase = true)
        )
    }

    var selectedType by remember(request) {
        val initial = editing?.parsedType ?: request.initialType
        mutableStateOf(
            if (request.initialBorsaMode && initial == TransactionType.TRANSFER) {
                TransactionType.EXPENSE
            } else {
                initial
            }
        )
    }
    var selectedCurrency by remember(request) {
        mutableStateOf(editing?.parsedCurrency ?: defaultCurrency)
    }
    var amountText by remember(request) {
        mutableStateOf(editing?.amount?.let { CalculatorEvaluator.formatResult(it) } ?: "")
    }
    val activeCategories = remember(selectedType, expenseCategories, incomeCategories) {
        val raw = if (selectedType == TransactionType.EXPENSE) expenseCategories else incomeCategories
        raw.filterNot { it.name.equals(CATEGORY_BIST_STOCK, ignoreCase = true) }
    }
    var selectedCategory by remember(request) {
        val candidate = editing?.category ?: request.initialCategory
        val fallback = (if (selectedType == TransactionType.EXPENSE) expenseCategories else incomeCategories)
            .firstOrNull { !it.name.equals(CATEGORY_BIST_STOCK, ignoreCase = true) }?.name
            ?: if (selectedType == TransactionType.EXPENSE) "Market" else "Maaş"
        mutableStateOf(
            if (candidate.isNullOrBlank() || candidate.equals(CATEGORY_BIST_STOCK, ignoreCase = true)) fallback else candidate
        )
    }
    var merchantText by remember(request) {
        mutableStateOf(editing?.merchant ?: request.initialMerchant ?: "")
    }
    var selectedPayment by remember(request) {
        mutableStateOf(
            editing?.paymentMethod
                ?: request.initialPaymentMethod
                ?: if ((editing?.parsedType ?: request.initialType) == TransactionType.TRANSFER) {
                    PaymentMethod.TRANSFER.label
                } else {
                    PaymentMethod.CASH.label
                }
        )
    }
    var noteText by remember(request) {
        mutableStateOf(editing?.note ?: "")
    }
    var selectedMillis by remember(request) {
        mutableLongStateOf(editing?.effectiveDate?.toDate()?.time ?: System.currentTimeMillis())
    }

    // Account selection state
    val initialSourceAcc = remember(request, accounts) {
        editing?.accountId?.let { id -> accounts.firstOrNull { it.id == id } }
    }
    val initialTargetAcc = remember(request, accounts) {
        editing?.toAccountId?.let { id -> accounts.firstOrNull { it.id == id } }
    }
    val initialGroup = remember(request, initialSourceAcc) {
        initialSourceAcc?.parsedGroup ?: AccountGroup.defaultForPaymentMethod(selectedPayment)
    }
    var selectedAccountGroup by remember(request) { mutableStateOf(initialGroup) }
    var selectedAccountId by remember(request) {
        mutableStateOf(
            editing?.accountId ?: accounts.filter { it.parsedGroup == initialGroup }.singleOrNull()?.id
        )
    }
    var toAccountGroup by remember(request) {
        mutableStateOf(initialTargetAcc?.parsedGroup ?: AccountGroup.BANK)
    }
    var toAccountId by remember(request) {
        mutableStateOf(editing?.toAccountId)
    }
    var accountManualOverride by remember(request) {
        mutableStateOf(editing?.accountId != null)
    }
    var transferAccountsError by remember { mutableStateOf<String?>(null) }

    // BIST account selection (supports multiple BIST accounts)
    var selectedBistAccountId by remember(request) {
        mutableStateOf(
            editing?.accountId?.takeIf { id -> investmentAccounts.any { it.id == id } }
                ?: investmentAccounts.firstOrNull()?.id
        )
    }
    LaunchedEffect(investmentAccounts, isBorsaMode) {
        if (isBorsaMode && (selectedBistAccountId == null || investmentAccounts.none { it.id == selectedBistAccountId })) {
            selectedBistAccountId = investmentAccounts.firstOrNull()?.id
        }
    }

    // Debt details when category == "Borç"
    var debtDirection by remember(request) {
        mutableStateOf(
            if ((editing?.parsedType ?: request.initialType) == TransactionType.EXPENSE) {
                DebtDirection.MY_DEBT
            } else {
                DebtDirection.OWED_TO_ME
            }
        )
    }
    var debtDueDateMillis by remember(request) { mutableStateOf<Long?>(null) }
    var categoriesExpanded by remember(request) { mutableStateOf(false) }

    var selectedRecurrence by remember(request) { mutableStateOf(RecurrencePeriod.NONE) }
    var customIntervalText by remember(request) { mutableStateOf("2") }
    var customIntervalUnit by remember(request) { mutableStateOf(RecurrenceUnit.WEEK) }
    var installmentCount by remember(request) { mutableIntStateOf(1) }

    // Unified in-app numeric + calculator keyboard state
    var activeNumericField by remember(request) {
        mutableStateOf<NumericFieldTarget?>(
            if (isBorsaMode) NumericFieldTarget.BIST_QTY else NumericFieldTarget.AMOUNT
        )
    }
    var showCalcOpsOnKeypad by remember(request) { mutableStateOf(false) }
    var eftCommissionText by remember(request) {
        mutableStateOf(
            if (!isEditingBist) {
                editing?.commission?.takeIf { it > 0.0 }?.let { CalculatorEvaluator.formatResult(it) } ?: ""
            } else ""
        )
    }

    // Multi-trade BIST rows state (single source of truth in Borsa mode)
    var bistTrades by remember(request) {
        val initialSettlement = if (editing != null && editing.isBistSell) {
            val sMillis = editing.settlementDate?.toDate()?.time
            val tMillis = editing.effectiveDate.toDate().time
            if (sMillis != null && sMillis > tMillis + 60_000L) BistSettlementMode.T_PLUS_2 else BistSettlementMode.IMMEDIATE
        } else {
            BistSettlementMode.T_PLUS_2
        }
        mutableStateOf(
            listOf(
                BistTradeDraftItem(
                    stockTicker = editing?.stockTicker ?: "",
                    stockQuantity = editing?.stockQuantity?.takeIf { it > 0.0 }?.let { CalculatorEvaluator.formatResult(it) } ?: "",
                    stockUnitPrice = editing?.stockUnitPrice?.takeIf { it > 0.0 }?.let { CalculatorEvaluator.formatResult(it) } ?: "",
                    stockCommission = if (isEditingBist) {
                        editing?.commission?.takeIf { it > 0.0 }?.let { CalculatorEvaluator.formatResult(it) } ?: ""
                    } else "",
                    stockSettlementMode = initialSettlement,
                    selectedBistAccountId = selectedBistAccountId,
                )
            )
        )
    }
    var activeBistTradeIndex by remember(request) { mutableIntStateOf(0) }
    var fetchingQuoteRowIndex by remember { mutableIntStateOf(0) }
    var fundingAccountId by remember(request) { mutableStateOf<String?>(null) }

    var amountError by remember { mutableStateOf<String?>(null) }
    var merchantError by remember { mutableStateOf<String?>(null) }
    var bistRowErrors by remember { mutableStateOf<Map<Int, String>>(emptyMap()) }
    var fundingError by remember { mutableStateOf<String?>(null) }
    var accountBalanceError by remember { mutableStateOf<String?>(null) }

    // Drafts state
    var drafts by remember { mutableStateOf(DraftPreferences.loadDrafts(context)) }
    var loadedDraftId by remember(request) { mutableStateOf<String?>(null) }
    var showDraftsDialog by remember { mutableStateOf(false) }
    var pendingUnsavedAction by remember { mutableStateOf<PendingUnsavedAction?>(null) }

    val coroutineBring = remember { BringIntoViewRequester() }
    val amountBringIntoView = remember { BringIntoViewRequester() }
    val transferBringIntoView = remember { BringIntoViewRequester() }
    val bistBringIntoView = remember { BringIntoViewRequester() }
    val fundingBringIntoView = remember { BringIntoViewRequester() }
    val merchantBringIntoView = remember { BringIntoViewRequester() }

    val selectedBistAccount = remember(investmentAccounts, selectedBistAccountId) {
        investmentAccounts.firstOrNull { it.id == selectedBistAccountId }
            ?: investmentAccounts.firstOrNull()
    }
    val activeBorsaCashBalanceTry = remember(bistPortfolio, selectedBistAccount) {
        if (selectedBistAccount != null) {
            bistPortfolio.accountCashBalancesTry[selectedBistAccount.id] ?: selectedBistAccount.initialBalance
        } else {
            bistPortfolio.borsaCashBalanceTry
        }
    }

    // Current balance map for every account (for non-negative balance checks & funding picker display)
    val accountBalances = remember(accounts, transactions, exchangeRates, bistPortfolio) {
        accounts.associate { acc ->
            val bal = if (acc.parsedGroup == AccountGroup.INVESTMENT) {
                bistPortfolio.accountCashBalancesTry[acc.id] ?: acc.initialBalance
            } else {
                computeAccountCurrentBalance(acc, transactions, exchangeRates)
            }
            acc.id to bal
        }
    }

    val isTransfer = !isBorsaMode && selectedType == TransactionType.TRANSFER
    val isBistSell = isBorsaMode && selectedType == TransactionType.INCOME
    val isBistBuy = isBorsaMode && selectedType == TransactionType.EXPENSE
    val isDebtCategory = !isBorsaMode && !isTransfer && selectedCategory.equals(CATEGORY_DEBT, ignoreCase = true)
    // Hide Havale/EFT commission on INCOME transactions
    val showEftCommissionField = !isBorsaMode && (isTransfer || (selectedType == TransactionType.EXPENSE && selectedAccountGroup == AccountGroup.BANK))
    val showInstallmentSection = !isBorsaMode &&
        editing == null &&
        selectedType == TransactionType.EXPENSE &&
        selectedAccountGroup == AccountGroup.CREDIT_CARD

    fun resolveNumber(raw: String): Double? =
        CalculatorEvaluator.evaluate(raw) ?: parseLocalizedAmount(raw)

    fun formSignature(): String = buildString {
        append(isBorsaMode).append('|')
        append(selectedType.name).append('|')
        append(amountText.trim()).append('|')
        append(merchantText.trim()).append('|')
        append(noteText.trim()).append('|')
        append(eftCommissionText.trim()).append('|')
        bistTrades.forEach { t ->
            append(t.stockTicker.trim()).append(':')
            append(t.stockQuantity.trim()).append(':')
            append(t.stockUnitPrice.trim()).append(':')
            append(t.stockCommission.trim()).append(';')
        }
    }

    var cleanSignature by remember(request) { mutableStateOf(formSignature()) }

    fun hasDirtyDraftChanges(): Boolean {
        if (editing != null) return false
        val currentSig = formSignature()
        if (currentSig == cleanSignature) return false
        return if (isBorsaMode) {
            noteText.isNotBlank() || bistTrades.any {
                it.stockTicker.isNotBlank() ||
                    it.stockQuantity.isNotBlank() ||
                    it.stockUnitPrice.isNotBlank() ||
                    it.stockCommission.isNotBlank()
            }
        } else {
            amountText.isNotBlank() ||
                merchantText.isNotBlank() ||
                noteText.isNotBlank() ||
                eftCommissionText.isNotBlank()
        }
    }

    fun buildCurrentDraft(): EntryDraft = EntryDraft(
        id = loadedDraftId ?: UUID.randomUUID().toString(),
        updatedAtMillis = System.currentTimeMillis(),
        isBorsaMode = isBorsaMode,
        type = if (isBorsaMode && selectedType == TransactionType.TRANSFER) TransactionType.EXPENSE else selectedType,
        amountInput = amountText,
        currency = selectedCurrency,
        category = selectedCategory,
        merchant = merchantText,
        note = noteText,
        selectedGroup = selectedAccountGroup,
        selectedAccountId = if (isBorsaMode) selectedBistAccountId else selectedAccountId,
        selectedToAccountId = toAccountId,
        eftCommissionInput = eftCommissionText,
        dateTimeMillis = selectedMillis,
        bistTrades = bistTrades.map { it.copy(selectedBistAccountId = selectedBistAccountId, selectedFundingAccountId = fundingAccountId) },
    )

    fun applyDraft(draft: EntryDraft) {
        loadedDraftId = draft.id
        isBorsaMode = draft.isBorsaMode
        selectedType = if (draft.isBorsaMode && draft.type == TransactionType.TRANSFER) TransactionType.EXPENSE else draft.type
        amountText = draft.amountInput
        selectedCurrency = draft.currency
        if (draft.category.isNotBlank()) selectedCategory = draft.category
        merchantText = draft.merchant
        noteText = draft.note
        draft.selectedGroup?.let { selectedAccountGroup = it }
        if (draft.isBorsaMode) {
            selectedBistAccountId = draft.selectedAccountId ?: investmentAccounts.firstOrNull()?.id
            bistTrades = draft.bistTrades.ifEmpty { listOf(BistTradeDraftItem()) }
            activeBistTradeIndex = 0
            fundingAccountId = draft.bistTrades.firstOrNull()?.selectedFundingAccountId
            activeNumericField = NumericFieldTarget.BIST_QTY
        } else {
            selectedAccountId = draft.selectedAccountId
            toAccountId = draft.selectedToAccountId
            eftCommissionText = draft.eftCommissionInput
            activeNumericField = NumericFieldTarget.AMOUNT
        }
        selectedMillis = draft.dateTimeMillis
        amountError = null
        merchantError = null
        bistRowErrors = emptyMap()
        fundingError = null
        accountBalanceError = null
        transferAccountsError = null
        cleanSignature = buildString {
            append(draft.isBorsaMode).append('|')
            append((if (draft.isBorsaMode && draft.type == TransactionType.TRANSFER) TransactionType.EXPENSE else draft.type).name).append('|')
            append(draft.amountInput.trim()).append('|')
            append(draft.merchant.trim()).append('|')
            append(draft.note.trim()).append('|')
            append(draft.eftCommissionInput.trim()).append('|')
            (if (draft.isBorsaMode) draft.bistTrades.ifEmpty { listOf(BistTradeDraftItem()) } else bistTrades).forEach { t ->
                append(t.stockTicker.trim()).append(':')
                append(t.stockQuantity.trim()).append(':')
                append(t.stockUnitPrice.trim()).append(':')
                append(t.stockCommission.trim()).append(';')
            }
        }
    }

    fun requestAttemptClose() {
        if (hasDirtyDraftChanges()) {
            pendingUnsavedAction = PendingUnsavedAction.CLOSE
        } else {
            onDismiss()
        }
    }

    fun requestOpenDrafts() {
        drafts = DraftPreferences.loadDrafts(context)
        if (hasDirtyDraftChanges()) {
            pendingUnsavedAction = PendingUnsavedAction.OPEN_DRAFTS
        } else {
            showDraftsDialog = true
        }
    }

    val sellableHoldings = remember(bistPortfolio.holdings, editing) {
        val base = bistPortfolio.holdings.toMutableList()
        if (editing != null && editing.isBistSell) {
            val editTicker = editing.stockTicker?.trim()?.uppercase()
                ?: editing.merchant.trim().uppercase().removePrefix("BIST:").trim()
            val editQty = editing.stockQuantity?.takeIf { it > 0.0 } ?: 0.0
            if (editTicker.isNotEmpty() && editQty > 0.0) {
                val idx = base.indexOfFirst { it.ticker.equals(editTicker, ignoreCase = true) }
                if (idx >= 0) {
                    val h = base[idx]
                    base[idx] = h.copy(totalLots = h.totalLots + editQty)
                } else {
                    val up = editing.stockUnitPrice?.takeIf { it > 0.0 } ?: (editing.amount / editQty)
                    base.add(
                        BistHoldingPosition(
                            ticker = editTicker,
                            totalLots = editQty,
                            totalCostTry = editing.amount,
                            avgCostPerLotTry = up,
                            currentUnitPriceTry = up,
                            currentValueTry = editing.amount,
                            profitLossTry = 0.0,
                            profitLossPercent = 0.0,
                            hasLiveQuote = false,
                        )
                    )
                }
            }
        }
        base.sortedByDescending { it.currentValueTry }
    }

    val availableBorsaTransferCashTry = remember(bistPortfolio, selectedAccountId, accounts, editing, exchangeRates) {
        val fromAcc = accounts.firstOrNull { it.id == selectedAccountId }
        var avail = if (fromAcc != null && fromAcc.parsedGroup == AccountGroup.INVESTMENT) {
            bistPortfolio.accountCashBalancesTry[fromAcc.id] ?: fromAcc.initialBalance
        } else {
            bistPortfolio.borsaCashBalanceTry
        }
        if (editing != null &&
            editing.parsedType == TransactionType.TRANSFER &&
            fromAcc != null &&
            editing.accountId == fromAcc.id
        ) {
            val origOut = editing.amount + (editing.commission ?: 0.0)
            avail += exchangeRates.toTry(origOut, editing.parsedCurrency) ?: origOut
        }
        avail.coerceAtLeast(0.0)
    }

    // Ensure sell rows select a valid owned holding when switching to Sell mode
    LaunchedEffect(isBorsaMode, isBistSell, sellableHoldings) {
        if (isBorsaMode && isBistSell && sellableHoldings.isNotEmpty()) {
            val updated = bistTrades.map { row ->
                val matches = sellableHoldings.firstOrNull { it.ticker.equals(row.stockTicker, ignoreCase = true) }
                if (matches == null) {
                    val first = sellableHoldings.first()
                    row.copy(
                        stockTicker = first.ticker,
                        stockUnitPrice = row.stockUnitPrice.ifBlank {
                            CalculatorEvaluator.formatResult(first.currentUnitPriceTry)
                        },
                    )
                } else row
            }
            if (updated != bistTrades) bistTrades = updated
        }
    }

    // Apply scanned receipt result (normal mode)
    LaunchedEffect(latestScannedReceipt?.first) {
        val result = latestScannedReceipt?.second ?: return@LaunchedEffect
        isBorsaMode = false
        selectedType = TransactionType.EXPENSE
        selectedCurrency = result.currency
        amountText = CalculatorEvaluator.formatResult(result.totalAmount)
        selectedCategory = result.category
        merchantText = result.merchant
        selectedPayment = result.paymentMethod
        if (!accountManualOverride) {
            val grp = AccountGroup.defaultForPaymentMethod(result.paymentMethod)
            selectedAccountGroup = grp
            val single = accounts.filter { it.parsedGroup == grp }.singleOrNull()
            if (single != null) selectedAccountId = single.id
        }
        result.dateMillis?.let { selectedMillis = it }
        if (result.noteDetails.isNotBlank()) {
            noteText = result.noteDetails.take(LedgerRepository.MAX_NOTE_LEN)
        }
        amountError = null
        merchantError = null
    }

    // Apply fetched BIST quote to the requested trade row
    LaunchedEffect(latestBistQuote?.first) {
        val quote = latestBistQuote?.second ?: return@LaunchedEffect
        val targetIdx = fetchingQuoteRowIndex.coerceIn(0, (bistTrades.size - 1).coerceAtLeast(0))
        if (targetIdx < bistTrades.size) {
            bistTrades = bistTrades.toMutableList().apply {
                this[targetIdx] = this[targetIdx].copy(
                    stockTicker = quote.ticker,
                    stockUnitPrice = CalculatorEvaluator.formatResult(quote.priceTry),
                )
            }
        }
        selectedCurrency = CurrencyOption.TRY
    }

    // Camera & Gallery launchers
    var tempCameraUri by remember { mutableStateOf<Uri?>(null) }
    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            onClearScanError()
            onScanReceipt(uri)
        }
    }
    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture(),
    ) { success ->
        val uri = tempCameraUri
        if (success && uri != null) {
            onClearScanError()
            onScanReceipt(uri)
        }
    }
    val cameraPermissionDeniedMsg = stringResource(R.string.entry_camera_permission_denied)
    val startCameraCapture = {
        val receiptsDir = File(context.cacheDir, "receipts").apply { mkdirs() }
        val photoFile = File(receiptsDir, "receipt_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            photoFile,
        )
        tempCameraUri = uri
        onLaunchExternalIntent()
        takePictureLauncher.launch(uri)
    }
    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) startCameraCapture()
        else Toast.makeText(context, cameraPermissionDeniedMsg, Toast.LENGTH_LONG).show()
    }
    val launchCamera: () -> Unit = {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA,
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) startCameraCapture()
        else {
            onLaunchExternalIntent()
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }
    val launchGallery: () -> Unit = {
        onLaunchExternalIntent()
        galleryLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    LaunchedEffect(request.openScannerOnStart) {
        if (request.openScannerOnStart && editing == null && !isBorsaMode) {
            val hasCamera = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.CAMERA,
            ) == PackageManager.PERMISSION_GRANTED
            if (hasCamera) startCameraCapture()
            else {
                onLaunchExternalIntent()
                cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
            }
        }
    }

    val accentColor by animateColorAsState(
        targetValue = when {
            isBorsaMode && selectedType == TransactionType.EXPENSE -> extended.income
            isBorsaMode && selectedType == TransactionType.INCOME -> extended.expense
            selectedType == TransactionType.EXPENSE -> extended.expense
            selectedType == TransactionType.INCOME -> extended.income
            else -> extended.transfer
        },
        label = "entry_accent",
    )

    val parsedAmountForPreview = remember(amountText) { resolveNumber(amountText) }
    val parsedEftCommission = remember(eftCommissionText, showEftCommissionField) {
        if (showEftCommissionField) (resolveNumber(eftCommissionText) ?: 0.0).coerceAtLeast(0.0) else 0.0
    }
    val tryPreview = remember(parsedAmountForPreview, selectedCurrency, exchangeRates) {
        if (!isBorsaMode && selectedCurrency != CurrencyOption.TRY && parsedAmountForPreview != null && parsedAmountForPreview > 0.0) {
            exchangeRates.toTry(parsedAmountForPreview, selectedCurrency)
        } else null
    }

    // Total BIST buy cost across all trade rows for shortfall calculation
    val rowTotalsTry = remember(bistTrades, isBorsaMode, selectedType) {
        bistTrades.map { row ->
            val qty = resolveNumber(row.stockQuantity) ?: 0.0
            val price = resolveNumber(row.stockUnitPrice) ?: 0.0
            val comm = resolveNumber(row.stockCommission) ?: 0.0
            if (qty > 0.0 && price > 0.0) {
                if (selectedType == TransactionType.INCOME) ((qty * price) - comm).coerceAtLeast(0.0)
                else (qty * price) + comm
            } else null
        }
    }
    val totalBistBuyTry = remember(isBistBuy, rowTotalsTry) {
        if (!isBistBuy) 0.0 else rowTotalsTry.sumOf { it ?: 0.0 }
    }
    val buyShortfallTry = remember(isBistBuy, editing, totalBistBuyTry, activeBorsaCashBalanceTry) {
        if (!isBistBuy || editing != null || totalBistBuyTry <= 0.0) 0.0
        else (totalBistBuyTry - activeBorsaCashBalanceTry.coerceAtLeast(0.0)).coerceAtLeast(0.0)
    }

    LaunchedEffect(buyShortfallTry, fundingAccounts) {
        if (buyShortfallTry > 0.01 && fundingAccountId == null && fundingAccounts.size == 1) {
            fundingAccountId = fundingAccounts.first().id
            fundingError = null
        } else if (buyShortfallTry <= 0.01) {
            fundingError = null
        }
    }

    val sellAvailabilityByTicker = remember(bistPortfolio.tradeHistory, sellableHoldings, selectedMillis, editing) {
        val excludeId = editing?.id?.takeIf { it.isNotBlank() }
        sellableHoldings.associate { holding ->
            val key = holding.ticker.trim().uppercase()
            key to computeBistSellAvailability(
                tradeHistory = bistPortfolio.tradeHistory,
                ticker = key,
                targetDateMillis = selectedMillis,
                excludeTransactionId = excludeId,
            )
        }
    }

    fun formatLotCount(value: Double): String = if (value % 1.0 == 0.0) {
        value.toLong().toString()
    } else {
        String.format(Locale("tr", "TR"), "%.2f", value)
    }

    fun formatShortBistDate(millis: Long, includeTimeIfSameDayAs: Long? = null): String {
        val tr = Locale("tr", "TR")
        if (includeTimeIfSameDayAs != null) {
            val a = Calendar.getInstance().apply { timeInMillis = millis }
            val b = Calendar.getInstance().apply { timeInMillis = includeTimeIfSameDayAs }
            val sameDay = a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
                a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)
            if (sameDay) {
                return SimpleDateFormat("d MMM HH:mm", tr).format(Date(millis))
            }
            val sameYear = a.get(Calendar.YEAR) == b.get(Calendar.YEAR)
            val pattern = if (sameYear) "d MMM" else "d MMM yyyy"
            return SimpleDateFormat(pattern, tr).format(Date(millis))
        }
        return SimpleDateFormat("d MMM yyyy", tr).format(Date(millis))
    }

    fun buildBistSellDateError(
        tickerKey: String,
        availability: BistSellAvailability,
        qtyCheck: Double,
        requirePositiveQty: Boolean,
    ): String? {
        val dateStr = formatShortBistDate(selectedMillis, availability.earliestBuyDateMillis)
        if (availability.maxSellableLots <= 1e-6) {
            val earliest = availability.earliestBuyDateMillis
            return when {
                availability.constrainedByLaterSale ->
                    "$dateStr tarihinde yapılan satış sonraki işlemlerinizle çakışıyor. Bu tarihte $tickerKey satamazsınız."
                earliest != null && earliest > selectedMillis -> {
                    val buyDateStr = formatShortBistDate(earliest, selectedMillis)
                    "$dateStr tarihinde elinizde $tickerKey hissesi yok (ilk alış: $buyDateStr)."
                }
                else -> "$dateStr tarihinde elinizde $tickerKey hissesi yok."
            }
        }
        if (requirePositiveQty && qtyCheck <= 0.0) {
            return "Satılacak lot adedini girin."
        }
        if (qtyCheck > availability.maxSellableLots + 1e-6) {
            val maxStr = formatLotCount(availability.maxSellableLots)
            return if (availability.constrainedByLaterSale) {
                "Bu satış sonraki işlemlerinizle çakışıyor. $dateStr tarihinde $tickerKey için en fazla $maxStr lot satabilirsiniz."
            } else {
                "$dateStr tarihinde elinizde $tickerKey için en fazla $maxStr lot var."
            }
        }
        return null
    }

    // Live cumulative lot validation across all sell rows
    val liveBistRowErrors = remember(isBistSell, isBistBuy, editing, bistTrades, sellAvailabilityByTicker, selectedMillis, bistPortfolio.tradeHistory) {
        val map = mutableMapOf<Int, String>()
        if (isBistSell) {
            val usedByTicker = mutableMapOf<String, Double>()
            bistTrades.forEachIndexed { idx, row ->
                val tickerKey = row.stockTicker.trim().uppercase()
                val availability = sellAvailabilityByTicker[tickerKey]
                if (availability != null) {
                    val qty = resolveNumber(row.stockQuantity) ?: 0.0
                    val cumulative = (usedByTicker[tickerKey] ?: 0.0) + qty
                    if (availability.maxSellableLots <= 1e-6) {
                        buildBistSellDateError(tickerKey, availability, qty, false)?.let { map[idx] = it }
                    } else if (row.stockQuantity.isNotBlank()) {
                        buildBistSellDateError(tickerKey, availability, cumulative, false)?.let { map[idx] = it }
                    }
                    usedByTicker[tickerKey] = cumulative
                }
            }
        } else if (isBistBuy && editing != null && editing.id.isNotBlank()) {
            val row = bistTrades.firstOrNull()
            val qtyCheck = row?.let { resolveNumber(it.stockQuantity) } ?: 0.0
            if (row != null && qtyCheck > 0.0) {
                val conflict = findBistTimelineConflict(
                    tradeHistory = bistPortfolio.tradeHistory,
                    replacedTransactionId = editing.id,
                    replacementTicker = row.stockTicker.trim().uppercase(),
                    replacementQuantity = qtyCheck,
                    replacementDateMillis = selectedMillis,
                )
                if (conflict != null) {
                    val cDate = formatShortBistDate(conflict.conflictDateMillis, selectedMillis)
                    map[0] = "Bu değişiklik $cDate tarihindeki ${conflict.ticker} satışında ${formatLotCount(conflict.deficitLots)} lot açık oluşturuyor."
                }
            }
        }
        map
    }

    // Live non-negative balance warning for non-BIST expenses/transfers
    val liveNonNegAccountError = remember(
        isBorsaMode,
        selectedType,
        selectedAccountId,
        accounts,
        accountBalances,
        amountText,
        eftCommissionText,
        showEftCommissionField,
        selectedCurrency,
        exchangeRates,
        editing,
    ) {
        if (isBorsaMode || selectedType == TransactionType.INCOME || amountText.isBlank()) null
        else {
            val fromAcc = accounts.firstOrNull { it.id == selectedAccountId } ?: return@remember null
            if (fromAcc.parsedGroup == AccountGroup.INVESTMENT || fromAcc.allowNegativeBalance) null
            else {
                val amt = resolveNumber(amountText) ?: return@remember null
                if (amt <= 0.0) null
                else {
                    val comm = if (showEftCommissionField) (resolveNumber(eftCommissionText) ?: 0.0).coerceAtLeast(0.0) else 0.0
                    val requiredTry = exchangeRates.toTry(amt + comm, selectedCurrency) ?: (amt + comm)
                    val requiredInAcc = if (fromAcc.parsedCurrency == CurrencyOption.TRY) {
                        requiredTry
                    } else {
                        exchangeRates.convert(requiredTry, CurrencyOption.TRY, fromAcc.parsedCurrency)
                    }
                    var avail = accountBalances[fromAcc.id] ?: fromAcc.initialBalance
                    if (editing != null && editing.accountId == fromAcc.id && editing.parsedType != TransactionType.INCOME) {
                        val origOut = editing.amount + (editing.commission ?: 0.0)
                        val origTry = exchangeRates.toTry(origOut, editing.parsedCurrency) ?: origOut
                        avail += if (fromAcc.parsedCurrency == CurrencyOption.TRY) origTry else exchangeRates.convert(origTry, CurrencyOption.TRY, fromAcc.parsedCurrency)
                    }
                    if (requiredInAcc > avail + 0.01) {
                        "${fromAcc.name} hesabı eksiye düşemez. Kullanılabilir bakiye: ${formatCurrency(avail.coerceAtLeast(0.0), fromAcc.parsedCurrency)}"
                    } else null
                }
            }
        }
    }

    // Immediate inline Borsa cash transfer limit check
    val liveTransferCashError = remember(
        isTransfer,
        selectedAccountId,
        accounts,
        amountText,
        eftCommissionText,
        selectedCurrency,
        exchangeRates,
        availableBorsaTransferCashTry,
    ) {
        if (!isTransfer || amountText.isBlank()) null
        else {
            val fromAcc = accounts.firstOrNull { it.id == selectedAccountId }
            val amt = resolveNumber(amountText)
            if (fromAcc?.parsedGroup == AccountGroup.INVESTMENT && amt != null && amt > 0.0) {
                val comm = (resolveNumber(eftCommissionText) ?: 0.0).coerceAtLeast(0.0)
                val requiredTry = exchangeRates.toTry(amt + comm, selectedCurrency) ?: (amt + comm)
                if (requiredTry > availableBorsaTransferCashTry + 0.01) {
                    "Hisse lotları transfer edilemez. En fazla ${formatCurrency(availableBorsaTransferCashTry, CurrencyOption.TRY)} nakit bakiye aktarabilirsiniz."
                } else null
            } else null
        }
    }

    val effectiveTransferError = liveTransferCashError ?: transferAccountsError ?: liveNonNegAccountError
    val effectiveAccountError = if (!isTransfer) (accountBalanceError ?: liveNonNegAccountError) else null

    val safeActiveBistIdx = activeBistTradeIndex.coerceIn(0, (bistTrades.size - 1).coerceAtLeast(0))
    val activeBistNumericField = activeNumericField?.takeIf {
        it == NumericFieldTarget.BIST_QTY ||
            it == NumericFieldTarget.BIST_PRICE ||
            it == NumericFieldTarget.BIST_COMMISSION
    }

    val getNumericValue: (NumericFieldTarget) -> String = { target ->
        when (target) {
            NumericFieldTarget.AMOUNT -> amountText
            NumericFieldTarget.EFT_COMMISSION -> eftCommissionText
            NumericFieldTarget.BIST_QTY -> bistTrades.getOrNull(safeActiveBistIdx)?.stockQuantity.orEmpty()
            NumericFieldTarget.BIST_PRICE -> bistTrades.getOrNull(safeActiveBistIdx)?.stockUnitPrice.orEmpty()
            NumericFieldTarget.BIST_COMMISSION -> bistTrades.getOrNull(safeActiveBistIdx)?.stockCommission.orEmpty()
        }
    }
    val setNumericValue: (NumericFieldTarget, String) -> Unit = { target, next ->
        when (target) {
            NumericFieldTarget.AMOUNT -> {
                amountText = next
                amountError = null
                accountBalanceError = null
            }
            NumericFieldTarget.EFT_COMMISSION -> eftCommissionText = next
            NumericFieldTarget.BIST_QTY -> {
                bistTrades = bistTrades.toMutableList().apply {
                    this[safeActiveBistIdx] = this[safeActiveBistIdx].copy(stockQuantity = next)
                }
                bistRowErrors = bistRowErrors - safeActiveBistIdx
            }
            NumericFieldTarget.BIST_PRICE -> {
                bistTrades = bistTrades.toMutableList().apply {
                    this[safeActiveBistIdx] = this[safeActiveBistIdx].copy(stockUnitPrice = next)
                }
                bistRowErrors = bistRowErrors - safeActiveBistIdx
            }
            NumericFieldTarget.BIST_COMMISSION -> {
                bistTrades = bistTrades.toMutableList().apply {
                    this[safeActiveBistIdx] = this[safeActiveBistIdx].copy(stockCommission = next)
                }
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = { requestAttemptClose() },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
        ) {
            // Header with mutually exclusive mode switch ("Borsa İşlemi" <-> "Yeni Kayıt")
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = when {
                        isBorsaMode && editing != null -> "Borsa İşlemini Düzenle"
                        isBorsaMode -> "Borsa İşlemi"
                        editing != null -> stringResource(R.string.entry_title_edit)
                        else -> stringResource(R.string.entry_title_new)
                    },
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (editing == null) {
                        OutlinedButton(
                            onClick = {
                                focusManager.clearFocus()
                                onClearBistError()
                                bistRowErrors = emptyMap()
                                fundingError = null
                                amountError = null
                                merchantError = null
                                accountBalanceError = null
                                transferAccountsError = null
                                if (isBorsaMode) {
                                    isBorsaMode = false
                                    activeNumericField = NumericFieldTarget.AMOUNT
                                } else {
                                    isBorsaMode = true
                                    selectedCurrency = CurrencyOption.TRY
                                    if (selectedType == TransactionType.TRANSFER) {
                                        selectedType = TransactionType.EXPENSE
                                    }
                                    if (selectedBistAccountId == null) {
                                        selectedBistAccountId = investmentAccounts.firstOrNull()?.id
                                    }
                                    activeNumericField = NumericFieldTarget.BIST_QTY
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("entry_toggle_borsa_mode"),
                        ) {
                            Icon(
                                imageVector = if (isBorsaMode) Icons.Rounded.ReceiptLong else Icons.Rounded.TrendingUp,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = if (isBorsaMode) "Yeni Kayıt" else "Borsa İşlemi",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                            )
                        }
                    } else if (onDelete != null) {
                        IconButton(
                            onClick = { onDelete(editing) },
                            modifier = Modifier.testTag("entry_delete_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = stringResource(R.string.cd_delete_record),
                                tint = extended.expense,
                            )
                        }
                    }
                    IconButton(
                        onClick = { requestAttemptClose() },
                        modifier = Modifier.testTag("entry_close_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.action_close),
                        )
                    }
                }
            }

            // ============ DEDICATED BORSA MODE ============
            if (isBorsaMode) {
                Spacer(modifier = Modifier.height(14.dp))

                // 2-Way Switcher: Al | Sat (NO Transfer!)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    TypeSegmentButton(
                        label = "Al",
                        icon = Icons.Rounded.ArrowUpward,
                        selected = selectedType == TransactionType.EXPENSE,
                        activeColor = extended.income,
                        onClick = {
                            selectedType = TransactionType.EXPENSE
                            bistRowErrors = emptyMap()
                            fundingError = null
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("borsa_type_buy_button"),
                    )
                    TypeSegmentButton(
                        label = "Sat",
                        icon = Icons.Rounded.ArrowDownward,
                        selected = selectedType == TransactionType.INCOME,
                        activeColor = extended.expense,
                        onClick = {
                            selectedType = TransactionType.INCOME
                            bistRowErrors = emptyMap()
                            fundingError = null
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("borsa_type_sell_button"),
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Selectable BIST Account (supports multiple BIST accounts & quick add)
                CompactAccountPickerSection(
                    title = "Borsa Hesabı",
                    accounts = investmentAccounts,
                    selectedAccountId = selectedBistAccount?.id,
                    selectedGroup = AccountGroup.INVESTMENT,
                    onSelectGroup = { _ ->
                        if (investmentAccounts.size == 1) {
                            selectedBistAccountId = investmentAccounts.first().id
                        }
                    },
                    onSelectAccount = { acc ->
                        selectedBistAccountId = acc?.id
                    },
                    allowNone = false,
                    availableGroups = listOf(AccountGroup.INVESTMENT),
                    defaultCurrency = CurrencyOption.TRY,
                    onQuickCreateAccount = onQuickCreateAccount,
                    testTagPrefix = "borsa_account",
                )

                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Kullanılabilir Nakit: ${formatCurrency(activeBorsaCashBalanceTry, CurrencyOption.TRY)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (bistPortfolio.pendingSettlementTry > 0.01) {
                        Text(
                            text = "Takas (T+2): ${formatCurrency(bistPortfolio.pendingSettlementTry, CurrencyOption.TRY)}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = extended.transfer,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Multi-trade BIST rows
                Column(
                    modifier = Modifier.bringIntoViewRequester(bistBringIntoView),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    bistTrades.forEachIndexed { idx, row ->
                        val rowErr = liveBistRowErrors[idx] ?: bistRowErrors[idx]
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (bistTrades.size > 1) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = "${if (isBistSell) "Satış" else "Alış"} İşlemi #${idx + 1}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    IconButton(
                                        onClick = {
                                            val next = bistTrades.toMutableList().apply { removeAt(idx) }
                                            bistTrades = next
                                            bistRowErrors = emptyMap()
                                            if (activeBistTradeIndex >= next.size) {
                                                activeBistTradeIndex = (next.size - 1).coerceAtLeast(0)
                                            }
                                        },
                                        modifier = Modifier.testTag("bist_remove_row_$idx"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = "İşlemi sil",
                                            tint = extended.expense,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                }
                            }
                            BistStockSection(
                                ticker = row.stockTicker,
                                quantityText = row.stockQuantity,
                                unitPriceText = row.stockUnitPrice,
                                commissionText = row.stockCommission,
                                activeNumericField = if (safeActiveBistIdx == idx) activeBistNumericField else null,
                                accentColor = accentColor,
                                isFetchingPrice = isFetchingBistPrice && fetchingQuoteRowIndex == idx,
                                bistError = if (safeActiveBistIdx == idx) bistError else null,
                                lotError = rowErr,
                                computedTotalTry = rowTotalsTry.getOrNull(idx),
                                isSale = isBistSell,
                                sellableHoldings = sellableHoldings,
                                sellAvailabilityByTicker = sellAvailabilityByTicker,
                                borsaCashBalanceTry = activeBorsaCashBalanceTry,
                                pendingSettlementTry = bistPortfolio.pendingSettlementTry,
                                settlementMode = row.stockSettlementMode,
                                transactionDateMillis = selectedMillis,
                                showInlineFunding = false,
                                onTickerChange = { code ->
                                    activeBistTradeIndex = idx
                                    bistTrades = bistTrades.toMutableList().apply {
                                        this[idx] = this[idx].copy(stockTicker = code)
                                    }
                                    bistRowErrors = bistRowErrors - idx
                                    onClearBistError()
                                },
                                onSelectHolding = { holding ->
                                    activeBistTradeIndex = idx
                                    bistTrades = bistTrades.toMutableList().apply {
                                        this[idx] = this[idx].copy(
                                            stockTicker = holding.ticker,
                                            stockUnitPrice = CalculatorEvaluator.formatResult(holding.currentUnitPriceTry),
                                        )
                                    }
                                    bistRowErrors = bistRowErrors - idx
                                    onClearBistError()
                                    activeNumericField = NumericFieldTarget.BIST_QTY
                                },
                                onSettlementModeChange = { mode ->
                                    bistTrades = bistTrades.toMutableList().apply {
                                        this[idx] = this[idx].copy(stockSettlementMode = mode)
                                    }
                                },
                                onFocusField = { target ->
                                    focusManager.clearFocus()
                                    activeBistTradeIndex = idx
                                    bistRowErrors = bistRowErrors - idx
                                    activeNumericField = target
                                },
                                onFetchPrice = {
                                    activeBistTradeIndex = idx
                                    fetchingQuoteRowIndex = idx
                                    onFetchBistPrice(row.stockTicker)
                                },
                            )
                        }
                    }
                }

                // Numeric keypad docked directly below trade cards
                AnimatedVisibility(visible = activeBistNumericField != null) {
                    activeBistNumericField?.let { target ->
                        Column {
                            Spacer(modifier = Modifier.height(10.dp))
                            val rowTitle = if (bistTrades.size > 1) "#${safeActiveBistIdx + 1} ${target.label}" else target.label
                            AppNumericKeypadPanel(
                                targetLabel = rowTitle,
                                currentValue = getNumericValue(target),
                                showCalculatorOps = showCalcOpsOnKeypad,
                                accentColor = accentColor,
                                onToggleCalculatorOps = { showCalcOpsOnKeypad = !showCalcOpsOnKeypad },
                                onValueChange = { setNumericValue(target, it) },
                                onDone = { activeNumericField = null },
                            )
                        }
                    }
                }

                // Shortfall funding picker BELOW the keypad (tap-to-open dialog style)
                if (!isBistSell && editing == null && buyShortfallTry > 0.01) {
                    Spacer(modifier = Modifier.height(12.dp))
                    BistFundingPickerField(
                        buyShortfallTry = buyShortfallTry,
                        borsaCashBalanceTry = activeBorsaCashBalanceTry,
                        computedTotalTry = totalBistBuyTry,
                        fundingAccounts = fundingAccounts,
                        selectedFundingAccountId = fundingAccountId,
                        fundingError = fundingError,
                        accountBalances = accountBalances,
                        onSelectFundingAccount = { acc ->
                            fundingAccountId = acc.id
                            fundingError = null
                        },
                        modifier = Modifier.bringIntoViewRequester(fundingBringIntoView),
                    )
                }

                // Full-width '+' button BELOW keypad to add another BIST buy/sell row
                if (editing == null) {
                    Spacer(modifier = Modifier.height(10.dp))
                    OutlinedButton(
                        onClick = {
                            val nextIdx = bistTrades.size
                            val defaultHolding = if (isBistSell) sellableHoldings.firstOrNull() else null
                            bistTrades = bistTrades + BistTradeDraftItem(
                                stockTicker = defaultHolding?.ticker.orEmpty(),
                                stockUnitPrice = defaultHolding?.let { CalculatorEvaluator.formatResult(it.currentUnitPriceTry) }.orEmpty(),
                                selectedBistAccountId = selectedBistAccount?.id,
                            )
                            activeBistTradeIndex = nextIdx
                            activeNumericField = NumericFieldTarget.BIST_QTY
                        },
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("bist_add_row_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isBistSell) "Başka Satış Ekle" else "Başka Alış Ekle",
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            } else {
                // ============ NORMAL ENTRY MODE ("Yeni Kayıt") ============
                if (selectedType == TransactionType.EXPENSE) {
                    Spacer(modifier = Modifier.height(10.dp))
                    ReceiptScannerCard(
                        isScanning = isScanningReceipt,
                        scanError = scanError,
                        onTakePhoto = launchCamera,
                        onPickGallery = launchGallery,
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // 3-Way Type Switcher: Gider | Gelir | Transfer
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    TypeSegmentButton(
                        label = stringResource(R.string.label_expense),
                        icon = Icons.Rounded.ArrowUpward,
                        selected = selectedType == TransactionType.EXPENSE,
                        activeColor = extended.expense,
                        onClick = {
                            selectedType = TransactionType.EXPENSE
                            transferAccountsError = null
                            accountBalanceError = null
                            if (activeCategories.none { it.name == selectedCategory } && expenseCategories.none { it.name == selectedCategory }) {
                                selectedCategory = expenseCategories.firstOrNull { !it.name.equals(CATEGORY_BIST_STOCK, ignoreCase = true) }?.name ?: "Market"
                            }
                            debtDirection = DebtDirection.MY_DEBT
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("type_expense_button"),
                    )
                    TypeSegmentButton(
                        label = stringResource(R.string.label_income),
                        icon = Icons.Rounded.ArrowDownward,
                        selected = selectedType == TransactionType.INCOME,
                        activeColor = extended.income,
                        onClick = {
                            selectedType = TransactionType.INCOME
                            transferAccountsError = null
                            accountBalanceError = null
                            if (incomeCategories.none { it.name == selectedCategory }) {
                                selectedCategory = incomeCategories.firstOrNull { !it.name.equals(CATEGORY_BIST_STOCK, ignoreCase = true) }?.name ?: "Maaş"
                            }
                            debtDirection = DebtDirection.OWED_TO_ME
                            if (activeNumericField != null &&
                                activeNumericField != NumericFieldTarget.AMOUNT &&
                                activeNumericField != NumericFieldTarget.EFT_COMMISSION
                            ) {
                                activeNumericField = NumericFieldTarget.AMOUNT
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("type_income_button"),
                    )
                    TypeSegmentButton(
                        label = stringResource(R.string.label_transfer),
                        icon = Icons.Rounded.SwapHoriz,
                        selected = selectedType == TransactionType.TRANSFER,
                        activeColor = extended.transfer,
                        onClick = {
                            selectedType = TransactionType.TRANSFER
                            selectedPayment = PaymentMethod.TRANSFER.label
                            selectedAccountGroup = AccountGroup.BANK
                            toAccountGroup = AccountGroup.BANK
                            val bankAccs = accounts.filter { it.parsedGroup == AccountGroup.BANK }
                            if (bankAccs.size == 1 && selectedAccountId == null) {
                                selectedAccountId = bankAccs.first().id
                            }
                            merchantError = null
                            transferAccountsError = null
                            accountBalanceError = null
                            if (activeNumericField != null &&
                                activeNumericField != NumericFieldTarget.AMOUNT &&
                                activeNumericField != NumericFieldTarget.EFT_COMMISSION
                            ) {
                                activeNumericField = NumericFieldTarget.AMOUNT
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("type_transfer_button"),
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Currency chips
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CurrencyOption.entries.forEach { option ->
                        FilterChip(
                            selected = selectedCurrency == option,
                            onClick = { selectedCurrency = option },
                            label = { Text("${option.symbol} ${option.code}") },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("entry_currency_${option.code.lowercase()}"),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Custom Amount Field
                CustomNumericFieldBox(
                    label = stringResource(R.string.entry_amount_label),
                    value = amountText,
                    placeholder = stringResource(R.string.entry_amount_hint),
                    prefix = if (selectedCurrency == CurrencyOption.TRY) null else "${selectedCurrency.symbol} ",
                    suffix = if (selectedCurrency == CurrencyOption.TRY) " ${selectedCurrency.symbol}" else null,
                    isFocused = activeNumericField == NumericFieldTarget.AMOUNT,
                    isError = amountError != null,
                    accentColor = accentColor,
                    isLarge = true,
                    supportingText = amountError?.let { err ->
                        { Text(err, style = MaterialTheme.typography.bodySmall, color = extended.expense) }
                    } ?: tryPreview?.let { preview ->
                        {
                            Text(
                                text = "Güncel kurla ≈ ${formatCurrency(preview, CurrencyOption.TRY)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    } ?: if (selectedCurrency != CurrencyOption.TRY && !exchangeRates.hasValidRates) {
                        {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = "TL karşılığı için güncel kur alınamadı.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Kuru yenile",
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clickable(onClick = onRefreshRates),
                                )
                            }
                        }
                    } else null,
                    onClick = {
                        focusManager.clearFocus()
                        activeNumericField = NumericFieldTarget.AMOUNT
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .bringIntoViewRequester(amountBringIntoView)
                        .testTag("entry_amount_input"),
                )

                AnimatedVisibility(visible = activeNumericField == NumericFieldTarget.AMOUNT) {
                    Column {
                        Spacer(modifier = Modifier.height(10.dp))
                        AppNumericKeypadPanel(
                            targetLabel = NumericFieldTarget.AMOUNT.label,
                            currentValue = amountText,
                            showCalculatorOps = showCalcOpsOnKeypad,
                            accentColor = accentColor,
                            onToggleCalculatorOps = { showCalcOpsOnKeypad = !showCalcOpsOnKeypad },
                            onValueChange = { setNumericValue(NumericFieldTarget.AMOUNT, it) },
                            onDone = { activeNumericField = null },
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Quick amount chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val quickAmounts = if (selectedType == TransactionType.EXPENSE) {
                        listOf("50", "100", "250", "500", "1000")
                    } else {
                        listOf("1000", "5000", "10000", "25000")
                    }
                    quickAmounts.forEach { preset ->
                        FilterChip(
                            selected = amountText == preset,
                            onClick = {
                                amountText = preset
                                amountError = null
                                accountBalanceError = null
                            },
                            label = {
                                Text(
                                    if (selectedCurrency == CurrencyOption.TRY) "$preset${selectedCurrency.symbol}"
                                    else "${selectedCurrency.symbol}$preset"
                                )
                            },
                            shape = RoundedCornerShape(12.dp),
                        )
                    }
                }

                if (isTransfer) {
                    Spacer(modifier = Modifier.height(16.dp))

                    CompactAccountPickerSection(
                        title = stringResource(R.string.entry_from_account_label),
                        accounts = accounts,
                        selectedAccountId = selectedAccountId,
                        selectedGroup = selectedAccountGroup,
                        onSelectGroup = { group ->
                            selectedAccountGroup = group
                            val groupAccs = accounts.filter { it.parsedGroup == group }
                            selectedAccountId = if (groupAccs.size == 1) groupAccs.first().id else groupAccs.firstOrNull()?.id
                            transferAccountsError = null
                        },
                        onSelectAccount = { acc ->
                            selectedAccountId = acc?.id
                            if (acc != null) selectedAccountGroup = acc.parsedGroup
                            transferAccountsError = null
                        },
                        allowNone = false,
                        availableGroups = AccountGroup.entries,
                        defaultCurrency = selectedCurrency,
                        onQuickCreateAccount = onQuickCreateAccount,
                        testTagPrefix = "transfer_from",
                    )

                    val selectedFromAcc = accounts.firstOrNull { it.id == selectedAccountId }
                    if (selectedFromAcc?.parsedGroup == AccountGroup.INVESTMENT) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "Transfer edilebilir Borsa nakit bakiyesi: ${formatCurrency(availableBorsaTransferCashTry, CurrencyOption.TRY)} • Hisse lotları transfer edilemez.",
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    CompactAccountPickerSection(
                        title = stringResource(R.string.entry_to_account_label),
                        accounts = accounts,
                        selectedAccountId = toAccountId,
                        selectedGroup = toAccountGroup,
                        onSelectGroup = { group ->
                            toAccountGroup = group
                            val groupAccs = accounts.filter { it.parsedGroup == group }
                            val candidate = if (groupAccs.size == 1) {
                                groupAccs.first()
                            } else {
                                groupAccs.firstOrNull { it.id != selectedAccountId } ?: groupAccs.firstOrNull()
                            }
                            toAccountId = candidate?.id
                            transferAccountsError = null
                        },
                        onSelectAccount = { acc ->
                            toAccountId = acc?.id
                            if (acc != null) toAccountGroup = acc.parsedGroup
                            transferAccountsError = null
                        },
                        allowNone = false,
                        availableGroups = AccountGroup.entries,
                        defaultCurrency = selectedCurrency,
                        onQuickCreateAccount = onQuickCreateAccount,
                        testTagPrefix = "transfer_to",
                    )

                    if (!effectiveTransferError.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = effectiveTransferError,
                            style = MaterialTheme.typography.bodySmall,
                            color = extended.expense,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.bringIntoViewRequester(transferBringIntoView),
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.height(16.dp))

                    Text(
                        text = stringResource(R.string.entry_category_label),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    TwoRowCollapsibleChipGrid(
                        items = activeCategories,
                        expanded = categoriesExpanded,
                        onToggleExpand = { categoriesExpanded = !categoriesExpanded },
                        modifier = Modifier.fillMaxWidth(),
                    ) { cat ->
                        val isSelected = selectedCategory.equals(cat.name, ignoreCase = true)
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                selectedCategory = cat.name
                                if (cat.name.equals(CATEGORY_DEBT, ignoreCase = true)) {
                                    debtDirection = if (selectedType == TransactionType.EXPENSE) {
                                        DebtDirection.MY_DEBT
                                    } else {
                                        DebtDirection.OWED_TO_ME
                                    }
                                }
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = LedgerDefaults.iconForKey(cat.iconKey),
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                            label = { Text(cat.name, maxLines = 1) },
                            shape = RoundedCornerShape(12.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = accentColor.copy(alpha = 0.14f),
                                selectedLabelColor = accentColor,
                                selectedLeadingIconColor = accentColor,
                            ),
                        )
                    }

                    // Inline Debt section when "Borç" category is chosen
                    AnimatedVisibility(visible = isDebtCategory) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp)
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp)),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Handshake,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Text(
                                        text = "Borç Bilgileri",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    DebtDirection.entries.forEach { dir ->
                                        FilterChip(
                                            selected = debtDirection == dir,
                                            onClick = { debtDirection = dir },
                                            label = { Text(dir.label) },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.testTag("entry_debt_dir_${dir.name.lowercase()}"),
                                        )
                                    }
                                }
                                OutlinedTextField(
                                    value = merchantText,
                                    onValueChange = {
                                        if (it.length <= 100) merchantText = it
                                        merchantError = null
                                    },
                                    label = { Text("Kişi veya Kurum") },
                                    isError = merchantError != null,
                                    supportingText = merchantError?.let { msg -> { Text(msg) } },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("entry_debt_person_input"),
                                )
                                Surface(
                                    onClick = {
                                        val cal = Calendar.getInstance().apply {
                                            debtDueDateMillis?.let { timeInMillis = it }
                                        }
                                        DatePickerDialog(
                                            context,
                                            { _, y, m, d ->
                                                cal.set(y, m, d, 12, 0, 0)
                                                cal.set(Calendar.MILLISECOND, 0)
                                                debtDueDateMillis = cal.timeInMillis
                                            },
                                            cal.get(Calendar.YEAR),
                                            cal.get(Calendar.MONTH),
                                            cal.get(Calendar.DAY_OF_MONTH),
                                        ).show()
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                                        .testTag("entry_debt_due_date_button"),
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
                                            text = debtDueDateMillis?.let {
                                                "Vade: ${formatDateTime(Timestamp(Date(it))).substringBefore(",")}"
                                            } ?: "Vade tarihi seç",
                                            style = MaterialTheme.typography.bodyMedium,
                                            modifier = Modifier.weight(1f),
                                        )
                                        if (debtDueDateMillis != null) {
                                            IconButton(onClick = { debtDueDateMillis = null }) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Close,
                                                    contentDescription = "Vade tarihini temizle",
                                                    modifier = Modifier.size(16.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Merchant ("Nereye" for Expense, "Nereden" for Income, "Transfer Açıklaması" for Transfer)
                if (!isDebtCategory) {
                    Spacer(modifier = Modifier.height(16.dp))
                    OutlinedTextField(
                        value = merchantText,
                        onValueChange = {
                            if (it.length <= 100) merchantText = it
                            merchantError = null
                        },
                        label = {
                            Text(
                                when (selectedType) {
                                    TransactionType.EXPENSE -> stringResource(R.string.entry_merchant_expense_label)
                                    TransactionType.INCOME -> stringResource(R.string.entry_merchant_income_label)
                                    TransactionType.TRANSFER -> "Transfer Açıklaması"
                                }
                            )
                        },
                        placeholder = {
                            Text(
                                if (isTransfer) "Kart ödemesi, birikim aktarımı…"
                                else stringResource(R.string.entry_merchant_hint)
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Storefront,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        },
                        isError = merchantError != null,
                        supportingText = merchantError?.let { msg -> { Text(msg) } },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .bringIntoViewRequester(merchantBringIntoView)
                            .testTag("entry_merchant_input"),
                    )

                    if (!isTransfer && recentMerchants.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            recentMerchants.forEach { merchant ->
                                FilterChip(
                                    selected = merchantText.equals(merchant, ignoreCase = true),
                                    onClick = {
                                        merchantText = merchant
                                        merchantError = null
                                    },
                                    label = { Text(merchant) },
                                    shape = RoundedCornerShape(12.dp),
                                )
                            }
                        }
                    }
                }

                // Account Selector for Expense / Income
                if (!isTransfer) {
                    Spacer(modifier = Modifier.height(16.dp))
                    CompactAccountPickerSection(
                        title = stringResource(R.string.entry_account_label),
                        accounts = accounts,
                        selectedAccountId = selectedAccountId,
                        selectedGroup = selectedAccountGroup,
                        onSelectGroup = { group ->
                            selectedAccountGroup = group
                            selectedPayment = group.toPaymentMethodLabel()
                            accountManualOverride = true
                            accountBalanceError = null
                            val groupAccs = accounts.filter { it.parsedGroup == group }
                            if (groupAccs.size == 1) {
                                selectedAccountId = groupAccs.first().id
                            } else if (accounts.none { it.id == selectedAccountId && it.parsedGroup == group }) {
                                selectedAccountId = groupAccs.firstOrNull()?.id
                            }
                        },
                        onSelectAccount = { acc ->
                            selectedAccountId = acc?.id
                            accountManualOverride = true
                            accountBalanceError = null
                            if (acc != null) {
                                selectedAccountGroup = acc.parsedGroup
                                selectedPayment = acc.parsedGroup.toPaymentMethodLabel()
                            }
                        },
                        allowNone = true,
                        availableGroups = AccountGroup.managementGroups,
                        defaultCurrency = selectedCurrency,
                        onQuickCreateAccount = onQuickCreateAccount,
                        testTagPrefix = "entry_account",
                    )

                    if (!effectiveAccountError.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = effectiveAccountError,
                            style = MaterialTheme.typography.bodySmall,
                            color = extended.expense,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.bringIntoViewRequester(coroutineBring),
                        )
                    }
                }

                // Havale / EFT Commission field (HIDDEN on Income!)
                AnimatedVisibility(visible = showEftCommissionField) {
                    Column(modifier = Modifier.padding(top = 12.dp)) {
                        CustomNumericFieldBox(
                            label = stringResource(R.string.entry_eft_commission_label),
                            value = eftCommissionText,
                            placeholder = "0,00",
                            prefix = if (selectedCurrency == CurrencyOption.TRY) null else "${selectedCurrency.symbol} ",
                            suffix = if (selectedCurrency == CurrencyOption.TRY) " ${selectedCurrency.symbol}" else null,
                            isFocused = activeNumericField == NumericFieldTarget.EFT_COMMISSION,
                            accentColor = accentColor,
                            supportingText = if (isTransfer && parsedAmountForPreview != null && parsedEftCommission > 0.0) {
                                {
                                    val totalDeduction = parsedAmountForPreview + parsedEftCommission
                                    Text(
                                        text = "Kaynak hesaptan toplam çıkış: ${formatCurrency(totalDeduction, selectedCurrency)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            } else null,
                            onClick = {
                                focusManager.clearFocus()
                                activeNumericField = NumericFieldTarget.EFT_COMMISSION
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("entry_eft_commission_input"),
                        )

                        AnimatedVisibility(visible = activeNumericField == NumericFieldTarget.EFT_COMMISSION) {
                            Column {
                                Spacer(modifier = Modifier.height(10.dp))
                                AppNumericKeypadPanel(
                                    targetLabel = NumericFieldTarget.EFT_COMMISSION.label,
                                    currentValue = eftCommissionText,
                                    showCalculatorOps = showCalcOpsOnKeypad,
                                    accentColor = accentColor,
                                    onToggleCalculatorOps = { showCalcOpsOnKeypad = !showCalcOpsOnKeypad },
                                    onValueChange = { setNumericValue(NumericFieldTarget.EFT_COMMISSION, it) },
                                    onDone = { activeNumericField = null },
                                )
                            }
                        }
                    }
                }

                // Credit Card Installments selector
                AnimatedVisibility(visible = showInstallmentSection) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 14.dp)
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp)),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "Taksit Sayısı",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                if (installmentCount > 1 && parsedAmountForPreview != null && parsedAmountForPreview > 0.0) {
                                    val perMonth = parsedAmountForPreview / installmentCount
                                    Text(
                                        text = "$installmentCount × ≈ ${formatCurrency(perMonth, selectedCurrency)}/ay",
                                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                FilterChip(
                                    selected = installmentCount == 1,
                                    onClick = { installmentCount = 1 },
                                    label = { Text("Tek Çekim") },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.testTag("entry_installment_1"),
                                )
                                InstallmentHelper.presetCounts.filter { it > 1 }.forEach { count ->
                                    FilterChip(
                                        selected = installmentCount == count,
                                        onClick = { installmentCount = count },
                                        label = { Text("$count Taksit") },
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.testTag("entry_installment_$count"),
                                    )
                                }
                            }
                            if (installmentCount > 1) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = "Özel ayar:",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Surface(
                                        onClick = { installmentCount = (installmentCount - 1).coerceAtLeast(1) },
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        modifier = Modifier
                                            .size(48.dp)
                                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp)),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(Icons.Rounded.Remove, contentDescription = "Taksit azalt", modifier = Modifier.size(18.dp))
                                        }
                                    }
                                    Text(
                                        text = "$installmentCount Ay",
                                        style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Surface(
                                        onClick = { installmentCount = (installmentCount + 1).coerceAtMost(36) },
                                        shape = RoundedCornerShape(8.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        modifier = Modifier
                                            .size(48.dp)
                                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp)),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(Icons.Rounded.Add, contentDescription = "Taksit artır", modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                                Text(
                                    text = "Tutar $installmentCount aya otomatik bölünür ve gelecek ayların gideri olarak kaydedilir.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Date & Time picker row (shared by both normal & Borsa modes)
            Text(
                text = stringResource(R.string.entry_date_label),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val displayTimestamp = Timestamp(Date(selectedMillis))
                Surface(
                    onClick = {
                        val cal = Calendar.getInstance().apply { timeInMillis = selectedMillis }
                        DatePickerDialog(
                            context,
                            { _, year, month, day ->
                                cal.set(Calendar.YEAR, year)
                                cal.set(Calendar.MONTH, month)
                                cal.set(Calendar.DAY_OF_MONTH, day)
                                selectedMillis = cal.timeInMillis
                            },
                            cal.get(Calendar.YEAR),
                            cal.get(Calendar.MONTH),
                            cal.get(Calendar.DAY_OF_MONTH),
                        ).show()
                    },
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .weight(1f)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp)),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CalendarToday,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = formatDateTime(displayTimestamp).substringBefore(","),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }

                Surface(
                    onClick = {
                        val cal = Calendar.getInstance().apply { timeInMillis = selectedMillis }
                        TimePickerDialog(
                            context,
                            { _, hour, minute ->
                                cal.set(Calendar.HOUR_OF_DAY, hour)
                                cal.set(Calendar.MINUTE, minute)
                                selectedMillis = cal.timeInMillis
                            },
                            cal.get(Calendar.HOUR_OF_DAY),
                            cal.get(Calendar.MINUTE),
                            true,
                        ).show()
                    },
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.border(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant,
                        RoundedCornerShape(14.dp),
                    ),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = formatDateTime(displayTimestamp).substringAfter(", "),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }

            // Recurrence (normal non-transfer new entries only)
            AnimatedVisibility(visible = !isBorsaMode && editing == null && !isTransfer) {
                Column(modifier = Modifier.padding(top = 16.dp)) {
                    Text(
                        text = stringResource(R.string.entry_recurrence_label),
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
                        RecurrencePeriod.selectablePeriods.forEach { period ->
                            FilterChip(
                                selected = selectedRecurrence == period,
                                onClick = { selectedRecurrence = period },
                                label = { Text(period.label) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("entry_recurrence_${period.code.lowercase()}"),
                            )
                        }
                    }

                    AnimatedVisibility(visible = selectedRecurrence == RecurrencePeriod.CUSTOM) {
                        val parsedInterval = (customIntervalText.toIntOrNull() ?: 1).coerceIn(1, 365)
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp)
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp)),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = "Her",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Surface(
                                        onClick = {
                                            customIntervalText = (parsedInterval - 1).coerceAtLeast(1).toString()
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        modifier = Modifier
                                            .size(48.dp)
                                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
                                            .testTag("custom_recurrence_dec"),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(Icons.Rounded.Remove, contentDescription = "Azalt")
                                        }
                                    }
                                    OutlinedTextField(
                                        value = customIntervalText,
                                        onValueChange = { raw ->
                                            customIntervalText = raw.filter { it.isDigit() }.take(3)
                                        },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("custom_recurrence_value_input"),
                                    )
                                    Surface(
                                        onClick = {
                                            customIntervalText = (parsedInterval + 1).coerceAtMost(365).toString()
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        modifier = Modifier
                                            .size(48.dp)
                                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
                                            .testTag("custom_recurrence_inc"),
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(Icons.Rounded.Add, contentDescription = "Artır")
                                        }
                                    }
                                }
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    RecurrenceUnit.entries.forEach { unit ->
                                        FilterChip(
                                            selected = customIntervalUnit == unit,
                                            onClick = { customIntervalUnit = unit },
                                            label = { Text(unit.label) },
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.testTag("custom_recurrence_unit_${unit.code.lowercase()}"),
                                        )
                                    }
                                }
                                Text(
                                    text = "Tekrar: ${RecurrencePeriod.formatLabel(RecurrencePeriod.CUSTOM, parsedInterval, customIntervalUnit.code)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Note
            OutlinedTextField(
                value = noteText,
                onValueChange = { if (it.length <= LedgerRepository.MAX_NOTE_LEN) noteText = it },
                label = { Text(stringResource(R.string.entry_note_label)) },
                placeholder = { Text(stringResource(R.string.entry_note_hint)) },
                minLines = 2,
                maxLines = 8,
                supportingText = {
                    if (noteText.isNotEmpty()) {
                        Text("${noteText.length}/${LedgerRepository.MAX_NOTE_LEN}")
                    }
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("entry_note_input"),
            )

            Spacer(modifier = Modifier.height(18.dp))

            // Outlined "Taslaklar" button right above "Kaydet" (matches Transfer outlined button style)
            if (editing == null) {
                OutlinedButton(
                    onClick = { requestOpenDrafts() },
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("entry_drafts_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Drafts,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (drafts.isEmpty()) "Taslaklar" else "Taslaklar (${drafts.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
            }

            // Save button
            val errorAmountMsg = stringResource(R.string.entry_error_amount)
            val errorMerchantMsg = stringResource(R.string.entry_error_merchant)
            val errorTransferMsg = stringResource(R.string.entry_error_transfer_accounts)

            Button(
                onClick = {
                    if (isBorsaMode) {
                        var valid = true
                        var firstErrorRequester: BringIntoViewRequester? = null
                        val rowErrs = mutableMapOf<Int, String>()
                        fundingError = null

                        val usedLotsByTicker = mutableMapOf<String, Double>()
                        val prepared = mutableListOf<BistTradeBatchEntry>()

                        bistTrades.forEachIndexed { idx, row ->
                            val tickerKey = row.stockTicker.trim().uppercase()
                            val qty = resolveNumber(row.stockQuantity) ?: 0.0
                            val price = resolveNumber(row.stockUnitPrice) ?: 0.0
                            val comm = (resolveNumber(row.stockCommission) ?: 0.0).coerceAtLeast(0.0)

                            when {
                                tickerKey.isEmpty() -> {
                                    rowErrs[idx] = "Hisse kodunu girin veya seçin."
                                    valid = false
                                }
                                isBistSell -> {
                                    val chosenHolding = sellableHoldings.firstOrNull { it.ticker.equals(tickerKey, ignoreCase = true) }
                                    if (chosenHolding == null) {
                                        rowErrs[idx] = "Lütfen portföyünüzde bulunan bir hisseyi seçin."
                                        valid = false
                                    } else {
                                        val cumQty = (usedLotsByTicker[tickerKey] ?: 0.0) + qty
                                        val availability = sellAvailabilityByTicker[tickerKey]
                                            ?: computeBistSellAvailability(
                                                tradeHistory = bistPortfolio.tradeHistory,
                                                ticker = tickerKey,
                                                targetDateMillis = selectedMillis,
                                                excludeTransactionId = editing?.id?.takeIf { it.isNotBlank() },
                                            )
                                        val dateLotErr = buildBistSellDateError(
                                            tickerKey = chosenHolding.ticker,
                                            availability = availability,
                                            qtyCheck = cumQty,
                                            requirePositiveQty = true,
                                        )
                                        if (dateLotErr != null) {
                                            rowErrs[idx] = dateLotErr
                                            valid = false
                                        } else if (price <= 0.0) {
                                            rowErrs[idx] = "Geçerli bir satış fiyatı girin."
                                            valid = false
                                        }
                                        usedLotsByTicker[tickerKey] = cumQty
                                    }
                                }
                                qty <= 0.0 -> {
                                    rowErrs[idx] = "Alınacak lot adedini girin."
                                    valid = false
                                }
                                price <= 0.0 -> {
                                    rowErrs[idx] = "Geçerli bir birim fiyat girin."
                                    valid = false
                                }
                            }

                            if (editing != null && editing.id.isNotBlank() && isBistBuy && valid) {
                                val conflict = findBistTimelineConflict(
                                    tradeHistory = bistPortfolio.tradeHistory,
                                    replacedTransactionId = editing.id,
                                    replacementTicker = tickerKey,
                                    replacementQuantity = qty,
                                    replacementDateMillis = selectedMillis,
                                )
                                if (conflict != null) {
                                    val cDate = formatShortBistDate(conflict.conflictDateMillis, selectedMillis)
                                    rowErrs[idx] = "Bu değişiklik $cDate tarihindeki ${conflict.ticker} satışında ${formatLotCount(conflict.deficitLots)} lot açık oluşturuyor."
                                    valid = false
                                }
                            }

                            val total = if (selectedType == TransactionType.INCOME) {
                                ((qty * price) - comm).coerceAtLeast(0.0)
                            } else {
                                (qty * price) + comm
                            }
                            val settlementTs: Timestamp? = if (isBistSell) {
                                if (row.stockSettlementMode == BistSettlementMode.IMMEDIATE) {
                                    Timestamp(Date(selectedMillis))
                                } else {
                                    Timestamp(Date(addBusinessDaysMillis(selectedMillis, 2)))
                                }
                            } else null

                            prepared += BistTradeBatchEntry(
                                type = selectedType,
                                ticker = tickerKey,
                                quantity = qty,
                                unitPrice = price,
                                commission = comm,
                                totalAmount = total,
                                settlementDate = settlementTs,
                                accountId = selectedBistAccount?.id,
                                accountName = selectedBistAccount?.name ?: LedgerRepository.BORSA_ACCOUNT_NAME,
                                fundingAccountId = null,
                                fundingAccountName = null,
                                fundingAmountTry = null,
                            )
                        }

                        if (rowErrs.isNotEmpty() && firstErrorRequester == null) {
                            firstErrorRequester = bistBringIntoView
                        }

                        // Validate funding account if buy shortfall exists
                        var chosenFundAcc: AccountRecord? = null
                        if (isBistBuy && editing == null && buyShortfallTry > 0.01) {
                            if (fundingAccounts.isEmpty()) {
                                fundingError = "Önce Hesaplar sekmesinden bir banka/nakit hesabı oluşturun."
                                valid = false
                                if (firstErrorRequester == null) firstErrorRequester = fundingBringIntoView
                            } else {
                                chosenFundAcc = fundingAccounts.firstOrNull { it.id == fundingAccountId }
                                if (chosenFundAcc == null) {
                                    fundingError = "Kalan ${formatCurrency(buyShortfallTry, CurrencyOption.TRY)} için kaynak hesap seçin."
                                    valid = false
                                    if (firstErrorRequester == null) firstErrorRequester = fundingBringIntoView
                                } else if (!chosenFundAcc.allowNegativeBalance) {
                                    val fundBal = accountBalances[chosenFundAcc.id] ?: chosenFundAcc.initialBalance
                                    val fundBalTry = exchangeRates.toTry(fundBal, chosenFundAcc.parsedCurrency) ?: fundBal
                                    if (buyShortfallTry > fundBalTry + 0.01) {
                                        fundingError = "${chosenFundAcc.name} hesabı eksiye düşemez (Bakiye: ${formatCurrency(fundBal.coerceAtLeast(0.0), chosenFundAcc.parsedCurrency)})."
                                        valid = false
                                        if (firstErrorRequester == null) firstErrorRequester = fundingBringIntoView
                                    }
                                }
                            }
                        }

                        bistRowErrors = rowErrs
                        if (!valid) {
                            firstErrorRequester?.let { target ->
                                coroutineScope.launch { target.bringIntoView() }
                            }
                        } else if (editing != null) {
                            val single = prepared.first()
                            onSave(
                                editing.id,
                                single.type,
                                single.totalAmount,
                                CurrencyOption.TRY,
                                CATEGORY_BIST_STOCK,
                                "BIST: ${single.ticker}",
                                AccountGroup.INVESTMENT.toPaymentMethodLabel(),
                                noteText.trim().ifEmpty { null },
                                detectDeviceLabel(context),
                                Timestamp(Date(selectedMillis)),
                                single.ticker,
                                single.quantity,
                                single.unitPrice,
                                single.commission,
                                single.accountId,
                                single.accountName,
                                null,
                                null,
                                null,
                                null,
                                RecurrencePeriod.NONE,
                                null,
                                null,
                                null,
                                single.settlementDate,
                                null,
                                null,
                                null,
                            )
                        } else {
                            // Distribute shortfall funding across buy rows sequentially so total funding == buyShortfallTry
                            var remainingBorsaCash = activeBorsaCashBalanceTry.coerceAtLeast(0.0)
                            val finalEntries = prepared.map { entry ->
                                if (entry.type == TransactionType.EXPENSE && chosenFundAcc != null) {
                                    val usedFromCash = remainingBorsaCash.coerceAtMost(entry.totalAmount)
                                    remainingBorsaCash = (remainingBorsaCash - usedFromCash).coerceAtLeast(0.0)
                                    val rowShortfall = (entry.totalAmount - usedFromCash).coerceAtLeast(0.0)
                                    if (rowShortfall > 0.01) {
                                        entry.copy(
                                            fundingAccountId = chosenFundAcc.id,
                                            fundingAccountName = chosenFundAcc.name,
                                            fundingAmountTry = rowShortfall,
                                        )
                                    } else entry
                                } else entry
                            }
                            onSaveBistTradesBatch(
                                finalEntries,
                                noteText.trim().ifEmpty { null },
                                detectDeviceLabel(context),
                                Timestamp(Date(selectedMillis)),
                            ) { ok ->
                                if (ok) {
                                    loadedDraftId?.let { id ->
                                        DraftPreferences.deleteDraft(context, id)
                                        loadedDraftId = null
                                    }
                                }
                            }
                        }
                    } else {
                        // Normal mode validation & save
                        val parsed = resolveNumber(amountText)
                        val fromAcc = accounts.firstOrNull { it.id == selectedAccountId }
                        val toAcc = accounts.firstOrNull { it.id == toAccountId }
                        val resolvedMerchant = if (isTransfer && merchantText.isBlank() && fromAcc != null && toAcc != null) {
                            "${fromAcc.name} → ${toAcc.name}"
                        } else {
                            merchantText.trim()
                        }
                        var valid = true
                        var firstErrorRequester: BringIntoViewRequester? = null
                        accountBalanceError = null

                        if (parsed == null || parsed <= 0.0 || parsed > LedgerRepository.MAX_AMOUNT) {
                            amountError = errorAmountMsg
                            valid = false
                            if (firstErrorRequester == null) firstErrorRequester = amountBringIntoView
                        }
                        if (isTransfer) {
                            if (fromAcc == null || toAcc == null || fromAcc.id == toAcc.id) {
                                transferAccountsError = errorTransferMsg
                                valid = false
                                if (firstErrorRequester == null) firstErrorRequester = transferBringIntoView
                            } else if (fromAcc.parsedGroup == AccountGroup.INVESTMENT && parsed != null) {
                                val comm = (resolveNumber(eftCommissionText) ?: 0.0).coerceAtLeast(0.0)
                                val requiredTry = exchangeRates.toTry(parsed + comm, selectedCurrency) ?: (parsed + comm)
                                if (requiredTry > availableBorsaTransferCashTry + 0.01) {
                                    transferAccountsError = "Hisse lotları transfer edilemez. En fazla ${formatCurrency(availableBorsaTransferCashTry, CurrencyOption.TRY)} nakit bakiye aktarabilirsiniz."
                                    valid = false
                                    if (firstErrorRequester == null) firstErrorRequester = transferBringIntoView
                                }
                            } else if (liveNonNegAccountError != null) {
                                transferAccountsError = liveNonNegAccountError
                                valid = false
                                if (firstErrorRequester == null) firstErrorRequester = transferBringIntoView
                            }
                        } else if (selectedType == TransactionType.EXPENSE && liveNonNegAccountError != null) {
                            accountBalanceError = liveNonNegAccountError
                            valid = false
                            if (firstErrorRequester == null) firstErrorRequester = coroutineBring
                        }
                        if (!isTransfer && resolvedMerchant.isEmpty()) {
                            merchantError = errorMerchantMsg
                            valid = false
                            if (firstErrorRequester == null) firstErrorRequester = merchantBringIntoView
                        }
                        if (!valid) {
                            firstErrorRequester?.let { target ->
                                coroutineScope.launch { target.bringIntoView() }
                            }
                        } else if (parsed != null) {
                            val commOut = if (showEftCommissionField) {
                                resolveNumber(eftCommissionText)?.takeIf { it > 0.0 }
                            } else null
                            val finalAmount = if (!isTransfer && showEftCommissionField && commOut != null && selectedType == TransactionType.EXPENSE) {
                                parsed + commOut
                            } else parsed
                            val effectiveRecurrence = if (editing == null && !isTransfer) selectedRecurrence else RecurrencePeriod.NONE
                            val effectiveCustomValue = if (effectiveRecurrence == RecurrencePeriod.CUSTOM) {
                                (customIntervalText.toIntOrNull() ?: 1).coerceIn(1, 365)
                            } else null
                            val effectiveCustomUnit = if (effectiveRecurrence == RecurrencePeriod.CUSTOM) {
                                customIntervalUnit
                            } else null
                            val effectiveInstallments = if (showInstallmentSection && installmentCount > 1) {
                                installmentCount
                            } else null
                            val savePayment = if (isTransfer) PaymentMethod.TRANSFER.label else selectedAccountGroup.toPaymentMethodLabel()
                            loadedDraftId?.let { id ->
                                DraftPreferences.deleteDraft(context, id)
                                loadedDraftId = null
                            }
                            onSave(
                                editing?.id,
                                selectedType,
                                finalAmount,
                                selectedCurrency,
                                if (isTransfer) CATEGORY_TRANSFER else selectedCategory.ifBlank { "Diğer Gider" },
                                resolvedMerchant,
                                savePayment,
                                noteText.trim().ifEmpty { null },
                                detectDeviceLabel(context),
                                Timestamp(Date(selectedMillis)),
                                null,
                                null,
                                null,
                                commOut,
                                fromAcc?.id,
                                fromAcc?.name,
                                if (isTransfer) toAcc?.id else null,
                                if (isTransfer) toAcc?.name else null,
                                if (isDebtCategory) debtDirection else null,
                                if (isDebtCategory) debtDueDateMillis?.let { Timestamp(Date(it)) } else null,
                                effectiveRecurrence,
                                effectiveCustomValue,
                                effectiveCustomUnit,
                                effectiveInstallments,
                                null,
                                null,
                                null,
                                null,
                            )
                        }
                    }
                },
                enabled = !isSaving && !isScanningReceipt && !(isBistSell && sellableHoldings.isEmpty()),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = accentColor,
                    contentColor = Color.White,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("entry_save_button"),
            ) {
                if (isSaving) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = Color.White,
                        strokeWidth = 2.5.dp,
                    )
                } else {
                    Text(
                        text = if (editing == null) {
                            stringResource(R.string.action_save)
                        } else {
                            stringResource(R.string.action_update)
                        },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }

    if (pendingUnsavedAction != null) {
        UnsavedDraftConfirmDialog(
            onSaveDraft = {
                val action = pendingUnsavedAction
                pendingUnsavedAction = null
                val savedDraft = buildCurrentDraft()
                drafts = DraftPreferences.saveDraft(context, savedDraft)
                loadedDraftId = savedDraft.id
                cleanSignature = formSignature()
                if (action == PendingUnsavedAction.CLOSE) {
                    Toast.makeText(context, "Taslaklara kaydedildi.", Toast.LENGTH_SHORT).show()
                    onDismiss()
                } else {
                    showDraftsDialog = true
                }
            },
            onDiscard = {
                val action = pendingUnsavedAction
                pendingUnsavedAction = null
                if (action == PendingUnsavedAction.CLOSE) {
                    onDismiss()
                } else {
                    showDraftsDialog = true
                }
            },
            onCancel = {
                pendingUnsavedAction = null
            },
        )
    }

    if (showDraftsDialog) {
        DraftsPickerDialog(
            drafts = drafts,
            onSelectDraft = { draft ->
                applyDraft(draft)
                showDraftsDialog = false
            },
            onDeleteDraft = { draft ->
                drafts = DraftPreferences.deleteDraft(context, draft.id)
                if (loadedDraftId == draft.id) loadedDraftId = null
            },
            onDismiss = { showDraftsDialog = false },
        )
    }
}

@Composable
private fun TypeSegmentButton(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    activeColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bg by animateColorAsState(
        targetValue = if (selected) activeColor else Color.Transparent,
        label = "segment_bg",
    )
    val fg by animateColorAsState(
        targetValue = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "segment_fg",
    )
    Box(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(17.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = fg,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            )
        }
    }
}

@Composable
private fun <T> TwoRowCollapsibleChipGrid(
    items: List<T>,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    modifier: Modifier = Modifier,
    chipContent: @Composable (T) -> Unit,
) {
    val toggleLayoutId = "two_row_chip_toggle"
    Layout(
        content = {
            items.forEach { item ->
                chipContent(item)
            }
            FilterChip(
                selected = expanded,
                onClick = onToggleExpand,
                label = { Text(if (expanded) "Daha az göster" else "Daha fazla göster") },
                trailingIcon = {
                    Icon(
                        imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .layoutId(toggleLayoutId)
                    .testTag("entry_categories_toggle_button"),
            )
        },
        modifier = modifier,
    ) { measurables, constraints ->
        val hGap = 8.dp.roundToPx()
        val vGap = 4.dp.roundToPx()
        val looseConstraints = constraints.copy(minWidth = 0, minHeight = 0)
        val itemMeasurables = measurables.filter { it.layoutId != toggleLayoutId }
        val toggleMeasurable = measurables.firstOrNull { it.layoutId == toggleLayoutId }

        val itemPlaceables = itemMeasurables.map { it.measure(looseConstraints) }
        val maxWidth = if (constraints.hasBoundedWidth) {
            constraints.maxWidth
        } else {
            val naturalRowWidth = itemPlaceables.sumOf { it.width } +
                (itemPlaceables.size - 1).coerceAtLeast(0) * hGap
            naturalRowWidth.coerceAtLeast(constraints.minWidth)
        }

        data class Positioned(val placeable: Placeable, val x: Int, val y: Int, val row: Int)

        val allPlaced = mutableListOf<Positioned>()
        var cursorX = 0
        var cursorY = 0
        var row = 0
        var rowMaxH = 0
        val rowHeights = mutableListOf<Int>()

        itemPlaceables.forEach { p ->
            if (cursorX > 0 && cursorX + p.width > maxWidth) {
                rowHeights.add(rowMaxH)
                row++
                cursorX = 0
                cursorY += rowMaxH + vGap
                rowMaxH = 0
            }
            allPlaced.add(Positioned(p, cursorX, cursorY, row))
            cursorX += p.width + hGap
            rowMaxH = maxOf(rowMaxH, p.height)
        }
        if (itemPlaceables.isNotEmpty()) {
            rowHeights.add(rowMaxH)
        }

        val overflowsTwoRows = rowHeights.size > 2 && allPlaced.isNotEmpty()
        val placedItems: List<Positioned> = if (!overflowsTwoRows || toggleMeasurable == null) {
            allPlaced
        } else {
            val togglePlaceable = toggleMeasurable.measure(looseConstraints)
            if (expanded) {
                val finalList = allPlaced.toMutableList()
                val last = allPlaced.last()
                var tx = last.x + last.placeable.width + hGap
                var ty = last.y
                var tRow = last.row
                if (tx + togglePlaceable.width > maxWidth) {
                    tx = 0
                    ty += rowHeights[last.row] + vGap
                    tRow++
                }
                finalList.add(Positioned(togglePlaceable, tx, ty, tRow))
                finalList
            } else {
                val firstRowItems = allPlaced.filter { it.row == 0 }
                val secondRowCandidates = allPlaced.filter { it.row == 1 }
                val secondRowStartY = (rowHeights.getOrNull(0) ?: 0) + vGap
                val keptSecondRow = mutableListOf<Positioned>()
                var rx = 0
                for (pos in secondRowCandidates) {
                    val neededWithToggle = rx + pos.placeable.width + hGap + togglePlaceable.width
                    if (neededWithToggle <= maxWidth) {
                        keptSecondRow.add(pos.copy(y = secondRowStartY))
                        rx += pos.placeable.width + hGap
                    } else {
                        break
                    }
                }
                firstRowItems + keptSecondRow + Positioned(
                    togglePlaceable,
                    rx,
                    secondRowStartY,
                    1,
                )
            }
        }

        val totalHeight = if (placedItems.isEmpty()) 0 else placedItems.maxOf { it.y + it.placeable.height }
        val layoutWidth = if (constraints.hasBoundedWidth) {
            maxWidth.coerceIn(constraints.minWidth, constraints.maxWidth)
        } else {
            maxWidth.coerceAtLeast(constraints.minWidth)
        }
        val layoutHeight = if (constraints.hasBoundedHeight) {
            totalHeight.coerceIn(constraints.minHeight, constraints.maxHeight)
        } else {
            totalHeight.coerceAtLeast(constraints.minHeight)
        }
        layout(layoutWidth, layoutHeight) {
            placedItems.forEach { it.placeable.placeRelative(it.x, it.y) }
        }
    }
}
