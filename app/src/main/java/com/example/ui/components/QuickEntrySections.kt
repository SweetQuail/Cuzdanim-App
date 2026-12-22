package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AccountGroup
import com.example.data.AccountRecord
import com.example.data.BistHoldingPosition
import com.example.data.BistSettlementMode
import com.example.data.CurrencyOption
import com.example.data.LedgerDefaults
import com.example.data.addBusinessDaysMillis
import com.example.ui.theme.LedgerTheme
import com.example.util.CalculatorEvaluator
import com.example.util.formatCurrency
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class NumericFieldTarget(val label: String) {
    AMOUNT("Tutar"),
    EFT_COMMISSION("Havale / EFT Komisyonu (₺)"),
    BIST_QTY("Adet (Lot)"),
    BIST_PRICE("Birim Fiyat (₺)"),
    BIST_COMMISSION("Komisyon (₺)"),
}

@Composable
fun CompactAccountPickerSection(
    title: String,
    accounts: List<AccountRecord>,
    selectedAccountId: String?,
    selectedGroup: AccountGroup,
    onSelectGroup: (AccountGroup) -> Unit,
    onSelectAccount: (AccountRecord?) -> Unit,
    allowNone: Boolean = true,
    availableGroups: List<AccountGroup> = AccountGroup.entries,
    defaultCurrency: CurrencyOption = CurrencyOption.TRY,
    onQuickCreateAccount: ((name: String, group: AccountGroup, initialBalance: Double, currency: CurrencyOption, statementDay: Int?, dueDay: Int?, allowNegativeBalance: Boolean, onCreated: (AccountRecord) -> Unit) -> Unit)? = null,
    testTagPrefix: String = "account_picker",
    modifier: Modifier = Modifier,
) {
    var showAccountDialog by remember { mutableStateOf(false) }
    var showCreateAccountDialog by remember { mutableStateOf(false) }

    val selectedAccount = remember(accounts, selectedAccountId) {
        accounts.firstOrNull { it.id == selectedAccountId }
    }
    val accountsInGroup = remember(accounts, selectedGroup) {
        accounts.filter { it.parsedGroup == selectedGroup }
    }
    val isBistPortfolioMode = selectedGroup == AccountGroup.INVESTMENT && selectedAccount == null
    val displayBorsaAccount = remember(accountsInGroup, selectedGroup) {
        if (selectedGroup == AccountGroup.INVESTMENT && accountsInGroup.size == 1) {
            accountsInGroup.first()
        } else null
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            availableGroups.forEach { group ->
                FilterChip(
                    selected = selectedGroup == group,
                    onClick = {
                        onSelectGroup(group)
                        val groupAccounts = accounts.filter { it.parsedGroup == group }
                        if (groupAccounts.size == 1) {
                            onSelectAccount(groupAccounts.first())
                        }
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = group.icon,
                            contentDescription = null,
                            modifier = Modifier.size(15.dp),
                        )
                    },
                    label = { Text(group.entryLabel) },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("${testTagPrefix}_group_${group.name.lowercase()}"),
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Surface(
            onClick = { showAccountDialog = true },
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                .testTag("${testTagPrefix}_selector"),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = when {
                            selectedAccount != null -> selectedAccount.parsedGroup.icon
                            isBistPortfolioMode -> AccountGroup.INVESTMENT.icon
                            else -> Icons.Rounded.AccountBalanceWallet
                        },
                        contentDescription = null,
                        tint = if (selectedAccount != null || isBistPortfolioMode) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = when {
                            selectedAccount != null -> "${selectedAccount.name} (${selectedAccount.parsedGroup.shortLabel})"
                            displayBorsaAccount != null -> "${displayBorsaAccount.name} (${AccountGroup.INVESTMENT.shortLabel})"
                            isBistPortfolioMode -> "Borsa Hesabı"
                            accountsInGroup.isNotEmpty() -> "${selectedGroup.shortLabel} hesabı seç…"
                            accounts.isNotEmpty() -> "Hesap seç…"
                            else -> "Henüz hesap eklenmedi"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (selectedAccount != null || isBistPortfolioMode) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (selectedAccount != null || isBistPortfolioMode) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }

    if (showAccountDialog) {
        val investmentAccounts = remember(accounts) {
            accounts.filter { it.parsedGroup == AccountGroup.INVESTMENT }
        }
        val visibleAccounts = remember(accounts) {
            accounts.filter { it.parsedGroup != AccountGroup.INVESTMENT }
        }
        val candidateList = if (selectedGroup == AccountGroup.INVESTMENT) {
            investmentAccounts
        } else if (accountsInGroup.isNotEmpty()) {
            accountsInGroup
        } else {
            visibleAccounts
        }
        AlertDialog(
            onDismissRequest = { showAccountDialog = false },
            title = { Text(title) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (selectedGroup == AccountGroup.INVESTMENT) {
                        if (allowNone && investmentAccounts.isEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        onSelectAccount(null)
                                        showAccountDialog = false
                                    }
                                    .padding(horizontal = 8.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(
                                    selected = selectedAccountId == null,
                                    onClick = {
                                        onSelectAccount(null)
                                        showAccountDialog = false
                                    },
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Borsa Hesabı",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                    Text(
                                        text = "Hisse alış/satış ve satılan nakit bakiyesi burada takip edilir.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        } else if (investmentAccounts.isEmpty()) {
                            Text(
                                text = "Borsa Hesabı hazırlanıyor…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else if (visibleAccounts.isEmpty()) {
                        Text(
                            text = "Henüz tanımlı hesap yok. Aşağıdaki tuştan hemen yeni bir hesap ekleyebilirsiniz.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        if (accountsInGroup.isEmpty()) {
                            Text(
                                text = "${selectedGroup.label} grubunda hesap bulunamadı. Diğer hesaplarınız:",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (allowNone) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable {
                                        onSelectAccount(null)
                                        showAccountDialog = false
                                    }
                                    .padding(horizontal = 8.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(
                                    selected = selectedAccountId == null,
                                    onClick = {
                                        onSelectAccount(null)
                                        showAccountDialog = false
                                    },
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Hesap seçimsiz kaydet",
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                        }
                    }
                    candidateList.forEach { acc ->
                        val isSelected = acc.id == selectedAccountId
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    onSelectAccount(acc)
                                    showAccountDialog = false
                                }
                                .padding(horizontal = 8.dp, vertical = 10.dp)
                                .testTag("${testTagPrefix}_option_${acc.id}"),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = isSelected,
                                onClick = {
                                    onSelectAccount(acc)
                                    showAccountDialog = false
                                },
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = acc.name,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                )
                                Text(
                                    text = "${acc.parsedGroup.label} • ${acc.parsedCurrency.code}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    if (onQuickCreateAccount != null) {
                        Spacer(modifier = Modifier.height(6.dp))
                        OutlinedButton(
                            onClick = {
                                showAccountDialog = false
                                showCreateAccountDialog = true
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("${testTagPrefix}_quick_add_account"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Yeni Hesap Ekle")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAccountDialog = false }) {
                    Text(stringResource(R.string.action_close))
                }
            },
        )
    }

    if (showCreateAccountDialog && onQuickCreateAccount != null) {
        AccountEditorDialog(
            initialGroup = selectedGroup,
            existingAccount = null,
            defaultCurrency = defaultCurrency,
            onDismiss = { showCreateAccountDialog = false },
            onSave = { name, group, initialBalance, currency, statementDay, dueDay, allowNegativeBalance ->
                showCreateAccountDialog = false
                onQuickCreateAccount(name, group, initialBalance, currency, statementDay, dueDay, allowNegativeBalance) { created ->
                    onSelectGroup(created.parsedGroup)
                    onSelectAccount(created)
                }
            },
        )
    }
}

@Composable
fun ReceiptScannerCard(
    isScanning: Boolean,
    scanError: String?,
    onTakePhoto: () -> Unit,
    onPickGallery: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .border(
                1.dp,
                MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                RoundedCornerShape(16.dp),
            ),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.DocumentScanner,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = stringResource(R.string.action_scan_receipt),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            if (isScanning) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.5.dp,
                    )
                    Text(
                        text = stringResource(R.string.entry_scanning_receipt),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = onTakePhoto,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("scan_camera_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CameraAlt,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Kamera",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                    OutlinedButton(
                        onClick = onPickGallery,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("scan_gallery_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PhotoLibrary,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Galeri",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
            if (!scanError.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = scanError,
                    style = MaterialTheme.typography.bodySmall,
                    color = LedgerTheme.extended.expense,
                )
            }
        }
    }
}

@Composable
fun CustomNumericFieldBox(
    label: String,
    value: String,
    placeholder: String = "0,00",
    prefix: String? = null,
    suffix: String? = null,
    isFocused: Boolean,
    isError: Boolean = false,
    accentColor: Color,
    isLarge: Boolean = false,
    supportingText: @Composable (() -> Unit)? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val borderColor = when {
        isError -> LedgerTheme.extended.expense
        isFocused -> accentColor
        else -> MaterialTheme.colorScheme.outline
    }
    val borderWidth = if (isFocused || isError) 2.dp else 1.dp

    Column(modifier = modifier) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .border(borderWidth, borderColor, RoundedCornerShape(14.dp))
                .clickable(onClick = onClick),
            shape = RoundedCornerShape(14.dp),
            color = if (isFocused) accentColor.copy(alpha = 0.06f) else MaterialTheme.colorScheme.surface,
        ) {
            Column(
                modifier = Modifier.padding(
                    horizontal = 14.dp,
                    vertical = if (isLarge) 12.dp else 10.dp,
                ),
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isFocused) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.SemiBold,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (!prefix.isNullOrEmpty()) {
                        Text(
                            text = prefix,
                            style = if (isLarge) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleMedium,
                            color = accentColor,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Text(
                        text = value.ifEmpty { placeholder },
                        style = (if (isLarge) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleMedium).copy(
                            fontFeatureSettings = "tnum"
                        ),
                        color = if (value.isEmpty()) {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                        } else if (isLarge) {
                            accentColor
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        fontWeight = if (isLarge) FontWeight.Bold else FontWeight.SemiBold,
                        maxLines = 1,
                    )
                    if (!suffix.isNullOrEmpty()) {
                        Text(
                            text = suffix,
                            style = if (isLarge) MaterialTheme.typography.headlineMedium else MaterialTheme.typography.titleMedium,
                            color = accentColor,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
        if (supportingText != null) {
            Box(modifier = Modifier.padding(start = 12.dp, top = 4.dp)) {
                supportingText()
            }
        }
    }
}

@Composable
fun AppNumericKeypadPanel(
    targetLabel: String,
    currentValue: String,
    showCalculatorOps: Boolean,
    accentColor: Color,
    onToggleCalculatorOps: () -> Unit,
    onValueChange: (String) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val hasOperator = currentValue.any { it in listOf('+', '−', '×', '÷', '-', '*', '/') }
    val evaluated = if (hasOperator) CalculatorEvaluator.evaluate(currentValue) else null

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp)),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Keypad Header with integrated Hesap Makinesi switch & Done button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = targetLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.SemiBold,
                    )
                    if (evaluated != null) {
                        Text(
                            text = "= ${CalculatorEvaluator.formatResult(evaluated)}",
                            style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                            color = accentColor,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }

                FilterChip(
                    selected = showCalculatorOps || hasOperator,
                    onClick = onToggleCalculatorOps,
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Calculate,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    label = { Text("Hesapla") },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("keypad_calc_toggle"),
                )

                Spacer(modifier = Modifier.width(6.dp))

                Surface(
                    onClick = {
                        if (hasOperator && evaluated != null && evaluated >= 0.0) {
                            onValueChange(CalculatorEvaluator.formatResult(evaluated))
                        }
                        onDone()
                    },
                    shape = RoundedCornerShape(10.dp),
                    color = accentColor,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("keypad_done_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Tamam",
                            tint = Color.White,
                            modifier = Modifier.size(17.dp),
                        )
                        Text(
                            text = "Tamam",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }

            // Calculator operator row accessed directly inside the keyboard
            AnimatedVisibility(visible = showCalculatorOps || hasOperator) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    listOf("+", "−", "×", "÷").forEach { op ->
                        CalcKeyButton(
                            label = op,
                            bgColor = accentColor.copy(alpha = 0.14f),
                            fgColor = accentColor,
                            onClick = {
                                val next = appendKeypadToken(currentValue, op)
                                onValueChange(next)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("calc_key_$op"),
                        )
                    }
                    CalcKeyButton(
                        label = "=",
                        bgColor = accentColor,
                        fgColor = Color.White,
                        onClick = {
                            val res = CalculatorEvaluator.evaluate(currentValue)
                            if (res != null && res >= 0.0) {
                                onValueChange(CalculatorEvaluator.formatResult(res))
                            }
                        },
                        modifier = Modifier
                            .weight(1.1f)
                            .testTag("calc_key_equals"),
                    )
                }
            }

            // Standard numeric pad rows
            val rows = listOf(
                listOf("7", "8", "9"),
                listOf("4", "5", "6"),
                listOf("1", "2", "3"),
            )
            rows.forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    row.forEach { digit ->
                        CalcKeyButton(
                            label = digit,
                            bgColor = MaterialTheme.colorScheme.surface,
                            fgColor = MaterialTheme.colorScheme.onSurface,
                            onClick = { onValueChange(appendKeypadToken(currentValue, digit)) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("keypad_key_$digit"),
                        )
                    }
                }
            }

            // Bottom row: C, 0, ',', Backspace
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                CalcKeyButton(
                    label = "C",
                    bgColor = LedgerTheme.extended.expenseContainer,
                    fgColor = LedgerTheme.extended.expense,
                    onClick = { onValueChange("") },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("keypad_key_clear"),
                )
                CalcKeyButton(
                    label = "0",
                    bgColor = MaterialTheme.colorScheme.surface,
                    fgColor = MaterialTheme.colorScheme.onSurface,
                    onClick = { onValueChange(appendKeypadToken(currentValue, "0")) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("keypad_key_0"),
                )
                CalcKeyButton(
                    label = ",",
                    bgColor = MaterialTheme.colorScheme.surface,
                    fgColor = MaterialTheme.colorScheme.onSurface,
                    onClick = { onValueChange(appendKeypadToken(currentValue, ",")) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("keypad_key_comma"),
                )
                Surface(
                    onClick = {
                        if (currentValue.isNotEmpty()) {
                            onValueChange(currentValue.dropLast(1))
                        }
                    },
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("keypad_key_backspace"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Backspace,
                            contentDescription = "Sil",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}

private fun appendKeypadToken(current: String, token: String): String {
    val ops = setOf('+', '−', '×', '÷')
    if (token.length == 1 && token[0] in ops) {
        if (current.isEmpty()) return current
        return if (current.last() in ops) current.dropLast(1) + token else current + token
    }
    if (token == ",") {
        val lastSegment = current.split('+', '−', '×', '÷').lastOrNull().orEmpty()
        if (lastSegment.contains(',')) return current
        return if (lastSegment.isEmpty()) current + "0," else current + ","
    }
    if (current.length >= 24) return current
    return current + token
}

@Composable
private fun CalcKeyButton(
    label: String,
    bgColor: Color,
    fgColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = bgColor,
        modifier = modifier.height(48.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                color = fgColor,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
fun BistStockSection(
    ticker: String,
    quantityText: String,
    unitPriceText: String,
    commissionText: String,
    activeNumericField: NumericFieldTarget?,
    accentColor: Color,
    isFetchingPrice: Boolean,
    bistError: String?,
    lotError: String? = null,
    computedTotalTry: Double?,
    isSale: Boolean = false,
    sellableHoldings: List<BistHoldingPosition> = emptyList(),
    sellAvailabilityByTicker: Map<String, com.example.data.BistSellAvailability> = emptyMap(),
    borsaCashBalanceTry: Double = 0.0,
    pendingSettlementTry: Double = 0.0,
    settlementMode: BistSettlementMode = BistSettlementMode.T_PLUS_2,
    transactionDateMillis: Long = System.currentTimeMillis(),
    fundingAccounts: List<AccountRecord> = emptyList(),
    selectedFundingAccountId: String? = null,
    buyShortfallTry: Double = 0.0,
    fundingError: String? = null,
    showInlineFunding: Boolean = false,
    onTickerChange: (String) -> Unit,
    onSelectHolding: (BistHoldingPosition) -> Unit = {},
    onSettlementModeChange: (BistSettlementMode) -> Unit = {},
    onSelectFundingAccount: (AccountRecord) -> Unit = {},
    onFocusField: (NumericFieldTarget) -> Unit,
    onFetchPrice: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tr = remember { Locale("tr", "TR") }
    val selectedDateShort = remember(transactionDateMillis, tr) {
        SimpleDateFormat("d MMM", tr).format(Date(transactionDateMillis))
    }
    val selectedHolding = remember(sellableHoldings, ticker) {
        sellableHoldings.firstOrNull { it.ticker.equals(ticker, ignoreCase = true) }
    }
    val selectedAvailability = remember(sellAvailabilityByTicker, ticker) {
        sellAvailabilityByTicker[ticker.trim().uppercase()]
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .border(
                1.dp,
                MaterialTheme.colorScheme.primary.copy(alpha = 0.28f),
                RoundedCornerShape(16.dp),
            ),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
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
                        imageVector = Icons.Rounded.TrendingUp,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = if (isSale) "Portföyümden Hisse Sat" else stringResource(R.string.bist_section_title),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    if (borsaCashBalanceTry > 0.01) {
                        Text(
                            text = "Nakit: ${formatCurrency(borsaCashBalanceTry, CurrencyOption.TRY)}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                    if (pendingSettlementTry > 0.01) {
                        Text(
                            text = "Takas (T+2): ${formatCurrency(pendingSettlementTry, CurrencyOption.TRY)}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                            color = LedgerTheme.extended.transfer,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }

            if (isSale) {
                // Strictly restrict selling to owned portfolio holdings — NO free-text ticker input
                if (sellableHoldings.isEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = LedgerTheme.extended.expenseContainer.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "Portföyünüzde satabileceğiniz hisse senedi bulunmuyor. Önce gider bölümünden hisse alımı ekleyin.",
                            style = MaterialTheme.typography.bodySmall,
                            color = LedgerTheme.extended.onExpenseContainer,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                } else {
                    Text(
                        text = "Satmak istediğiniz hisseyi portföyünüzden seçin:",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        sellableHoldings.forEach { holding ->
                            val isSelected = holding.ticker.equals(ticker, ignoreCase = true)
                            val availability = sellAvailabilityByTicker[holding.ticker.trim().uppercase()]
                            val dateMaxLots = availability?.maxSellableLots ?: holding.totalLots
                            val isDateRestricted = availability != null &&
                                kotlin.math.abs(availability.maxSellableLots - holding.totalLots) > 1e-6
                            val isZeroOnDate = availability != null && availability.maxSellableLots <= 1e-6
                            val lotLabel = if (holding.totalLots % 1.0 == 0.0) {
                                "${holding.totalLots.toLong()} lot"
                            } else {
                                "${String.format(tr, "%.2f", holding.totalLots)} lot"
                            }
                            val dateLotLabel = if (dateMaxLots % 1.0 == 0.0) {
                                "${dateMaxLots.toLong()} lot"
                            } else {
                                "${String.format(tr, "%.2f", dateMaxLots)} lot"
                            }
                            Surface(
                                onClick = { onSelectHolding(holding) },
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) {
                                    accentColor.copy(alpha = 0.14f)
                                } else {
                                    MaterialTheme.colorScheme.surface
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(
                                        width = if (isSelected) 1.5.dp else 1.dp,
                                        color = when {
                                            isSelected && isZeroOnDate -> LedgerTheme.extended.expense
                                            isSelected -> accentColor
                                            else -> MaterialTheme.colorScheme.outlineVariant
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                    )
                                    .testTag("bist_sell_holding_${holding.ticker}"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        RadioButton(
                                            selected = isSelected,
                                            onClick = { onSelectHolding(holding) },
                                        )
                                        Column {
                                            Text(
                                                text = "${holding.ticker} • $lotLabel",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isSelected) accentColor else MaterialTheme.colorScheme.onSurface,
                                            )
                                            Text(
                                                text = if (isDateRestricted) {
                                                    "$selectedDateShort tarihinde satılabilir: $dateLotLabel"
                                                } else {
                                                    "Ort. maliyet: ${formatCurrency(holding.avgCostPerLotTry, CurrencyOption.TRY)}"
                                                },
                                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                                color = if (isZeroOnDate) {
                                                    LedgerTheme.extended.expense
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant
                                                },
                                                fontWeight = if (isDateRestricted) FontWeight.SemiBold else FontWeight.Normal,
                                            )
                                        }
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = formatCurrency(holding.currentUnitPriceTry, CurrencyOption.TRY),
                                            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        Text(
                                            text = "güncel",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (selectedHolding != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                        ) {
                            OutlinedIconButton(
                                onClick = onFetchPrice,
                                enabled = !isFetchingPrice && ticker.isNotBlank(),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("bist_fetch_price_button"),
                            ) {
                                if (isFetchingPrice) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = stringResource(R.string.cd_fetch_bist_price),
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                // Buy mode: popular BIST chips + free-text ticker input
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    LedgerDefaults.popularBistTickers.take(12).forEach { code ->
                        FilterChip(
                            selected = ticker.equals(code, ignoreCase = true),
                            onClick = { onTickerChange(code) },
                            label = { Text(code) },
                            shape = RoundedCornerShape(10.dp),
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = ticker,
                        onValueChange = { if (it.length <= 15) onTickerChange(it.uppercase()) },
                        label = { Text(stringResource(R.string.bist_ticker_label)) },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("bist_ticker_input"),
                    )
                    OutlinedIconButton(
                        onClick = onFetchPrice,
                        enabled = !isFetchingPrice && ticker.isNotBlank(),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .size(54.dp)
                            .testTag("bist_fetch_price_button"),
                    ) {
                        if (isFetchingPrice) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = stringResource(R.string.cd_fetch_bist_price),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }

            if (!isSale || sellableHoldings.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    CustomNumericFieldBox(
                        label = if (isSale && selectedHolding != null) {
                            val maxLots = selectedAvailability?.maxSellableLots ?: selectedHolding.totalLots
                            val maxStr = if (maxLots % 1.0 == 0.0) {
                                maxLots.toLong().toString()
                            } else {
                                String.format(tr, "%.2f", maxLots)
                            }
                            if (selectedAvailability != null && kotlin.math.abs(maxLots - selectedHolding.totalLots) > 1e-6) {
                                "Lot ($selectedDateShort maks $maxStr)"
                            } else {
                                "Lot (Maks $maxStr)"
                            }
                        } else {
                            stringResource(R.string.bist_quantity_label)
                        },
                        value = quantityText,
                        placeholder = "0",
                        isFocused = activeNumericField == NumericFieldTarget.BIST_QTY,
                        isError = lotError != null,
                        accentColor = accentColor,
                        onClick = { onFocusField(NumericFieldTarget.BIST_QTY) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("bist_quantity_input"),
                    )
                    CustomNumericFieldBox(
                        label = stringResource(R.string.bist_unit_price_label),
                        value = unitPriceText,
                        placeholder = "0,00",
                        suffix = " ₺",
                        isFocused = activeNumericField == NumericFieldTarget.BIST_PRICE,
                        accentColor = accentColor,
                        onClick = { onFocusField(NumericFieldTarget.BIST_PRICE) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("bist_unit_price_input"),
                    )
                }

                if (!lotError.isNullOrBlank()) {
                    Text(
                        text = lotError,
                        style = MaterialTheme.typography.bodySmall,
                        color = LedgerTheme.extended.expense,
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                CustomNumericFieldBox(
                    label = stringResource(R.string.bist_commission_label),
                    value = commissionText,
                    placeholder = "0,00",
                    suffix = " ₺",
                    isFocused = activeNumericField == NumericFieldTarget.BIST_COMMISSION,
                    accentColor = accentColor,
                    onClick = { onFocusField(NumericFieldTarget.BIST_COMMISSION) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("bist_commission_input"),
                )

                if (computedTotalTry != null && computedTotalTry > 0.0) {
                    val summaryPrefix = if (isSale) {
                        "Borsa Nakit Bakiyesine Geçecek Net Tutar:"
                    } else {
                        "Hesaplanan Toplam (Komisyon Dahil):"
                    }
                    Text(
                        text = "$summaryPrefix ${formatCurrency(computedTotalTry, CurrencyOption.TRY)}",
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                    )
                }

                // T+2 Settlement (Valör) Selector on Sell
                if (isSale) {
                    val tPlus2Millis = remember(transactionDateMillis) {
                        addBusinessDaysMillis(transactionDateMillis, 2)
                    }
                    val dateFmt = remember(tr) { SimpleDateFormat("d MMM EEEE", tr) }
                    val tPlus2Label = remember(tPlus2Millis, dateFmt) { dateFmt.format(Date(tPlus2Millis)) }
                    val tPlus2AlreadyPassed = tPlus2Millis <= System.currentTimeMillis()

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Hesaba Ne Zaman Geçsin?",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            BistSettlementMode.entries.forEach { mode ->
                                val isSelected = settlementMode == mode
                                Surface(
                                    onClick = { onSettlementModeChange(mode) },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isSelected) {
                                        accentColor.copy(alpha = 0.14f)
                                    } else {
                                        MaterialTheme.colorScheme.surface
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .border(
                                            width = if (isSelected) 1.5.dp else 1.dp,
                                            color = if (isSelected) accentColor else MaterialTheme.colorScheme.outlineVariant,
                                            shape = RoundedCornerShape(12.dp),
                                        )
                                        .testTag("bist_settlement_${mode.name.lowercase()}"),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                    ) {
                                        Text(
                                            text = mode.label,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (isSelected) accentColor else MaterialTheme.colorScheme.onSurface,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            maxLines = 1,
                                        )
                                        Text(
                                            text = if (mode == BistSettlementMode.IMMEDIATE) {
                                                "Aynı gün kullanılabilir"
                                            } else {
                                                tPlus2Label
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                        if (settlementMode == BistSettlementMode.T_PLUS_2 && tPlus2AlreadyPassed) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = LedgerTheme.extended.incomeContainer.copy(alpha = 0.65f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = "Geçmiş tarihli satış: Takas tarihi ($tPlus2Label) geçtiği için tutar doğrudan bakiyeye eklenir.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = LedgerTheme.extended.onIncomeContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                )
                            }
                        } else if (settlementMode == BistSettlementMode.T_PLUS_2) {
                            Text(
                                text = "Tutar $tPlus2Label gününe kadar 'Takas Bekleyen' olarak görünür; o gün geldiğinde kullanılabilir nakit ve net bakiyeye eklenir.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                // Buy shortfall funding account picker (optional inline; moved below keypad by default)
                if (showInlineFunding && !isSale && buyShortfallTry > 0.01) {
                    BistFundingPickerField(
                        buyShortfallTry = buyShortfallTry,
                        borsaCashBalanceTry = borsaCashBalanceTry,
                        computedTotalTry = computedTotalTry ?: 0.0,
                        fundingAccounts = fundingAccounts,
                        selectedFundingAccountId = selectedFundingAccountId,
                        fundingError = fundingError,
                        onSelectFundingAccount = onSelectFundingAccount,
                    )
                }
            }

            if (!bistError.isNullOrBlank()) {
                Text(
                    text = bistError,
                    style = MaterialTheme.typography.bodySmall,
                    color = LedgerTheme.extended.expense,
                )
            }
        }
    }
}

@Composable
fun BistFundingPickerField(
    buyShortfallTry: Double,
    borsaCashBalanceTry: Double,
    computedTotalTry: Double,
    fundingAccounts: List<AccountRecord>,
    selectedFundingAccountId: String?,
    fundingError: String?,
    onSelectFundingAccount: (AccountRecord) -> Unit,
    accountBalances: Map<String, Double> = emptyMap(),
    testTagPrefix: String = "bist_funding",
    modifier: Modifier = Modifier,
) {
    var showDialog by remember { mutableStateOf(false) }
    val selectedAcc = remember(fundingAccounts, selectedFundingAccountId) {
        fundingAccounts.firstOrNull { it.id == selectedFundingAccountId }
    }
    val usedFromBorsa = borsaCashBalanceTry.coerceAtLeast(0.0).coerceAtMost(computedTotalTry.coerceAtLeast(0.0))

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier
            .fillMaxWidth()
            .border(
                width = if (fundingError != null) 1.5.dp else 1.dp,
                color = if (fundingError != null) LedgerTheme.extended.expense else MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                shape = RoundedCornerShape(14.dp),
            )
            .testTag("${testTagPrefix}_section"),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "Yetersiz Borsa Bakiyesi — Kalan Tutar Aktarımı",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = if (usedFromBorsa > 0.01) {
                    "Borsa nakit: ${formatCurrency(usedFromBorsa, CurrencyOption.TRY)} kullanılacak • Kalan eksik: ${formatCurrency(buyShortfallTry, CurrencyOption.TRY)}"
                } else {
                    "Borsa nakit bakiyesi yok • Tamamı (${formatCurrency(buyShortfallTry, CurrencyOption.TRY)}) seçeceğiniz hesaptan aktarılacak"
                },
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (fundingAccounts.isEmpty()) {
                Text(
                    text = "Önce Hesaplar sekmesinden bir banka/nakit hesabı oluşturun.",
                    style = MaterialTheme.typography.bodySmall,
                    color = LedgerTheme.extended.expense,
                )
            } else {
                Surface(
                    onClick = { showDialog = true },
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            width = if (fundingError != null) 1.5.dp else 1.dp,
                            color = if (fundingError != null) LedgerTheme.extended.expense else MaterialTheme.colorScheme.outlineVariant,
                            shape = RoundedCornerShape(14.dp),
                        )
                        .testTag("${testTagPrefix}_selector"),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = selectedAcc?.parsedGroup?.icon ?: Icons.Rounded.AccountBalanceWallet,
                                contentDescription = null,
                                tint = if (selectedAcc != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                            Text(
                                text = selectedAcc?.let { "${it.name} (${it.parsedGroup.shortLabel})" }
                                    ?: "Kalan ${formatCurrency(buyShortfallTry, CurrencyOption.TRY)} için hesap seç…",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (selectedAcc != null) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (selectedAcc != null) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
            if (!fundingError.isNullOrBlank()) {
                Text(
                    text = fundingError,
                    style = MaterialTheme.typography.bodySmall,
                    color = LedgerTheme.extended.expense,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }

    if (showDialog) {
        AlertDialog(
            onDismissRequest = { showDialog = false },
            title = { Text("Kaynak Hesap Seç") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Eksik kalan ${formatCurrency(buyShortfallTry, CurrencyOption.TRY)} bu hesaptan aktarılacak.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 6.dp),
                    )
                    fundingAccounts.forEach { acc ->
                        val isChosen = acc.id == selectedFundingAccountId
                        val bal = accountBalances[acc.id]
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    onSelectFundingAccount(acc)
                                    showDialog = false
                                }
                                .padding(horizontal = 8.dp, vertical = 10.dp)
                                .testTag("${testTagPrefix}_account_${acc.id}"),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(
                                selected = isChosen,
                                onClick = {
                                    onSelectFundingAccount(acc)
                                    showDialog = false
                                },
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = acc.name,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = if (isChosen) FontWeight.Bold else FontWeight.Medium,
                                )
                                val sub = buildString {
                                    append(acc.parsedGroup.label)
                                    append(" • ")
                                    append(acc.parsedCurrency.code)
                                    if (bal != null) {
                                        append(" • Bakiye: ")
                                        append(formatCurrency(bal, acc.parsedCurrency))
                                    }
                                    if (!acc.allowNegativeBalance) {
                                        append(" • Eksiye düşmez")
                                    }
                                }
                                Text(
                                    text = sub,
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showDialog = false }) {
                    Text(stringResource(R.string.action_close))
                }
            },
        )
    }
}
