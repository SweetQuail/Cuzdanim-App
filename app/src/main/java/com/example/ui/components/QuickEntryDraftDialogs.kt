package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Drafts
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.TransactionType
import com.example.ui.theme.LedgerTheme
import com.example.util.EntryDraft
import com.example.util.formatCurrency
import com.example.util.formatDateTime
import com.example.util.parseLocalizedAmount
import com.google.firebase.Timestamp
import java.util.Date

@Composable
fun UnsavedDraftConfirmDialog(
    onSaveDraft: () -> Unit,
    onDiscard: () -> Unit,
    onCancel: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onCancel,
        title = { Text("Taslaklara kaydedilsin mi?") },
        text = {
            Text(
                text = "Yarım kalan kayıt bilgilerinizi taslaklara kaydedip daha sonra kaldığınız yerden devam edebilirsiniz.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        },
        confirmButton = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = onSaveDraft,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("draft_confirm_save_button"),
                ) {
                    Text("Kaydet")
                }
                OutlinedButton(
                    onClick = onDiscard,
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, LedgerTheme.extended.expense.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("draft_confirm_discard_button"),
                ) {
                    Text(
                        text = "Kaydetme",
                        color = LedgerTheme.extended.expense,
                    )
                }
                TextButton(
                    onClick = onCancel,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("draft_confirm_cancel_button"),
                ) {
                    Text("Vazgeç")
                }
            }
        },
    )
}

@Composable
fun DraftsPickerDialog(
    drafts: List<EntryDraft>,
    onSelectDraft: (EntryDraft) -> Unit,
    onDeleteDraft: (EntryDraft) -> Unit,
    onDismiss: () -> Unit,
) {
    val extended = LedgerTheme.extended
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Drafts,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp),
                )
                Text("Taslaklar (${drafts.size})")
            }
        },
        text = {
            if (drafts.isEmpty()) {
                Text(
                    text = "Henüz kaydedilmiş bir taslak yok. Yarım bıraktığınız kayıtlar burada listelenir.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    drafts.forEach { draft ->
                        val icon = when {
                            draft.isBorsaMode -> Icons.Rounded.TrendingUp
                            draft.type == TransactionType.EXPENSE -> Icons.Rounded.ArrowUpward
                            draft.type == TransactionType.INCOME -> Icons.Rounded.ArrowDownward
                            else -> Icons.Rounded.SwapHoriz
                        }
                        val tint = when {
                            draft.isBorsaMode -> MaterialTheme.colorScheme.primary
                            draft.type == TransactionType.EXPENSE -> extended.expense
                            draft.type == TransactionType.INCOME -> extended.income
                            else -> extended.transfer
                        }
                        val title = if (draft.isBorsaMode) {
                            val tickers = draft.bistTrades.mapNotNull { it.stockTicker.trim().takeIf(String::isNotEmpty) }
                            val sideLabel = if (draft.type == TransactionType.INCOME) "Satış" else "Alış"
                            if (tickers.isNotEmpty()) {
                                "Borsa $sideLabel: ${tickers.joinToString(", ")}"
                            } else {
                                "Borsa $sideLabel (${draft.bistTrades.size.coerceAtLeast(1)} işlem)"
                            }
                        } else {
                            val parts = buildList {
                                if (draft.merchant.isNotBlank()) add(draft.merchant.trim())
                                if (draft.category.isNotBlank()) add(draft.category.trim())
                            }
                            if (parts.isNotEmpty()) parts.joinToString(" • ") else when (draft.type) {
                                TransactionType.EXPENSE -> "Gider Taslağı"
                                TransactionType.INCOME -> "Gelir Taslağı"
                                TransactionType.TRANSFER -> "Transfer Taslağı"
                            }
                        }
                        val subtitle = buildString {
                            if (!draft.isBorsaMode && draft.amountInput.isNotBlank()) {
                                val parsed = parseLocalizedAmount(draft.amountInput)
                                if (parsed != null && parsed > 0.0) {
                                    append(formatCurrency(parsed, draft.currency))
                                    append(" • ")
                                } else {
                                    append(draft.amountInput)
                                    append(" • ")
                                }
                            } else if (draft.isBorsaMode) {
                                append("${draft.bistTrades.size.coerceAtLeast(1)} satır • ")
                            }
                            append(formatDateTime(Timestamp(Date(draft.updatedAtMillis))))
                        }

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onSelectDraft(draft) }
                                .testTag("draft_item_${draft.id}"),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = tint,
                                    modifier = Modifier.size(20.dp),
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = subtitle,
                                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteDraft(draft) },
                                    modifier = Modifier.testTag("draft_delete_${draft.id}"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Taslağı sil",
                                        tint = extended.expense,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Kapat")
            }
        },
    )
}
