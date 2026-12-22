package com.example.ui

import android.Manifest
import android.app.Activity
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.ui.zIndex
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlin.math.roundToInt
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerSnapDistance
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.NavigationRailDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.LaunchQuickAction
import com.example.R
import com.example.ai.ReceiptScannerService
import com.example.ai.ScannedReceiptResult
import com.example.auth.onGoogleSignInClicked
import com.example.auth.signOutUser
import com.example.data.AppLockMode
import com.example.data.AppLockTimeout
import com.example.data.BistQuote
import com.example.data.CurrencyOption
import com.example.data.LOCAL_USER_ID
import com.example.data.LedgerRepository
import com.example.data.LocalLedgerDatabase
import com.example.data.MarketDataService
import com.example.data.TransactionRecord
import com.example.data.TransactionType
import com.example.data.UiState
import com.example.data.computeMonthlyReportSummary
import com.example.data.computeNetBalance
import com.example.reminders.DueReminderScheduler
import com.example.reminders.ReminderScheduler
import com.example.ui.components.AppLockScreen
import com.example.ui.components.DeleteConfirmDialog
import com.example.ui.components.QuickEntrySheet
import com.example.ui.components.VoiceReviewSheet
import com.example.ui.screens.AccountsAndDebtsScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TransactionsScreen
import com.example.ui.theme.CuzdanimTheme
import com.example.ui.theme.ThemeMode
import com.example.util.AppLockPreferences
import com.example.util.NetworkMonitor
import com.example.util.SyncPreferences
import com.example.util.detectDeviceLabel
import com.example.util.formatCurrency
import com.example.util.isInMonth
import com.example.util.isSameDay
import com.example.util.shareCsvReport
import com.example.util.shareMonthlyExcelReport
import com.example.util.shareMonthlyPdfReport
import com.example.widgets.WidgetStateStore
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.firestoreSettings
import com.google.firebase.firestore.persistentCacheSettings
import kotlinx.coroutines.launch
import java.util.Calendar

private data class NavDestination(
    val tab: LedgerTab,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

private val Destinations = listOf(
    NavDestination(LedgerTab.OVERVIEW, R.string.nav_overview, Icons.Rounded.Home, Icons.Outlined.Home),
    NavDestination(LedgerTab.TRANSACTIONS, R.string.nav_transactions, Icons.Rounded.ReceiptLong, Icons.Outlined.ReceiptLong),
    NavDestination(LedgerTab.ACCOUNTS, R.string.nav_accounts, Icons.Rounded.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet),
    NavDestination(LedgerTab.SETTINGS, R.string.nav_settings, Icons.Rounded.Settings, Icons.Outlined.Settings),
)

internal enum class PagerRoute(
    val tab: LedgerTab,
) {
    OVERVIEW(LedgerTab.OVERVIEW),
    TRANSACTIONS(LedgerTab.TRANSACTIONS),
    ACCOUNTS(LedgerTab.ACCOUNTS),
    SETTINGS(LedgerTab.SETTINGS),
}

internal fun pageIndexFor(
    tab: LedgerTab,
    @Suppress("UNUSED_PARAMETER") txSubTab: TransactionsSubTab = TransactionsSubTab.LIST,
    @Suppress("UNUSED_PARAMETER") accSubTab: AccountsSubTab = AccountsSubTab.ACCOUNTS,
): Int = when (tab) {
    LedgerTab.OVERVIEW -> PagerRoute.OVERVIEW.ordinal
    LedgerTab.TRANSACTIONS -> PagerRoute.TRANSACTIONS.ordinal
    LedgerTab.ACCOUNTS -> PagerRoute.ACCOUNTS.ordinal
    LedgerTab.SETTINGS -> PagerRoute.SETTINGS.ordinal
}

internal fun mainTabProgressFor(rawPageProgress: Float): Float {
    val maxIndex = (PagerRoute.entries.size - 1).toFloat()
    return rawPageProgress.coerceIn(0f, maxIndex)
}

@Composable
fun CuzdanimApp(
    launchQuickAction: LaunchQuickAction? = null,
    onLaunchQuickActionConsumed: () -> Unit = {},
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var themeMode by remember { mutableStateOf(ThemeMode.SYSTEM) }

    var activeLockMode by remember { mutableStateOf(AppLockPreferences.loadMode(context)) }
    var isAppLocked by remember { mutableStateOf(AppLockPreferences.loadMode(context) != AppLockMode.NONE) }
    var suppressNextAutoLock by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    val isChangingConfig = (context as? Activity)?.isChangingConfigurations == true
                    val latestMode = AppLockPreferences.loadMode(context)
                    activeLockMode = latestMode
                    if (!isChangingConfig && !suppressNextAutoLock && latestMode != AppLockMode.NONE) {
                        when (AppLockPreferences.loadTimeout(context)) {
                            AppLockTimeout.IMMEDIATE -> isAppLocked = true
                            AppLockTimeout.ON_APP_LAUNCH -> Unit
                            else -> AppLockPreferences.saveLastBackgroundMillis(
                                context,
                                System.currentTimeMillis(),
                            )
                        }
                    }
                }
                Lifecycle.Event.ON_RESUME -> {
                    val latestMode = AppLockPreferences.loadMode(context)
                    activeLockMode = latestMode
                    if (!suppressNextAutoLock && latestMode != AppLockMode.NONE &&
                        AppLockPreferences.shouldLockOnResume(context)
                    ) {
                        isAppLocked = true
                    }
                    AppLockPreferences.clearLastBackgroundMillis(context)
                    suppressNextAutoLock = false
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val effectiveUserId = currentUser?.uid ?: LOCAL_USER_ID

    CuzdanimTheme(themeMode = themeMode) {
        key(effectiveUserId) {
            val viewModel: LedgerViewModel = viewModel(
                key = effectiveUserId,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val dbId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(dbId)
                        try {
                            db.firestoreSettings = firestoreSettings {
                                setLocalCacheSettings(persistentCacheSettings {})
                            }
                        } catch (_: IllegalStateException) {
                            // Already started; persistent cache is already active.
                        }
                        val localDao = LocalLedgerDatabase.getInstance(app).ledgerDao()
                        LedgerViewModel(
                            repository = LedgerRepository(db = db, localDao = localDao),
                            currentUserId = effectiveUserId,
                            marketDataService = MarketDataService(app),
                            receiptScannerService = ReceiptScannerService(),
                            networkStatusFlow = NetworkMonitor.observeStatus(app),
                            initialSyncMode = SyncPreferences.loadMode(app),
                            initialLockMode = AppLockPreferences.loadMode(app),
                            initialLockTimeout = AppLockPreferences.loadTimeout(app),
                        )
                    }
                },
            )
            val vmTheme by viewModel.themeMode.collectAsStateWithLifecycle()
            val vmLockMode by viewModel.appLockMode.collectAsStateWithLifecycle()
            LaunchedEffect(vmTheme) { themeMode = vmTheme }
            LaunchedEffect(vmLockMode) { activeLockMode = vmLockMode }

            Box(modifier = Modifier.fillMaxSize()) {
                val resolvedDisplayName = currentUser?.displayName?.takeIf { it.isNotBlank() }
                    ?: currentUser?.providerData?.firstNotNullOfOrNull { it.displayName?.takeIf { n -> n.isNotBlank() } }
                val resolvedEmail = currentUser?.email?.takeIf { it.isNotBlank() }
                    ?: currentUser?.providerData?.firstNotNullOfOrNull { it.email?.takeIf { e -> e.isNotBlank() } }
                val resolvedPhotoUrl = currentUser?.photoUrl?.toString()?.takeIf { it.isNotBlank() }
                    ?: currentUser?.providerData?.firstNotNullOfOrNull { it.photoUrl?.toString()?.takeIf { p -> p.isNotBlank() } }
                MainLedgerShell(
                    viewModel = viewModel,
                    isSignedIn = currentUser != null,
                    userDisplayName = resolvedDisplayName,
                    userEmail = resolvedEmail,
                    userPhotoUrl = resolvedPhotoUrl,
                    onAuthChanged = { currentUser = Firebase.auth.currentUser },
                    onSuppressAutoLock = { suppressNextAutoLock = true },
                    launchQuickAction = launchQuickAction,
                    onLaunchQuickActionConsumed = onLaunchQuickActionConsumed,
                )

                var lastShownLockMode by remember { mutableStateOf(activeLockMode) }
                if (activeLockMode != AppLockMode.NONE) {
                    lastShownLockMode = activeLockMode
                }
                AnimatedVisibility(
                    visible = isAppLocked && activeLockMode != AppLockMode.NONE,
                    enter = fadeIn(animationSpec = tween(220)) + scaleIn(
                        initialScale = 0.95f,
                        animationSpec = spring(
                            dampingRatio = 0.85f,
                            stiffness = Spring.StiffnessMediumLow,
                        ),
                    ),
                    exit = fadeOut(animationSpec = tween(190)) + scaleOut(
                        targetScale = 1.03f,
                        animationSpec = tween(190),
                    ),
                ) {
                    AppLockScreen(
                        mode = lastShownLockMode.takeIf { it != AppLockMode.NONE } ?: activeLockMode,
                        signedInEmail = currentUser?.email,
                        onSuppressAutoLock = { suppressNextAutoLock = true },
                        onLockUpdated = { updatedMode ->
                            activeLockMode = updatedMode
                            viewModel.refreshAppLockState(context)
                        },
                        onUnlocked = { isAppLocked = false },
                    )
                }
            }
        }
    }
}

