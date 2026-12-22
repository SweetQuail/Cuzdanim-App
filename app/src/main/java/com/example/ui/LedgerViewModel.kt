package com.example.ui

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.ReceiptScannerService
import com.example.ai.ScannedReceiptResult
import com.example.ai.VoiceLedgerService
import com.example.data.AccountGroup
import com.example.data.AccountRecord
import com.example.data.AppLockMode
import com.example.data.AppLockTimeout
import com.example.data.BistOpeningHolding
import com.example.data.BistPortfolioSummary
import com.example.data.BistQuote
import com.example.data.CATEGORY_BIST_STOCK
import com.example.data.CATEGORY_DEBT
import com.example.data.CATEGORY_TRANSFER
import com.example.data.CategoryOption
import com.example.data.CurrencyOption
import com.example.data.CustomCategory
import com.example.data.DebtDirection
import com.example.data.DebtRecord
import com.example.data.ExchangeRates
import com.example.data.LOCAL_USER_ID
import com.example.data.LedgerDefaults
import com.example.data.LedgerRepository
import com.example.data.MarketDataService
import com.example.data.PagedTransactions
import com.example.data.PaymentMethod
import com.example.data.RecurrencePeriod
import java.util.Date
import com.example.data.RecurrenceUnit
import com.example.data.RecurringRuleRecord
import com.example.data.SyncNetworkMode
import com.example.data.TransactionRecord
import com.example.data.TransactionType
import com.example.data.UiState
import com.example.data.UserSettings
import com.example.data.VoiceDraftTransaction
import com.example.data.computeAccountCurrentBalance
import com.example.data.computeBistPortfolio
import com.example.data.computeBistSellAvailability
import com.example.data.findBistTimelineConflict
import com.example.reminders.ReminderScheduler
import com.example.ui.theme.ThemeMode
import com.example.util.AppLockPreferences
import com.example.util.NetworkStatus
import com.example.util.SyncPreferences
import com.example.util.parseTransactionsCsv
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class LedgerTab {
    OVERVIEW,
    TRANSACTIONS,
    ACCOUNTS,
    SETTINGS,
}

enum class TransactionsSubTab(val label: String) {
    LIST("Hareketler"),
    ANALYTICS("Analiz"),
}

enum class AccountsSubTab(val label: String) {
    ACCOUNTS("Hesaplarım"),
    DEBTS("Borçlar"),
}

enum class PeriodFilter(val label: String) {
    THIS_MONTH("Bu Ay"),
    LAST_MONTH("Geçen Ay"),
    ALL_TIME("Tümü"),
}

sealed interface LedgerEvent {
    data class ShowMessage(val message: String, val isError: Boolean = false) : LedgerEvent
    data class ShowDeletedUndo(val record: TransactionRecord) : LedgerEvent
    data class ReminderSynced(val enabled: Boolean, val hour: Int, val minute: Int) : LedgerEvent
    data class ReceiptScanned(val result: ScannedReceiptResult) : LedgerEvent
    data class BistQuoteLoaded(val quote: BistQuote) : LedgerEvent
}

data class QuickEntryRequest(
    val editingRecord: TransactionRecord? = null,
    val initialType: TransactionType = TransactionType.EXPENSE,
    val initialCategory: String? = null,
    val initialMerchant: String? = null,
    val initialPaymentMethod: String? = null,
    val openScannerOnStart: Boolean = false,
    val initialBorsaMode: Boolean = false,
)

data class BistTradeBatchEntry(
    val type: TransactionType,
    val ticker: String,
    val quantity: Double,
    val unitPrice: Double,
    val commission: Double,
    val totalAmount: Double,
    val settlementDate: Timestamp?,
    val accountId: String?,
    val accountName: String?,
    val fundingAccountId: String?,
    val fundingAccountName: String?,
    val fundingAmountTry: Double?,
)

data class VoiceSheetUiState(
    val isOpen: Boolean = false,
    val isRecording: Boolean = false,
    val isAnalyzing: Boolean = false,
    val isSavingDrafts: Boolean = false,
    val drafts: List<VoiceDraftTransaction> = emptyList(),
    val missingInfoQuestions: List<String> = emptyList(),
    val assistantMessage: String? = null,
    val errorMessage: String? = null,
    val startRecordingImmediately: Boolean = false,
)

