package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CandlestickChart
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AccountRecord
import com.example.data.BistHoldingPosition
import com.example.data.BistOpeningHolding
import com.example.data.BistPortfolioSummary
import com.example.data.BistTickerStat
import com.example.data.BistTradeLogEntry
import com.example.data.BistTradeLogKind
import com.example.data.CurrencyOption
import com.example.data.ExchangeRates
import com.example.data.LedgerDefaults
import com.example.ui.theme.ChartPalette
import com.example.ui.theme.LedgerTheme
import com.example.util.formatCurrency
import com.example.util.formatDateTime
import com.example.util.parseLocalizedAmount
import com.google.firebase.Timestamp
import java.util.Date
import java.util.Locale
import kotlin.math.abs

private data class PortfolioSlice(
    val label: String,
    val subtitle: String,
    val valueTry: Double,
    val color: Color,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BistPortfolioDetailSheet(
    portfolio: BistPortfolioSummary,
    defaultCurrency: CurrencyOption,
    exchangeRates: ExchangeRates,
    isRefreshing: Boolean,
    onRefreshQuotes: () -> Unit,
    onOpenTransfer: () -> Unit,
    onDismiss: () -> Unit,
    openingHoldings: List<BistOpeningHolding> = emptyList(),
    investmentAccounts: List<AccountRecord> = emptyList(),
    onUpsertOpeningHolding: (
        holdingId: String?,
        ticker: String,
        lots: Double,
        avgCost: Double,
        accountId: String?,
        accountName: String?,
    ) -> Unit = { _, _, _, _, _, _ -> },
    onDeleteOpeningHolding: (BistOpeningHolding) -> Unit = {},
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val extended = LedgerTheme.extended
    val tr = remember { Locale("tr", "TR") }
    var showOpeningDialog by remember { mutableStateOf(false) }
    var editingOpening by remember { mutableStateOf<BistOpeningHolding?>(null) }

    val slices = remember(portfolio, extended.income) {
        val list = mutableListOf<PortfolioSlice>()
        portfolio.holdings.forEachIndexed { idx, h ->
            if (h.currentValueTry > 0.01) {
                val lotText = formatLotLabel(h.totalLots, tr)
                list += PortfolioSlice(
                    label = h.ticker,
                    subtitle = lotText,
                    valueTry = h.currentValueTry,
                    color = ChartPalette[idx % ChartPalette.size],
                )
            }
        }
        if (portfolio.borsaCashBalanceTry > 0.01) {
            list += PortfolioSlice(
                label = "Nakit Bakiye",
                subtitle = "Transfer edilebilir",
                valueTry = portfolio.borsaCashBalanceTry,
                color = extended.income,
            )
        }
        if (portfolio.pendingSettlementTry > 0.01) {
            list += PortfolioSlice(
                label = "Takas Bekleyen",
                subtitle = "T+2 valörlü satış",
                valueTry = portfolio.pendingSettlementTry,
                color = extended.transfer,
            )
        }
        list
    }

    val totalSliceValue = remember(slices) { slices.sumOf { it.valueTry } }
    val totalGain = portfolio.totalProfitLossTry >= -0.005
    val totalPnlColor = when {
        abs(portfolio.totalProfitLossTry) < 0.005 -> MaterialTheme.colorScheme.onSurface
        totalGain -> extended.income
        else -> extended.expense
    }
    val totalSign = if (portfolio.totalProfitLossTry > 0.005) "+" else ""

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.testTag("bist_portfolio_detail_sheet"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CandlestickChart,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Column {
                        Text(
                            text = "BIST Portföyüm",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Dağılım, analiz ve işlem geçmişi",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (portfolio.holdings.isNotEmpty()) {
                        IconButton(
                            onClick = onRefreshQuotes,
                            enabled = !isRefreshing,
                            modifier = Modifier.testTag("bist_detail_refresh_button"),
                        ) {
                            if (isRefreshing) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "Fiyatları yenile",
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("bist_detail_close_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Kapat",
                        )
                    }
                }
            }

            // Donut Chart & Value Breakdown
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp)),
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    if (slices.isNotEmpty() && totalSliceValue > 0.01) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(210.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            val trackColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                            Canvas(modifier = Modifier.size(192.dp)) {
                                val strokeWidth = 28.dp.toPx()
                                val inset = strokeWidth / 2f
                                val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
                                val topLeft = Offset(inset, inset)
                                drawArc(
                                    color = trackColor,
                                    startAngle = 0f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    topLeft = topLeft,
                                    size = arcSize,
                                    style = Stroke(width = strokeWidth),
                                )
                                var startAngle = -90f
                                val gap = if (slices.size > 1) 2.5f else 0f
                                slices.forEach { slice ->
                                    val sweep = ((slice.valueTry / totalSliceValue) * 360.0).toFloat()
                                    val drawSweep = (sweep - gap).coerceAtLeast(1f)
                                    drawArc(
                                        color = slice.color,
                                        startAngle = startAngle,
                                        sweepAngle = drawSweep,
                                        useCenter = false,
                                        topLeft = topLeft,
                                        size = arcSize,
                                        style = Stroke(width = strokeWidth, cap = StrokeCap.Butt),
                                    )
                                    startAngle += sweep
                                }
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "Portföy Değeri",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = formatCurrency(portfolio.totalPortfolioValueTry, CurrencyOption.TRY),
                                    style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                                    fontWeight = FontWeight.Bold,
                                )
                                if (defaultCurrency != CurrencyOption.TRY) {
                                    val conv = exchangeRates.convert(portfolio.totalPortfolioValueTry, CurrencyOption.TRY, defaultCurrency)
                                    Text(
                                        text = "≈ ${formatCurrency(conv, defaultCurrency)}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }

                        // Legend rows
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            slices.forEach { slice ->
                                val pct = (slice.valueTry / totalSliceValue) * 100.0
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(12.dp)
                                                .clip(CircleShape)
                                                .background(slice.color),
                                        )
                                        Text(
                                            text = slice.label,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "• ${slice.subtitle}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text(
                                            text = formatCurrency(slice.valueTry, CurrencyOption.TRY),
                                            style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            text = String.format(tr, "%%%.1f", pct),
                                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                text = "Aktif Portföy Değeri",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = formatCurrency(0.0, CurrencyOption.TRY),
                                style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "Açık hisse pozisyonu veya Borsa nakit bakiyesi yok. Geçmiş işlemler ve kâr/zarar kayıtları aşağıda korunur.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    // Stocks vs Cash Split
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        PortfolioMetricPill(
                            label = "Hisse Senetleri",
                            value = formatCurrency(portfolio.totalCurrentValueTry, CurrencyOption.TRY),
                            sub = "Transfer edilemez",
                            modifier = Modifier.weight(1f),
                        )
                        PortfolioMetricPill(
                            label = "Nakit Bakiye",
                            value = formatCurrency(portfolio.borsaCashBalanceTry, CurrencyOption.TRY),
                            sub = "Transfer edilebilir",
                            valueColor = if (portfolio.borsaCashBalanceTry > 0.01) extended.income else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                    }

                    if (portfolio.pendingSettlementTry > 0.01) {
                        PortfolioMetricPill(
                            label = "Takas Bekleyen (T+2)",
                            value = formatCurrency(portfolio.pendingSettlementTry, CurrencyOption.TRY),
                            sub = "Valör tarihi gelince nakit bakiyeye ve net bakiyeye eklenir",
                            valueColor = extended.transfer,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            editingOpening = null
                            showOpeningDialog = true
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("bist_add_opening_holding_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Elimde Olan Hisse Ekle")
                    }

                    if (portfolio.borsaCashBalanceTry > 0.01) {
                        OutlinedButton(
                            onClick = {
                                onDismiss()
                                onOpenTransfer()
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("bist_detail_transfer_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SwapHoriz,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Nakit Bakiyeyi Başka Hesaba Aktar")
                        }
                    }
                }
            }

            // Summary Analytics Grid
            Text(
                text = "Portföy Analizleri",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val totalPctSign = if (portfolio.totalProfitLossPercent > 0.005) "+" else ""
                    PortfolioMetricPill(
                        label = "Toplam Net Kâr / Zarar",
                        value = "$totalSign${formatCurrency(portfolio.totalProfitLossTry, CurrencyOption.TRY)}",
                        sub = String.format(tr, "%s%%%.2f", totalPctSign, if (abs(portfolio.totalProfitLossPercent) < 0.005) 0.0 else portfolio.totalProfitLossPercent),
                        valueColor = totalPnlColor,
                        modifier = Modifier.weight(1f),
                    )
                    val realizedPos = portfolio.realizedProfitLossTry >= -0.005
                    val realizedSign = if (portfolio.realizedProfitLossTry > 0.005) "+" else ""
                    PortfolioMetricPill(
                        label = "Gerçekleşen K/Z",
                        value = "$realizedSign${formatCurrency(portfolio.realizedProfitLossTry, CurrencyOption.TRY)}",
                        sub = "Kapanan satışlardan",
                        valueColor = when {
                            abs(portfolio.realizedProfitLossTry) < 0.005 -> MaterialTheme.colorScheme.onSurface
                            realizedPos -> extended.income
                            else -> extended.expense
                        },
                        modifier = Modifier.weight(1f),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PortfolioMetricPill(
                        label = "Toplam Alım",
                        value = formatCurrency(portfolio.totalInvestedTry, CurrencyOption.TRY),
                        sub = "${portfolio.tradeHistory.count { it.kind == BistTradeLogKind.BUY }} alış işlemi",
                        modifier = Modifier.weight(1f),
                    )
                    PortfolioMetricPill(
                        label = "Toplam Satış",
                        value = formatCurrency(portfolio.totalProceedsTry, CurrencyOption.TRY),
                        sub = "${portfolio.tradeHistory.count { it.kind == BistTradeLogKind.SELL }} satış işlemi",
                        modifier = Modifier.weight(1f),
                    )
                }
                if (portfolio.totalCommissionsTry > 0.01) {
                    PortfolioMetricPill(
                        label = "Toplam Ödenen Komisyon",
                        value = formatCurrency(portfolio.totalCommissionsTry, CurrencyOption.TRY),
                        sub = "Alış, satış ve transfer komisyonları dahil",
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }

            // Open Holdings List
            if (portfolio.holdings.isNotEmpty()) {
                Text(
                    text = "Elimdeki Hisseler (${portfolio.holdings.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    portfolio.holdings.forEach { holding ->
                        DetailHoldingRow(holding = holding, tr = tr)
                    }
                }
            }

            // Per-Ticker Performance Stats
            if (portfolio.tickerStats.isNotEmpty()) {
                Text(
                    text = "Hisse Bazlı Performans",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    portfolio.tickerStats.forEach { stat ->
                        DetailTickerStatRow(stat = stat, tr = tr)
                    }
                }
            }

            // Opening Holdings List (not shown in Hareketler)
            if (openingHoldings.isNotEmpty()) {
                Text(
                    text = "Başlangıç Hisseleri (${openingHoldings.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "Bu hisseler başlangıç bakiyesi gibi eklenir; Hareketler sekmesinde görünmez.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    openingHoldings.forEach { oh ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp)),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 14.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${oh.ticker} • ${formatLotLabel(oh.lots, tr)}",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    val sub = buildString {
                                        append("Ort. maliyet: ")
                                        append(formatCurrency(oh.avgCostPerLotTry, CurrencyOption.TRY))
                                        if (!oh.accountName.isNullOrBlank()) {
                                            append(" • ")
                                            append(oh.accountName)
                                        }
                                    }
                                    Text(
                                        text = sub,
                                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        editingOpening = oh
                                        showOpeningDialog = true
                                    },
                                    modifier = Modifier.testTag("opening_holding_edit_${oh.id}"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = "Başlangıç hissesini düzenle",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteOpeningHolding(oh) },
                                    modifier = Modifier.testTag("opening_holding_delete_${oh.id}"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Başlangıç hissesini sil",
                                        tint = extended.expense,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Full Trade & Transfer Log
            if (portfolio.tradeHistory.isNotEmpty()) {
                Text(
                    text = "İşlem Geçmişi (${portfolio.tradeHistory.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    portfolio.tradeHistory.forEach { entry ->
                        DetailTradeLogRow(
                            entry = entry,
                            showAccountName = portfolio.accountCashBalancesTry.size > 1,
                            tr = tr,
                        )
                    }
                }
            }
        }
    }

    if (showOpeningDialog) {
        OpeningHoldingEditorDialog(
            existing = editingOpening,
            investmentAccounts = investmentAccounts,
            onDismiss = {
                showOpeningDialog = false
                editingOpening = null
            },
            onSave = { ticker, lots, avgCost, accId, accName ->
                onUpsertOpeningHolding(editingOpening?.id, ticker, lots, avgCost, accId, accName)
                showOpeningDialog = false
                editingOpening = null
            },
        )
    }
}

@Composable
private fun PortfolioMetricPill(
    label: String,
    value: String,
    sub: String? = null,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp)),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                fontWeight = FontWeight.Bold,
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!sub.isNullOrBlank()) {
                Text(
                    text = sub,
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun DetailHoldingRow(holding: BistHoldingPosition, tr: Locale) {
    val extended = LedgerTheme.extended
    val isGain = holding.profitLossTry >= -0.005
    val pnlColor = when {
        abs(holding.profitLossTry) < 0.005 -> MaterialTheme.colorScheme.onSurfaceVariant
        isGain -> extended.income
        else -> extended.expense
    }
    val sign = if (holding.profitLossTry > 0.005) "+" else ""
    val pctSign = if (holding.profitLossPercent > 0.005) "+" else ""
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${holding.ticker} • ${formatLotLabel(holding.totalLots, tr)}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "Ort: ${formatCurrency(holding.avgCostPerLotTry, CurrencyOption.TRY)} • Güncel: ${formatCurrency(holding.currentUnitPriceTry, CurrencyOption.TRY)}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = formatCurrency(holding.currentValueTry, CurrencyOption.TRY),
                    style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "$sign${formatCurrency(holding.profitLossTry, CurrencyOption.TRY)} (${String.format(tr, "%s%%%.1f", pctSign, if (abs(holding.profitLossPercent) < 0.005) 0.0 else holding.profitLossPercent)})",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = pnlColor,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

@Composable
private fun DetailTickerStatRow(stat: BistTickerStat, tr: Locale) {
    val extended = LedgerTheme.extended
    val isGain = stat.totalProfitLossTry >= -0.005
    val pnlColor = when {
        abs(stat.totalProfitLossTry) < 0.005 -> MaterialTheme.colorScheme.onSurfaceVariant
        isGain -> extended.income
        else -> extended.expense
    }
    val sign = if (stat.totalProfitLossTry > 0.005) "+" else ""
    val pctSign = if (stat.profitLossPercent > 0.005) "+" else ""
    val statusText = if (stat.openLots > 1e-6) {
        "Açık (${formatLotLabel(stat.openLots, tr)})"
    } else {
        "Kapatıldı"
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp)),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = stat.ticker,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                    ) {
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
                Text(
                    text = "$sign${formatCurrency(stat.totalProfitLossTry, CurrencyOption.TRY)} (${String.format(tr, "%s%%%.1f", pctSign, if (abs(stat.profitLossPercent) < 0.005) 0.0 else stat.profitLossPercent)})",
                    style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"),
                    color = pnlColor,
                    fontWeight = FontWeight.Bold,
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Alım: ${formatCurrency(stat.totalBoughtTry, CurrencyOption.TRY)} (${stat.buyCount})",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "Satış: ${formatCurrency(stat.totalSoldTry, CurrencyOption.TRY)} (${stat.sellCount})",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (stat.totalCommissionsTry > 0.01) {
                Text(
                    text = "Komisyon: ${formatCurrency(stat.totalCommissionsTry, CurrencyOption.TRY)}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun DetailTradeLogRow(
    entry: BistTradeLogEntry,
    showAccountName: Boolean = false,
    tr: Locale,
) {
    val extended = LedgerTheme.extended
    val icon = when (entry.kind) {
        BistTradeLogKind.BUY -> Icons.Rounded.ArrowUpward
        BistTradeLogKind.SELL -> Icons.Rounded.ArrowDownward
        BistTradeLogKind.TRANSFER_IN -> Icons.Rounded.AccountBalanceWallet
        BistTradeLogKind.TRANSFER_OUT -> Icons.Rounded.SwapHoriz
    }
    val tint = when (entry.kind) {
        BistTradeLogKind.BUY -> extended.expense
        BistTradeLogKind.SELL -> extended.income
        BistTradeLogKind.TRANSFER_IN -> MaterialTheme.colorScheme.primary
        BistTradeLogKind.TRANSFER_OUT -> extended.transfer
    }
    val title = when (entry.kind) {
        BistTradeLogKind.BUY -> if (entry.isOpening) {
            "${entry.ticker.orEmpty()} • Başlangıç"
        } else {
            "${entry.ticker.orEmpty()} • Alış"
        }
        BistTradeLogKind.SELL -> "${entry.ticker.orEmpty()} • Satış"
        BistTradeLogKind.TRANSFER_IN -> "Nakit Girişi" + (entry.counterpartyAccountName?.let { " ($it)" } ?: "")
        BistTradeLogKind.TRANSFER_OUT -> "Nakit Çekim" + (entry.counterpartyAccountName?.let { " → $it" } ?: "")
    }
    val dateLabel = formatDateTime(Timestamp(Date(entry.dateMillis)))
    val subLine = buildString {
        if (entry.quantity != null && entry.quantity > 0.0) {
            append(formatLotLabel(entry.quantity, tr))
            if (entry.unitPriceTry != null && entry.unitPriceTry > 0.0) {
                append(" × ${formatCurrency(entry.unitPriceTry, CurrencyOption.TRY)}")
            }
            append(" • ")
        }
        if (showAccountName && !entry.accountName.isNullOrBlank()) {
            append(entry.accountName)
            append(" • ")
        }
        append(dateLabel)
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(tint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = entry.kind.label,
                    tint = tint,
                    modifier = Modifier.size(18.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subLine,
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (entry.isPendingSettlement && entry.settlementDateMillis != null) {
                    val settleLabel = formatDateTime(Timestamp(Date(entry.settlementDateMillis))).substringBefore(" ")
                    Text(
                        text = "T+2 Bekliyor • $settleLabel tarihinde bakiyeye geçecek",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = extended.transfer,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                if (entry.commissionTry > 0.01) {
                    Text(
                        text = "Komisyon: ${formatCurrency(entry.commissionTry, CurrencyOption.TRY)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = formatCurrency(entry.amountTry, CurrencyOption.TRY),
                    style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                entry.realizedPnlTry?.let { pnl ->
                    val pGain = pnl >= -0.005
                    val pSign = if (pnl > 0.005) "+" else ""
                    Text(
                        text = "K/Z: $pSign${formatCurrency(pnl, CurrencyOption.TRY)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = when {
                            abs(pnl) < 0.005 -> MaterialTheme.colorScheme.onSurfaceVariant
                            pGain -> extended.income
                            else -> extended.expense
                        },
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
private fun OpeningHoldingEditorDialog(
    existing: BistOpeningHolding?,
    investmentAccounts: List<AccountRecord>,
    onDismiss: () -> Unit,
    onSave: (ticker: String, lots: Double, avgCost: Double, accountId: String?, accountName: String?) -> Unit,
) {
    var ticker by remember(existing) { mutableStateOf(existing?.ticker.orEmpty()) }
    var lotsRaw by remember(existing) {
        mutableStateOf(
            existing?.lots?.let { if (it % 1.0 == 0.0) it.toLong().toString() else it.toString().replace('.', ',') }.orEmpty()
        )
    }
    var avgCostRaw by remember(existing) {
        mutableStateOf(
            existing?.avgCostPerLotTry?.let { if (it % 1.0 == 0.0) it.toLong().toString() else it.toString().replace('.', ',') }.orEmpty()
        )
    }
    var selectedAccId by remember(existing, investmentAccounts) {
        mutableStateOf(existing?.accountId ?: investmentAccounts.firstOrNull()?.id)
    }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Elimde Olan Hisse Ekle" else "Başlangıç Hissesini Düzenle") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Halihazırda elinizde bulunan hisseleri başlangıç pozisyonu olarak ekleyebilirsiniz. Bu kayıtlar Hareketler sekmesinde görünmez.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    LedgerDefaults.popularBistTickers.take(10).forEach { code ->
                        FilterChip(
                            selected = ticker.equals(code, ignoreCase = true),
                            onClick = {
                                ticker = code
                                errorMsg = null
                            },
                            label = { Text(code) },
                        )
                    }
                }
                OutlinedTextField(
                    value = ticker,
                    onValueChange = {
                        if (it.length <= 15) ticker = it.uppercase()
                        errorMsg = null
                    },
                    label = { Text("Hisse Kodu (Örn. THYAO)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("opening_holding_ticker_input"),
                )
                OutlinedTextField(
                    value = lotsRaw,
                    onValueChange = {
                        lotsRaw = it
                        errorMsg = null
                    },
                    label = { Text("Lot Adedi") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("opening_holding_lots_input"),
                )
                OutlinedTextField(
                    value = avgCostRaw,
                    onValueChange = {
                        avgCostRaw = it
                        errorMsg = null
                    },
                    label = { Text("Ortalama Maliyet (₺)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("opening_holding_cost_input"),
                )
                if (investmentAccounts.size > 1) {
                    Text("Borsa Hesabı", style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        investmentAccounts.forEach { acc ->
                            FilterChip(
                                selected = selectedAccId == acc.id,
                                onClick = { selectedAccId = acc.id },
                                label = { Text(acc.name) },
                            )
                        }
                    }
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
                    val code = ticker.trim().uppercase()
                    val lots = parseLocalizedAmount(lotsRaw)
                    val avgCost = parseLocalizedAmount(avgCostRaw)
                    when {
                        code.isEmpty() -> errorMsg = "Hisse kodunu girin."
                        lots == null || lots <= 0.0 -> errorMsg = "0'dan büyük bir lot adedi girin."
                        avgCost == null || avgCost <= 0.0 -> errorMsg = "Geçerli bir ortalama maliyet girin."
                        else -> {
                            val acc = investmentAccounts.firstOrNull { it.id == selectedAccId }
                            onSave(code, lots, avgCost, acc?.id, acc?.name)
                        }
                    }
                },
                modifier = Modifier.testTag("opening_holding_save_button"),
            ) {
                Text("Kaydet")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Vazgeç")
            }
        },
    )
}

private fun formatLotLabel(lots: Double, tr: Locale): String =
    if (lots % 1.0 == 0.0) {
        "${lots.toLong()} lot"
    } else {
        "${String.format(tr, "%.2f", lots)} lot"
    }