@Composable
private fun MainLedgerShell(
    viewModel: LedgerViewModel,
    isSignedIn: Boolean,
    userDisplayName: String?,
    userEmail: String?,
    userPhotoUrl: String? = null,
    onAuthChanged: () -> Unit,
    onSuppressAutoLock: () -> Unit,
    launchQuickAction: LaunchQuickAction?,
    onLaunchQuickActionConsumed: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    val activeTab by viewModel.activeTab.collectAsStateWithLifecycle()
    val transactionsSubTab by viewModel.transactionsSubTab.collectAsStateWithLifecycle()
    val accountsSubTab by viewModel.accountsSubTab.collectAsStateWithLifecycle()
    val transactionsState by viewModel.transactionsState.collectAsStateWithLifecycle()
    val accounts by viewModel.accountsState.collectAsStateWithLifecycle()
    val debts by viewModel.debtsState.collectAsStateWithLifecycle()
    val recurringRules by viewModel.recurringRulesState.collectAsStateWithLifecycle()
    val settings by viewModel.settingsState.collectAsStateWithLifecycle()
    val customCategories by viewModel.customCategoriesState.collectAsStateWithLifecycle()
    val categoriesByType by viewModel.allCategoriesByType.collectAsStateWithLifecycle()
    val recentMerchants by viewModel.recentMerchants.collectAsStateWithLifecycle()
    val selectedTransaction by viewModel.selectedTransaction.collectAsStateWithLifecycle()
    val quickEntryRequest by viewModel.quickEntryRequest.collectAsStateWithLifecycle()
    val voiceSheetState by viewModel.voiceSheetState.collectAsStateWithLifecycle()
    val hasMoreTransactions by viewModel.hasMoreTransactions.collectAsStateWithLifecycle()
    val isLoadingMoreTransactions by viewModel.isLoadingMoreTransactions.collectAsStateWithLifecycle()
    val bistPortfolio by viewModel.bistPortfolioState.collectAsStateWithLifecycle()
    val openingHoldings by viewModel.openingHoldingsState.collectAsStateWithLifecycle()
    val isRefreshingPortfolio by viewModel.isRefreshingPortfolio.collectAsStateWithLifecycle()
    val isSaving by viewModel.isSaving.collectAsStateWithLifecycle()
    val isSyncing by viewModel.isSyncing.collectAsStateWithLifecycle()
    val isResetting by viewModel.isResetting.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val isSyncAllowedByPreference by viewModel.isSyncAllowedByPreference.collectAsStateWithLifecycle()
    val syncNetworkMode by viewModel.syncNetworkMode.collectAsStateWithLifecycle()
    val appLockMode by viewModel.appLockMode.collectAsStateWithLifecycle()
    val appLockTimeout by viewModel.appLockTimeout.collectAsStateWithLifecycle()
    val hasPendingWrites by viewModel.hasPendingWrites.collectAsStateWithLifecycle()
    val lastSyncedAtMillis by viewModel.lastSyncedAtMillis.collectAsStateWithLifecycle()
    val exchangeRates by viewModel.exchangeRates.collectAsStateWithLifecycle()
    val isRefreshingRates by viewModel.isRefreshingRates.collectAsStateWithLifecycle()
    val isScanningReceipt by viewModel.isScanningReceipt.collectAsStateWithLifecycle()
    val scanError by viewModel.scanError.collectAsStateWithLifecycle()
    val isFetchingBistPrice by viewModel.isFetchingBistPrice.collectAsStateWithLifecycle()
    val bistError by viewModel.bistError.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()

    val txLoadedCount = (transactionsState as? UiState.Success)?.data?.size ?: 0
    val isCloudNetworkReady = isOnline && isSyncAllowedByPreference
    LaunchedEffect(
        isSignedIn,
        isCloudNetworkReady,
        userEmail,
        userDisplayName,
        txLoadedCount,
        accounts.size,
        debts.size,
    ) {
        if (isSignedIn && isCloudNetworkReady) {
            viewModel.syncUserProfile(
                email = userEmail,
                displayName = userDisplayName,
                photoUrl = userPhotoUrl,
                deviceLabel = detectDeviceLabel(context),
            )
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, viewModel) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.processDueRecurring(detectDeviceLabel(context))
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val currency = remember(settings.currency) { CurrencyOption.fromCode(settings.currency) }
    var pendingDeleteRecord by remember { mutableStateOf<TransactionRecord?>(null) }
    var latestScannedReceipt by remember { mutableStateOf<Pair<Int, ScannedReceiptResult>?>(null) }
    var latestBistQuote by remember { mutableStateOf<Pair<Int, BistQuote>?>(null) }
    var receiptSeq by remember { mutableStateOf(0) }
    var bistSeq by remember { mutableStateOf(0) }
    var isSigningIn by remember { mutableStateOf(false) }
    var showSyncSignInPrompt by remember { mutableStateOf(false) }
    var addAccountTriggerSeq by remember { mutableStateOf(0) }
    var addDebtTriggerSeq by remember { mutableStateOf(0) }

    val csvImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            viewModel.importCsvFromUri(context, uri)
        }
    }

    val startGoogleSignIn: () -> Unit = {
        if (!isSigningIn) {
            isSigningIn = true
            onSuppressAutoLock()
            onGoogleSignInClicked(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {
                    isSigningIn = false
                    onAuthChanged()
                },
                onAuthError = { msg ->
                    isSigningIn = false
                    scope.launch { snackbarHostState.showSnackbar(msg) }
                },
                scope = scope,
                onAuthCancelled = { isSigningIn = false },
            )
        }
    }

    // Return to Overview tab on system back when on secondary tab
    BackHandler(enabled = activeTab != LedgerTab.OVERVIEW) {
        viewModel.selectTab(LedgerTab.OVERVIEW)
    }

    // Open Quick Entry or Voice Sheet when launched from widget or daily reminder notification
    LaunchedEffect(launchQuickAction?.seq) {
        val action = launchQuickAction ?: return@LaunchedEffect
        if (action.openVoice) {
            viewModel.openVoiceSheet(startRecordingImmediately = false)
        } else {
            viewModel.openQuickEntry(
                QuickEntryRequest(
                    initialType = action.initialType,
                    openScannerOnStart = action.openScanner,
                )
            )
        }
        onLaunchQuickActionConsumed()
    }

    LaunchedEffect(quickEntryRequest) {
        if (quickEntryRequest == null) {
            latestScannedReceipt = null
            latestBistQuote = null
        }
    }

    // Keep home screen widgets up-to-date with latest balance (settled investment cash + non-investment accounts), monthly totals, and today's expense
    LaunchedEffect(transactionsState, accounts, bistPortfolio, currency, exchangeRates) {
        val records = (transactionsState as? UiState.Success)?.data ?: return@LaunchedEffect
        val totalBalance = computeNetBalance(
            accounts = accounts,
            transactions = records,
            borsaCashBalanceTry = bistPortfolio.borsaCashBalanceTry,
            currency = currency,
            exchangeRates = exchangeRates,
        )
        val today = Calendar.getInstance()
        val year = today.get(Calendar.YEAR)
        val month = today.get(Calendar.MONTH)
        val monthlyIncome = records
            .filter { it.isCashIncome && isInMonth(it.effectiveDate, year, month) }
            .sumOf { rec -> exchangeRates.convert(rec.amount, rec.parsedCurrency, currency) }
        val monthlyExpense = records
            .filter { it.isCashExpense && isInMonth(it.effectiveDate, year, month) }
            .sumOf { rec -> exchangeRates.convert(rec.amount, rec.parsedCurrency, currency) }
        val todayExpense = records
            .filter {
                it.isCashExpense &&
                    isSameDay(Calendar.getInstance().apply { time = it.effectiveDate.toDate() }, today)
            }
            .sumOf { rec -> exchangeRates.convert(rec.amount, rec.parsedCurrency, currency) }

        val recentSummaries = records
            .sortedByDescending { it.effectiveDate.toDate().time }
            .take(3)
            .map { rec ->
                val title = rec.merchant.ifBlank { rec.category.ifBlank { rec.parsedType.label } }
                val amtText = formatCurrency(rec.amount, rec.parsedCurrency)
                Triple(title, amtText, rec.parsedType.name)
            }

        WidgetStateStore.updateSummary(
            context = context,
            balanceLabel = formatCurrency(totalBalance, currency),
            monthlyIncomeLabel = formatCurrency(monthlyIncome, currency),
            monthlyExpenseLabel = formatCurrency(monthlyExpense, currency),
            todayExpenseLabel = formatCurrency(todayExpense, currency),
            recentItems = recentSummaries,
        )
    }

    // Keep local AlarmManager synced whenever reminder settings change
    LaunchedEffect(settings.reminderEnabled, settings.reminderHour, settings.reminderMinute) {
        ReminderScheduler.saveAndApply(
            context = context,
            enabled = settings.reminderEnabled,
            hour = settings.reminderHour,
            minute = settings.reminderMinute,
        )
    }

    // Keep 1-day-before due-date alarms synced for bills, debts, and credit cards
    LaunchedEffect(debts, recurringRules, accounts) {
        DueReminderScheduler.sync(
            context = context,
            debts = debts,
            recurringRules = recurringRules,
            accounts = accounts,
        )
    }

    val undoLabel = stringResource(R.string.action_undo)
    val permissionDeniedMsg = stringResource(R.string.settings_permission_denied)
    val testSentMsg = stringResource(R.string.settings_test_sent)

    // Runtime notification permission launcher for Android 13+
    var pendingTestNotification by remember { mutableStateOf(false) }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            if (pendingTestNotification) {
                pendingTestNotification = false
                ReminderScheduler.showReminderNotification(context)
                scope.launch { snackbarHostState.showSnackbar(testSentMsg) }
            } else {
                viewModel.updateSettings(reminderEnabled = true)
            }
        } else {
            pendingTestNotification = false
            scope.launch { snackbarHostState.showSnackbar(permissionDeniedMsg) }
        }
    }

    // Observe one-shot ViewModel events
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is LedgerEvent.ShowMessage -> {
                    snackbarHostState.showSnackbar(event.message)
                }
                is LedgerEvent.ShowDeletedUndo -> {
                    val result = snackbarHostState.showSnackbar(
                        message = "Kayıt silindi.",
                        actionLabel = undoLabel,
                        duration = SnackbarDuration.Short,
                    )
                    if (result == SnackbarResult.ActionPerformed) {
                        viewModel.restoreDeletedTransaction(event.record)
                    }
                }
                is LedgerEvent.ReminderSynced -> {
                    ReminderScheduler.saveAndApply(
                        context = context,
                        enabled = event.enabled,
                        hour = event.hour,
                        minute = event.minute,
                    )
                }
                is LedgerEvent.ReceiptScanned -> {
                    receiptSeq++
                    latestScannedReceipt = receiptSeq to event.result
                }
                is LedgerEvent.BistQuoteLoaded -> {
                    bistSeq++
                    latestBistQuote = bistSeq to event.quote
                }
            }
        }
    }

    val pagerRoutes = PagerRoute.entries
    val initialPageIndex = remember { pageIndexFor(activeTab, transactionsSubTab, accountsSubTab) }
    val pagerState = rememberPagerState(
        initialPage = initialPageIndex,
        pageCount = { pagerRoutes.size },
    )
    var pendingProgrammaticPage by remember { mutableStateOf<Int?>(null) }
    var pagerAnimJob by remember { mutableStateOf<Job?>(null) }
    val currentActiveTab by rememberUpdatedState(activeTab)
    val currentTxSubTab by rememberUpdatedState(transactionsSubTab)
    val currentAccSubTab by rememberUpdatedState(accountsSubTab)

    val isModalOpen = quickEntryRequest != null ||
        voiceSheetState.isOpen ||
        pendingDeleteRecord != null ||
        showSyncSignInPrompt

    val navigateToPage: (Int) -> Unit = remember(pagerState, scope, viewModel) {
        { targetPage ->
            val clamped = targetPage.coerceIn(0, pagerRoutes.lastIndex)
            val route = pagerRoutes[clamped]
            viewModel.selectTab(route.tab)
            pagerAnimJob?.cancel()
            pendingProgrammaticPage = clamped
            pagerAnimJob = scope.launch {
                try {
                    pagerState.animateScrollToPage(
                        page = clamped,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMedium,
                        ),
                    )
                } finally {
                    if (pendingProgrammaticPage == clamped) {
                        pendingProgrammaticPage = null
                    }
                }
            }
        }
    }

    val navigateToMainTab: (LedgerTab) -> Unit = { tab ->
        val target = pageIndexFor(tab, currentTxSubTab, currentAccSubTab)
        navigateToPage(target)
    }

    // Handle external ViewModel state changes (e.g. BackHandler, Dashboard shortcuts, deep links)
    LaunchedEffect(activeTab) {
        val targetPage = pageIndexFor(activeTab, transactionsSubTab, accountsSubTab)
        if (pendingProgrammaticPage == targetPage) return@LaunchedEffect
        if (!pagerState.isScrollInProgress && pagerState.settledPage != targetPage) {
            pagerAnimJob?.cancel()
            pendingProgrammaticPage = targetPage
            try {
                pagerState.animateScrollToPage(
                    page = targetPage,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMedium,
                    ),
                )
            } finally {
                if (pendingProgrammaticPage == targetPage) {
                    pendingProgrammaticPage = null
                }
            }
        }
    }

    // Sync ViewModel strictly when a USER swipe finishes settling (never fight ongoing animations or offsets)
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }
            .distinctUntilChanged()
            .collect { settled ->
                if (pendingProgrammaticPage != null) return@collect
                val route = pagerRoutes.getOrNull(settled) ?: return@collect
                if (route.tab != currentActiveTab) {
                    viewModel.selectTab(route.tab)
                }
            }
    }

    val mainFlingBehavior = PagerDefaults.flingBehavior(
        state = pagerState,
        pagerSnapDistance = PagerSnapDistance.atMost(1),
        snapPositionalThreshold = 0.25f,
        snapAnimationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
    )

    val rawPageProgress = (pagerState.currentPage + pagerState.currentPageOffsetFraction)
        .coerceIn(0f, (pagerRoutes.size - 1).toFloat())
    val displayedRoute = pagerRoutes[rawPageProgress.roundToInt().coerceIn(0, pagerRoutes.lastIndex)]
    val displayedTab = displayedRoute.tab
    val railTabProgress = mainTabProgressFor(rawPageProgress)
    val transactionsSubProgress by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (transactionsSubTab == TransactionsSubTab.ANALYTICS) 1f else 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "tx_sub_progress",
    )
    val accountsSubProgress by androidx.compose.animation.core.animateFloatAsState(
        targetValue = if (accountsSubTab == AccountsSubTab.DEBTS) 1f else 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow),
        label = "acc_sub_progress",
    )

    val handleContextualAdd: () -> Unit = {
        when (displayedRoute) {
            PagerRoute.ACCOUNTS -> if (currentAccSubTab == AccountsSubTab.DEBTS) {
                addDebtTriggerSeq++
            } else {
                addAccountTriggerSeq++
            }
            PagerRoute.OVERVIEW,
            PagerRoute.TRANSACTIONS,
            -> viewModel.openQuickEntry(QuickEntryRequest())
            PagerRoute.SETTINGS -> Unit
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useNavRail) {
                    SlidingBottomNavBar(
                        activeTab = displayedTab,
                        tabProgress = railTabProgress,
                        onSelectTab = navigateToMainTab,
                    )
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useNavRail) {
                    SlidingNavRail(
                        activeTab = displayedTab,
                        tabProgress = railTabProgress,
                        onSelectTab = navigateToMainTab,
                    )
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    HorizontalPager(
                        state = pagerState,
                        userScrollEnabled = !isModalOpen,
                        beyondViewportPageCount = 1,
                        flingBehavior = mainFlingBehavior,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("main_tab_pager"),
                    ) { page ->
                        when (pagerRoutes[page]) {
                            PagerRoute.OVERVIEW -> DashboardScreen(
                                transactionsState = transactionsState,
                                accounts = accounts,
                                debts = debts,
                                bistPortfolio = bistPortfolio,
                                settings = settings,
                                customCategories = customCategories,
                                userDisplayName = userDisplayName,
                                isSignedIn = isSignedIn,
                                exchangeRates = exchangeRates,
                                isOnline = isOnline,
                                isSyncing = isSyncing,
                                hasPendingWrites = hasPendingWrites,
                                isSyncAllowedByPreference = isSyncAllowedByPreference,
                                syncNetworkMode = syncNetworkMode,
                                onManualSync = {
                                    if (isSignedIn) {
                                        viewModel.manualSync()
                                    } else {
                                        showSyncSignInPrompt = true
                                    }
                                },
                                onQuickAdd = { req -> viewModel.openQuickEntry(req) },
                                onVoiceAdd = { viewModel.openVoiceSheet(startRecordingImmediately = false) },
                                onTransactionClick = { record ->
                                    viewModel.openQuickEntry(QuickEntryRequest(editingRecord = record))
                                },
                                onSeeAllTransactions = {
                                    viewModel.selectTransactionsSubTab(TransactionsSubTab.LIST)
                                    navigateToPage(PagerRoute.TRANSACTIONS.ordinal)
                                },
                                onOpenDebts = {
                                    viewModel.selectAccountsSubTab(AccountsSubTab.DEBTS)
                                    navigateToPage(PagerRoute.ACCOUNTS.ordinal)
                                },
                            )

                            PagerRoute.TRANSACTIONS -> {
                                TransactionsScreen(
                                    activeSubTab = transactionsSubTab,
                                    subTabProgress = transactionsSubProgress,
                                    onSelectSubTab = { sub -> viewModel.selectTransactionsSubTab(sub) },
                                    transactionsState = transactionsState,
                                    currency = currency,
                                    exchangeRates = exchangeRates,
                                    customCategories = customCategories,
                                    categoryBudgets = settings.categoryBudgets,
                                    monthlyBudget = settings.monthlyBudget,
                                    onExportMonthlyPdf = { summary ->
                                        onSuppressAutoLock()
                                        shareMonthlyPdfReport(context, summary).onFailure {
                                            scope.launch { snackbarHostState.showSnackbar("PDF oluşturulamadı.") }
                                        }
                                    },
                                    onExportMonthlyExcel = { summary ->
                                        onSuppressAutoLock()
                                        shareMonthlyExcelReport(context, summary).onFailure {
                                            scope.launch { snackbarHostState.showSnackbar("Excel dosyası oluşturulamadı.") }
                                        }
                                    },
                                    selectedTransaction = selectedTransaction,
                                    onSelectTransaction = { viewModel.selectTransaction(it.id) },
                                    onEditTransaction = { record ->
                                        viewModel.openQuickEntry(QuickEntryRequest(editingRecord = record))
                                    },
                                    onDeleteTransaction = { pendingDeleteRecord = it },
                                    onQuickAdd = { viewModel.openQuickEntry(QuickEntryRequest()) },
                                    hasMoreTransactions = hasMoreTransactions,
                                    isLoadingMoreTransactions = isLoadingMoreTransactions,
                                    onLoadMoreTransactions = { viewModel.loadMoreTransactions() },
                                )
                            }

                            PagerRoute.ACCOUNTS -> {
                                AccountsAndDebtsScreen(
                                    activeSubTab = accountsSubTab,
                                    subTabProgress = accountsSubProgress,
                                    onSelectSubTab = { sub -> viewModel.selectAccountsSubTab(sub) },
                                    accounts = accounts,
                                    debts = debts,
                                    bistPortfolio = bistPortfolio,
                                    openingHoldings = openingHoldings,
                                    accountGroupOrder = settings.accountGroupOrder,
                                    isRefreshingPortfolio = isRefreshingPortfolio,
                                    transactionsState = transactionsState,
                                    defaultCurrency = currency,
                                    exchangeRates = exchangeRates,
                                    onAddAccount = { name, group, initialBalance, accCurrency, statementDay, dueDay, allowNegativeBalance ->
                                        viewModel.addAccount(name, group, initialBalance, accCurrency, statementDay, dueDay, allowNegativeBalance)
                                    },
                                    onUpdateAccount = { id, name, group, initialBalance, accCurrency, statementDay, dueDay, allowNegativeBalance ->
                                        viewModel.updateAccount(id, name, group, initialBalance, accCurrency, statementDay, dueDay, allowNegativeBalance)
                                    },
                                    onDeleteAccount = { viewModel.deleteAccount(it) },
                                    onChangeAccountGroupOrder = { newOrder ->
                                        viewModel.updateSettings(accountGroupOrder = newOrder)
                                    },
                                    onUpsertOpeningHolding = { holdingId, ticker, lots, avgCost, accId, accName ->
                                        viewModel.upsertOpeningHolding(holdingId, ticker, lots, avgCost, accId, accName)
                                    },
                                    onDeleteOpeningHolding = { holding ->
                                        viewModel.deleteOpeningHolding(holding)
                                    },
                                    onOpenTransfer = {
                                        viewModel.openQuickEntry(QuickEntryRequest(initialType = TransactionType.TRANSFER))
                                    },
                                    onRefreshPortfolio = { viewModel.refreshPortfolioQuotes() },
                                    onAddDebt = { personName, direction, amount, debtCurrency, note, dueDate ->
                                        viewModel.addDebt(personName, direction, amount, debtCurrency, note, dueDate)
                                    },
                                    onUpdateDebt = { debtId, personName, direction, amount, debtCurrency, note, dueDate ->
                                        viewModel.updateDebt(debtId, personName, direction, amount, debtCurrency, note, dueDate)
                                    },
                                    onToggleDebtSettled = { viewModel.toggleDebtSettled(it) },
                                    onDeleteDebt = { viewModel.deleteDebt(it) },
                                    addAccountTriggerSeq = addAccountTriggerSeq,
                                    addDebtTriggerSeq = addDebtTriggerSeq,
                                )
                            }

                            PagerRoute.SETTINGS -> {
                                val records = (transactionsState as? UiState.Success)?.data ?: emptyList()
                                SettingsScreen(
                                    isSignedIn = isSignedIn,
                                    isSigningIn = isSigningIn,
                                    userDisplayName = userDisplayName,
                                    userEmail = userEmail,
                                    settings = settings,
                                    customCategories = customCategories,
                                    recurringRules = recurringRules,
                                    transactions = records,
                                    accounts = accounts,
                                    expenseCategories = categoriesByType.first,
                                    incomeCategories = categoriesByType.second,
                                    themeMode = themeMode,
                                    hasExportableRecords = records.isNotEmpty(),
                                    isOnline = isOnline,
                                    isSyncing = isSyncing,
                                    isResetting = isResetting,
                                    hasPendingWrites = hasPendingWrites,
                                    isSyncAllowedByPreference = isSyncAllowedByPreference,
                                    syncNetworkMode = syncNetworkMode,
                                    appLockMode = appLockMode,
                                    appLockTimeout = appLockTimeout,
                                    lastSyncedAtMillis = lastSyncedAtMillis,
                                    exchangeRates = exchangeRates,
                                    isRefreshingRates = isRefreshingRates,
                                    onSignInWithGoogle = startGoogleSignIn,
                                    onManualSync = { viewModel.manualSync() },
                                    onChangeSyncNetworkMode = { mode ->
                                        viewModel.setSyncNetworkMode(context, mode)
                                    },
                                    onUpdateAppLock = { mode, pin, password, timeout, secQ, secA, autoSubmit ->
                                        viewModel.updateAppLock(
                                            context = context,
                                            mode = mode,
                                            newPin = pin,
                                            newPassword = password,
                                            newTimeout = timeout,
                                            securityQuestion = secQ,
                                            securityAnswer = secA,
                                            autoSubmitPin = autoSubmit,
                                        )
                                    },
                                    onToggleRecurringRule = { rule ->
                                        viewModel.toggleRecurringRuleActive(rule)
                                    },
                                    onUpdateRecurringRule = { ruleId, type, amount, cur, category, merchant, paymentMethod, note, accountId, accountName, period, nextRunAtMillis, customVal, customUnit, isActive ->
                                        viewModel.updateRecurringRule(
                                            ruleId = ruleId,
                                            type = type,
                                            amount = amount,
                                            currency = cur,
                                            category = category,
                                            merchant = merchant,
                                            paymentMethod = paymentMethod,
                                            note = note,
                                            accountId = accountId,
                                            accountName = accountName,
                                            period = period,
                                            nextRunAtMillis = nextRunAtMillis,
                                            customIntervalValue = customVal,
                                            customIntervalUnit = customUnit,
                                            isActive = isActive,
                                        )
                                    },
                                    onDeleteRecurringRule = { rule ->
                                        viewModel.deleteRecurringRule(rule)
                                    },
                                    onExecuteRecurringRuleNow = { rule ->
                                        viewModel.executeRecurringRuleNow(rule, detectDeviceLabel(context))
                                    },
                                    onPayInstallmentNow = { tx ->
                                        viewModel.payInstallmentNow(tx)
                                    },
                                    onRefreshRates = { viewModel.refreshExchangeRates(silent = false) },
                                    onToggleReminder = { enabled ->
                                        if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                            !ReminderScheduler.hasNotificationPermission(context)
                                        ) {
                                            pendingTestNotification = false
                                            onSuppressAutoLock()
                                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        } else {
                                            viewModel.updateSettings(reminderEnabled = enabled)
                                        }
                                    },
                                    onChangeReminderTime = { hour, minute ->
                                        viewModel.updateSettings(
                                            reminderHour = hour,
                                            reminderMinute = minute,
                                        )
                                    },
                                    onSendTestNotification = {
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                            !ReminderScheduler.hasNotificationPermission(context)
                                        ) {
                                            pendingTestNotification = true
                                            onSuppressAutoLock()
                                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        } else {
                                            ReminderScheduler.showReminderNotification(context)
                                            scope.launch { snackbarHostState.showSnackbar(testSentMsg) }
                                        }
                                    },
                                    onChangeCurrency = { newCurrency ->
                                        viewModel.updateSettings(currency = newCurrency)
                                    },
                                    onChangeMonthlyBudget = { budget ->
                                        viewModel.updateSettings(monthlyBudget = budget)
                                    },
                                    onChangeCategoryBudgets = { categoryBudgets ->
                                        viewModel.updateSettings(categoryBudgets = categoryBudgets)
                                    },
                                    onChangeThemeMode = { mode ->
                                        viewModel.setThemeMode(mode)
                                    },
                                    onAddCategory = { name, type, iconKey ->
                                        viewModel.addCustomCategory(name, type, iconKey)
                                    },
                                    onDeleteCategory = { cat ->
                                        viewModel.deleteCustomCategory(cat)
                                    },
                                    onEditCategory = { option, newName, newIconKey ->
                                        viewModel.editCategory(option, newName, newIconKey)
                                    },
                                    onResetCategoryOverride = { option ->
                                        viewModel.resetCategoryOverride(option)
                                    },
                                    onChangeCategoryOrders = { expOrder, incOrder ->
                                        viewModel.updateSettings(
                                            expenseCategoryOrder = expOrder,
                                            incomeCategoryOrder = incOrder,
                                        )
                                    },
                                    onExportCsv = {
                                        if (records.isNotEmpty()) {
                                            onSuppressAutoLock()
                                            shareCsvReport(context, records)
                                        }
                                    },
                                    onExportMonthlyPdf = {
                                        if (records.isNotEmpty()) {
                                            val cal = Calendar.getInstance()
                                            val summary = computeMonthlyReportSummary(
                                                records = records,
                                                year = cal.get(Calendar.YEAR),
                                                month = cal.get(Calendar.MONTH),
                                                currency = currency,
                                                exchangeRates = exchangeRates,
                                            )
                                            onSuppressAutoLock()
                                            shareMonthlyPdfReport(context, summary).onFailure {
                                                scope.launch { snackbarHostState.showSnackbar("PDF oluşturulamadı.") }
                                            }
                                        }
                                    },
                                    onExportMonthlyExcel = {
                                        if (records.isNotEmpty()) {
                                            val cal = Calendar.getInstance()
                                            val summary = computeMonthlyReportSummary(
                                                records = records,
                                                year = cal.get(Calendar.YEAR),
                                                month = cal.get(Calendar.MONTH),
                                                currency = currency,
                                                exchangeRates = exchangeRates,
                                            )
                                            onSuppressAutoLock()
                                            shareMonthlyExcelReport(context, summary).onFailure {
                                                scope.launch { snackbarHostState.showSnackbar("Excel dosyası oluşturulamadı.") }
                                            }
                                        }
                                    },
                                    onImportCsv = {
                                        onSuppressAutoLock()
                                        csvImportLauncher.launch(arrayOf("*/*"))
                                    },
                                    onResetAllData = {
                                        viewModel.resetAllData(context)
                                    },
                                    onSignOut = {
                                        signOutUser(credentialManager, scope) {
                                            onAuthChanged()
                                        }
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }

        // Bottom-right floating action buttons pinned reliably on both phone and tablet
        AnimatedVisibility(
            visible = displayedTab != LedgerTab.SETTINGS,
            enter = scaleIn(
                initialScale = 0.72f,
                animationSpec = tween(200, easing = FastOutSlowInEasing),
            ) + fadeIn(tween(160)),
            exit = scaleOut(
                targetScale = 0.72f,
                animationSpec = tween(160, easing = FastOutSlowInEasing),
            ) + fadeOut(tween(120)),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(
                    end = if (useNavRail) 24.dp else 16.dp,
                    bottom = if (useNavRail) 24.dp else 92.dp,
                )
                .zIndex(3f),
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalAlignment = Alignment.End,
            ) {
                SmallFloatingActionButton(
                    onClick = { viewModel.openVoiceSheet(startRecordingImmediately = false) },
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.testTag("fab_voice_entry"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Mic,
                        contentDescription = stringResource(R.string.cd_voice_entry),
                    )
                }
                FloatingActionButton(
                    onClick = handleContextualAdd,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    shape = RoundedCornerShape(18.dp),
                    elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 4.dp),
                    modifier = Modifier.testTag("fab_quick_add"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = stringResource(R.string.cd_quick_add),
                    )
                }
            }
        }

        // Overlay SnackbarHost at the bottom in front of FABs, swipeable left/right to dismiss
        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(
                    start = 16.dp,
                    end = 16.dp,
                    bottom = if (useNavRail) 24.dp else 90.dp,
                )
                .zIndex(4f),
        ) { data ->
            key(data) {
                val dismissState = rememberSwipeToDismissBoxState()
                LaunchedEffect(dismissState.currentValue) {
                    if (dismissState.currentValue != SwipeToDismissBoxValue.Settled) {
                        data.dismiss()
                    }
                }
                SwipeToDismissBox(
                    state = dismissState,
                    enableDismissFromStartToEnd = true,
                    enableDismissFromEndToStart = true,
                    backgroundContent = {},
                ) {
                    Snackbar(snackbarData = data)
                }
            }
        }
    }

    if (showSyncSignInPrompt) {
        AlertDialog(
            onDismissRequest = { showSyncSignInPrompt = false },
            title = { Text(stringResource(R.string.sync_signin_prompt_title)) },
            text = { Text(stringResource(R.string.sync_signin_prompt_body)) },
            confirmButton = {
                Button(
                    onClick = {
                        showSyncSignInPrompt = false
                        startGoogleSignIn()
                    },
                    modifier = Modifier.testTag("prompt_google_signin_button"),
                ) {
                    Text(stringResource(R.string.auth_sign_in_google))
                }
            },
            dismissButton = {
                TextButton(onClick = { showSyncSignInPrompt = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    val activeRequest = quickEntryRequest
    if (activeRequest != null) {
        QuickEntrySheet(
            request = activeRequest,
            defaultCurrency = currency,
            exchangeRates = exchangeRates,
            expenseCategories = categoriesByType.first,
            incomeCategories = categoriesByType.second,
            accounts = accounts,
            bistPortfolio = bistPortfolio,
            recentMerchants = recentMerchants,
            isSaving = isSaving,
            isScanningReceipt = isScanningReceipt,
            scanError = scanError,
            latestScannedReceipt = latestScannedReceipt,
            isFetchingBistPrice = isFetchingBistPrice,
            bistError = bistError,
            latestBistQuote = latestBistQuote,
            onScanReceipt = { uri -> viewModel.scanReceipt(context, uri) },
            onClearScanError = { viewModel.clearScanError() },
            onRefreshRates = { viewModel.refreshExchangeRates(silent = false) },
            onFetchBistPrice = { ticker -> viewModel.fetchBistPrice(ticker) },
            onClearBistError = { viewModel.clearBistError() },
            onLaunchExternalIntent = onSuppressAutoLock,
            onQuickCreateAccount = { name, group, initialBalance, accCurrency, statementDay, dueDay, allowNegativeBalance, onCreated ->
                viewModel.addAccount(name, group, initialBalance, accCurrency, statementDay, dueDay, allowNegativeBalance, onCreated)
            },
            transactions = (transactionsState as? UiState.Success)?.data.orEmpty(),
            onSaveBistTradesBatch = { entries, note, device, date, onComplete ->
                viewModel.saveBistTradesBatch(entries, note, device, date, onComplete)
            },
            onSave = { editingId, type, amount, txCurrency, category, merchant, payment, note, device, date, ticker, qty, unitPrice, commission, accountId, accountName, toAccountId, toAccountName, debtDirection, debtDueDate, recurrencePeriod, customIntervalValue, customIntervalUnit, installmentCount, settlementDate, fundingAccountId, fundingAccountName, fundingAmountTry ->
                viewModel.saveTransaction(
                    editingId = editingId,
                    type = type,
                    amount = amount,
                    currency = txCurrency,
                    category = category,
                    merchant = merchant,
                    paymentMethod = payment,
                    note = note,
                    deviceLabel = device,
                    transactionDate = date,
                    stockTicker = ticker,
                    stockQuantity = qty,
                    stockUnitPrice = unitPrice,
                    commission = commission,
                    accountId = accountId,
                    accountName = accountName,
                    toAccountId = toAccountId,
                    toAccountName = toAccountName,
                    debtDirection = debtDirection,
                    debtDueDate = debtDueDate,
                    recurrencePeriod = recurrencePeriod,
                    customIntervalValue = customIntervalValue,
                    customIntervalUnit = customIntervalUnit,
                    installmentCount = installmentCount,
                    settlementDate = settlementDate,
                    fundingAccountId = fundingAccountId,
                    fundingAccountName = fundingAccountName,
                    fundingAmountTry = fundingAmountTry,
                )
            },
            onDelete = { record ->
                viewModel.dismissQuickEntry()
                pendingDeleteRecord = record
            },
            onDismiss = {
                latestScannedReceipt = null
                latestBistQuote = null
                viewModel.dismissQuickEntry()
            },
        )
    }

    if (voiceSheetState.isOpen) {
        VoiceReviewSheet(
            uiState = voiceSheetState,
            expenseCategories = categoriesByType.first,
            incomeCategories = categoriesByType.second,
            accounts = accounts,
            onStartRecording = { viewModel.setVoiceRecording(true) },
            onRecordingCancelled = { viewModel.setVoiceRecording(false) },
            onStopAndAnalyzeAudio = { bytes -> viewModel.submitVoiceAudio(bytes) },
            onSubmitTextCommand = { cmd -> viewModel.submitVoiceTextCommand(cmd) },
            onUpdateDraft = { updated -> viewModel.updateVoiceDraft(updated) },
            onRemoveDraft = { tempId -> viewModel.removeVoiceDraft(tempId) },
            onConfirmSaveAll = { deviceLabel -> viewModel.confirmSaveVoiceDrafts(deviceLabel) },
            onLaunchExternalIntent = onSuppressAutoLock,
            onConfirmDiscard = { viewModel.closeVoiceSheetConfirmed() },
        )
    }

    val deleteTarget = pendingDeleteRecord
    if (deleteTarget != null) {
        DeleteConfirmDialog(
            record = deleteTarget,
            onConfirm = {
                viewModel.deleteTransaction(deleteTarget)
                pendingDeleteRecord = null
            },
            onDismiss = { pendingDeleteRecord = null },
        )
    }
}

@Composable
private fun SlidingBottomNavBar(
    activeTab: LedgerTab,
    tabProgress: Float,
    onSelectTab: (LedgerTab) -> Unit,
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(NavigationBarDefaults.windowInsets)
                .height(76.dp),
        ) {
            val slotWidth = maxWidth / Destinations.size
            val pillWidth = 64.dp.coerceAtMost(slotWidth - 12.dp)
            val pillHeight = 32.dp
            val pillTop = 12.dp
            val pillOffsetX = slotWidth * tabProgress + (slotWidth - pillWidth) / 2f

            Box(
                modifier = Modifier
                    .offset(x = pillOffsetX, y = pillTop)
                    .size(width = pillWidth, height = pillHeight)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.secondaryContainer),
            )

            Row(modifier = Modifier.fillMaxSize()) {
                Destinations.forEach { dest ->
                    val isSelected = activeTab == dest.tab
                    val label = stringResource(dest.labelRes)
                    val iconTint by animateColorAsState(
                        targetValue = if (isSelected) {
                            MaterialTheme.colorScheme.onSecondaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        animationSpec = tween(durationMillis = 180),
                        label = "nav_icon_tint_${dest.tab.name}",
                    )
                    val labelTint by animateColorAsState(
                        targetValue = if (isSelected) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        animationSpec = tween(durationMillis = 180),
                        label = "nav_label_tint_${dest.tab.name}",
                    )

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .semantics {
                                role = Role.Tab
                                this.selected = isSelected
                            }
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = { onSelectTab(dest.tab) },
                            )
                            .testTag("nav_${dest.tab.name.lowercase()}"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Spacer(modifier = Modifier.height(pillTop))
                        Box(
                            modifier = Modifier.size(width = pillWidth, height = pillHeight),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (isSelected) dest.selectedIcon else dest.unselectedIcon,
                                contentDescription = label,
                                tint = iconTint,
                                modifier = Modifier.size(24.dp),
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            color = labelTint,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SlidingNavRail(
    activeTab: LedgerTab,
    tabProgress: Float,
    onSelectTab: (LedgerTab) -> Unit,
) {
    val itemHeight = 56.dp
    val itemGap = 8.dp
    val pillWidth = 56.dp
    val pillHeight = 32.dp
    val pillOffsetY = (itemHeight + itemGap) * tabProgress + 4.dp

    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxHeight()
            .width(88.dp)
            .windowInsetsPadding(NavigationRailDefaults.windowInsets),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .offset(y = pillOffsetY)
                        .size(width = pillWidth, height = pillHeight)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.secondaryContainer),
                )

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(itemGap),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Destinations.forEach { dest ->
                        val isSelected = activeTab == dest.tab
                        val label = stringResource(dest.labelRes)
                        val iconTint by animateColorAsState(
                            targetValue = if (isSelected) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            animationSpec = tween(durationMillis = 180),
                            label = "rail_icon_tint_${dest.tab.name}",
                        )
                        val labelTint by animateColorAsState(
                            targetValue = if (isSelected) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            animationSpec = tween(durationMillis = 180),
                            label = "rail_label_tint_${dest.tab.name}",
                        )

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(itemHeight)
                                .semantics {
                                    role = Role.Tab
                                    this.selected = isSelected
                                }
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                    onClick = { onSelectTab(dest.tab) },
                                )
                                .testTag("rail_${dest.tab.name.lowercase()}"),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Box(
                                modifier = Modifier.size(width = pillWidth, height = pillHeight),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = if (isSelected) dest.selectedIcon else dest.unselectedIcon,
                                    contentDescription = label,
                                    tint = iconTint,
                                    modifier = Modifier.size(24.dp),
                                )
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                color = labelTint,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }
    }
}
