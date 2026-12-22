package com.example.ui.screens

import android.app.TimePickerDialog
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CurrencyExchange
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Pin
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AccountRecord
import com.example.data.AppLockMode
import com.example.data.AppLockTimeout
import com.example.data.CategoryOption
import com.example.data.CurrencyOption
import com.example.data.CustomCategory
import com.example.data.ExchangeRates
import com.example.data.LedgerDefaults
import com.example.data.RecurrencePeriod
import com.example.data.RecurrenceUnit
import com.example.data.RecurringRuleRecord
import com.example.data.SyncNetworkMode
import com.example.data.TransactionRecord
import com.example.data.TransactionType
import com.example.data.UserSettings
import com.example.data.applyCategoryOrder
import com.example.data.computeSubscriptionAnalytics
import com.example.ui.components.RecurringRuleEditorDialog
import com.example.ui.components.RecurringRulesCard
import com.example.ui.theme.LedgerTheme
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.ledgerSwitchColors
import com.example.util.AppLockPreferences
import com.example.util.formatCurrency
import com.example.util.formatDateTime
import com.example.util.formatTime
import com.example.util.parseLocalizedAmount
import com.google.firebase.Timestamp
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    isSignedIn: Boolean,
    isSigningIn: Boolean,
    userDisplayName: String?,
    userEmail: String?,
    settings: UserSettings,
    customCategories: List<CustomCategory>,
    recurringRules: List<RecurringRuleRecord>,
    transactions: List<TransactionRecord> = emptyList(),
    accounts: List<AccountRecord> = emptyList(),
    expenseCategories: List<CategoryOption> = LedgerDefaults.expenseCategories,
    incomeCategories: List<CategoryOption> = LedgerDefaults.incomeCategories,
    themeMode: ThemeMode,
    hasExportableRecords: Boolean,
    isOnline: Boolean,
    isSyncing: Boolean,
    isResetting: Boolean,
    hasPendingWrites: Boolean,
    isSyncAllowedByPreference: Boolean,
    syncNetworkMode: SyncNetworkMode,
    appLockMode: AppLockMode,
    appLockTimeout: AppLockTimeout,
    lastSyncedAtMillis: Long?,
    exchangeRates: ExchangeRates,
    isRefreshingRates: Boolean,
    onSignInWithGoogle: () -> Unit,
    onManualSync: () -> Unit,
    onChangeSyncNetworkMode: (SyncNetworkMode) -> Unit,
    onUpdateAppLock: (AppLockMode, String?, String?, AppLockTimeout, String?, String?, Boolean) -> Unit,
    onToggleRecurringRule: (RecurringRuleRecord) -> Unit,
    onUpdateRecurringRule: (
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
    ) -> Unit = { _, _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
    onDeleteRecurringRule: (RecurringRuleRecord) -> Unit,
    onExecuteRecurringRuleNow: (RecurringRuleRecord) -> Unit = {},
    onPayInstallmentNow: (TransactionRecord) -> Unit = {},
    onRefreshRates: () -> Unit,
    onToggleReminder: (Boolean) -> Unit,
    onChangeReminderTime: (Int, Int) -> Unit,
    onSendTestNotification: () -> Unit,
    onChangeCurrency: (CurrencyOption) -> Unit,
    onChangeMonthlyBudget: (Double) -> Unit,
    onChangeCategoryBudgets: (Map<String, Double>) -> Unit,
    onChangeThemeMode: (ThemeMode) -> Unit,
    onAddCategory: (String, TransactionType, String) -> Unit,
    onDeleteCategory: (CustomCategory) -> Unit,
    onEditCategory: (CategoryOption, String, String) -> Unit = { _, _, _ -> },
    onResetCategoryOverride: (CategoryOption) -> Unit = {},
    onChangeCategoryOrders: (expenseOrder: List<String>, incomeOrder: List<String>) -> Unit = { _, _ -> },
    onExportCsv: () -> Unit,
    onExportMonthlyPdf: () -> Unit = {},
    onExportMonthlyExcel: () -> Unit = {},
    onImportCsv: () -> Unit,
    onResetAllData: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val currency = remember(settings.currency) { CurrencyOption.fromCode(settings.currency) }

    var showSyncModeDialog by remember { mutableStateOf(false) }
    var showAppLockDialog by remember { mutableStateOf(false) }
    var showBudgetDialog by remember { mutableStateOf(false) }
    var showCategoryBudgetsDialog by remember { mutableStateOf(false) }
    var showCategoryDialog by remember { mutableStateOf(false) }
    var showCategoryOrderDialog by remember { mutableStateOf(false) }
    var editingCategory by remember { mutableStateOf<CategoryOption?>(null) }
    var editingRecurringRule by remember { mutableStateOf<RecurringRuleRecord?>(null) }
    var categoryListType by remember { mutableStateOf(TransactionType.EXPENSE) }
    var showSignOutDialog by remember { mutableStateOf(false) }
    var showResetDialog by remember { mutableStateOf(false) }

    val accountSyncCard: @Composable () -> Unit = {
        SettingsCard {
                    Text(
                        text = stringResource(R.string.settings_account_title),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    if (!isSignedIn) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Smartphone,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(26.dp),
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.settings_account_local_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = stringResource(R.string.settings_account_local_desc),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Button(
                            onClick = onSignInWithGoogle,
                            enabled = !isSigningIn,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_google_signin_button"),
                        ) {
                            if (isSigningIn) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.AccountCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.action_sign_in_sync))
                        }
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AccountCircle,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(30.dp),
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = userDisplayName?.takeIf { it.isNotBlank() } ?: "Google Kullanıcısı",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                                if (!userEmail.isNullOrBlank()) {
                                    Text(
                                        text = userEmail,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Sync status summary pill
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (isOnline && isSyncAllowedByPreference && !hasPendingWrites) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                            } else {
                                LedgerTheme.extended.goldContainer.copy(alpha = 0.7f)
                            },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = if (isOnline && isSyncAllowedByPreference) Icons.Rounded.CloudDone else Icons.Rounded.CloudOff,
                                    contentDescription = null,
                                    tint = if (isOnline && isSyncAllowedByPreference && !hasPendingWrites) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        LedgerTheme.extended.onGoldContainer
                                    },
                                    modifier = Modifier.size(18.dp),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = when {
                                            !isOnline -> "İnternet bağlantısı yok."
                                            !isSyncAllowedByPreference && syncNetworkMode == SyncNetworkMode.WIFI_ONLY ->
                                                "Senkronizasyon için Wi-Fi ağı bekleniyor."
                                            !isSyncAllowedByPreference && syncNetworkMode == SyncNetworkMode.CELLULAR_ONLY ->
                                                "Senkronizasyon için mobil veri bekleniyor."
                                            hasPendingWrites -> "Eşitlenmeyi bekleyen kayıtlar var."
                                            else -> "Bulut hesabı senkronize."
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    if (lastSyncedAtMillis != null) {
                                        Text(
                                            text = "Son eşitleme: ${formatDateTime(Timestamp(Date(lastSyncedAtMillis)))}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Compact click-to-choose Sync Network selector row
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .clickable { showSyncModeDialog = true }
                                .padding(horizontal = 14.dp, vertical = 14.dp)
                                .testTag("sync_mode_selector_button"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Wifi,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(19.dp),
                                )
                                Text(
                                    text = stringResource(R.string.settings_sync_mode_title),
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(
                                    text = syncNetworkMode.label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                )
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Button(
                            onClick = onManualSync,
                            enabled = !isSyncing,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_manual_sync_button"),
                        ) {
                            if (isSyncing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Sync,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.action_sync_now))
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        OutlinedButton(
                            onClick = { showSignOutDialog = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("sign_out_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Logout,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.action_sign_out))
                        }
                    }
        }
    }

    val dailyReminderCard: @Composable () -> Unit = {
        SettingsCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (settings.reminderEnabled) LedgerTheme.extended.goldContainer
                                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                                )
                                .then(
                                    if (!settings.reminderEnabled) {
                                        Modifier.border(
                                            1.dp,
                                            MaterialTheme.colorScheme.outlineVariant,
                                            RoundedCornerShape(12.dp),
                                        )
                                    } else Modifier
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (settings.reminderEnabled) {
                                    Icons.Rounded.NotificationsActive
                                } else {
                                    Icons.Rounded.NotificationsOff
                                },
                                contentDescription = null,
                                tint = if (settings.reminderEnabled) {
                                    LedgerTheme.extended.onGoldContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(21.dp),
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.settings_reminder_title),
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = if (settings.reminderEnabled) {
                                    "Her gün ${formatTime(settings.reminderHour, settings.reminderMinute)} saatinde aktif."
                                } else {
                                    stringResource(R.string.settings_reminder_desc)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = settings.reminderEnabled,
                            onCheckedChange = onToggleReminder,
                            colors = ledgerSwitchColors(),
                            modifier = Modifier.testTag("reminder_toggle"),
                        )
                    }

                    AnimatedVisibility(visible = settings.reminderEnabled) {
                        Column {
                            Spacer(modifier = Modifier.height(14.dp))
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .clickable {
                                        TimePickerDialog(
                                            context,
                                            { _, h, m -> onChangeReminderTime(h, m) },
                                            settings.reminderHour,
                                            settings.reminderMinute,
                                            true,
                                        ).show()
                                    }
                                    .padding(horizontal = 14.dp, vertical = 12.dp)
                                    .testTag("reminder_time_button"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Schedule,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(19.dp),
                                    )
                                    Text(
                                        text = stringResource(R.string.settings_reminder_time),
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                }
                                Text(
                                    text = formatTime(settings.reminderHour, settings.reminderMinute),
                                    style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                )
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            TextButton(
                                onClick = onSendTestNotification,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("test_reminder_button"),
                            ) {
                                Text(stringResource(R.string.action_test_reminder))
                            }
                        }
                    }
        }
    }

    val preferencesCard: @Composable () -> Unit = {
        SettingsCard {
                    Text(
                        text = stringResource(R.string.settings_preferences_title),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = stringResource(R.string.settings_currency_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CurrencyOption.entries.forEach { option ->
                            FilterChip(
                                selected = currency == option,
                                onClick = { onChangeCurrency(option) },
                                label = { Text("${option.symbol} ${option.code}") },
                                shape = RoundedCornerShape(12.dp),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CurrencyExchange,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                if (exchangeRates.hasValidRates) {
                                    val tr = Locale("tr", "TR")
                                    Text(
                                        text = String.format(
                                            tr,
                                            "1 USD = %.2f₺  •  1 EUR = %.2f₺",
                                            exchangeRates.usdToTry,
                                            exchangeRates.eurToTry,
                                        ),
                                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                } else {
                                    Text(
                                        text = "Güncel kur bilgisi henüz alınmadı.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            IconButton(
                                onClick = onRefreshRates,
                                enabled = !isRefreshingRates,
                                modifier = Modifier.testTag("refresh_rates_button"),
                            ) {
                                if (isRefreshingRates) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(16.dp),
                                        strokeWidth = 2.dp,
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = "Kurları güncelle",
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Monthly Spending Limit row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .clickable { showBudgetDialog = true }
                            .padding(horizontal = 14.dp, vertical = 14.dp)
                            .testTag("budget_row_button"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AccountBalanceWallet,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                            Column {
                                Text(
                                    text = stringResource(R.string.settings_budget_label),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = stringResource(R.string.settings_budget_desc),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (settings.monthlyBudget > 0) {
                                formatCurrency(settings.monthlyBudget, currency)
                            } else {
                                stringResource(R.string.settings_budget_unset)
                            },
                            style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Category-based Monthly Budget Limits row
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .clickable { showCategoryBudgetsDialog = true }
                            .padding(horizontal = 14.dp, vertical = 14.dp)
                            .testTag("category_budgets_row_button"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PieChart,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                            Column {
                                Text(
                                    text = "Kategori Bütçe Limitleri",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = "Kategori başına %80 ve %100 doluluk uyarısı alın.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        val activeCatLimitCount = settings.categoryBudgets.count { it.value > 0.0 }
                        Text(
                            text = if (activeCatLimitCount > 0) "$activeCatLimitCount limit" else "Ayarla",
                            style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = stringResource(R.string.settings_theme_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            ThemeMode.SYSTEM to R.string.settings_theme_system,
                            ThemeMode.LIGHT to R.string.settings_theme_light,
                            ThemeMode.DARK to R.string.settings_theme_dark,
                        ).forEach { (mode, labelRes) ->
                            FilterChip(
                                selected = themeMode == mode,
                                onClick = { onChangeThemeMode(mode) },
                                label = { Text(stringResource(labelRes)) },
                                shape = RoundedCornerShape(12.dp),
                            )
                        }
                    }
        }
    }

    val customCategoriesCard: @Composable () -> Unit = {
        val displayedCategories = remember(categoryListType, customCategories, settings.expenseCategoryOrder, settings.incomeCategoryOrder) {
            val merged = LedgerDefaults.mergeCategoriesForType(categoryListType, customCategories)
            val order = if (categoryListType == TransactionType.EXPENSE) settings.expenseCategoryOrder else settings.incomeCategoryOrder
            applyCategoryOrder(merged, order)
        }
        val isExpenseTab = categoryListType == TransactionType.EXPENSE
        var categoriesExpanded by remember(categoryListType) { mutableStateOf(false) }
        val maxCollapsed = 5
        val visibleCategories = if (categoriesExpanded || displayedCategories.size <= maxCollapsed) {
            displayedCategories
        } else {
            displayedCategories.take(maxCollapsed)
        }

        SettingsCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.settings_categories_title),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(
                        onClick = { showCategoryOrderDialog = true },
                        modifier = Modifier.testTag("sort_categories_button"),
                    ) {
                        Icon(Icons.Rounded.SwapVert, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                        Text("Sırala")
                    }
                    TextButton(
                        onClick = { showCategoryDialog = true },
                        modifier = Modifier.testTag("add_category_button"),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(stringResource(R.string.action_add))
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = categoryListType == TransactionType.EXPENSE,
                    onClick = { categoryListType = TransactionType.EXPENSE },
                    label = { Text(stringResource(R.string.label_expense)) },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("categories_tab_expense"),
                )
                FilterChip(
                    selected = categoryListType == TransactionType.INCOME,
                    onClick = { categoryListType = TransactionType.INCOME },
                    label = { Text(stringResource(R.string.label_income)) },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("categories_tab_income"),
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            if (displayedCategories.isEmpty()) {
                Text(
                    text = stringResource(R.string.settings_categories_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                visibleCategories.forEach { catOption ->
                    val isLocked = LedgerDefaults.isSystemLockedCategoryName(catOption.originalDefaultName ?: catOption.name)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { editingCategory = catOption }
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (isExpenseTab) LedgerTheme.extended.expenseContainer
                                    else LedgerTheme.extended.incomeContainer
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = LedgerDefaults.iconForKey(catOption.iconKey),
                                contentDescription = null,
                                tint = if (isExpenseTab) LedgerTheme.extended.expense else LedgerTheme.extended.income,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = catOption.name, style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = when {
                                    catOption.isDefaultOverride -> "Düzenlendi (varsayılan)"
                                    catOption.isCustom -> "Özel"
                                    isLocked -> "Varsayılan • sistem adı sabit"
                                    else -> "Varsayılan"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        IconButton(
                            onClick = { editingCategory = catOption },
                            modifier = Modifier.testTag("edit_category_${catOption.name}"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Kategoriyi düzenle",
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                        if (catOption.isDefaultOverride) {
                            IconButton(
                                onClick = { onResetCategoryOverride(catOption) },
                                modifier = Modifier.testTag("reset_category_${catOption.name}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.RestartAlt,
                                    contentDescription = "Varsayılana döndür",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        } else if (catOption.isCustom && catOption.customId.isNotBlank()) {
                            IconButton(
                                onClick = {
                                    val target = customCategories.firstOrNull { it.id == catOption.customId }
                                    if (target != null) onDeleteCategory(target)
                                },
                                modifier = Modifier.testTag("delete_category_${catOption.name}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = stringResource(R.string.action_delete),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
                if (displayedCategories.size > maxCollapsed) {
                    TextButton(
                        onClick = { categoriesExpanded = !categoriesExpanded },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_categories_toggle_expand"),
                    ) {
                        Text(
                            text = if (categoriesExpanded) {
                                "Daha az göster"
                            } else {
                                "Daha fazla göster (${displayedCategories.size - maxCollapsed})"
                            },
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }

    val subscriptionsAndRecurringCard: @Composable () -> Unit = {
        val subAnalytics = remember(recurringRules, transactions, currency, exchangeRates) {
            computeSubscriptionAnalytics(
                rules = recurringRules,
                currency = currency,
                exchangeRates = exchangeRates,
                transactions = transactions,
            )
        }
        RecurringRulesCard(
            rules = recurringRules,
            customCategories = customCategories,
            onToggleActive = onToggleRecurringRule,
            onDeleteRule = onDeleteRecurringRule,
            analytics = subAnalytics,
            currency = currency,
            onExecuteRuleNow = onExecuteRecurringRuleNow,
            onPayInstallmentNow = onPayInstallmentNow,
            onEditRule = { rule -> editingRecurringRule = rule },
        )
    }

    val appLockCard: @Composable () -> Unit = {
        SettingsCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { showAppLockDialog = true }
                            .padding(vertical = 2.dp)
                            .testTag("settings_app_lock_button"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (appLockMode != AppLockMode.NONE) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f)
                                    }
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (appLockMode == AppLockMode.BIOMETRIC) {
                                    Icons.Rounded.Fingerprint
                                } else {
                                    Icons.Rounded.Lock
                                },
                                contentDescription = null,
                                tint = if (appLockMode != AppLockMode.NONE) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(21.dp),
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.settings_security_title),
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = if (appLockMode != AppLockMode.NONE) {
                                    "Otomatik kilit: ${appLockTimeout.label}"
                                } else {
                                    stringResource(R.string.settings_security_desc)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = appLockMode.label,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
        }
    }

    val dataManagementCard: @Composable () -> Unit = {
        SettingsCard {
                    Text(
                        text = stringResource(R.string.settings_data_title),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.settings_export_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Button(
                            onClick = onExportCsv,
                            enabled = hasExportableRecords,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("export_csv_button"),
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.action_export_csv))
                        }
                        OutlinedButton(
                            onClick = onImportCsv,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("import_csv_button"),
                        ) {
                            Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(stringResource(R.string.action_import_csv))
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(
                            onClick = onExportMonthlyPdf,
                            enabled = hasExportableRecords,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_export_pdf_button"),
                        ) {
                            Text("Aylık PDF", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = onExportMonthlyExcel,
                            enabled = hasExportableRecords,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_export_excel_button"),
                        ) {
                            Text("Aylık Excel", maxLines = 1)
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = stringResource(R.string.settings_reset_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { showResetDialog = true },
                        enabled = !isResetting,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = LedgerTheme.extended.expense,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("reset_all_data_button"),
                    ) {
                        if (isResetting) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = LedgerTheme.extended.expense,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.DeleteForever,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.action_reset_all))
                    }
        }
    }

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
                contentPadding = PaddingValues(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 104.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                item(key = "settings_header") {
                    Text(
                        text = stringResource(R.string.nav_settings),
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
                item(key = "settings_row_account_prefs") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Box(modifier = Modifier.weight(1f)) { accountSyncCard() }
                        Box(modifier = Modifier.weight(1f)) { preferencesCard() }
                    }
                }
                item(key = "settings_row_lock_reminder") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Box(modifier = Modifier.weight(1f)) { appLockCard() }
                        Box(modifier = Modifier.weight(1f)) { dailyReminderCard() }
                    }
                }
                item(key = "settings_row_categories_data") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Box(modifier = Modifier.weight(1f)) { customCategoriesCard() }
                        Box(modifier = Modifier.weight(1f)) { dataManagementCard() }
                    }
                }
                item(key = "settings_subscriptions") {
                    subscriptionsAndRecurringCard()
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                item {
                    Text(
                        text = stringResource(R.string.nav_settings),
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
                item(key = "settings_account_sync") { accountSyncCard() }
                item(key = "settings_daily_reminder") { dailyReminderCard() }
                item(key = "settings_preferences") { preferencesCard() }
                item(key = "settings_custom_categories") { customCategoriesCard() }
                item(key = "settings_subscriptions") { subscriptionsAndRecurringCard() }
                item(key = "settings_app_lock") { appLockCard() }
                item(key = "settings_data_management") { dataManagementCard() }
            }
        }
    }

    if (showSyncModeDialog) {
        AlertDialog(
            onDismissRequest = { showSyncModeDialog = false },
            title = { Text(stringResource(R.string.settings_sync_mode_label)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    SyncNetworkMode.entries.forEach { mode ->
                        val selected = syncNetworkMode == mode
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    onChangeSyncNetworkMode(mode)
                                    showSyncModeDialog = false
                                }
                                .padding(horizontal = 8.dp, vertical = 10.dp)
                                .testTag("sync_mode_${mode.code.lowercase()}"),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = selected,
                                onClick = {
                                    onChangeSyncNetworkMode(mode)
                                    showSyncModeDialog = false
                                },
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showSyncModeDialog = false }) {
                    Text(stringResource(R.string.action_close))
                }
            },
        )
    }

    if (showBudgetDialog) {
        var input by remember {
            mutableStateOf(
                if (settings.monthlyBudget > 0) settings.monthlyBudget.toLong().toString() else ""
            )
        }
        AlertDialog(
            onDismissRequest = { showBudgetDialog = false },
            title = { Text(stringResource(R.string.settings_budget_label)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.settings_budget_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = input,
                        onValueChange = { input = it },
                        label = { Text("Aylık Limit (${currency.symbol})") },
                        placeholder = { Text("0 = limit yok") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        listOf("5000", "10000", "20000", "35000").forEach { preset ->
                            FilterChip(
                                selected = input == preset,
                                onClick = { input = preset },
                                label = {
                                    Text(
                                        if (currency == CurrencyOption.TRY) "$preset${currency.symbol}"
                                        else "${currency.symbol}$preset"
                                    )
                                },
                                shape = RoundedCornerShape(10.dp),
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val value = if (input.isBlank()) 0.0 else (parseLocalizedAmount(input) ?: 0.0)
                        onChangeMonthlyBudget(value.coerceAtLeast(0.0))
                        showBudgetDialog = false
                    }
                ) {
                    Text(stringResource(R.string.action_save))
                }
            },
            dismissButton = {
                Row {
                    if (settings.monthlyBudget > 0) {
                        TextButton(
                            onClick = {
                                onChangeMonthlyBudget(0.0)
                                showBudgetDialog = false
                            }
                        ) {
                            Text("Limiti Kaldır")
                        }
                    }
                    TextButton(onClick = { showBudgetDialog = false }) {
                        Text(stringResource(R.string.action_cancel))
                    }
                }
            },
        )
    }

    if (showCategoryBudgetsDialog) {
        val expenseCategoryNames = remember(customCategories) {
            (LedgerDefaults.expenseCategories.map { it.name } +
                customCategories
                    .filter { TransactionType.fromRaw(it.type) == TransactionType.EXPENSE }
                    .map { it.name })
                .distinct()
        }
        CategoryBudgetsDialog(
            categoryNames = expenseCategoryNames,
            existingLimits = settings.categoryBudgets,
            currency = currency,
            customCategories = customCategories,
            onSave = { updatedMap ->
                onChangeCategoryBudgets(updatedMap)
                showCategoryBudgetsDialog = false
            },
            onDismiss = { showCategoryBudgetsDialog = false },
        )
    }

    if (showCategoryDialog) {
        AddCategoryDialog(
            onAdd = { name, type, iconKey ->
                onAddCategory(name, type, iconKey)
                showCategoryDialog = false
            },
            onDismiss = { showCategoryDialog = false },
        )
    }

    editingCategory?.let { target ->
        EditCategoryDialog(
            option = target,
            onSave = { newName, newIconKey ->
                onEditCategory(target, newName, newIconKey)
                editingCategory = null
            },
            onReset = if (target.isDefaultOverride) {
                {
                    onResetCategoryOverride(target)
                    editingCategory = null
                }
            } else null,
            onDismiss = { editingCategory = null },
        )
    }

    editingRecurringRule?.let { targetRule ->
        RecurringRuleEditorDialog(
            rule = targetRule,
            accounts = accounts,
            expenseCategories = expenseCategories,
            incomeCategories = incomeCategories,
            onDismiss = { editingRecurringRule = null },
            onSave = { type, amount, cur, category, merchant, paymentMethod, note, accountId, accountName, period, nextRunAtMillis, customVal, customUnit, isActive ->
                onUpdateRecurringRule(
                    targetRule.id,
                    type,
                    amount,
                    cur,
                    category,
                    merchant,
                    paymentMethod,
                    note,
                    accountId,
                    accountName,
                    period,
                    nextRunAtMillis,
                    customVal,
                    customUnit,
                    isActive,
                )
                editingRecurringRule = null
            },
        )
    }

    if (showCategoryOrderDialog) {
        val orderedExpense = remember(customCategories, settings.expenseCategoryOrder) {
            val base = LedgerDefaults.mergeCategoriesForType(TransactionType.EXPENSE, customCategories)
                .distinctBy { it.name.lowercase() }
            applyCategoryOrder(base, settings.expenseCategoryOrder)
        }
        val orderedIncome = remember(customCategories, settings.incomeCategoryOrder) {
            val base = LedgerDefaults.mergeCategoriesForType(TransactionType.INCOME, customCategories)
                .distinctBy { it.name.lowercase() }
            applyCategoryOrder(base, settings.incomeCategoryOrder)
        }
        CategoryOrderDialog(
            initialExpense = orderedExpense,
            initialIncome = orderedIncome,
            onSave = { expOrder, incOrder ->
                onChangeCategoryOrders(expOrder, incOrder)
                showCategoryOrderDialog = false
            },
            onDismiss = { showCategoryOrderDialog = false },
        )
    }

    if (showSignOutDialog) {
        AlertDialog(
            onDismissRequest = { showSignOutDialog = false },
            title = { Text(stringResource(R.string.sign_out_confirm_title)) },
            text = { Text(stringResource(R.string.sign_out_confirm_body)) },
            confirmButton = {
                Button(
                    onClick = {
                        showSignOutDialog = false
                        onSignOut()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = LedgerTheme.extended.expense,
                        contentColor = MaterialTheme.colorScheme.surface,
                    ),
                ) {
                    Text(stringResource(R.string.action_sign_out))
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text(stringResource(R.string.reset_confirm_title)) },
            text = { Text(stringResource(R.string.reset_confirm_body)) },
            confirmButton = {
                Button(
                    onClick = {
                        showResetDialog = false
                        onResetAllData()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = LedgerTheme.extended.expense,
                        contentColor = MaterialTheme.colorScheme.surface,
                    ),
                    modifier = Modifier.testTag("confirm_reset_button"),
                ) {
                    Text(stringResource(R.string.action_reset_all))
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        )
    }

    if (showAppLockDialog) {
        AppLockConfigDialog(
            currentMode = appLockMode,
            currentTimeout = appLockTimeout,
            currentAutoSubmitPin = AppLockPreferences.isAutoSubmitPinEnabled(context),
            hasExistingPin = AppLockPreferences.hasPin(context),
            hasExistingPassword = AppLockPreferences.hasPassword(context),
            hasExistingSecurityQuestion = AppLockPreferences.hasSecurityQuestion(context),
            existingSecurityQuestion = AppLockPreferences.getSecurityQuestion(context),
            canBiometric = AppLockPreferences.canAuthenticateBiometric(context),
            onSave = { mode, pin, password, timeout, secQ, secA, autoSubmitPin ->
                onUpdateAppLock(mode, pin, password, timeout, secQ, secA, autoSubmitPin)
                showAppLockDialog = false
            },
            onDismiss = { showAppLockDialog = false },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AppLockConfigDialog(
    currentMode: AppLockMode,
    currentTimeout: AppLockTimeout,
    currentAutoSubmitPin: Boolean,
    hasExistingPin: Boolean,
    hasExistingPassword: Boolean,
    hasExistingSecurityQuestion: Boolean,
    existingSecurityQuestion: String?,
    canBiometric: Boolean,
    onSave: (AppLockMode, String?, String?, AppLockTimeout, String?, String?, Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var selectedMode by remember { mutableStateOf(currentMode) }
    var selectedTimeout by remember { mutableStateOf(currentTimeout) }
    var autoSubmitPin by remember { mutableStateOf(currentAutoSubmitPin) }
    var changePinExpanded by remember { mutableStateOf(false) }
    var changePasswordExpanded by remember { mutableStateOf(false) }
    var changeQuestionExpanded by remember { mutableStateOf(false) }
    var pinInput by remember { mutableStateOf("") }
    var pinConfirm by remember { mutableStateOf("") }
    var passwordInput by remember { mutableStateOf("") }
    var passwordConfirm by remember { mutableStateOf("") }
    val presetQuestions = AppLockPreferences.securityQuestions
    var selectedQuestion by remember {
        mutableStateOf(
            existingSecurityQuestion?.takeIf { it in presetQuestions } ?: presetQuestions.first()
        )
    }
    var useCustomQuestion by remember {
        mutableStateOf(existingSecurityQuestion != null && existingSecurityQuestion !in presetQuestions)
    }
    var customQuestion by remember {
        mutableStateOf(if (useCustomQuestion) existingSecurityQuestion.orEmpty() else "")
    }
    var securityAnswer by remember { mutableStateOf("") }
    var credentialError by remember { mutableStateOf<String?>(null) }

    val needsPin = selectedMode == AppLockMode.PIN || selectedMode == AppLockMode.PIN_AND_BIOMETRIC
    val mustEnterPin = needsPin && (!hasExistingPin || changePinExpanded)

    val needsPassword = selectedMode == AppLockMode.PASSWORD || selectedMode == AppLockMode.PASSWORD_AND_BIOMETRIC
    val mustEnterPassword = needsPassword && (!hasExistingPassword || changePasswordExpanded)

    val needsSecurityQuestionSection = needsPin || needsPassword
    val mustEnterSecurityQuestion = needsSecurityQuestionSection &&
        (!hasExistingSecurityQuestion || changeQuestionExpanded)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.settings_security_title)) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                AppLockMode.entries.forEach { mode ->
                    val biometricMode = mode == AppLockMode.BIOMETRIC ||
                        mode == AppLockMode.PIN_AND_BIOMETRIC ||
                        mode == AppLockMode.PASSWORD_AND_BIOMETRIC
                    val enabled = !biometricMode || canBiometric
                    val isSelected = selectedMode == mode
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(enabled = enabled) {
                                selectedMode = mode
                                credentialError = null
                            }
                            .padding(horizontal = 6.dp, vertical = 6.dp)
                            .testTag("lock_mode_${mode.code.lowercase()}"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = isSelected,
                            onClick = {
                                if (enabled) {
                                    selectedMode = mode
                                    credentialError = null
                                }
                            },
                            enabled = enabled,
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = mode.label,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                color = if (enabled) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                                },
                            )
                            if (biometricMode && !canBiometric) {
                                Text(
                                    text = "Cihazda parmak izi / yüz tanıma ayarlı değil",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }

                if (needsPin && hasExistingPin && !changePinExpanded) {
                    TextButton(
                        onClick = { changePinExpanded = true },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.Pin, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Mevcut PIN Kodunu Değiştir")
                    }
                }

                if (mustEnterPin) {
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = { raw ->
                            val filtered = raw.filter { it.isDigit() }.take(6)
                            pinInput = filtered
                            credentialError = null
                        },
                        label = { Text("PIN Kodu") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("lock_pin_input"),
                    )
                    OutlinedTextField(
                        value = pinConfirm,
                        onValueChange = { raw ->
                            val filtered = raw.filter { it.isDigit() }.take(6)
                            pinConfirm = filtered
                            credentialError = null
                        },
                        label = { Text("PIN Kodu Tekrar") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        isError = credentialError != null && pinConfirm != pinInput,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("lock_pin_confirm"),
                    )
                }

                if (needsPin) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { autoSubmitPin = !autoSubmitPin }
                            .padding(horizontal = 4.dp, vertical = 4.dp)
                            .testTag("lock_auto_submit_pin_row"),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = autoSubmitPin,
                            onCheckedChange = { autoSubmitPin = it },
                            modifier = Modifier.testTag("lock_auto_submit_pin_checkbox"),
                        )
                        Text(
                            text = "Haneler dolunca otomatik gir",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                if (needsPassword && hasExistingPassword && !changePasswordExpanded) {
                    TextButton(
                        onClick = { changePasswordExpanded = true },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Mevcut Parolayı Değiştir")
                    }
                }

                if (mustEnterPassword) {
                    OutlinedTextField(
                        value = passwordInput,
                        onValueChange = {
                            passwordInput = it
                            credentialError = null
                        },
                        label = { Text("Parola") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("lock_password_input"),
                    )
                    OutlinedTextField(
                        value = passwordConfirm,
                        onValueChange = {
                            passwordConfirm = it
                            credentialError = null
                        },
                        label = { Text("Parola Tekrar") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        isError = credentialError != null && passwordConfirm != passwordInput,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("lock_password_confirm"),
                    )
                }

                if (needsSecurityQuestionSection) {
                    Spacer(modifier = Modifier.height(4.dp))
                    if (hasExistingSecurityQuestion && !changeQuestionExpanded) {
                        TextButton(
                            onClick = { changeQuestionExpanded = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("lock_change_security_question_button"),
                        ) {
                            Text("Güvenlik Sorusunu Değiştir")
                        }
                    } else {
                        Text(
                            text = "Şifre Kurtarma Güvenlik Sorusu",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            presetQuestions.forEachIndexed { idx, q ->
                                FilterChip(
                                    selected = !useCustomQuestion && selectedQuestion == q,
                                    onClick = {
                                        useCustomQuestion = false
                                        selectedQuestion = q
                                        credentialError = null
                                    },
                                    label = { Text(q) },
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.testTag("lock_sec_q_$idx"),
                                )
                            }
                            FilterChip(
                                selected = useCustomQuestion,
                                onClick = {
                                    useCustomQuestion = true
                                    credentialError = null
                                },
                                label = { Text("Özel soru yaz") },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.testTag("lock_sec_q_custom"),
                            )
                        }
                        if (useCustomQuestion) {
                            OutlinedTextField(
                                value = customQuestion,
                                onValueChange = {
                                    customQuestion = it.take(100)
                                    credentialError = null
                                },
                                label = { Text("Güvenlik Sorunuz") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("lock_security_question_input"),
                            )
                        }
                        OutlinedTextField(
                            value = securityAnswer,
                            onValueChange = {
                                securityAnswer = it.take(80)
                                credentialError = null
                            },
                            label = { Text("Güvenlik Sorusu Cevabı") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("lock_security_answer_input"),
                        )
                    }
                }

                if (!credentialError.isNullOrBlank()) {
                    Text(
                        text = credentialError!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = LedgerTheme.extended.expense,
                    )
                }

                if (selectedMode != AppLockMode.NONE) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Otomatik Kilitleme Süresi",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        AppLockTimeout.entries.forEach { timeout ->
                            FilterChip(
                                selected = selectedTimeout == timeout,
                                onClick = { selectedTimeout = timeout },
                                label = { Text(timeout.label) },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.testTag("lock_timeout_${timeout.code.lowercase()}"),
                            )
                        }
                    }
                    Text(
                        text = when (selectedTimeout) {
                            AppLockTimeout.IMMEDIATE -> "Arka plana alındığında anında kilitlenir."
                            AppLockTimeout.ON_APP_LAUNCH -> "Yalnızca uygulama sıfırdan açıldığında kilitlenir."
                            else -> "Arka planda ${selectedTimeout.label.lowercase(Locale("tr", "TR"))} kilitlenir."
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (mustEnterPin) {
                        if (pinInput.length !in 4..6) {
                            credentialError = "PIN 4 ile 6 haneli rakam olmalıdır."
                            return@Button
                        }
                        if (pinInput != pinConfirm) {
                            credentialError = "Girilen PIN kodları eşleşmiyor."
                            return@Button
                        }
                    }
                    if (mustEnterPassword) {
                        if (passwordInput.length < 4) {
                            credentialError = "Parola en az 4 karakter olmalıdır."
                            return@Button
                        }
                        if (passwordInput != passwordConfirm) {
                            credentialError = "Girilen parolalar eşleşmiyor."
                            return@Button
                        }
                    }
                    val finalQuestion = if (useCustomQuestion) customQuestion.trim() else selectedQuestion
                    val finalAnswer = securityAnswer.trim()
                    if (mustEnterSecurityQuestion) {
                        if (finalQuestion.length < 3) {
                            credentialError = "Lütfen geçerli bir güvenlik sorusu girin."
                            return@Button
                        }
                        if (finalAnswer.length < 2) {
                            credentialError = "Lütfen kurtarma için güvenlik sorusu cevabını girin."
                            return@Button
                        }
                    }
                    onSave(
                        selectedMode,
                        if (mustEnterPin) pinInput else null,
                        if (mustEnterPassword) passwordInput else null,
                        selectedTimeout,
                        if (mustEnterSecurityQuestion) finalQuestion else null,
                        if (mustEnterSecurityQuestion) finalAnswer else null,
                        autoSubmitPin,
                    )
                },
                modifier = Modifier.testTag("save_app_lock_button"),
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

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp)),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            content()
        }
    }
}

@Composable
private fun AddCategoryDialog(
    onAdd: (String, TransactionType, String) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(TransactionType.EXPENSE) }
    var iconKey by remember { mutableStateOf(LedgerDefaults.iconPickerKeys.first()) }
    val iconRows = remember { LedgerDefaults.iconPickerKeys.chunked(5) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.action_add_category)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 40) name = it },
                    label = { Text(stringResource(R.string.settings_category_name_hint)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = type == TransactionType.EXPENSE,
                        onClick = { type = TransactionType.EXPENSE },
                        label = { Text(stringResource(R.string.label_expense)) },
                    )
                    FilterChip(
                        selected = type == TransactionType.INCOME,
                        onClick = { type = TransactionType.INCOME },
                        label = { Text(stringResource(R.string.label_income)) },
                    )
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    iconRows.forEach { rowKeys ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            rowKeys.forEach { key ->
                                val selected = iconKey == key
                                Surface(
                                    onClick = { iconKey = key },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("cat_icon_$key"),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = LedgerDefaults.iconForKey(key),
                                            contentDescription = key,
                                            tint = if (selected) {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            modifier = Modifier.size(21.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onAdd(name.trim(), type, iconKey) },
                enabled = name.trim().isNotEmpty(),
            ) {
                Text(stringResource(R.string.action_add))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}

@Composable
private fun EditCategoryDialog(
    option: CategoryOption,
    onSave: (String, String) -> Unit,
    onReset: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    val isNameLocked = LedgerDefaults.isSystemLockedCategoryName(option.originalDefaultName ?: option.name)
    var name by remember(option) { mutableStateOf(option.name) }
    var iconKey by remember(option) { mutableStateOf(option.iconKey) }
    val iconRows = remember { LedgerDefaults.iconPickerKeys.chunked(5) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Kategoriyi Düzenle") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (!isNameLocked && it.length <= 40) name = it },
                    enabled = !isNameLocked,
                    label = { Text(stringResource(R.string.settings_category_name_hint)) },
                    supportingText = if (isNameLocked) {
                        { Text("Borsa ve borç takibi bu adla eşleştiği için yalnızca simge değiştirilebilir.") }
                    } else null,
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    iconRows.forEach { rowKeys ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            rowKeys.forEach { key ->
                                val selected = iconKey == key
                                Surface(
                                    onClick = { iconKey = key },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("edit_cat_icon_$key"),
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = LedgerDefaults.iconForKey(key),
                                            contentDescription = key,
                                            tint = if (selected) {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            modifier = Modifier.size(21.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                if (onReset != null) {
                    OutlinedButton(
                        onClick = onReset,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Varsayılan Ayarlara Döndür")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name.trim(), iconKey) },
                enabled = name.trim().isNotEmpty(),
                modifier = Modifier.testTag("save_edit_category_button"),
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategoryBudgetsDialog(
    categoryNames: List<String>,
    existingLimits: Map<String, Double>,
    currency: CurrencyOption,
    customCategories: List<CustomCategory>,
    onSave: (Map<String, Double>) -> Unit,
    onDismiss: () -> Unit,
) {
    var draftLimits by remember { mutableStateOf(existingLimits.filterValues { it > 0.0 }) }
    var selectedCategory by remember {
        mutableStateOf(categoryNames.firstOrNull().orEmpty())
    }
    var amountInput by remember(selectedCategory) {
        val current = draftLimits[selectedCategory]
        mutableStateOf(if (current != null && current > 0.0) current.toLong().toString() else "")
    }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Kategori Bütçe Limitleri") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 430.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Aylık harcama %80 ve %100 seviyesine ulaştığında özet ve analiz ekranında uyarı gösterilir.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    categoryNames.forEach { cat ->
                        val hasLimit = (draftLimits[cat] ?: 0.0) > 0.0
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = {
                                selectedCategory = cat
                                errorMsg = null
                            },
                            label = {
                                Text(if (hasLimit) "$cat •" else cat)
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = LedgerDefaults.iconForCategoryName(cat, customCategories),
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                            },
                            shape = RoundedCornerShape(10.dp),
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = amountInput,
                        onValueChange = {
                            amountInput = it
                            errorMsg = null
                        },
                        label = { Text("$selectedCategory limiti (${currency.symbol})") },
                        placeholder = { Text("0 = kaldır") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("category_budget_amount_input"),
                    )
                    Button(
                        onClick = {
                            val parsed = if (amountInput.isBlank()) 0.0 else parseLocalizedAmount(amountInput)
                            if (parsed == null || parsed < 0.0) {
                                errorMsg = "Geçerli bir tutar girin."
                            } else {
                                draftLimits = draftLimits.toMutableMap().apply {
                                    if (parsed == 0.0) remove(selectedCategory)
                                    else put(selectedCategory, parsed)
                                }
                                errorMsg = null
                            }
                        },
                        modifier = Modifier.testTag("category_budget_apply_button"),
                    ) {
                        Text("Uygula")
                    }
                }
                if (errorMsg != null) {
                    Text(
                        text = errorMsg!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = LedgerTheme.extended.expense,
                    )
                }

                if (draftLimits.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Tanımlı Limitler",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    draftLimits.entries.sortedBy { it.key }.forEach { (cat, limit) ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = LedgerDefaults.iconForCategoryName(cat, customCategories),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = cat,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = formatCurrency(limit, currency),
                                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                )
                                IconButton(
                                    onClick = {
                                        draftLimits = draftLimits.toMutableMap().apply { remove(cat) }
                                    },
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Limiti kaldır",
                                        tint = LedgerTheme.extended.expense,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val pendingParsed = if (amountInput.isBlank()) null else parseLocalizedAmount(amountInput)
                    val finalMap = draftLimits.toMutableMap()
                    if (selectedCategory.isNotBlank() && pendingParsed != null) {
                        if (pendingParsed <= 0.0) finalMap.remove(selectedCategory)
                        else finalMap[selectedCategory] = pendingParsed
                    }
                    onSave(finalMap.filterValues { it > 0.0 })
                },
                modifier = Modifier.testTag("category_budgets_save_button"),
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

@Composable
private fun CategoryOrderDialog(
    initialExpense: List<com.example.data.CategoryOption>,
    initialIncome: List<com.example.data.CategoryOption>,
    onSave: (expenseOrder: List<String>, incomeOrder: List<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    var activeType by remember { mutableStateOf(TransactionType.EXPENSE) }
    var expenseList by remember(initialExpense) { mutableStateOf(initialExpense) }
    var incomeList by remember(initialIncome) { mutableStateOf(initialIncome) }

    val currentList = if (activeType == TransactionType.EXPENSE) expenseList else incomeList

    fun updateCurrentList(updated: List<com.example.data.CategoryOption>) {
        if (activeType == TransactionType.EXPENSE) expenseList = updated else incomeList = updated
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Kategorileri Sırala") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(TransactionType.EXPENSE, TransactionType.INCOME).forEach { type ->
                        FilterChip(
                            selected = activeType == type,
                            onClick = { activeType = type },
                            label = { Text(type.label) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("category_order_tab_${type.name.lowercase()}"),
                        )
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    currentList.forEachIndexed { index, cat ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = LedgerDefaults.iconForKey(cat.iconKey),
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = cat.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.weight(1f),
                                )
                                IconButton(
                                    onClick = {
                                        if (index > 0) {
                                            val mutable = currentList.toMutableList()
                                            val item = mutable.removeAt(index)
                                            mutable.add(index - 1, item)
                                            updateCurrentList(mutable)
                                        }
                                    },
                                    enabled = index > 0,
                                    modifier = Modifier.testTag("cat_move_up_${activeType.name.lowercase()}_$index"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ArrowUpward,
                                        contentDescription = "${cat.name} yukarı taşı",
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        if (index < currentList.lastIndex) {
                                            val mutable = currentList.toMutableList()
                                            val item = mutable.removeAt(index)
                                            mutable.add(index + 1, item)
                                            updateCurrentList(mutable)
                                        }
                                    },
                                    enabled = index < currentList.lastIndex,
                                    modifier = Modifier.testTag("cat_move_down_${activeType.name.lowercase()}_$index"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ArrowDownward,
                                        contentDescription = "${cat.name} aşağı taşı",
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        expenseList.map { it.name },
                        incomeList.map { it.name },
                    )
                },
                modifier = Modifier.testTag("category_order_save_button"),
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

