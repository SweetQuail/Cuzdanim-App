package com.example.ui.components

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CurrencyOption
import com.example.data.CustomCategory
import com.example.data.LedgerDefaults
import com.example.data.RecurringRuleRecord
import com.example.data.SubscriptionAnalytics
import com.example.data.TransactionRecord
import com.example.data.TransactionType
import com.example.ui.theme.LedgerTheme
import com.example.ui.theme.ledgerSwitchColors
import com.example.util.formatDateTime
import com.example.util.formatSignedAmount

@Composable
fun RecurringRulesCard(
    rules: List<RecurringRuleRecord>,
    customCategories: List<CustomCategory>,
    onToggleActive: (RecurringRuleRecord) -> Unit,
    onDeleteRule: (RecurringRuleRecord) -> Unit,
    analytics: SubscriptionAnalytics? = null,
    currency: CurrencyOption = CurrencyOption.TRY,
    onExecuteRuleNow: ((RecurringRuleRecord) -> Unit)? = null,
    onPayInstallmentNow: ((TransactionRecord) -> Unit)? = null,
    onEditRule: ((RecurringRuleRecord) -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val extended = LedgerTheme.extended
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp)),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Repeat,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Text(
                        text = stringResource(R.string.settings_recurring_title),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
                if (rules.isNotEmpty()) {
                    val activeCount = rules.count { it.isActive }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                    ) {
                        Text(
                            text = "$activeCount aktif",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (analytics != null && (analytics.activeCount > 0 || analytics.installments.isNotEmpty())) {
                SubscriptionAnalyticsContent(
                    analytics = analytics,
                    currency = currency,
                    customCategories = customCategories,
                    onExecuteNow = onExecuteRuleNow,
                    onPayInstallmentNow = onPayInstallmentNow,
                )
                Spacer(modifier = Modifier.height(14.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                Spacer(modifier = Modifier.height(12.dp))
            }

            if (rules.isEmpty() && (analytics == null || analytics.installments.isEmpty())) {
                Text(
                    text = stringResource(R.string.settings_recurring_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else if (rules.isNotEmpty()) {
                Text(
                    text = "Düzenli Gelir ve Giderler",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    rules.forEach { rule ->
                        val isIncome = rule.parsedType == TransactionType.INCOME
                        val accent = if (isIncome) extended.income else extended.expense
                        val container = if (isIncome) extended.incomeContainer else extended.expenseContainer
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                                .clickable(enabled = onEditRule != null) { onEditRule?.invoke(rule) }
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                .testTag("recurring_rule_card_${rule.id}"),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(container),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = LedgerDefaults.iconForCategoryName(rule.category, customCategories),
                                        contentDescription = rule.category,
                                        tint = accent,
                                        modifier = Modifier.size(19.dp),
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = rule.merchant.ifBlank { rule.category },
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (rule.isActive) {
                                            MaterialTheme.colorScheme.onSurface
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = buildString {
                                            append(rule.displayPeriodLabel)
                                            rule.nextRunAt?.let { nextTs ->
                                                append(" • Sonraki: ")
                                                append(formatDateTime(nextTs).substringBefore(","))
                                            }
                                            rule.accountName?.takeIf { it.isNotBlank() }?.let { acc ->
                                                append(" • ")
                                                append(acc)
                                            }
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = formatSignedAmount(rule.amount, rule.parsedType, rule.parsedCurrency),
                                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                    color = accent,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                if (onEditRule != null) {
                                    TextButton(
                                        onClick = { onEditRule(rule) },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("recurring_edit_${rule.id}"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Edit,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Düzenle")
                                    }
                                } else {
                                    Spacer(modifier = Modifier.width(1.dp))
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Switch(
                                        checked = rule.isActive,
                                        onCheckedChange = { onToggleActive(rule) },
                                        colors = ledgerSwitchColors(),
                                        modifier = Modifier.testTag("recurring_toggle_${rule.id}"),
                                    )
                                    IconButton(
                                        onClick = { onDeleteRule(rule) },
                                        modifier = Modifier.testTag("recurring_delete_${rule.id}"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = stringResource(R.string.action_delete),
                                            tint = extended.expense,
                                            modifier = Modifier.size(19.dp),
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