class LedgerViewModel(
    private val repository: LedgerRepository,
    val currentUserId: String,
    private val marketDataService: MarketDataService,
    private val receiptScannerService: ReceiptScannerService,
    networkStatusFlow: Flow<NetworkStatus>,
    initialSyncMode: SyncNetworkMode,
    initialLockMode: AppLockMode = AppLockMode.NONE,
    initialLockTimeout: AppLockTimeout = AppLockTimeout.IMMEDIATE,
    private val voiceLedgerService: VoiceLedgerService = VoiceLedgerService(),
) : ViewModel() {

    val isLocalMode: Boolean = currentUserId == LOCAL_USER_ID

    private val _events = MutableSharedFlow<LedgerEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<LedgerEvent> = _events.asSharedFlow()

    private val _isSaving = MutableStateFlow(false)
    val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _isResetting = MutableStateFlow(false)
    val isResetting: StateFlow<Boolean> = _isResetting.asStateFlow()

    private val _lastSyncedAtMillis = MutableStateFlow<Long?>(null)
    val lastSyncedAtMillis: StateFlow<Long?> = _lastSyncedAtMillis.asStateFlow()

    private val _hasPendingWrites = MutableStateFlow(false)
    val hasPendingWrites: StateFlow<Boolean> = _hasPendingWrites.asStateFlow()

    private val _syncNetworkMode = MutableStateFlow(initialSyncMode)
    val syncNetworkMode: StateFlow<SyncNetworkMode> = _syncNetworkMode.asStateFlow()

    private val _appLockMode = MutableStateFlow(initialLockMode)
    val appLockMode: StateFlow<AppLockMode> = _appLockMode.asStateFlow()

    private val _appLockTimeout = MutableStateFlow(initialLockTimeout)
    val appLockTimeout: StateFlow<AppLockTimeout> = _appLockTimeout.asStateFlow()

    private val _exchangeRates = MutableStateFlow(marketDataService.loadCachedRates())
    val exchangeRates: StateFlow<ExchangeRates> = _exchangeRates.asStateFlow()

    private val _isRefreshingRates = MutableStateFlow(false)
    val isRefreshingRates: StateFlow<Boolean> = _isRefreshingRates.asStateFlow()

    private val _isScanningReceipt = MutableStateFlow(false)
    val isScanningReceipt: StateFlow<Boolean> = _isScanningReceipt.asStateFlow()

    private val _scanError = MutableStateFlow<String?>(null)
    val scanError: StateFlow<String?> = _scanError.asStateFlow()

    private val _isFetchingBistPrice = MutableStateFlow(false)
    val isFetchingBistPrice: StateFlow<Boolean> = _isFetchingBistPrice.asStateFlow()

    private val _bistError = MutableStateFlow<String?>(null)
    val bistError: StateFlow<String?> = _bistError.asStateFlow()

    private val _activeTab = MutableStateFlow(LedgerTab.OVERVIEW)
    val activeTab: StateFlow<LedgerTab> = _activeTab.asStateFlow()

    private val _transactionsSubTab = MutableStateFlow(TransactionsSubTab.LIST)
    val transactionsSubTab: StateFlow<TransactionsSubTab> = _transactionsSubTab.asStateFlow()

    private val _accountsSubTab = MutableStateFlow(AccountsSubTab.ACCOUNTS)
    val accountsSubTab: StateFlow<AccountsSubTab> = _accountsSubTab.asStateFlow()

    private val _themeMode = MutableStateFlow(ThemeMode.SYSTEM)
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    private val _quickEntryRequest = MutableStateFlow<QuickEntryRequest?>(null)
    val quickEntryRequest: StateFlow<QuickEntryRequest?> = _quickEntryRequest.asStateFlow()

    private val _voiceSheetState = MutableStateFlow(VoiceSheetUiState())
    val voiceSheetState: StateFlow<VoiceSheetUiState> = _voiceSheetState.asStateFlow()

    private val _bistQuotes = MutableStateFlow<Map<String, BistQuote>>(emptyMap())
    val bistQuotes: StateFlow<Map<String, BistQuote>> = _bistQuotes.asStateFlow()

    private val _isRefreshingPortfolio = MutableStateFlow(false)
    val isRefreshingPortfolio: StateFlow<Boolean> = _isRefreshingPortfolio.asStateFlow()

    private val _selectedTransactionId = MutableStateFlow<String?>(null)
    val selectedTransactionId: StateFlow<String?> = _selectedTransactionId.asStateFlow()

    private val _transactionPageLimit = MutableStateFlow(LedgerRepository.DEFAULT_TRANSACTION_PAGE_SIZE)

    private val _hasMoreTransactions = MutableStateFlow(false)
    val hasMoreTransactions: StateFlow<Boolean> = _hasMoreTransactions.asStateFlow()

    private val _isLoadingMoreTransactions = MutableStateFlow(false)
    val isLoadingMoreTransactions: StateFlow<Boolean> = _isLoadingMoreTransactions.asStateFlow()

    val networkStatus: StateFlow<NetworkStatus> = networkStatusFlow
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = NetworkStatus(isOnline = true),
        )

    val isOnline: StateFlow<Boolean> = networkStatus
        .map { it.isOnline }
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = true,
        )

    val isSyncAllowedByPreference: StateFlow<Boolean> =
        combine(networkStatus, _syncNetworkMode) { status, mode ->
            status.allowsSync(mode)
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = true,
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    val transactionsState: StateFlow<UiState<List<TransactionRecord>>> =
        _transactionPageLimit
            .flatMapLatest { pageLimit ->
                repository.observeTransactions(currentUserId, pageLimit)
            }
            .map<PagedTransactions, UiState<List<TransactionRecord>>> { paged ->
                _hasPendingWrites.value = paged.hasPendingWrites
                _hasMoreTransactions.value = paged.hasMore
                _isLoadingMoreTransactions.value = false
                if (!paged.hasPendingWrites) {
                    _lastSyncedAtMillis.value = System.currentTimeMillis()
                }
                UiState.Success(paged.records)
            }
            .catch { error ->
                _isLoadingMoreTransactions.value = false
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing transactions", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Hareketler yüklenemedi."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading,
            )

    val accountsState: StateFlow<List<AccountRecord>> =
        repository.observeAccounts(currentUserId)
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                Log.w(TAG, "Error observing accounts", firestoreError ?: error)
                emit(emptyList())
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = emptyList(),
            )

    val debtsState: StateFlow<List<DebtRecord>> =
        repository.observeDebts(currentUserId)
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                Log.w(TAG, "Error observing debts", firestoreError ?: error)
                emit(emptyList())
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = emptyList(),
            )

    val settingsState: StateFlow<UserSettings> =
        repository.observeSettings(currentUserId)
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                Log.w(TAG, "Error observing settings", firestoreError ?: error)
                emit(UserSettings(userId = currentUserId))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UserSettings(userId = currentUserId),
            )

    val customCategoriesState: StateFlow<List<CustomCategory>> =
        repository.observeCategories(currentUserId)
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                Log.w(TAG, "Error observing categories", firestoreError ?: error)
                emit(emptyList())
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = emptyList(),
            )

    val recurringRulesState: StateFlow<List<RecurringRuleRecord>> =
        repository.observeRecurringRules(currentUserId)
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                Log.w(TAG, "Error observing recurring rules", firestoreError ?: error)
                emit(emptyList())
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = emptyList(),
            )

    val openingHoldingsState: StateFlow<List<BistOpeningHolding>> =
        repository.observeOpeningHoldings(currentUserId)
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                Log.w(TAG, "Error observing opening holdings", firestoreError ?: error)
                emit(emptyList())
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = emptyList(),
            )

    val bistPortfolioState: StateFlow<BistPortfolioSummary> =
        combine(
            transactionsState,
            accountsState,
            openingHoldingsState,
            _exchangeRates,
            _bistQuotes,
        ) { txState, accounts, openingHoldings, rates, quotes ->
            val records = (txState as? UiState.Success)?.data ?: emptyList()
            val borsaAccounts = accounts.filter { it.parsedGroup == AccountGroup.INVESTMENT }
            val borsaIds = borsaAccounts.map { it.id }.toSet() + LedgerRepository.BORSA_ACCOUNT_ID
            val borsaInitialByAccountTry = borsaAccounts.associate { acc ->
                acc.id to (rates.toTry(acc.initialBalance, acc.parsedCurrency) ?: acc.initialBalance)
            }
            val borsaInitialTry = borsaInitialByAccountTry.values.sum()
            computeBistPortfolio(
                records = records,
                exchangeRates = rates,
                liveQuotes = quotes,
                borsaAccountIds = borsaIds,
                borsaInitialBalanceTry = borsaInitialTry,
                openingHoldings = openingHoldings,
                borsaInitialBalancesByAccountTry = borsaInitialByAccountTry,
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = BistPortfolioSummary(emptyList(), 0.0, 0.0, 0.0, 0.0),
        )

    val allCategoriesByType: StateFlow<Pair<List<CategoryOption>, List<CategoryOption>>> =
        combine(customCategoriesState, settingsState) { custom, settings ->
            val mergedExpense = LedgerDefaults.mergeCategoriesForType(TransactionType.EXPENSE, custom)
            val mergedIncome = LedgerDefaults.mergeCategoriesForType(TransactionType.INCOME, custom)
            com.example.data.applyCategoryOrder(
                mergedExpense,
                settings.expenseCategoryOrder,
            ) to com.example.data.applyCategoryOrder(
                mergedIncome,
                settings.incomeCategoryOrder,
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = LedgerDefaults.expenseCategories to LedgerDefaults.incomeCategories,
        )

    val recentMerchants: StateFlow<List<String>> =
        transactionsState
            .map { state ->
                if (state is UiState.Success) {
                    state.data
                        .filter { it.parsedType != TransactionType.TRANSFER }
                        .map { it.merchant.trim() }
                        .filter { it.isNotEmpty() }
                        .groupingBy { it }
                        .eachCount()
                        .entries
                        .sortedByDescending { it.value }
                        .map { it.key }
                        .take(8)
                } else {
                    emptyList()
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = emptyList(),
            )

    val selectedTransaction: StateFlow<TransactionRecord?> =
        combine(transactionsState, _selectedTransactionId) { state, selectedId ->
            if (state is UiState.Success && selectedId != null) {
                state.data.firstOrNull { it.id == selectedId }
            } else {
                null
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = null,
        )

    init {
        viewModelScope.launch {
            if (!isLocalMode) {
                repository.migrateLocalDataToCloud(currentUserId).onSuccess { count ->
                    if (count > 0) {
                        _events.emit(LedgerEvent.ShowMessage("Yerel kayıtlarınız Google hesabınızla eşitlendi."))
                    }
                }
            }
            repository.ensureBorsaAccount(currentUserId)
            repository.processDueRecurringRules(
                expectedUserId = currentUserId,
                deviceLabel = "Telefon",
            )
            if (!isLocalMode) {
                combine(networkStatus, _syncNetworkMode) { status, mode ->
                    status.allowsSync(mode)
                }
                    .distinctUntilChanged()
                    .collect { allowed ->
                        repository.setCloudNetworkEnabled(allowed)
                    }
            }
        }
        viewModelScope.launch {
            transactionsState
                .map { state ->
                    val rows = (state as? UiState.Success)?.data ?: emptyList()
                    rows.filter { it.isBistAsset }
                        .mapNotNull { tx ->
                            tx.stockTicker?.trim()?.uppercase()
                                ?: tx.merchant.trim().uppercase().removePrefix("BIST:").trim().takeIf { it.isNotEmpty() }
                        }
                        .toSet()
                }
                .distinctUntilChanged()
                .collect { tickers ->
                    if (tickers.isNotEmpty()) {
                        fetchPortfolioQuotes(tickers, silent = true)
                    }
                }
        }
        refreshExchangeRates(silent = true)
    }

    fun selectTab(tab: LedgerTab) {
        _activeTab.value = tab
    }

    private var lastSyncedProfileSignature: String? = null
    private var inFlightProfileSignature: String? = null

    fun syncUserProfile(
        email: String?,
        displayName: String?,
        photoUrl: String?,
        deviceLabel: String,
    ) {
        if (isLocalMode) return
        val authUser = Firebase.auth.currentUser
        val txCount = (transactionsState.value as? UiState.Success)?.data?.size ?: 0
        val accCount = accountsState.value.size
        val debtCount = debtsState.value.size
        val safeEmail = email?.takeIf { it.isNotBlank() }
            ?: authUser?.email?.takeIf { it.isNotBlank() }
            ?: authUser?.providerData?.firstNotNullOfOrNull { it.email?.takeIf { e -> e.isNotBlank() } }
            ?: ""
        val safeName = displayName?.takeIf { it.isNotBlank() }
            ?: authUser?.displayName?.takeIf { it.isNotBlank() }
            ?: authUser?.providerData?.firstNotNullOfOrNull { it.displayName?.takeIf { n -> n.isNotBlank() } }
            ?: ""
        val safePhoto = photoUrl?.takeIf { it.isNotBlank() }
            ?: authUser?.photoUrl?.toString()?.takeIf { it.isNotBlank() }
        val signature = "$safeEmail|$safeName|$deviceLabel|$txCount|$accCount|$debtCount"
        if (signature == lastSyncedProfileSignature || signature == inFlightProfileSignature) return
        inFlightProfileSignature = signature
        viewModelScope.launch {
            try {
                val res = repository.upsertUserProfile(
                    expectedUserId = currentUserId,
                    email = safeEmail,
                    displayName = safeName,
                    photoUrl = safePhoto,
                    deviceLabel = deviceLabel,
                    transactionCount = txCount,
                    accountCount = accCount,
                    debtCount = debtCount,
                )
                if (res.isSuccess) {
                    lastSyncedProfileSignature = signature
                } else if (lastSyncedProfileSignature == signature) {
                    lastSyncedProfileSignature = null
                }
            } finally {
                if (inFlightProfileSignature == signature) {
                    inFlightProfileSignature = null
                }
            }
        }
    }

    fun selectTransactionsSubTab(subTab: TransactionsSubTab) {
        _transactionsSubTab.value = subTab
    }

    fun selectAccountsSubTab(subTab: AccountsSubTab) {
        _accountsSubTab.value = subTab
    }

    fun openDebtsTab() {
        _accountsSubTab.value = AccountsSubTab.DEBTS
        _activeTab.value = LedgerTab.ACCOUNTS
    }

    fun setThemeMode(mode: ThemeMode) {
        _themeMode.value = mode
    }

    fun setSyncNetworkMode(context: Context, mode: SyncNetworkMode) {
        SyncPreferences.saveMode(context, mode)
        _syncNetworkMode.value = mode
    }

    fun updateAppLock(
        context: Context,
        mode: AppLockMode,
        newPin: String? = null,
        newPassword: String? = null,
        newTimeout: AppLockTimeout? = null,
        securityQuestion: String? = null,
        securityAnswer: String? = null,
        autoSubmitPin: Boolean? = null,
    ) {
        if (!newPin.isNullOrBlank()) {
            AppLockPreferences.savePin(context, newPin)
        }
        if (!newPassword.isNullOrBlank()) {
            AppLockPreferences.savePassword(context, newPassword)
        }
        if (!securityQuestion.isNullOrBlank() && !securityAnswer.isNullOrBlank()) {
            AppLockPreferences.saveSecurityQuestion(context, securityQuestion, securityAnswer)
        }
        if (autoSubmitPin != null) {
            AppLockPreferences.saveAutoSubmitPin(context, autoSubmitPin)
        }
        AppLockPreferences.resetLockoutState(context)
        AppLockPreferences.saveMode(context, mode)
        _appLockMode.value = AppLockPreferences.loadMode(context)
        if (newTimeout != null) {
            AppLockPreferences.saveTimeout(context, newTimeout)
            _appLockTimeout.value = newTimeout
        }
    }

    fun refreshAppLockState(context: Context) {
        _appLockMode.value = AppLockPreferences.loadMode(context)
        _appLockTimeout.value = AppLockPreferences.loadTimeout(context)
    }

    fun setAppLockTimeout(context: Context, timeout: AppLockTimeout) {
        AppLockPreferences.saveTimeout(context, timeout)
        _appLockTimeout.value = timeout
    }

    fun selectTransaction(id: String?) {
        _selectedTransactionId.value = id
    }

    fun loadMoreTransactions() {
        if (!_hasMoreTransactions.value || _isLoadingMoreTransactions.value) return
        _isLoadingMoreTransactions.value = true
        _transactionPageLimit.value += LedgerRepository.TRANSACTION_PAGE_STEP
    }

    fun openQuickEntry(request: QuickEntryRequest = QuickEntryRequest()) {
        _scanError.value = null
        _bistError.value = null
        _quickEntryRequest.value = request
    }

    fun dismissQuickEntry() {
        _scanError.value = null
        _bistError.value = null
        _quickEntryRequest.value = null
    }

    fun clearScanError() {
        _scanError.value = null
    }

    fun clearBistError() {
        _bistError.value = null
    }

    fun openVoiceSheet(startRecordingImmediately: Boolean = false) {
        _voiceSheetState.value = _voiceSheetState.value.copy(
            isOpen = true,
            errorMessage = null,
            startRecordingImmediately = startRecordingImmediately,
        )
    }

    fun closeVoiceSheetConfirmed() {
        _voiceSheetState.value = VoiceSheetUiState()
    }

    fun setVoiceRecording(recording: Boolean) {
        _voiceSheetState.value = _voiceSheetState.value.copy(
            isRecording = recording,
            startRecordingImmediately = false,
            errorMessage = if (recording) null else _voiceSheetState.value.errorMessage,
        )
    }

    fun submitVoiceAudio(audioBytes: ByteArray, extraText: String? = null) {
        if (_voiceSheetState.value.isAnalyzing) return
        viewModelScope.launch {
            _voiceSheetState.value = _voiceSheetState.value.copy(
                isRecording = false,
                isAnalyzing = true,
                errorMessage = null,
            )
            val current = _voiceSheetState.value
            val allCats = allCategoriesByType.value.first + allCategoriesByType.value.second
            val defaultCur = CurrencyOption.fromCode(settingsState.value.currency)
            val result = voiceLedgerService.parseVoiceOrText(
                audioBytes = audioBytes,
                textCommand = extraText,
                categories = allCats,
                accounts = accountsState.value,
                defaultCurrency = defaultCur,
                existingDrafts = current.drafts,
            )
            result.fold(
                onSuccess = { parsed ->
                    _voiceSheetState.value = _voiceSheetState.value.copy(
                        isAnalyzing = false,
                        drafts = parsed.drafts,
                        missingInfoQuestions = parsed.missingInfoQuestions,
                        assistantMessage = parsed.assistantMessage,
                        errorMessage = null,
                    )
                },
                onFailure = { err ->
                    _voiceSheetState.value = _voiceSheetState.value.copy(
                        isAnalyzing = false,
                        errorMessage = err.localizedMessage ?: "Ses kaydı çözümlenemedi.",
                    )
                }
            )
        }
    }

    fun submitVoiceTextCommand(command: String) {
        if (command.isBlank() || _voiceSheetState.value.isAnalyzing) return
        viewModelScope.launch {
            _voiceSheetState.value = _voiceSheetState.value.copy(
                isAnalyzing = true,
                errorMessage = null,
            )
            val current = _voiceSheetState.value
            val allCats = allCategoriesByType.value.first + allCategoriesByType.value.second
            val defaultCur = CurrencyOption.fromCode(settingsState.value.currency)
            val result = voiceLedgerService.parseVoiceOrText(
                audioBytes = null,
                textCommand = command.trim(),
                categories = allCats,
                accounts = accountsState.value,
                defaultCurrency = defaultCur,
                existingDrafts = current.drafts,
            )
            result.fold(
                onSuccess = { parsed ->
                    _voiceSheetState.value = _voiceSheetState.value.copy(
                        isAnalyzing = false,
                        drafts = parsed.drafts,
                        missingInfoQuestions = parsed.missingInfoQuestions,
                        assistantMessage = parsed.assistantMessage,
                        errorMessage = null,
                    )
                },
                onFailure = { err ->
                    _voiceSheetState.value = _voiceSheetState.value.copy(
                        isAnalyzing = false,
                        errorMessage = err.localizedMessage ?: "Talimat işlenemedi.",
                    )
                }
            )
        }
    }

    fun updateVoiceDraft(updated: VoiceDraftTransaction) {
        val currentDrafts = _voiceSheetState.value.drafts.map {
            if (it.tempId == updated.tempId) updated else it
        }
        _voiceSheetState.value = _voiceSheetState.value.copy(drafts = currentDrafts)
    }

    fun removeVoiceDraft(tempId: String) {
        val remaining = _voiceSheetState.value.drafts.filterNot { it.tempId == tempId }
        _voiceSheetState.value = _voiceSheetState.value.copy(drafts = remaining)
    }

    fun confirmSaveVoiceDrafts(deviceLabel: String) {
        val drafts = _voiceSheetState.value.drafts
        if (drafts.isEmpty() || _voiceSheetState.value.isSavingDrafts) return
        val invalid = drafts.firstOrNull { it.amount <= 0.0 }
        if (invalid != null) {
            _voiceSheetState.value = _voiceSheetState.value.copy(
                errorMessage = "Lütfen tüm kayıtlar için 0'dan büyük bir tutar girin.",
            )
            return
        }
        viewModelScope.launch {
            _voiceSheetState.value = _voiceSheetState.value.copy(
                isSavingDrafts = true,
                errorMessage = null,
            )
            repository.batchAddTransactions(
                expectedUserId = currentUserId,
                drafts = drafts,
                deviceLabel = deviceLabel,
            ).fold(
                onSuccess = { count ->
                    _voiceSheetState.value = VoiceSheetUiState()
                    _events.emit(LedgerEvent.ShowMessage("$count sesli kayıt eklendi."))
                },
                onFailure = { err ->
                    _voiceSheetState.value = _voiceSheetState.value.copy(
                        isSavingDrafts = false,
                        errorMessage = err.localizedMessage ?: "Kayıtlar eklenemedi.",
                    )
                }
            )
        }
    }

    fun refreshPortfolioQuotes() {
        val holdingTickers = bistPortfolioState.value.holdings.map { it.ticker }.toSet()
        if (holdingTickers.isEmpty()) return
        fetchPortfolioQuotes(holdingTickers, silent = false)
    }

    private fun fetchPortfolioQuotes(tickers: Set<String>, silent: Boolean) {
        if (_isRefreshingPortfolio.value) return
        viewModelScope.launch {
            _isRefreshingPortfolio.value = true
            try {
                val updated = _bistQuotes.value.toMutableMap()
                var anyFetched = false
                for (ticker in tickers) {
                    marketDataService.fetchBistQuote(ticker).onSuccess { quote ->
                        updated[quote.ticker] = quote
                        anyFetched = true
                    }
                }
                _bistQuotes.value = updated
                if (!silent) {
                    val msg = if (anyFetched) "BIST portföy fiyatları güncellendi." else "BIST fiyatları alınamadı."
                    _events.emit(LedgerEvent.ShowMessage(msg, isError = !anyFetched))
                }
            } finally {
                _isRefreshingPortfolio.value = false
            }
        }
    }

    fun processDueRecurring(deviceLabel: String) {
        viewModelScope.launch {
            repository.processDueRecurringRules(currentUserId, deviceLabel)
        }
    }

    fun toggleRecurringRuleActive(rule: RecurringRuleRecord) {
        viewModelScope.launch {
            repository.setRecurringRuleActive(currentUserId, rule.id, !rule.isActive).onFailure { err ->
                _events.emit(
                    LedgerEvent.ShowMessage(
                        err.localizedMessage ?: "Tekrar durumu güncellenemedi.",
                        isError = true,
                    )
                )
            }
        }
    }

    fun updateRecurringRule(
        ruleId: String,
        type: TransactionType,
        amount: Double,
        currency: CurrencyOption,
        category: String,
        merchant: String,
        paymentMethod: String,
        note: String?,
        accountId: String?,
        accountName: String?,
        period: RecurrencePeriod,
        nextRunAtMillis: Long,
        customIntervalValue: Int?,
        customIntervalUnit: RecurrenceUnit?,
        isActive: Boolean,
    ) {
        viewModelScope.launch {
            repository.updateRecurringRule(
                expectedUserId = currentUserId,
                ruleId = ruleId,
                type = type,
                amount = amount,
                currency = currency,
                category = category,
                merchant = merchant,
                paymentMethod = paymentMethod,
                note = note,
                accountId = accountId,
                accountName = accountName,
                period = period,
                nextRunAtMillis = nextRunAtMillis,
                customIntervalValue = customIntervalValue,
                customIntervalUnit = customIntervalUnit,
                isActive = isActive,
            ).fold(
                onSuccess = { _events.emit(LedgerEvent.ShowMessage("Düzenli işlem güncellendi.")) },
                onFailure = { err ->
                    _events.emit(
                        LedgerEvent.ShowMessage(
                            err.localizedMessage ?: "Düzenli işlem güncellenemedi.",
                            isError = true,
                        )
                    )
                }
            )
        }
    }

    fun deleteRecurringRule(rule: RecurringRuleRecord) {
        viewModelScope.launch {
            repository.deleteRecurringRule(currentUserId, rule.id).fold(
                onSuccess = { _events.emit(LedgerEvent.ShowMessage("Tekrarlayan işlem silindi.")) },
                onFailure = { err ->
                    _events.emit(
                        LedgerEvent.ShowMessage(
                            err.localizedMessage ?: "Tekrarlayan işlem silinemedi.",
                            isError = true,
                        )
                    )
                }
            )
        }
    }

    fun manualSync() {
        if (_isSyncing.value || isLocalMode) return
        viewModelScope.launch {
            val status = networkStatus.value
            val mode = _syncNetworkMode.value
            if (!status.isOnline) {
                _events.emit(
                    LedgerEvent.ShowMessage(
                        "İnternet bağlantısı yok. Çevrimdışı veriler kullanılıyor.",
                        isError = true,
                    )
                )
                return@launch
            }
            if (!status.allowsSync(mode)) {
                val hint = if (mode == SyncNetworkMode.WIFI_ONLY) {
                    "Senkronizasyon yalnızca Wi-Fi ağına ayarlı."
                } else {
                    "Senkronizasyon yalnızca mobil veriye ayarlı."
                }
                _events.emit(LedgerEvent.ShowMessage(hint, isError = true))
                return@launch
            }
            _isSyncing.value = true
            try {
                repository.setCloudNetworkEnabled(true)
                val result = repository.forceSync(currentUserId)
                result.fold(
                    onSuccess = {
                        _lastSyncedAtMillis.value = System.currentTimeMillis()
                        _hasPendingWrites.value = false
                        refreshExchangeRates(silent = true)
                        _events.emit(LedgerEvent.ShowMessage("Senkronizasyon tamamlandı."))
                    },
                    onFailure = { error ->
                        _events.emit(
                            LedgerEvent.ShowMessage(
                                error.localizedMessage ?: "Senkronizasyon tamamlanamadı.",
                                isError = true,
                            )
                        )
                    }
                )
            } finally {
                _isSyncing.value = false
            }
        }
    }

    fun resetAllData(context: Context) {
        if (_isResetting.value) return
        viewModelScope.launch {
            _isResetting.value = true
            try {
                repository.setCloudNetworkEnabled(true)
                val result = repository.resetAllUserData(currentUserId)
                result.fold(
                    onSuccess = {
                        _selectedTransactionId.value = null
                        _transactionPageLimit.value = LedgerRepository.DEFAULT_TRANSACTION_PAGE_SIZE
                        _hasMoreTransactions.value = false
                        _isLoadingMoreTransactions.value = false
                        _themeMode.value = ThemeMode.SYSTEM
                        SyncPreferences.saveMode(context, SyncNetworkMode.WIFI_AND_CELLULAR)
                        _syncNetworkMode.value = SyncNetworkMode.WIFI_AND_CELLULAR
                        AppLockPreferences.clearAll(context)
                        _appLockMode.value = AppLockMode.NONE
                        _appLockTimeout.value = AppLockTimeout.IMMEDIATE
                        ReminderScheduler.saveAndApply(context, enabled = false, hour = 21, minute = 0)
                        _events.emit(LedgerEvent.ShowMessage("Tüm veriler sıfırlandı."))
                    },
                    onFailure = { error ->
                        _events.emit(
                            LedgerEvent.ShowMessage(
                                error.localizedMessage ?: "Veriler sıfırlanamadı.",
                                isError = true,
                            )
                        )
                    }
                )
            } finally {
                _isResetting.value = false
            }
        }
    }

    fun importCsvFromUri(context: Context, uri: Uri) {
        viewModelScope.launch {
            try {
                val rawText = withContext(Dispatchers.IO) {
                    context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                }
                if (rawText.isNullOrBlank()) {
                    _events.emit(LedgerEvent.ShowMessage("Seçilen dosya boş veya okunamadı.", isError = true))
                    return@launch
                }
                val parsedRows = parseTransactionsCsv(rawText)
                if (parsedRows.isEmpty()) {
                    _events.emit(LedgerEvent.ShowMessage("CSV içinde geçerli hareket satırı bulunamadı.", isError = true))
                    return@launch
                }
                repository.batchImportTransactions(
                    expectedUserId = currentUserId,
                    rows = parsedRows,
                    existingAccounts = accountsState.value,
                ).fold(
                    onSuccess = { count ->
                        _events.emit(LedgerEvent.ShowMessage("$count hareket başarıyla içeri aktarıldı."))
                    },
                    onFailure = { error ->
                        _events.emit(
                            LedgerEvent.ShowMessage(
                                error.localizedMessage ?: "CSV içeri aktarılamadı.",
                                isError = true,
                            )
                        )
                    }
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _events.emit(
                    LedgerEvent.ShowMessage(
                        e.localizedMessage ?: "CSV dosyası okunamadı.",
                        isError = true,
                    )
                )
            }
        }
    }

    fun refreshExchangeRates(silent: Boolean = false) {
        if (_isRefreshingRates.value) return
        viewModelScope.launch {
            _isRefreshingRates.value = true
            try {
                val result = marketDataService.fetchLiveExchangeRates()
                result.fold(
                    onSuccess = { rates ->
                        _exchangeRates.value = rates
                        if (!silent) {
                            _events.emit(LedgerEvent.ShowMessage("Döviz kurları güncellendi."))
                        }
                    },
                    onFailure = {
                        if (!silent) {
                            _events.emit(
                                LedgerEvent.ShowMessage(
                                    "Kur bilgisi alınamadı. Kayıtlı son kur kullanılıyor.",
                                    isError = true,
                                )
                            )
                        }
                    }
                )
            } finally {
                _isRefreshingRates.value = false
            }
        }
    }

    fun fetchBistPrice(ticker: String) {
        if (_isFetchingBistPrice.value) return
        viewModelScope.launch {
            _isFetchingBistPrice.value = true
            _bistError.value = null
            try {
                val result = marketDataService.fetchBistQuote(ticker)
                result.fold(
                    onSuccess = { quote ->
                        _events.emit(LedgerEvent.BistQuoteLoaded(quote))
                    },
                    onFailure = { error ->
                        _bistError.value = error.localizedMessage ?: "BIST fiyatı alınamadı."
                    }
                )
            } finally {
                _isFetchingBistPrice.value = false
            }
        }
    }

    fun scanReceipt(context: Context, imageUri: Uri) {
        if (_isScanningReceipt.value) return
        viewModelScope.launch {
            _isScanningReceipt.value = true
            _scanError.value = null
            try {
                val result = receiptScannerService.scanReceipt(context.applicationContext, imageUri)
                result.fold(
                    onSuccess = { scanned ->
                        _events.emit(LedgerEvent.ReceiptScanned(scanned))
                    },
                    onFailure = { error ->
                        _scanError.value = error.localizedMessage
                            ?: "Fiş okunamadı. Daha net bir fotoğrafla tekrar deneyin."
                    }
                )
            } finally {
                _isScanningReceipt.value = false
            }
        }
    }

    fun saveTransaction(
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
        stockTicker: String? = null,
        stockQuantity: Double? = null,
        stockUnitPrice: Double? = null,
        commission: Double? = null,
        accountId: String? = null,
        accountName: String? = null,
        toAccountId: String? = null,
        toAccountName: String? = null,
        debtDirection: DebtDirection? = null,
        debtDueDate: Timestamp? = null,
        recurrencePeriod: RecurrencePeriod = RecurrencePeriod.NONE,
        customIntervalValue: Int? = null,
        customIntervalUnit: RecurrenceUnit? = null,
        installmentCount: Int? = null,
        settlementDate: Timestamp? = null,
        fundingAccountId: String? = null,
        fundingAccountName: String? = null,
        fundingAmountTry: Double? = null,
    ) {
        if (_isSaving.value) return
        viewModelScope.launch {
            _isSaving.value = true
            try {
                var effectiveAccountId = accountId
                var effectiveAccountName = accountName
                var effectivePaymentMethod = paymentMethod
                val isBistEntry = type != TransactionType.TRANSFER &&
                    category.equals(CATEGORY_BIST_STOCK, ignoreCase = true)
                if (isBistEntry) {
                    val investmentAccounts = accountsState.value.filter { it.parsedGroup == AccountGroup.INVESTMENT }
                    val chosenBorsaAcc = accountId?.let { id -> investmentAccounts.firstOrNull { it.id == id } }
                        ?: investmentAccounts.firstOrNull()
                        ?: repository.ensureBorsaAccount(currentUserId).getOrNull()
                    effectiveAccountId = chosenBorsaAcc?.id ?: LedgerRepository.BORSA_ACCOUNT_ID
                    effectiveAccountName = chosenBorsaAcc?.name ?: LedgerRepository.BORSA_ACCOUNT_NAME
                    effectivePaymentMethod = AccountGroup.INVESTMENT.toPaymentMethodLabel()

                    val normTicker = (stockTicker ?: merchant.removePrefix("BIST:"))
                        .trim()
                        .uppercase()
                    val tradeDateMillis = transactionDate.toDate().time
                    val qtyVal = stockQuantity ?: 0.0
                    val history = bistPortfolioState.value.tradeHistory
                    if (type == TransactionType.INCOME) {
                        val availability = computeBistSellAvailability(
                            tradeHistory = history,
                            ticker = normTicker,
                            targetDateMillis = tradeDateMillis,
                            excludeTransactionId = editingId?.takeIf { it.isNotBlank() },
                        )
                        if (availability.maxSellableLots <= 1e-6 || qtyVal > availability.maxSellableLots + 1e-6) {
                            _events.emit(
                                LedgerEvent.ShowMessage(
                                    "Seçilen tarihte ($normTicker) satılabilir yeterli lot bulunmuyor.",
                                    isError = true,
                                )
                            )
                            return@launch
                        }
                    } else if (type == TransactionType.EXPENSE && !editingId.isNullOrBlank()) {
                        val conflict = findBistTimelineConflict(
                            tradeHistory = history,
                            replacedTransactionId = editingId,
                            replacementTicker = normTicker,
                            replacementQuantity = qtyVal,
                            replacementDateMillis = tradeDateMillis,
                        )
                        if (conflict != null) {
                            _events.emit(
                                LedgerEvent.ShowMessage(
                                    "Bu değişiklik sonraki ${conflict.ticker} satışında lot açığı oluşturuyor.",
                                    isError = true,
                                )
                            )
                            return@launch
                        }
                    }
                } else if (type == TransactionType.EXPENSE || type == TransactionType.TRANSFER) {
                    val sourceAcc = effectiveAccountId?.let { id -> accountsState.value.firstOrNull { it.id == id } }
                    if (sourceAcc != null && sourceAcc.parsedGroup != AccountGroup.INVESTMENT && !sourceAcc.allowNegativeBalance) {
                        val allTxs = (transactionsState.value as? UiState.Success)?.data.orEmpty()
                            .filterNot { !editingId.isNullOrBlank() && it.id == editingId }
                        val currentBal = computeAccountCurrentBalance(sourceAcc, allTxs, _exchangeRates.value)
                        val outAmount = amount + (if (type == TransactionType.TRANSFER) (commission ?: 0.0) else 0.0)
                        val outInAccCur = _exchangeRates.value.convert(outAmount, currency, sourceAcc.parsedCurrency)
                        if (currentBal - outInAccCur < -0.009) {
                            _events.emit(
                                LedgerEvent.ShowMessage(
                                    "${sourceAcc.name} hesabı eksi bakiyeye düşemez.",
                                    isError = true,
                                )
                            )
                            return@launch
                        }
                    }
                }
                if (editingId.isNullOrBlank()) {
                    // If buying BIST stock with insufficient Borsa cash, automatically record funding transfer first
                    var fundingCreated = false
                    if (isBistEntry &&
                        type == TransactionType.EXPENSE &&
                        !fundingAccountId.isNullOrBlank() &&
                        fundingAmountTry != null &&
                        fundingAmountTry > 0.01
                    ) {
                        val transferTimeMillis = (transactionDate.toDate().time - 1000L).coerceAtLeast(0L)
                        val sourceLabel = fundingAccountName?.takeIf { it.isNotBlank() } ?: "Hesap"
                        val tickerLabel = stockTicker?.takeIf { it.isNotBlank() } ?: merchant
                        val transferRes = repository.saveTransactionWithRelated(
                            expectedUserId = currentUserId,
                            type = TransactionType.TRANSFER,
                            amount = fundingAmountTry,
                            currency = CurrencyOption.TRY,
                            category = CATEGORY_TRANSFER,
                            merchant = "$sourceLabel → ${effectiveAccountName ?: LedgerRepository.BORSA_ACCOUNT_NAME}",
                            paymentMethod = PaymentMethod.TRANSFER.label,
                            note = "BIST alım fonlaması: $tickerLabel",
                            deviceLabel = deviceLabel,
                            transactionDate = Timestamp(Date(transferTimeMillis)),
                            accountId = fundingAccountId,
                            accountName = sourceLabel,
                            toAccountId = effectiveAccountId,
                            toAccountName = effectiveAccountName,
                        )
                        if (transferRes.isFailure) {
                            _events.emit(
                                LedgerEvent.ShowMessage(
                                    transferRes.exceptionOrNull()?.localizedMessage ?: "Borsa fonlama transferi oluşturulamadı.",
                                    isError = true,
                                )
                            )
                            return@launch
                        }
                        fundingCreated = true
                    }

                    val result = repository.saveTransactionWithRelated(
                        expectedUserId = currentUserId,
                        type = type,
                        amount = amount,
                        currency = currency,
                        category = category,
                        merchant = merchant,
                        paymentMethod = effectivePaymentMethod,
                        note = note,
                        deviceLabel = deviceLabel,
                        transactionDate = transactionDate,
                        stockTicker = stockTicker,
                        stockQuantity = stockQuantity,
                        stockUnitPrice = stockUnitPrice,
                        commission = commission,
                        accountId = effectiveAccountId,
                        accountName = effectiveAccountName,
                        toAccountId = toAccountId,
                        toAccountName = toAccountName,
                        debtDirection = debtDirection,
                        debtDueDate = debtDueDate,
                        recurrencePeriod = recurrencePeriod,
                        customIntervalValue = customIntervalValue,
                        customIntervalUnit = customIntervalUnit,
                        installmentCount = installmentCount,
                        settlementDate = settlementDate,
                    )
                    result.fold(
                        onSuccess = {
                            _quickEntryRequest.value = null
                            val offlineHint = if (!isLocalMode && !isSyncAllowedByPreference.value) {
                                " (çevrimdışı kaydedildi)"
                            } else {
                                ""
                            }
                            val fundHint = if (fundingCreated && fundingAmountTry != null) {
                                " (Eksik tutar aktarıldı)"
                            } else {
                                ""
                            }
                            val recHint = if (recurrencePeriod != RecurrencePeriod.NONE && type != TransactionType.TRANSFER) {
                                val recLabel = RecurrencePeriod.formatLabel(
                                    recurrencePeriod,
                                    customIntervalValue,
                                    customIntervalUnit?.code,
                                )
                                " ($recLabel tekrar tanımlandı)"
                            } else if (type == TransactionType.EXPENSE && installmentCount != null && installmentCount in 2..36) {
                                " ($installmentCount taksit oluşturuldu)"
                            } else {
                                ""
                            }
                            _events.emit(LedgerEvent.ShowMessage("Kayıt eklendi$fundHint$recHint$offlineHint."))
                        },
                        onFailure = { error ->
                            _events.emit(
                                LedgerEvent.ShowMessage(
                                    error.localizedMessage ?: "Kayıt kaydedilemedi.",
                                    isError = true,
                                )
                            )
                        }
                    )
                } else {
                    repository.updateTransaction(
                        expectedUserId = currentUserId,
                        transactionId = editingId,
                        type = type,
                        amount = amount,
                        currency = currency,
                        category = category,
                        merchant = merchant,
                        paymentMethod = effectivePaymentMethod,
                        note = note,
                        deviceLabel = deviceLabel,
                        transactionDate = transactionDate,
                        stockTicker = stockTicker,
                        stockQuantity = stockQuantity,
                        stockUnitPrice = stockUnitPrice,
                        commission = commission,
                        accountId = effectiveAccountId,
                        accountName = effectiveAccountName,
                        toAccountId = toAccountId,
                        toAccountName = toAccountName,
                        settlementDate = settlementDate,
                    ).fold(
                        onSuccess = {
                            _quickEntryRequest.value = null
                            val offlineHint = if (!isLocalMode && !isSyncAllowedByPreference.value) {
                                " (çevrimdışı kaydedildi)"
                            } else {
                                ""
                            }
                            _events.emit(LedgerEvent.ShowMessage("Kayıt güncellendi$offlineHint."))
                        },
                        onFailure = { error ->
                            _events.emit(
                                LedgerEvent.ShowMessage(
                                    error.localizedMessage ?: "Kayıt güncellenemedi.",
                                    isError = true,
                                )
                            )
                        }
                    )
                }
            } finally {
                _isSaving.value = false
            }
        }
    }

    fun deleteTransaction(record: TransactionRecord) {
        viewModelScope.launch {
            repository.deleteTransaction(currentUserId, record.id).fold(
                onSuccess = {
                    if (_selectedTransactionId.value == record.id) {
                        _selectedTransactionId.value = null
                    }
                    _events.emit(LedgerEvent.ShowDeletedUndo(record))
                },
                onFailure = { error ->
                    _events.emit(
                        LedgerEvent.ShowMessage(
                            error.localizedMessage ?: "Kayıt silinemedi.",
                            isError = true
                        )
                    )
                }
            )
        }
    }

    fun restoreDeletedTransaction(record: TransactionRecord) {
        viewModelScope.launch {
            repository.addTransaction(
                expectedUserId = currentUserId,
                type = record.parsedType,
                amount = record.amount,
                currency = record.parsedCurrency,
                category = record.category,
                merchant = record.merchant,
                paymentMethod = record.paymentMethod,
                note = record.note,
                deviceLabel = record.deviceLabel ?: "Telefon",
                transactionDate = record.effectiveDate,
                stockTicker = record.stockTicker,
                stockQuantity = record.stockQuantity,
                stockUnitPrice = record.stockUnitPrice,
                commission = record.commission,
                accountId = record.accountId,
                accountName = record.accountName,
                toAccountId = record.toAccountId,
                toAccountName = record.toAccountName,
            ).fold(
                onSuccess = {
                    _events.emit(LedgerEvent.ShowMessage("Kayıt geri yüklendi."))
                },
                onFailure = {
                    _events.emit(LedgerEvent.ShowMessage("Kayıt geri yüklenemedi.", isError = true))
                }
            )
        }
    }

    fun saveBistTradesBatch(
        entries: List<BistTradeBatchEntry>,
        note: String?,
        deviceLabel: String,
        transactionDate: Timestamp,
        onComplete: ((Boolean) -> Unit)? = null,
    ) {
        if (_isSaving.value || entries.isEmpty()) return
        viewModelScope.launch {
            _isSaving.value = true
            try {
                val investmentAccounts = accountsState.value.filter { it.parsedGroup == AccountGroup.INVESTMENT }
                val defaultBorsa = investmentAccounts.firstOrNull()
                    ?: repository.ensureBorsaAccount(currentUserId).getOrNull()
                val baseMillis = transactionDate.toDate().time
                var savedCount = 0

                for ((index, entry) in entries.withIndex()) {
                    val targetBorsa = entry.accountId?.let { id -> investmentAccounts.firstOrNull { it.id == id } }
                        ?: defaultBorsa
                    val borsaId = targetBorsa?.id ?: LedgerRepository.BORSA_ACCOUNT_ID
                    val borsaName = targetBorsa?.name ?: LedgerRepository.BORSA_ACCOUNT_NAME
                    val entryTimestamp = Timestamp(Date(baseMillis + index * 2000L))

                    if (entry.type == TransactionType.EXPENSE &&
                        !entry.fundingAccountId.isNullOrBlank() &&
                        entry.fundingAmountTry != null &&
                        entry.fundingAmountTry > 0.01
                    ) {
                        val sourceAcc = accountsState.value.firstOrNull { it.id == entry.fundingAccountId }
                        if (sourceAcc != null && !sourceAcc.allowNegativeBalance) {
                            val allTxs = (transactionsState.value as? UiState.Success)?.data.orEmpty()
                            val currentBal = computeAccountCurrentBalance(sourceAcc, allTxs, _exchangeRates.value)
                            val needInSourceCur = _exchangeRates.value.convert(
                                entry.fundingAmountTry,
                                CurrencyOption.TRY,
                                sourceAcc.parsedCurrency,
                            )
                            if (currentBal - needInSourceCur < -0.009) {
                                _events.emit(
                                    LedgerEvent.ShowMessage(
                                        "${sourceAcc.name} hesabı eksi bakiyeye düşemez.",
                                        isError = true,
                                    )
                                )
                                onComplete?.invoke(false)
                                return@launch
                            }
                        }
                        val transferRes = repository.saveTransactionWithRelated(
                            expectedUserId = currentUserId,
                            type = TransactionType.TRANSFER,
                            amount = entry.fundingAmountTry,
                            currency = CurrencyOption.TRY,
                            category = CATEGORY_TRANSFER,
                            merchant = "${entry.fundingAccountName ?: sourceAcc?.name ?: "Hesap"} → $borsaName",
                            paymentMethod = PaymentMethod.TRANSFER.label,
                            note = "BIST alım fonlaması: ${entry.ticker}",
                            deviceLabel = deviceLabel,
                            transactionDate = Timestamp(Date((entryTimestamp.toDate().time - 1000L).coerceAtLeast(0L))),
                            accountId = entry.fundingAccountId,
                            accountName = entry.fundingAccountName ?: sourceAcc?.name ?: "Hesap",
                            toAccountId = borsaId,
                            toAccountName = borsaName,
                        )
                        if (transferRes.isFailure) {
                            _events.emit(
                                LedgerEvent.ShowMessage(
                                    transferRes.exceptionOrNull()?.localizedMessage ?: "Borsa fonlama transferi oluşturulamadı.",
                                    isError = true,
                                )
                            )
                            onComplete?.invoke(false)
                            return@launch
                        }
                    }

                    val res = repository.saveTransactionWithRelated(
                        expectedUserId = currentUserId,
                        type = entry.type,
                        amount = entry.totalAmount,
                        currency = CurrencyOption.TRY,
                        category = CATEGORY_BIST_STOCK,
                        merchant = "BIST: ${entry.ticker}",
                        paymentMethod = AccountGroup.INVESTMENT.toPaymentMethodLabel(),
                        note = note,
                        deviceLabel = deviceLabel,
                        transactionDate = entryTimestamp,
                        stockTicker = entry.ticker,
                        stockQuantity = entry.quantity,
                        stockUnitPrice = entry.unitPrice,
                        commission = entry.commission.takeIf { it > 0.0 },
                        accountId = borsaId,
                        accountName = borsaName,
                        settlementDate = entry.settlementDate,
                    )
                    if (res.isFailure) {
                        _events.emit(
                            LedgerEvent.ShowMessage(
                                res.exceptionOrNull()?.localizedMessage ?: "${entry.ticker} işlemi kaydedilemedi.",
                                isError = true,
                            )
                        )
                        onComplete?.invoke(false)
                        return@launch
                    }
                    savedCount++
                }

                _quickEntryRequest.value = null
                _events.emit(
                    LedgerEvent.ShowMessage(
                        if (savedCount == 1) "Borsa işlemi kaydedildi." else "$savedCount borsa işlemi kaydedildi."
                    )
                )
                onComplete?.invoke(true)
            } finally {
                _isSaving.value = false
            }
        }
    }

    fun upsertOpeningHolding(
        holdingId: String?,
        ticker: String,
        lots: Double,
        avgCostPerLotTry: Double,
        accountId: String?,
        accountName: String?,
    ) {
        viewModelScope.launch {
            repository.upsertOpeningHolding(
                expectedUserId = currentUserId,
                holdingId = holdingId,
                ticker = ticker,
                lots = lots,
                avgCostPerLotTry = avgCostPerLotTry,
                accountId = accountId,
                accountName = accountName,
            ).fold(
                onSuccess = {
                    _events.emit(
                        LedgerEvent.ShowMessage(
                            if (holdingId.isNullOrBlank()) "Başlangıç hissesi eklendi." else "Başlangıç hissesi güncellendi."
                        )
                    )
                },
                onFailure = { err ->
                    _events.emit(
                        LedgerEvent.ShowMessage(err.localizedMessage ?: "Hisse kaydedilemedi.", isError = true)
                    )
                }
            )
        }
    }

    fun deleteOpeningHolding(holding: BistOpeningHolding) {
        viewModelScope.launch {
            repository.deleteOpeningHolding(currentUserId, holding.id).fold(
                onSuccess = { _events.emit(LedgerEvent.ShowMessage("Başlangıç hissesi silindi.")) },
                onFailure = { err ->
                    _events.emit(LedgerEvent.ShowMessage(err.localizedMessage ?: "Hisse silinemedi.", isError = true))
                }
            )
        }
    }

    fun executeRecurringRuleNow(rule: RecurringRuleRecord, deviceLabel: String) {
        viewModelScope.launch {
            repository.executeRecurringRuleNow(
                expectedUserId = currentUserId,
                rule = rule,
                deviceLabel = deviceLabel,
            ).fold(
                onSuccess = {
                    val label = if (rule.parsedType == TransactionType.EXPENSE) {
                        "${rule.merchant} ödendi ve sonraki periyot güncellendi."
                    } else {
                        "${rule.merchant} hesaba aktarıldı ve sonraki periyot güncellendi."
                    }
                    _events.emit(LedgerEvent.ShowMessage(label))
                },
                onFailure = { err ->
                    _events.emit(
                        LedgerEvent.ShowMessage(err.localizedMessage ?: "İşlem gerçekleştirilemedi.", isError = true)
                    )
                }
            )
        }
    }

    fun payInstallmentNow(installmentTx: TransactionRecord) {
        viewModelScope.launch {
            repository.payInstallmentNow(
                expectedUserId = currentUserId,
                installmentTx = installmentTx,
            ).fold(
                onSuccess = {
                    val idxLabel = if (installmentTx.installmentIndex != null && installmentTx.installmentCount != null) {
                        " (${installmentTx.installmentIndex}/${installmentTx.installmentCount} taksit)"
                    } else ""
                    val title = installmentTx.merchant.ifBlank { installmentTx.category }
                    _events.emit(LedgerEvent.ShowMessage("$title$idxLabel bugün olarak ödendi."))
                },
                onFailure = { err ->
                    _events.emit(
                        LedgerEvent.ShowMessage(err.localizedMessage ?: "Taksit ödenemedi.", isError = true)
                    )
                }
            )
        }
    }

    fun addAccount(
        name: String,
        group: AccountGroup,
        initialBalance: Double,
        currency: CurrencyOption,
        statementDay: Int? = null,
        dueDay: Int? = null,
        allowNegativeBalance: Boolean = false,
        onCreated: ((AccountRecord) -> Unit)? = null,
    ) {
        viewModelScope.launch {
            repository.addAccount(
                expectedUserId = currentUserId,
                name = name,
                group = group,
                initialBalance = initialBalance,
                currency = currency,
                statementDay = statementDay,
                dueDay = dueDay,
                allowNegativeBalance = allowNegativeBalance,
            ).fold(
                onSuccess = { createdId ->
                    onCreated?.invoke(
                        AccountRecord(
                            id = createdId,
                            userId = currentUserId,
                            name = name.trim().take(50),
                            group = group.name,
                            initialBalance = initialBalance,
                            currency = currency.code,
                            statementDay = if (group == AccountGroup.CREDIT_CARD) statementDay?.coerceIn(1, 31) else null,
                            dueDay = if (group == AccountGroup.CREDIT_CARD) dueDay?.coerceIn(1, 31) else null,
                            allowNegativeBalance = allowNegativeBalance,
                        )
                    )
                    if (onCreated == null) {
                        _events.emit(LedgerEvent.ShowMessage("Hesap eklendi."))
                    }
                },
                onFailure = { err ->
                    _events.emit(LedgerEvent.ShowMessage(err.localizedMessage ?: "Hesap eklenemedi.", isError = true))
                }
            )
        }
    }

    fun updateAccount(
        accountId: String,
        name: String,
        group: AccountGroup,
        initialBalance: Double,
        currency: CurrencyOption,
        statementDay: Int? = null,
        dueDay: Int? = null,
        allowNegativeBalance: Boolean = false,
    ) {
        viewModelScope.launch {
            repository.updateAccount(
                expectedUserId = currentUserId,
                accountId = accountId,
                name = name,
                group = group,
                initialBalance = initialBalance,
                currency = currency,
                statementDay = statementDay,
                dueDay = dueDay,
                allowNegativeBalance = allowNegativeBalance,
            ).fold(
                onSuccess = { _events.emit(LedgerEvent.ShowMessage("Hesap güncellendi.")) },
                onFailure = { err ->
                    _events.emit(LedgerEvent.ShowMessage(err.localizedMessage ?: "Hesap güncellenemedi.", isError = true))
                }
            )
        }
    }

    fun deleteAccount(account: AccountRecord) {
        viewModelScope.launch {
            repository.deleteAccount(currentUserId, account.id).fold(
                onSuccess = { _events.emit(LedgerEvent.ShowMessage("Hesap silindi.")) },
                onFailure = { err ->
                    _events.emit(LedgerEvent.ShowMessage(err.localizedMessage ?: "Hesap silinemedi.", isError = true))
                }
            )
        }
    }

    fun addDebt(
        personName: String,
        direction: DebtDirection,
        amount: Double,
        currency: CurrencyOption,
        note: String? = null,
        dueDate: Timestamp? = null,
    ) {
        viewModelScope.launch {
            repository.addDebt(
                expectedUserId = currentUserId,
                personName = personName,
                direction = direction,
                amount = amount,
                currency = currency,
                note = note,
                dueDate = dueDate,
            ).fold(
                onSuccess = { _events.emit(LedgerEvent.ShowMessage("Borç kaydı eklendi.")) },
                onFailure = { err ->
                    _events.emit(LedgerEvent.ShowMessage(err.localizedMessage ?: "Borç eklenemedi.", isError = true))
                }
            )
        }
    }

    fun updateDebt(
        debtId: String,
        personName: String,
        direction: DebtDirection,
        amount: Double,
        currency: CurrencyOption,
        note: String? = null,
        dueDate: Timestamp? = null,
    ) {
        viewModelScope.launch {
            repository.updateDebt(
                expectedUserId = currentUserId,
                debtId = debtId,
                personName = personName,
                direction = direction,
                amount = amount,
                currency = currency,
                note = note,
                dueDate = dueDate,
            ).fold(
                onSuccess = { _events.emit(LedgerEvent.ShowMessage("Borç kaydı güncellendi.")) },
                onFailure = { err ->
                    _events.emit(LedgerEvent.ShowMessage(err.localizedMessage ?: "Borç güncellenemedi.", isError = true))
                }
            )
        }
    }

    fun toggleDebtSettled(debt: DebtRecord) {
        viewModelScope.launch {
            repository.setDebtSettled(currentUserId, debt.id, !debt.isSettled).onFailure { err ->
                _events.emit(LedgerEvent.ShowMessage(err.localizedMessage ?: "Durum güncellenemedi.", isError = true))
            }
        }
    }

    fun deleteDebt(debt: DebtRecord) {
        viewModelScope.launch {
            repository.deleteDebt(currentUserId, debt.id).fold(
                onSuccess = { _events.emit(LedgerEvent.ShowMessage("Borç kaydı silindi.")) },
                onFailure = { err ->
                    _events.emit(LedgerEvent.ShowMessage(err.localizedMessage ?: "Borç silinemedi.", isError = true))
                }
            )
        }
    }

    fun updateSettings(
        currency: CurrencyOption = CurrencyOption.fromCode(settingsState.value.currency),
        reminderEnabled: Boolean = settingsState.value.reminderEnabled,
        reminderHour: Int = settingsState.value.reminderHour,
        reminderMinute: Int = settingsState.value.reminderMinute,
        monthlyBudget: Double = settingsState.value.monthlyBudget,
        categoryBudgets: Map<String, Double> = settingsState.value.categoryBudgets,
        expenseCategoryOrder: List<String> = settingsState.value.expenseCategoryOrder,
        incomeCategoryOrder: List<String> = settingsState.value.incomeCategoryOrder,
        accountGroupOrder: List<String> = settingsState.value.accountGroupOrder,
    ) {
        viewModelScope.launch {
            repository.saveSettings(
                expectedUserId = currentUserId,
                currency = currency,
                reminderEnabled = reminderEnabled,
                reminderHour = reminderHour,
                reminderMinute = reminderMinute,
                monthlyBudget = monthlyBudget,
                categoryBudgets = categoryBudgets,
                expenseCategoryOrder = expenseCategoryOrder,
                incomeCategoryOrder = incomeCategoryOrder,
                accountGroupOrder = accountGroupOrder,
                hasExistingDocument = settingsState.value.createdAt != null,
            ).fold(
                onSuccess = {
                    _events.emit(
                        LedgerEvent.ReminderSynced(reminderEnabled, reminderHour, reminderMinute)
                    )
                },
                onFailure = { error ->
                    _events.emit(
                        LedgerEvent.ShowMessage(
                            error.localizedMessage ?: "Ayarlar kaydedilemedi.",
                            isError = true
                        )
                    )
                }
            )
        }
    }

    fun addCustomCategory(name: String, type: TransactionType, iconKey: String) {
        viewModelScope.launch {
            repository.addCustomCategory(currentUserId, name, type, iconKey).fold(
                onSuccess = {
                    _events.emit(LedgerEvent.ShowMessage("Kategori eklendi."))
                },
                onFailure = { error ->
                    _events.emit(
                        LedgerEvent.ShowMessage(
                            error.localizedMessage ?: "Kategori eklenemedi.",
                            isError = true
                        )
                    )
                }
            )
        }
    }

    fun deleteCustomCategory(category: CustomCategory) {
        viewModelScope.launch {
            repository.deleteCustomCategory(currentUserId, category.id).fold(
                onSuccess = {
                    _events.emit(LedgerEvent.ShowMessage("Kategori silindi."))
                },
                onFailure = { error ->
                    _events.emit(
                        LedgerEvent.ShowMessage(
                            error.localizedMessage ?: "Kategori silinemedi.",
                            isError = true
                        )
                    )
                }
            )
        }
    }

    fun editCategory(option: CategoryOption, newName: String, newIconKey: String) {
        viewModelScope.launch {
            val targetId = when {
                option.customId.isNotBlank() -> option.customId
                else -> LedgerDefaults.builtInCategoryOverrideId(option.type, option.name)
            }
            val safeName = if (LedgerDefaults.isSystemLockedCategoryName(option.originalDefaultName ?: option.name)) {
                option.originalDefaultName ?: option.name
            } else {
                newName.trim()
            }
            repository.upsertCategory(currentUserId, targetId, safeName, option.type, newIconKey).fold(
                onSuccess = {
                    _events.emit(LedgerEvent.ShowMessage("Kategori güncellendi."))
                },
                onFailure = { error ->
                    _events.emit(
                        LedgerEvent.ShowMessage(
                            error.localizedMessage ?: "Kategori güncellenemedi.",
                            isError = true,
                        )
                    )
                }
            )
        }
    }

    fun resetCategoryOverride(option: CategoryOption) {
        if (option.customId.isBlank()) return
        viewModelScope.launch {
            repository.deleteCustomCategory(currentUserId, option.customId).fold(
                onSuccess = {
                    _events.emit(LedgerEvent.ShowMessage("Varsayılan kategori geri yüklendi."))
                },
                onFailure = { error ->
                    _events.emit(
                        LedgerEvent.ShowMessage(
                            error.localizedMessage ?: "Kategori sıfırlanamadı.",
                            isError = true,
                        )
                    )
                }
            )
        }
    }

    private companion object {
        const val TAG = "LedgerVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
