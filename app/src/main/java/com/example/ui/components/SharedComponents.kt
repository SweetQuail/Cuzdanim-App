package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Tablet
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CurrencyOption
import com.example.data.CustomCategory
import com.example.data.ExchangeRates
import com.example.data.LedgerDefaults
import com.example.data.SyncNetworkMode
import com.example.data.TransactionRecord
import com.example.data.TransactionType
import com.example.ui.theme.LedgerTheme
import com.example.util.formatCurrency
import com.example.util.formatDateTime
import com.example.util.formatShortTime
import com.example.util.formatSignedAmount

@Composable
fun SyncStatusPill(
    isSignedIn: Boolean = true,
    isOnline: Boolean = true,
    isSyncing: Boolean = false,
    hasPendingWrites: Boolean = false,
    isSyncAllowedByPreference: Boolean = true,
    syncNetworkMode: SyncNetworkMode = SyncNetworkMode.WIFI_AND_CELLULAR,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val extended = LedgerTheme.extended
    val (label, bgColor, fgColor, icon) = when {
        !isSignedIn -> Quad(
            stringResource(R.string.label_local_mode),
            MaterialTheme.colorScheme.surfaceVariant,
            MaterialTheme.colorScheme.onSurfaceVariant,
            Icons.Rounded.Smartphone,
        )
        isSyncing -> Quad(
            stringResource(R.string.label_syncing),
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
            MaterialTheme.colorScheme.onPrimaryContainer,
            null,
        )
        !isOnline -> Quad(
            stringResource(R.string.label_offline),
            extended.goldContainer,
            extended.onGoldContainer,
            Icons.Rounded.CloudOff,
        )
        !isSyncAllowedByPreference -> Quad(
            if (syncNetworkMode == SyncNetworkMode.WIFI_ONLY) {
                stringResource(R.string.label_sync_paused_wifi)
            } else {
                stringResource(R.string.label_sync_paused_cellular)
            },
            extended.goldContainer,
            extended.onGoldContainer,
            Icons.Rounded.CloudOff,
        )
        hasPendingWrites -> Quad(
            stringResource(R.string.label_pending_sync),
            extended.goldContainer.copy(alpha = 0.85f),
            extended.onGoldContainer,
            Icons.Rounded.CloudUpload,
        )
        else -> Quad(
            stringResource(R.string.label_synced),
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f),
            MaterialTheme.colorScheme.onPrimaryContainer,
            Icons.Rounded.CloudDone,
        )
    }

    Surface(
        modifier = modifier
            .then(
                if (onClick != null) {
                    Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable(onClick = onClick)
                } else {
                    Modifier
                }
            ),
        shape = RoundedCornerShape(50),
        color = bgColor,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            if (isSignedIn && isSyncing) {
                CircularProgressIndicator(
                    modifier = Modifier.size(13.dp),
                    strokeWidth = 2.dp,
                    color = fgColor,
                )
            } else if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = stringResource(R.string.cd_sync_status),
                    modifier = Modifier.size(14.dp),
                    tint = fgColor,
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = fgColor,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

@Composable
fun TransactionRowCard(
    record: TransactionRecord,
    exchangeRates: ExchangeRates = ExchangeRates(),
    customCategories: List<CustomCategory>,
    isSelected: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LedgerTheme.extended
    val txType = record.parsedType
    val txCurrency = record.parsedCurrency
    val tryEquivalent = if (txCurrency != CurrencyOption.TRY) {
        exchangeRates.toTry(record.amount, txCurrency)
    } else {
        null
    }
    val isAsset = record.isBistAsset
    val (badgeBg, badgeTint, amountColor) = when {
        isAsset -> Triple(
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.primary,
            MaterialTheme.colorScheme.primary,
        )
        txType == TransactionType.EXPENSE -> Triple(extended.expenseContainer, extended.expense, extended.expense)
        txType == TransactionType.INCOME -> Triple(extended.incomeContainer, extended.income, extended.income)
        else -> Triple(extended.transferContainer, extended.transfer, extended.transfer)
    }
    val borderColor = if (isSelected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }

    val titleText = when {
        txType == TransactionType.TRANSFER &&
            !record.accountName.isNullOrBlank() &&
            !record.toAccountName.isNullOrBlank() ->
            "${record.accountName} → ${record.toAccountName}"
        else -> record.merchant.ifBlank { record.category }
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .border(
                width = if (isSelected) 1.5.dp else 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(18.dp),
            )
            .clickable(onClick = onClick)
            .testTag("transaction_item_${record.id}"),
        shape = RoundedCornerShape(18.dp),
        color = if (isSelected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        tonalElevation = if (isSelected) 2.dp else 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(badgeBg),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = LedgerDefaults.iconForCategoryName(record.category, customCategories),
                    contentDescription = record.category,
                    tint = badgeTint,
                    modifier = Modifier.size(22.dp),
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = titleText,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = when {
                            isAsset -> if (record.isBistSell) "Varlık • Borsa Satış" else "Varlık • Borsa Alış"
                            txType == TransactionType.TRANSFER -> "Transfer"
                            else -> record.category
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                    Text(
                        text = "•",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.outline,
                    )
                    val secondaryText = when {
                        !record.stockTicker.isNullOrBlank() -> {
                            val qty = record.stockQuantity?.takeIf { it > 0 }?.let {
                                if (it % 1.0 == 0.0) "${it.toLong()} lot" else "$it lot"
                            }
                            if (qty != null) "${record.stockTicker} • $qty" else record.stockTicker
                        }
                        txType != TransactionType.TRANSFER && !record.accountName.isNullOrBlank() ->
                            "${record.accountName} (${record.paymentMethod})"
                        txType == TransactionType.TRANSFER && (record.commission ?: 0.0) > 0.0 ->
                            "${record.paymentMethod} • Komisyon: ${formatCurrency(record.commission ?: 0.0, txCurrency)}"
                        else -> record.paymentMethod
                    }
                    Text(
                        text = secondaryText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                val instCount = record.installmentCount
                val instIdx = record.installmentIndex
                if (instCount != null && instCount > 1 && instIdx != null) {
                    Spacer(modifier = Modifier.height(3.dp))
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                    ) {
                        Text(
                            text = "$instIdx/$instCount Taksit",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = if (isAsset) formatCurrency(record.amount, txCurrency) else formatSignedAmount(record.amount, txType, txCurrency),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFeatureSettings = "tnum"
                    ),
                    color = amountColor,
                    fontWeight = FontWeight.Bold,
                )
                if (tryEquivalent != null) {
                    Text(
                        text = "≈ ${formatCurrency(tryEquivalent, CurrencyOption.TRY)}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFeatureSettings = "tnum"
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Medium,
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    val deviceLabel = record.deviceLabel
                    if (!deviceLabel.isNullOrBlank()) {
                        Icon(
                            imageVector = if (deviceLabel.equals("Tablet", ignoreCase = true)) {
                                Icons.Rounded.Tablet
                            } else {
                                Icons.Rounded.Smartphone
                            },
                            contentDescription = deviceLabel,
                            modifier = Modifier.size(11.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        )
                    }
                    Text(
                        text = formatShortTime(record.effectiveDate),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                    )
                }
            }
        }
    }
}

@Composable
fun EmptyLedgerState(
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    showIllustration: Boolean = true,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (showIllustration) {
            Image(
                painter = painterResource(id = R.drawable.img_empty_ledger),
                contentDescription = stringResource(R.string.cd_empty_illustration),
                modifier = Modifier
                    .widthIn(max = 220.dp)
                    .height(145.dp)
                    .clip(RoundedCornerShape(20.dp)),
                contentScale = ContentScale.Crop,
            )
            Spacer(modifier = Modifier.height(16.dp))
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 320.dp),
        )
        if (actionLabel != null && onAction != null) {
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = onAction,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.testTag("empty_state_action_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = actionLabel)
            }
        }
    }
}

@Composable
fun TransactionDetailPane(
    record: TransactionRecord,
    exchangeRates: ExchangeRates = ExchangeRates(),
    customCategories: List<CustomCategory>,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val extended = LedgerTheme.extended
    val txType = record.parsedType
    val txCurrency = record.parsedCurrency
    val tryEquivalent = if (txCurrency != CurrencyOption.TRY) {
        exchangeRates.toTry(record.amount, txCurrency)
    } else {
        null
    }
    val isAsset = record.isBistAsset
    val (accent, container) = when {
        isAsset -> MaterialTheme.colorScheme.primary to MaterialTheme.colorScheme.primaryContainer
        txType == TransactionType.EXPENSE -> extended.expense to extended.expenseContainer
        txType == TransactionType.INCOME -> extended.income to extended.incomeContainer
        else -> extended.transfer to extended.transferContainer
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(24.dp)),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(modifier = Modifier.padding(24.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(container),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = LedgerDefaults.iconForCategoryName(record.category, customCategories),
                        contentDescription = record.category,
                        tint = accent,
                        modifier = Modifier.size(26.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isAsset) {
                            if (record.isBistSell) "Varlık Satışı (BIST)" else "Varlık Alımı (BIST)"
                        } else {
                            record.parsedType.label
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = accent,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Text(
                        text = record.merchant,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = container.copy(alpha = 0.65f),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
                    Text(
                        text = if (isAsset) formatCurrency(record.amount, txCurrency) else formatSignedAmount(record.amount, txType, txCurrency),
                        style = MaterialTheme.typography.displayMedium.copy(
                            fontFeatureSettings = "tnum"
                        ),
                        color = accent,
                    )
                    if (tryEquivalent != null) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Güncel kurla ≈ ${formatCurrency(tryEquivalent, CurrencyOption.TRY)}",
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontFeatureSettings = "tnum"
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            DetailRow("Konu / Kategori", record.category)
            DetailRow(
                when (txType) {
                    TransactionType.EXPENSE -> "Nereye"
                    TransactionType.INCOME -> "Nereden"
                    TransactionType.TRANSFER -> "Transfer"
                },
                record.merchant
            )
            if (!record.accountName.isNullOrBlank()) {
                DetailRow(
                    if (txType == TransactionType.TRANSFER) "Kaynak Hesap" else "Hesap",
                    record.accountName,
                )
            }
            if (!record.toAccountName.isNullOrBlank()) {
                DetailRow("Hedef Hesap", record.toAccountName)
            }
            DetailRow("Para Birimi", txCurrency.displayName)
            DetailRow(stringResource(R.string.entry_payment_label), record.paymentMethod)
            if (!record.stockTicker.isNullOrBlank()) {
                DetailRow("BIST Hisse Kodu", record.stockTicker)
            }
            record.stockQuantity?.takeIf { it > 0.0 }?.let { qty ->
                val formatted = if (qty % 1.0 == 0.0) qty.toLong().toString() else qty.toString()
                DetailRow("Adet (Lot)", formatted)
            }
            record.stockUnitPrice?.takeIf { it > 0.0 }?.let { unitPrice ->
                DetailRow("Birim Fiyat", formatCurrency(unitPrice, CurrencyOption.TRY))
            }
            record.commission?.takeIf { it > 0.0 }?.let { comm ->
                DetailRow("Komisyon", formatCurrency(comm, txCurrency))
            }
            if (record.installmentCount != null && record.installmentCount > 1 && record.installmentIndex != null) {
                DetailRow("Taksit", "${record.installmentIndex} / ${record.installmentCount}")
            }
            DetailRow("Tarih ve Saat", formatDateTime(record.effectiveDate))
            if (!record.deviceLabel.isNullOrBlank()) {
                DetailRow("Kaydeden Cihaz", record.deviceLabel)
            }
            if (!record.note.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.entry_note_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(4.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = record.note,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Button(
                    onClick = onEdit,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("detail_edit_button"),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(stringResource(R.string.action_edit))
                }
                Surface(
                    onClick = onDelete,
                    shape = RoundedCornerShape(14.dp),
                    color = extended.expenseContainer,
                    modifier = Modifier.testTag("detail_delete_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.cd_delete_record),
                            tint = extended.expense,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = stringResource(R.string.action_delete),
                            style = MaterialTheme.typography.labelLarge,
                            color = extended.expense,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End,
        )
    }
}

@Composable
fun DeleteConfirmDialog(
    record: TransactionRecord,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(LedgerTheme.extended.expenseContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = null,
                    tint = LedgerTheme.extended.expense,
                )
            }
        },
        title = {
            Text(text = stringResource(R.string.delete_confirm_title))
        },
        text = {
            Text(
                text = stringResource(
                    R.string.delete_confirm_body,
                    record.merchant.ifBlank { record.category },
                    formatCurrency(record.amount, record.parsedCurrency)
                )
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = LedgerTheme.extended.expense,
                    contentColor = MaterialTheme.colorScheme.surface,
                ),
                modifier = Modifier.testTag("confirm_delete_button"),
            ) {
                Text(stringResource(R.string.action_delete))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}
