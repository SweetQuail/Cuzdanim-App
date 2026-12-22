package com.example.ui.components

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AccountGroup
import com.example.data.AccountRecord
import com.example.data.CurrencyOption
import com.example.ui.theme.ledgerSwitchColors
import com.example.util.parseLocalizedAmount

@Composable
fun AccountEditorDialog(
    initialGroup: AccountGroup,
    existingAccount: AccountRecord?,
    defaultCurrency: CurrencyOption,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        group: AccountGroup,
        initialBalance: Double,
        currency: CurrencyOption,
        statementDay: Int?,
        dueDay: Int?,
        allowNegativeBalance: Boolean,
    ) -> Unit,
) {
    var name by remember { mutableStateOf(existingAccount?.name ?: "") }
    var group by remember { mutableStateOf(initialGroup) }
    var balanceRaw by remember {
        mutableStateOf(
            existingAccount?.let {
                if (it.initialBalance == 0.0) "" else it.initialBalance.toString()
            } ?: ""
        )
    }
    var currency by remember { mutableStateOf(existingAccount?.parsedCurrency ?: defaultCurrency) }
    var statementDayRaw by remember { mutableStateOf(existingAccount?.statementDay?.toString().orEmpty()) }
    var dueDayRaw by remember { mutableStateOf(existingAccount?.dueDay?.toString().orEmpty()) }
    var allowNegativeBalance by remember { mutableStateOf(existingAccount?.allowNegativeBalance ?: false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existingAccount == null) "Hesap Ekle" else "Hesabı Düzenle") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Hesap Grubu", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    AccountGroup.managementGroups.forEach { g ->
                        FilterChip(
                            selected = group == g,
                            onClick = { group = g },
                            label = { Text(g.shortLabel) },
                            modifier = Modifier.testTag("account_dialog_group_${g.name.lowercase()}"),
                        )
                    }
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        errorMsg = null
                    },
                    label = { Text("Hesap Adı") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("account_dialog_name_input"),
                )
                OutlinedTextField(
                    value = balanceRaw,
                    onValueChange = {
                        balanceRaw = it
                        errorMsg = null
                    },
                    label = { Text("Başlangıç Bakiyesi") },
                    placeholder = { Text("0") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("account_dialog_balance_input"),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CurrencyOption.entries.forEach { cur ->
                        FilterChip(
                            selected = currency == cur,
                            onClick = { currency = cur },
                            label = { Text("${cur.symbol} ${cur.code}") },
                            modifier = Modifier.testTag("account_dialog_currency_${cur.code.lowercase()}"),
                        )
                    }
                }
                if (group != AccountGroup.INVESTMENT) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                            Text(
                                text = "Eksiye düşebilir mi?",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                            )
                            Text(
                                text = if (allowNegativeBalance) {
                                    "Bakiye yetersiz olsa da harcama veya transfer yapılabilir."
                                } else {
                                    "Bakiye yetersizse harcama veya transfer engellenir."
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = allowNegativeBalance,
                            onCheckedChange = { allowNegativeBalance = it },
                            colors = ledgerSwitchColors(),
                            modifier = Modifier.testTag("account_dialog_allow_negative_switch"),
                        )
                    }
                }
                if (group == AccountGroup.CREDIT_CARD) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = statementDayRaw,
                            onValueChange = { raw ->
                                statementDayRaw = raw.filter { it.isDigit() }.take(2)
                                errorMsg = null
                            },
                            label = { Text("Ekstre Kesim") },
                            placeholder = { Text("1-31") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("account_dialog_statement_day_input"),
                        )
                        OutlinedTextField(
                            value = dueDayRaw,
                            onValueChange = { raw ->
                                dueDayRaw = raw.filter { it.isDigit() }.take(2)
                                errorMsg = null
                            },
                            label = { Text("Son Ödeme") },
                            placeholder = { Text("1-31") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("account_dialog_due_day_input"),
                        )
                    }
                    Text(
                        text = "Son ödeme gününden 1 gün önce hatırlatma gönderilir.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                    val trimmed = name.trim()
                    if (trimmed.isEmpty()) {
                        errorMsg = "Lütfen bir hesap adı girin."
                        return@Button
                    }
                    val parsedBalance = if (balanceRaw.isBlank()) 0.0 else parseLocalizedAmount(balanceRaw)
                    if (parsedBalance == null) {
                        errorMsg = "Geçerli bir bakiye tutarı girin."
                        return@Button
                    }
                    val statementDay = if (group == AccountGroup.CREDIT_CARD && statementDayRaw.isNotBlank()) {
                        val d = statementDayRaw.toIntOrNull()
                        if (d == null || d !in 1..31) {
                            errorMsg = "Ekstre kesim günü 1 ile 31 arasında olmalıdır."
                            return@Button
                        }
                        d
                    } else null
                    val dueDay = if (group == AccountGroup.CREDIT_CARD && dueDayRaw.isNotBlank()) {
                        val d = dueDayRaw.toIntOrNull()
                        if (d == null || d !in 1..31) {
                            errorMsg = "Son ödeme günü 1 ile 31 arasında olmalıdır."
                            return@Button
                        }
                        d
                    } else null
                    val resolvedAllowNegative = if (group == AccountGroup.INVESTMENT) false else allowNegativeBalance
                    onSave(trimmed, group, parsedBalance, currency, statementDay, dueDay, resolvedAllowNegative)
                },
                modifier = Modifier.testTag("account_dialog_save_button"),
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
