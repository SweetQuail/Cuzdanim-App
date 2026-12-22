package com.example.ui.components

import android.app.DatePickerDialog
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AccountGroup
import com.example.data.AccountRecord
import com.example.data.CATEGORY_BIST_STOCK
import com.example.data.CategoryOption
import com.example.data.CurrencyOption
import com.example.data.PaymentMethod
import com.example.data.RecurrencePeriod
import com.example.data.RecurrenceUnit
import com.example.data.RecurringRuleRecord
import com.example.data.TransactionType
import com.example.ui.theme.LedgerTheme
import com.example.ui.theme.ledgerSwitchColors
import com.example.util.formatDateTime
import com.example.util.parseLocalizedAmount
import com.google.firebase.Timestamp
import java.util.Calendar
import java.util.Date

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RecurringRuleEditorDialog(
    rule: RecurringRuleRecord,
    accounts: List<AccountRecord>,
    expenseCategories: List<CategoryOption>,
    incomeCategories: List<CategoryOption>,
    onDismiss: () -> Unit,
    onSave: (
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
    ) -> Unit,
) {
    val context = LocalContext.current
    val extended = LedgerTheme.extended

    var type by remember(rule.id) {
        mutableStateOf(
            if (rule.parsedType == TransactionType.INCOME) TransactionType.INCOME else TransactionType.EXPENSE
        )
    }
    var merchant by remember(rule.id) { mutableStateOf(rule.merchant) }
    var amountRaw by remember(rule.id) {
        mutableStateOf(
            if (rule.amount % 1.0 == 0.0) rule.amount.toLong().toString() else rule.amount.toString()
        )
    }
    var currency by remember(rule.id) { mutableStateOf(rule.parsedCurrency) }
    var category by remember(rule.id) { mutableStateOf(rule.category) }

    val availableAccounts = remember(accounts) {
        accounts.filter { it.parsedGroup != AccountGroup.INVESTMENT }
    }
    var selectedAccountId by remember(rule.id) { mutableStateOf(rule.accountId) }
    var paymentMethod by remember(rule.id) { mutableStateOf(rule.paymentMethod) }

    var period by remember(rule.id) {
        mutableStateOf(
            rule.parsedPeriod.takeIf { it != RecurrencePeriod.NONE } ?: RecurrencePeriod.MONTHLY
        )
    }
    var customIntervalRaw by remember(rule.id) {
        mutableStateOf((rule.customIntervalValue ?: 1).coerceIn(1, 365).toString())
    }
    var customUnit by remember(rule.id) { mutableStateOf(rule.parsedCustomUnit) }
    var nextRunAtMillis by remember(rule.id) {
        mutableStateOf(rule.nextRunAt?.toDate()?.time ?: System.currentTimeMillis())
    }
    var note by remember(rule.id) { mutableStateOf(rule.note.orEmpty()) }
    var isActive by remember(rule.id) { mutableStateOf(rule.isActive) }
    var errorMsg by remember(rule.id) { mutableStateOf<String?>(null) }

    val categoriesForType = remember(type, expenseCategories, incomeCategories) {
        val raw = if (type == TransactionType.INCOME) incomeCategories else expenseCategories
        raw.filterNot { it.name.equals(CATEGORY_BIST_STOCK, ignoreCase = true) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Düzenli İşlemi Düzenle") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Tür", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = type == TransactionType.EXPENSE,
                        onClick = {
                            type = TransactionType.EXPENSE
                            if (expenseCategories.none { it.name == category }) {
                                category = expenseCategories.firstOrNull {
                                    !it.name.equals(CATEGORY_BIST_STOCK, ignoreCase = true)
                                }?.name ?: category
                            }
                        },
                        label = { Text(stringResource(R.string.label_expense)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = extended.expenseContainer,
                            selectedLabelColor = extended.onExpenseContainer,
                        ),
                        modifier = Modifier.testTag("recurring_edit_type_expense"),
                    )
                    FilterChip(
                        selected = type == TransactionType.INCOME,
                        onClick = {
                            type = TransactionType.INCOME
                            if (incomeCategories.none { it.name == category }) {
                                category = incomeCategories.firstOrNull {
                                    !it.name.equals(CATEGORY_BIST_STOCK, ignoreCase = true)
                                }?.name ?: category
                            }
                        },
                        label = { Text(stringResource(R.string.label_income)) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = extended.incomeContainer,
                            selectedLabelColor = extended.onIncomeContainer,
                        ),
                        modifier = Modifier.testTag("recurring_edit_type_income"),
                    )
                }

                OutlinedTextField(
                    value = merchant,
                    onValueChange = {
                        merchant = it.take(100)
                        errorMsg = null
                    },
                    label = {
                        Text(
                            if (type == TransactionType.INCOME) {
                                stringResource(R.string.entry_merchant_income_label)
                            } else {
                                stringResource(R.string.entry_merchant_expense_label)
                            }
                        )
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("recurring_edit_merchant_input"),
                )

                OutlinedTextField(
                    value = amountRaw,
                    onValueChange = {
                        amountRaw = it
                        errorMsg = null
                    },
                    label = { Text("Tutar (${currency.symbol})") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("recurring_edit_amount_input"),
                )

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CurrencyOption.entries.forEach { cur ->
                        FilterChip(
                            selected = currency == cur,
                            onClick = { currency = cur },
                            label = { Text("${cur.symbol} ${cur.code}") },
                            modifier = Modifier.testTag("recurring_edit_currency_${cur.code.lowercase()}"),
                        )
                    }
                }

                Text("Kategori", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    categoriesForType.forEach { opt ->
                        FilterChip(
                            selected = category == opt.name,
                            onClick = { category = opt.name },
                            label = { Text(opt.name) },
                        )
                    }
                }

                if (availableAccounts.isNotEmpty()) {
                    Text("Hesap / Ödeme Yöntemi", style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        availableAccounts.forEach { acc ->
                            FilterChip(
                                selected = selectedAccountId == acc.id,
                                onClick = {
                                    selectedAccountId = acc.id
                                    paymentMethod = acc.parsedGroup.toPaymentMethodLabel()
                                },
                                label = { Text(acc.name) },
                            )
                        }
                    }
                } else {
                    Text("Ödeme Yöntemi", style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        PaymentMethod.entries.forEach { method ->
                            FilterChip(
                                selected = paymentMethod.equals(method.label, ignoreCase = true),
                                onClick = {
                                    selectedAccountId = null
                                    paymentMethod = method.label
                                },
                                label = { Text(method.label) },
                            )
                        }
                    }
                }

                Text("Tekrarlama Sıklığı", style = MaterialTheme.typography.labelMedium)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    RecurrencePeriod.recurringPeriods.forEach { p ->
                        FilterChip(
                            selected = period == p,
                            onClick = { period = p },
                            label = { Text(p.label) },
                            modifier = Modifier.testTag("recurring_edit_period_${p.code.lowercase()}"),
                        )
                    }
                }

                if (period == RecurrencePeriod.CUSTOM) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = customIntervalRaw,
                            onValueChange = { raw ->
                                customIntervalRaw = raw.filter { it.isDigit() }.take(3)
                                errorMsg = null
                            },
                            label = { Text("Her") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.width(88.dp),
                        )
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            RecurrenceUnit.entries.forEach { unit ->
                                FilterChip(
                                    selected = customUnit == unit,
                                    onClick = { customUnit = unit },
                                    label = { Text(unit.label) },
                                )
                            }
                        }
                    }
                }

                Text("Sonraki İşlem Tarihi", style = MaterialTheme.typography.labelMedium)
                Surface(
                    onClick = {
                        val cal = Calendar.getInstance().apply { timeInMillis = nextRunAtMillis }
                        DatePickerDialog(
                            context,
                            { _, y, m, d ->
                                cal.set(y, m, d, 9, 0, 0)
                                cal.set(Calendar.MILLISECOND, 0)
                                nextRunAtMillis = cal.timeInMillis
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
                        .heightIn(min = 48.dp)
                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(12.dp))
                        .testTag("recurring_edit_date_button"),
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
                            text = formatDateTime(Timestamp(Date(nextRunAtMillis))).substringBefore(","),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(300) },
                    label = { Text("Not (isteğe bağlı)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            text = "Aktif",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            text = if (isActive) {
                                "Tarihi geldiğinde otomatik olarak işlenir."
                            } else {
                                "Duraklatıldı; tekrar açılana kadar işlenmez."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = isActive,
                        onCheckedChange = { isActive = it },
                        colors = ledgerSwitchColors(),
                        modifier = Modifier.testTag("recurring_edit_active_switch"),
                    )
                }

                if (errorMsg != null) {
                    Text(
                        text = errorMsg!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val trimmedMerchant = merchant.trim()
                    if (trimmedMerchant.isEmpty()) {
                        errorMsg = "Lütfen bir başlık veya yer adı girin."
                        return@Button
                    }
                    val parsedAmount = parseLocalizedAmount(amountRaw)
                    if (parsedAmount == null || parsedAmount <= 0.0 || parsedAmount > 100_000_000.0) {
                        errorMsg = "Geçerli bir tutar girin."
                        return@Button
                    }
                    val customVal = if (period == RecurrencePeriod.CUSTOM) {
                        val v = customIntervalRaw.toIntOrNull()
                        if (v == null || v !in 1..365) {
                            errorMsg = "Tekrar aralığı 1 ile 365 arasında olmalıdır."
                            return@Button
                        }
                        v
                    } else null
                    val selectedAcc = availableAccounts.firstOrNull { it.id == selectedAccountId }
                    val resolvedPaymentMethod = selectedAcc?.parsedGroup?.toPaymentMethodLabel()
                        ?: paymentMethod.ifBlank { PaymentMethod.OTHER.label }

                    onSave(
                        type,
                        parsedAmount,
                        currency,
                        category.ifBlank { categoriesForType.firstOrNull()?.name ?: "Diğer" },
                        trimmedMerchant,
                        resolvedPaymentMethod,
                        note.trim().takeIf { it.isNotEmpty() },
                        selectedAcc?.id,
                        selectedAcc?.name,
                        period,
                        nextRunAtMillis,
                        customVal,
                        if (period == RecurrencePeriod.CUSTOM) customUnit else null,
                        isActive,
                    )
                },
                modifier = Modifier.testTag("recurring_edit_save_button"),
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
