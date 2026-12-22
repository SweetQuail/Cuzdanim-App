package com.example.data

import androidx.annotation.Keep
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.BeachAccess
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CandlestickChart
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Checkroom
import androidx.compose.material.icons.rounded.ChildCare
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DirectionsBike
import androidx.compose.material.icons.rounded.DirectionsBus
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.material.icons.rounded.Handyman
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Laptop
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.MedicalServices
import androidx.compose.material.icons.rounded.Medication
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Park
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Subscriptions
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.VolunteerActivism
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.Work
import androidx.compose.ui.graphics.vector.ImageVector
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.PropertyName
import com.google.firebase.firestore.ServerTimestamp
import java.util.Calendar
import java.util.Locale

const val CATEGORY_BIST_STOCK = "Borsa Hissesi"
const val CATEGORY_DEBT = "Borç"
const val CATEGORY_TRANSFER = "Hesap Transferi"

enum class SyncNetworkMode(val code: String, val label: String) {
    WIFI_AND_CELLULAR("ALL", "Wi-Fi ve Mobil Veri"),
    WIFI_ONLY("WIFI_ONLY", "Yalnızca Wi-Fi"),
    CELLULAR_ONLY("CELLULAR_ONLY", "Yalnızca Mobil Veri");

    companion object {
        fun fromCode(code: String?): SyncNetworkMode =
            entries.firstOrNull { it.code == code } ?: WIFI_AND_CELLULAR
    }
}

enum class TransactionType(val label: String) {
    EXPENSE("Gider"),
    INCOME("Gelir"),
    TRANSFER("Transfer");

    companion object {
        fun fromRaw(raw: String?): TransactionType =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: EXPENSE
    }
}

enum class CurrencyOption(val code: String, val symbol: String, val displayName: String) {
    TRY("TRY", "₺", "Türk Lirası (₺)"),
    USD("USD", "$", "ABD Doları ($)"),
    EUR("EUR", "€", "Euro (€)");

    companion object {
        fun fromCode(code: String?): CurrencyOption =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: TRY
    }
}

enum class PaymentMethod(val label: String, val icon: ImageVector) {
    CASH("Nakit", Icons.Rounded.Payments),
    CREDIT_CARD("Kredi Kartı", Icons.Rounded.CreditCard),
    DEBIT_CARD("Banka Kartı", Icons.Rounded.AccountBalanceWallet),
    TRANSFER("Havale / EFT", Icons.Rounded.SwapHoriz),
    OTHER("Diğer", Icons.Rounded.AccountBalance);

    companion object {
        fun fromLabel(label: String?): PaymentMethod =
            entries.firstOrNull { it.label.equals(label, ignoreCase = true) } ?: OTHER
    }
}

enum class AccountGroup(
    val label: String,
    val shortLabel: String,
    val icon: ImageVector,
    val entryLabel: String = shortLabel,
) {
    CASH("Nakit Hesabı", "Nakit", Icons.Rounded.Payments),
    BANK("Banka Hesapları", "Banka", Icons.Rounded.AccountBalance, "Banka / EFT / Havale"),
    CREDIT_CARD("Kredi Kartı", "Kredi Kartı", Icons.Rounded.CreditCard),
    INVESTMENT("Yatırım Hesabı", "Yatırım", Icons.Rounded.CandlestickChart),
    OTHER("Diğer Hesaplar", "Diğer", Icons.Rounded.AccountBalanceWallet);

    fun toPaymentMethodLabel(): String = when (this) {
        CASH -> PaymentMethod.CASH.label
        BANK -> PaymentMethod.TRANSFER.label
        CREDIT_CARD -> PaymentMethod.CREDIT_CARD.label
        INVESTMENT -> "Yatırım"
        OTHER -> PaymentMethod.OTHER.label
    }

    companion object {
        val managementGroups: List<AccountGroup>
            get() = listOf(CASH, BANK, CREDIT_CARD, INVESTMENT, OTHER)

        fun fromRaw(raw: String?): AccountGroup =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: OTHER

        fun defaultForPaymentMethod(label: String): AccountGroup = when {
            label.equals("Yatırım", ignoreCase = true) -> INVESTMENT
            else -> when (PaymentMethod.fromLabel(label)) {
                PaymentMethod.CASH -> CASH
                PaymentMethod.CREDIT_CARD -> CREDIT_CARD
                PaymentMethod.DEBIT_CARD, PaymentMethod.TRANSFER -> BANK
                PaymentMethod.OTHER -> OTHER
            }
        }
    }
}

enum class DebtDirection(val label: String) {
    MY_DEBT("Benim Borcum"),
    OWED_TO_ME("Bana Olan Borç");

    companion object {
        fun fromRaw(raw: String?): DebtDirection =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: MY_DEBT
    }
}

enum class AppLockMode(val code: String, val label: String) {
    NONE("NONE", "Kapalı"),
    PIN("PIN", "PIN Kodu"),
    PASSWORD("PASSWORD", "Parola"),
    BIOMETRIC("BIOMETRIC", "Biyometrik"),
    PIN_AND_BIOMETRIC("BOTH", "PIN + Biyometrik"),
    PASSWORD_AND_BIOMETRIC("PASS_BIO", "Parola + Biyometrik");

    companion object {
        fun fromCode(code: String?): AppLockMode =
            entries.firstOrNull { it.code == code } ?: NONE
    }
}

enum class AppLockTimeout(val code: String, val label: String, val durationMillis: Long) {
    IMMEDIATE("IMMEDIATE", "Anında", 0L),
    ON_APP_LAUNCH("ON_LAUNCH", "Her Girişte", -1L),
    AFTER_1_MIN("1M", "1 Dakika Sonra", 60_000L),
    AFTER_5_MIN("5M", "5 Dakika Sonra", 5 * 60_000L),
    AFTER_10_MIN("10M", "10 Dakika Sonra", 10 * 60_000L),
    AFTER_30_MIN("30M", "30 Dakika Sonra", 30 * 60_000L),
    AFTER_1_HOUR("1H", "1 Saat Sonra", 60 * 60_000L);

    companion object {
        fun fromCode(code: String?): AppLockTimeout =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: IMMEDIATE
    }
}

enum class RecurrenceUnit(val code: String, val label: String) {
    DAY("DAY", "Gün"),
    WEEK("WEEK", "Hafta"),
    MONTH("MONTH", "Ay"),
    YEAR("YEAR", "Yıl");

    companion object {
        fun fromCode(code: String?): RecurrenceUnit =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: MONTH
    }
}

enum class RecurrencePeriod(val code: String, val label: String, val shortLabel: String) {
    NONE("NONE", "Tek Seferlik", "Tek Sefer"),
    DAILY("DAILY", "Günlük", "Her Gün"),
    WEEKLY("WEEKLY", "Haftalık", "Her Hafta"),
    MONTHLY("MONTHLY", "Aylık", "Her Ay"),
    YEARLY("YEARLY", "Yıllık", "Her Yıl"),
    CUSTOM("CUSTOM", "Özel", "Özel");

    fun nextOccurrenceMillis(
        fromMillis: Long,
        customValue: Int = 1,
        customUnit: RecurrenceUnit = RecurrenceUnit.MONTH,
    ): Long {
        val cal = java.util.Calendar.getInstance().apply { timeInMillis = fromMillis }
        val step = customValue.coerceIn(1, 365)
        when (this) {
            NONE -> Unit
            DAILY -> cal.add(java.util.Calendar.DAY_OF_YEAR, 1)
            WEEKLY -> cal.add(java.util.Calendar.WEEK_OF_YEAR, 1)
            MONTHLY -> cal.add(java.util.Calendar.MONTH, 1)
            YEARLY -> cal.add(java.util.Calendar.YEAR, 1)
            CUSTOM -> when (customUnit) {
                RecurrenceUnit.DAY -> cal.add(java.util.Calendar.DAY_OF_YEAR, step)
                RecurrenceUnit.WEEK -> cal.add(java.util.Calendar.WEEK_OF_YEAR, step)
                RecurrenceUnit.MONTH -> cal.add(java.util.Calendar.MONTH, step)
                RecurrenceUnit.YEAR -> cal.add(java.util.Calendar.YEAR, step)
            }
        }
        return cal.timeInMillis
    }

    companion object {
        val selectablePeriods: List<RecurrencePeriod>
            get() = listOf(NONE, DAILY, WEEKLY, MONTHLY, YEARLY, CUSTOM)

        val recurringPeriods: List<RecurrencePeriod>
            get() = listOf(DAILY, WEEKLY, MONTHLY, YEARLY, CUSTOM)

        fun fromCode(code: String?): RecurrencePeriod =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: NONE

        fun formatLabel(
            period: RecurrencePeriod,
            customValue: Int? = null,
            customUnit: String? = null,
        ): String {
            if (period != CUSTOM) return period.label
            val value = (customValue ?: 1).coerceIn(1, 365)
            val unit = RecurrenceUnit.fromCode(customUnit)
            return "Her $value ${unit.label}"
        }
    }
}

data class CategoryOption(
    val name: String,
    val type: TransactionType,
    val iconKey: String,
    val isCustom: Boolean = false,
    val customId: String = "",
    val isDefaultOverride: Boolean = false,
    val originalDefaultName: String? = null,
)

data class QuickTemplate(
    val label: String,
    val type: TransactionType,
    val category: String,
    val merchant: String,
    val paymentMethod: String,
    val iconKey: String,
)

@Keep
@IgnoreExtraProperties
data class TransactionRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val type: String = TransactionType.EXPENSE.name,
    val amount: Double = 0.0,
    val currency: String? = null,
    val category: String = "",
    val merchant: String = "",
    val paymentMethod: String = PaymentMethod.CASH.label,
    val note: String? = null,
    val deviceLabel: String? = null,
    val stockTicker: String? = null,
    val stockQuantity: Double? = null,
    val stockUnitPrice: Double? = null,
    val commission: Double? = null,
    val accountId: String? = null,
    val accountName: String? = null,
    val toAccountId: String? = null,
    val toAccountName: String? = null,
    val installmentGroupId: String? = null,
    val installmentIndex: Int? = null,
    val installmentCount: Int? = null,
    val settlementDate: Timestamp? = null,
    val transactionDate: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val parsedType: TransactionType
        get() = TransactionType.fromRaw(type)

    val parsedCurrency: CurrencyOption
        get() = CurrencyOption.fromCode(currency)

    val effectiveDate: Timestamp
        get() = transactionDate ?: createdAt ?: Timestamp(0, 0)

    private fun matchesBist(): Boolean =
        category.equals(CATEGORY_BIST_STOCK, ignoreCase = true) || !stockTicker.isNullOrBlank()

    val isBistBuy: Boolean
        get() = parsedType == TransactionType.EXPENSE && matchesBist()

    val isBistSell: Boolean
        get() = parsedType == TransactionType.INCOME && matchesBist()

    /**
     * Borsa İstanbul (BIST) hisse alış ve satış işlemleri gider/gelir değil,
     * finansal varlık işlemi olarak değerlendirilir.
     */
    val isBistAsset: Boolean
        get() = isBistBuy || isBistSell

    /**
     * Tüketim/harcama kalemi olarak sayılan gerçek giderler (BIST hisse yatırımları hariç).
     */
    val isCashExpense: Boolean
        get() = parsedType == TransactionType.EXPENSE && !isBistBuy

    /**
     * Normal gelir kalemleri (BIST hisse satış anapara dönüşleri hariç).
     */
    val isCashIncome: Boolean
        get() = parsedType == TransactionType.INCOME && !isBistSell
}

enum class BistTradeLogKind(val label: String) {
    BUY("Alış"),
    SELL("Satış"),
    TRANSFER_IN("Nakit Aktarımı (Giriş)"),
    TRANSFER_OUT("Nakit Aktarımı (Çıkış)"),
}

enum class BistSettlementMode(val label: String) {
    IMMEDIATE("Hemen"),
    T_PLUS_2("2 İş Günü Sonra"),
}

/**
 * Adds business days (skipping Saturday and Sunday) to the given epoch timestamp,
 * keeping the same hour/minute so settlement comparisons stay intuitive.
 */
fun addBusinessDaysMillis(fromMillis: Long, businessDays: Int): Long {
    val cal = Calendar.getInstance().apply { timeInMillis = fromMillis }
    var added = 0
    while (added < businessDays) {
        cal.add(Calendar.DAY_OF_MONTH, 1)
        val dow = cal.get(Calendar.DAY_OF_WEEK)
        if (dow != Calendar.SATURDAY && dow != Calendar.SUNDAY) {
            added++
        }
    }
    return cal.timeInMillis
}

fun isSettlementDueMillis(settlementMillis: Long, nowMillis: Long = System.currentTimeMillis()): Boolean {
    val settleCal = Calendar.getInstance().apply {
        timeInMillis = settlementMillis
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    val nowCal = Calendar.getInstance().apply {
        timeInMillis = nowMillis
        set(Calendar.HOUR_OF_DAY, 23)
        set(Calendar.MINUTE, 59)
        set(Calendar.SECOND, 59)
        set(Calendar.MILLISECOND, 999)
    }
    // If settlement date is strictly after today, it is still pending (T+2)
    return settleCal.timeInMillis <= nowCal.timeInMillis && settlementMillis <= nowMillis
}

data class BistTradeLogEntry(
    val id: String,
    val kind: BistTradeLogKind,
    val ticker: String? = null,
    val quantity: Double? = null,
    val unitPriceTry: Double? = null,
    val commissionTry: Double = 0.0,
    val amountTry: Double,
    val realizedPnlTry: Double? = null,
    val counterpartyAccountName: String? = null,
    val dateMillis: Long,
    val settlementDateMillis: Long? = null,
    val isPendingSettlement: Boolean = false,
    val note: String? = null,
    val accountId: String? = null,
    val accountName: String? = null,
    val isOpening: Boolean = false,
)

data class BistTickerStat(
    val ticker: String,
    val openLots: Double,
    val currentValueTry: Double,
    val totalBoughtTry: Double,
    val totalSoldTry: Double,
    val totalCommissionsTry: Double,
    val realizedProfitLossTry: Double,
    val unrealizedProfitLossTry: Double,
    val totalProfitLossTry: Double,
    val profitLossPercent: Double,
    val tradeCount: Int,
    val buyCount: Int,
    val sellCount: Int,
)

data class BistHoldingPosition(
    val ticker: String,
    val totalLots: Double,
    val totalCostTry: Double,
    val avgCostPerLotTry: Double,
    val currentUnitPriceTry: Double,
    val currentValueTry: Double,
    val profitLossTry: Double,
    val profitLossPercent: Double,
    val hasLiveQuote: Boolean,
)

data class BistClosedPosition(
    val ticker: String,
    val totalBoughtTry: Double,
    val totalSoldTry: Double,
    val realizedProfitLossTry: Double,
    val realizedProfitLossPercent: Double,
)

data class BistPortfolioSummary(
    val holdings: List<BistHoldingPosition>,
    val totalCostTry: Double,
    val totalCurrentValueTry: Double,
    val totalProfitLossTry: Double,
    val totalProfitLossPercent: Double,
    val closedTrades: List<BistClosedPosition> = emptyList(),
    val totalInvestedTry: Double = totalCostTry,
    val totalProceedsTry: Double = 0.0,
    val realizedProfitLossTry: Double = 0.0,
    val unrealizedProfitLossTry: Double = totalCurrentValueTry - totalCostTry,
    val borsaCashBalanceTry: Double = 0.0,
    val pendingSettlementTry: Double = 0.0,
    val totalPortfolioValueTry: Double = totalCurrentValueTry + borsaCashBalanceTry + pendingSettlementTry,
    val totalCommissionsTry: Double = 0.0,
    val tickerStats: List<BistTickerStat> = emptyList(),
    val tradeHistory: List<BistTradeLogEntry> = emptyList(),
    val accountCashBalancesTry: Map<String, Double> = emptyMap(),
) {
    val hasActivity: Boolean
        get() = holdings.isNotEmpty() ||
            closedTrades.isNotEmpty() ||
            borsaCashBalanceTry > 0.01 ||
            pendingSettlementTry > 0.01 ||
            tradeHistory.isNotEmpty()
}

@Keep
@IgnoreExtraProperties
data class BistOpeningHolding(
    @DocumentId val id: String = "",
    val userId: String = "",
    val ticker: String = "",
    val lots: Double = 0.0,
    val avgCostPerLotTry: Double = 0.0,
    val accountId: String? = null,
    val accountName: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

data class BistSellAvailability(
    val ticker: String,
    val heldAtDate: Double,
    val maxSellableLots: Double,
    val earliestBuyDateMillis: Long? = null,
    val constrainedByLaterSale: Boolean = false,
)

data class BistTimelineConflict(
    val ticker: String,
    val conflictDateMillis: Long,
    val deficitLots: Double,
)

private fun normalizeBistTicker(raw: String?): String =
    raw?.trim()?.uppercase()?.removePrefix("BIST:")?.removeSuffix(".IS").orEmpty()

/**
 * Computes how many lots of [ticker] can be sold at [targetDateMillis] without creating
 * a negative position at [targetDateMillis] or on any later historical sale date.
 */
fun computeBistSellAvailability(
    tradeHistory: List<BistTradeLogEntry>,
    ticker: String,
    targetDateMillis: Long,
    excludeTransactionId: String? = null,
): BistSellAvailability {
    val normTicker = normalizeBistTicker(ticker)
    if (normTicker.isEmpty()) {
        return BistSellAvailability(ticker = "", heldAtDate = 0.0, maxSellableLots = 0.0)
    }
    val relevant = tradeHistory
        .filter { entry ->
            (entry.kind == BistTradeLogKind.BUY || entry.kind == BistTradeLogKind.SELL) &&
                normalizeBistTicker(entry.ticker) == normTicker &&
                (excludeTransactionId == null || entry.id != excludeTransactionId) &&
                (entry.quantity ?: 0.0) > 0.0
        }
        .sortedWith(
            compareBy<BistTradeLogEntry> { it.dateMillis }
                .thenBy { if (it.kind == BistTradeLogKind.BUY) 0 else 1 }
                .thenBy { it.id }
        )

    val earliestBuyMillis = relevant.firstOrNull { it.kind == BistTradeLogKind.BUY }?.dateMillis
    var balance = 0.0
    var minFutureBalance = Double.POSITIVE_INFINITY
    var hasFuture = false

    relevant.forEach { entry ->
        val qty = entry.quantity ?: 0.0
        if (entry.dateMillis <= targetDateMillis) {
            balance = if (entry.kind == BistTradeLogKind.BUY) {
                balance + qty
            } else {
                (balance - qty).coerceAtLeast(0.0)
            }
        } else {
            if (!hasFuture) {
                hasFuture = true
                minFutureBalance = balance
            }
            balance = if (entry.kind == BistTradeLogKind.BUY) {
                balance + qty
            } else {
                balance - qty
            }
            if (balance < minFutureBalance) {
                minFutureBalance = balance
            }
        }
    }

    // Re-compute heldAtDate directly (prefix only)
    var heldAtDate = 0.0
    relevant.forEach { entry ->
        if (entry.dateMillis <= targetDateMillis) {
            val qty = entry.quantity ?: 0.0
            heldAtDate = if (entry.kind == BistTradeLogKind.BUY) {
                heldAtDate + qty
            } else {
                (heldAtDate - qty).coerceAtLeast(0.0)
            }
        }
    }

    val maxSellable = if (hasFuture) {
        minOf(heldAtDate, minFutureBalance).coerceAtLeast(0.0)
    } else {
        heldAtDate.coerceAtLeast(0.0)
    }
    val constrainedByLater = heldAtDate > 1e-6 && maxSellable + 1e-6 < heldAtDate

    return BistSellAvailability(
        ticker = normTicker,
        heldAtDate = heldAtDate,
        maxSellableLots = maxSellable,
        earliestBuyDateMillis = earliestBuyMillis,
        constrainedByLaterSale = constrainedByLater,
    )
}

/**
 * Checks whether modifying or replacing a BIST BUY transaction would leave any subsequent
 * SELL transaction without sufficient lots.
 */
fun findBistTimelineConflict(
    tradeHistory: List<BistTradeLogEntry>,
    replacedTransactionId: String,
    replacementTicker: String?,
    replacementQuantity: Double?,
    replacementDateMillis: Long?,
): BistTimelineConflict? {
    val oldEntry = tradeHistory.firstOrNull { it.id == replacedTransactionId }
    val affectedTickers = setOfNotNull(
        oldEntry?.ticker?.let { normalizeBistTicker(it) }?.takeIf { it.isNotEmpty() },
        replacementTicker?.let { normalizeBistTicker(it) }?.takeIf { it.isNotEmpty() },
    )
    if (affectedTickers.isEmpty()) return null

    affectedTickers.forEach { normTicker ->
        val entries = tradeHistory
            .filter { entry ->
                (entry.kind == BistTradeLogKind.BUY || entry.kind == BistTradeLogKind.SELL) &&
                    normalizeBistTicker(entry.ticker) == normTicker &&
                    entry.id != replacedTransactionId &&
                    (entry.quantity ?: 0.0) > 0.0
            }
            .toMutableList()

        if (replacementTicker != null &&
            normalizeBistTicker(replacementTicker) == normTicker &&
            replacementQuantity != null && replacementQuantity > 0.0 &&
            replacementDateMillis != null
        ) {
            entries += BistTradeLogEntry(
                id = replacedTransactionId,
                kind = BistTradeLogKind.BUY,
                ticker = normTicker,
                quantity = replacementQuantity,
                amountTry = 0.0,
                dateMillis = replacementDateMillis,
            )
        }

        val sorted = entries.sortedWith(
            compareBy<BistTradeLogEntry> { it.dateMillis }
                .thenBy { if (it.kind == BistTradeLogKind.BUY) 0 else 1 }
                .thenBy { it.id }
        )

        var balance = 0.0
        sorted.forEach { entry ->
            val qty = entry.quantity ?: 0.0
            if (entry.kind == BistTradeLogKind.BUY) {
                balance += qty
            } else {
                balance -= qty
                if (balance < -1e-6) {
                    return BistTimelineConflict(
                        ticker = normTicker,
                        conflictDateMillis = entry.dateMillis,
                        deficitLots = -balance,
                    )
                }
            }
        }
    }
    return null
}

private data class MutableTickerAccumulator(
    val ticker: String,
    var lotsHeld: Double = 0.0,
    var remainingCostTry: Double = 0.0,
    var totalBoughtTry: Double = 0.0,
    var totalSoldTry: Double = 0.0,
    var realizedCostBasisTry: Double = 0.0,
    var realizedPnlTry: Double = 0.0,
    var totalCommissionsTry: Double = 0.0,
    var buyCount: Int = 0,
    var sellCount: Int = 0,
    var latestRecordedPriceTry: Double = 0.0,
)

fun computeBistPortfolio(
    records: List<TransactionRecord>,
    exchangeRates: ExchangeRates,
    liveQuotes: Map<String, BistQuote>,
    borsaAccountIds: Set<String> = emptySet(),
    borsaInitialBalanceTry: Double = 0.0,
    nowMillis: Long = System.currentTimeMillis(),
    openingHoldings: List<BistOpeningHolding> = emptyList(),
    borsaInitialBalancesByAccountTry: Map<String, Double> = emptyMap(),
): BistPortfolioSummary {
    val relevantRows = records
        .filter { row ->
            row.isBistAsset || (
                row.parsedType == TransactionType.TRANSFER && borsaAccountIds.isNotEmpty() && (
                    (row.accountId != null && row.accountId in borsaAccountIds) ||
                        (row.toAccountId != null && row.toAccountId in borsaAccountIds)
                    )
                )
        }
        .sortedWith(
            compareBy<TransactionRecord> { it.effectiveDate.toDate().time }
                .thenBy { row ->
                    // Ensure funding transfers into Borsa execute before same-millisecond buys
                    if (row.parsedType == TransactionType.TRANSFER && row.toAccountId in borsaAccountIds) 0 else 1
                }
                .thenBy { it.id }
        )

    val validOpeningHoldings = openingHoldings.filter { it.ticker.isNotBlank() && it.lots > 0.0 }
    val startingCash = if (borsaInitialBalancesByAccountTry.isNotEmpty()) {
        borsaInitialBalancesByAccountTry.values.sumOf { it.coerceAtLeast(0.0) }
    } else {
        borsaInitialBalanceTry.coerceAtLeast(0.0)
    }
    if (relevantRows.isEmpty() && startingCash <= 0.0 && validOpeningHoldings.isEmpty()) {
        return BistPortfolioSummary(
            holdings = emptyList(),
            totalCostTry = 0.0,
            totalCurrentValueTry = 0.0,
            totalProfitLossTry = 0.0,
            totalProfitLossPercent = 0.0,
            borsaCashBalanceTry = 0.0,
            pendingSettlementTry = 0.0,
            totalPortfolioValueTry = 0.0,
            accountCashBalancesTry = borsaInitialBalancesByAccountTry.mapValues { it.value.coerceAtLeast(0.0) },
        )
    }

    fun resolveTicker(row: TransactionRecord): String {
        val fromTicker = row.stockTicker?.trim()?.uppercase()?.removePrefix("BIST:")?.removeSuffix(".IS").orEmpty()
        val fromMerchant = row.merchant.trim().uppercase().removePrefix("BIST:").trim()
        return fromTicker.ifEmpty { fromMerchant }.ifEmpty { "BIST" }
    }

    var cashBalanceTry = startingCash
    val accountCashBalances = linkedMapOf<String, Double>()
    borsaInitialBalancesByAccountTry.forEach { (id, bal) ->
        accountCashBalances[id] = bal.coerceAtLeast(0.0)
    }
    var pendingSettlementTry = 0.0
    var totalCommissionsAll = 0.0
    val accumulators = linkedMapOf<String, MutableTickerAccumulator>()
    val tradeLog = mutableListOf<BistTradeLogEntry>()

    validOpeningHoldings.forEach { opening ->
        val normTicker = normalizeBistTicker(opening.ticker).ifEmpty { return@forEach }
        val lots = opening.lots.coerceAtLeast(0.0)
        val unitCost = opening.avgCostPerLotTry.coerceAtLeast(0.0)
        val costTotal = lots * unitCost
        val acc = accumulators.getOrPut(normTicker) { MutableTickerAccumulator(normTicker) }
        acc.lotsHeld += lots
        acc.remainingCostTry += costTotal
        acc.totalBoughtTry += costTotal
        if (unitCost > 0.0 && acc.latestRecordedPriceTry <= 0.0) {
            acc.latestRecordedPriceTry = unitCost
        }
        tradeLog += BistTradeLogEntry(
            id = "opening_${opening.id}",
            kind = BistTradeLogKind.BUY,
            ticker = normTicker,
            quantity = lots,
            unitPriceTry = unitCost,
            commissionTry = 0.0,
            amountTry = costTotal,
            dateMillis = 0L,
            note = "Başlangıç Portföyü",
            accountId = opening.accountId,
            accountName = opening.accountName,
            isOpening = true,
        )
    }

    relevantRows.forEach { tx ->
        val txTry = exchangeRates.toTry(tx.amount, tx.parsedCurrency) ?: tx.amount
        val commTry = tx.commission
            ?.let { exchangeRates.toTry(it, tx.parsedCurrency) ?: it }
            ?.coerceAtLeast(0.0) ?: 0.0
        val dateMillis = tx.effectiveDate.toDate().time

        when {
            tx.parsedType == TransactionType.TRANSFER -> {
                val isFromBorsa = tx.accountId != null && tx.accountId in borsaAccountIds
                val isToBorsa = tx.toAccountId != null && tx.toAccountId in borsaAccountIds
                if (isToBorsa && !isFromBorsa) {
                    cashBalanceTry += txTry
                    tx.toAccountId?.let { accId ->
                        accountCashBalances[accId] = (accountCashBalances[accId] ?: 0.0) + txTry
                    }
                    tradeLog += BistTradeLogEntry(
                        id = tx.id,
                        kind = BistTradeLogKind.TRANSFER_IN,
                        amountTry = txTry,
                        counterpartyAccountName = tx.accountName?.takeIf { it.isNotBlank() },
                        dateMillis = dateMillis,
                        note = tx.note,
                        accountId = tx.toAccountId,
                        accountName = tx.toAccountName,
                    )
                } else if (isFromBorsa && !isToBorsa) {
                    cashBalanceTry = (cashBalanceTry - txTry - commTry).coerceAtLeast(0.0)
                    tx.accountId?.let { accId ->
                        accountCashBalances[accId] = ((accountCashBalances[accId] ?: 0.0) - txTry - commTry).coerceAtLeast(0.0)
                    }
                    totalCommissionsAll += commTry
                    tradeLog += BistTradeLogEntry(
                        id = tx.id,
                        kind = BistTradeLogKind.TRANSFER_OUT,
                        commissionTry = commTry,
                        amountTry = txTry,
                        counterpartyAccountName = tx.toAccountName?.takeIf { it.isNotBlank() },
                        dateMillis = dateMillis,
                        note = tx.note,
                        accountId = tx.accountId,
                        accountName = tx.accountName,
                    )
                } else if (isFromBorsa && isToBorsa && tx.accountId != tx.toAccountId) {
                    tx.accountId?.let { fromId ->
                        accountCashBalances[fromId] = ((accountCashBalances[fromId] ?: 0.0) - txTry - commTry).coerceAtLeast(0.0)
                    }
                    tx.toAccountId?.let { toId ->
                        accountCashBalances[toId] = (accountCashBalances[toId] ?: 0.0) + txTry
                    }
                    cashBalanceTry = (cashBalanceTry - commTry).coerceAtLeast(0.0)
                    totalCommissionsAll += commTry
                }
            }

            tx.isBistBuy -> {
                val ticker = resolveTicker(tx)
                val acc = accumulators.getOrPut(ticker) { MutableTickerAccumulator(ticker) }
                val q = tx.stockQuantity?.takeIf { it > 0.0 } ?: 1.0
                val up = tx.stockUnitPrice?.takeIf { it > 0.0 }
                    ?: (if (q > 0.0) (txTry - commTry).coerceAtLeast(0.0) / q else txTry)
                acc.lotsHeld += q
                acc.remainingCostTry += txTry
                acc.totalBoughtTry += txTry
                acc.totalCommissionsTry += commTry
                acc.buyCount += 1
                totalCommissionsAll += commTry
                if (up > 0.0) {
                    acc.latestRecordedPriceTry = up
                }
                if (cashBalanceTry > 0.0) {
                    cashBalanceTry = (cashBalanceTry - txTry).coerceAtLeast(0.0)
                }
                tx.accountId?.takeIf { it in borsaAccountIds }?.let { accId ->
                    val current = accountCashBalances[accId] ?: 0.0
                    if (current > 0.0) {
                        accountCashBalances[accId] = (current - txTry).coerceAtLeast(0.0)
                    }
                }
                tradeLog += BistTradeLogEntry(
                    id = tx.id,
                    kind = BistTradeLogKind.BUY,
                    ticker = ticker,
                    quantity = q,
                    unitPriceTry = up,
                    commissionTry = commTry,
                    amountTry = txTry,
                    dateMillis = dateMillis,
                    note = tx.note,
                    accountId = tx.accountId,
                    accountName = tx.accountName,
                )
            }

            tx.isBistSell -> {
                val ticker = resolveTicker(tx)
                val acc = accumulators.getOrPut(ticker) { MutableTickerAccumulator(ticker) }
                val explicitQty = tx.stockQuantity?.takeIf { it > 0.0 }
                val unitPrice = tx.stockUnitPrice?.takeIf { it > 0.0 }
                val sellQty = when {
                    explicitQty != null -> explicitQty
                    unitPrice != null && unitPrice > 0.0 -> (txTry / unitPrice).coerceAtLeast(0.0)
                    acc.lotsHeld > 0.0 -> acc.lotsHeld
                    else -> 1.0
                }
                if (unitPrice != null && unitPrice > 0.0) {
                    acc.latestRecordedPriceTry = unitPrice
                }
                val matchedQty = if (acc.lotsHeld > 0.0) sellQty.coerceAtMost(acc.lotsHeld) else 0.0
                val costOfSold = if (acc.lotsHeld > 0.0 && matchedQty > 0.0) {
                    acc.remainingCostTry * (matchedQty / acc.lotsHeld)
                } else {
                    0.0
                }
                acc.lotsHeld = (acc.lotsHeld - matchedQty).coerceAtLeast(0.0)
                acc.remainingCostTry = (acc.remainingCostTry - costOfSold).coerceAtLeast(0.0)
                if (acc.lotsHeld <= 1e-6) {
                    acc.lotsHeld = 0.0
                    acc.remainingCostTry = 0.0
                }
                val salePnl = txTry - costOfSold
                acc.totalSoldTry += txTry
                acc.realizedCostBasisTry += costOfSold
                acc.realizedPnlTry += salePnl
                acc.totalCommissionsTry += commTry
                acc.sellCount += 1
                totalCommissionsAll += commTry
                val settlementMillis = tx.settlementDate?.toDate()?.time
                val isPending = settlementMillis != null && settlementMillis > nowMillis
                if (isPending) {
                    pendingSettlementTry += txTry
                } else {
                    cashBalanceTry += txTry
                    tx.accountId?.takeIf { it in borsaAccountIds }?.let { accId ->
                        accountCashBalances[accId] = (accountCashBalances[accId] ?: 0.0) + txTry
                    }
                }
                tradeLog += BistTradeLogEntry(
                    id = tx.id,
                    kind = BistTradeLogKind.SELL,
                    ticker = ticker,
                    quantity = sellQty,
                    unitPriceTry = unitPrice ?: (if (sellQty > 0.0) (txTry + commTry) / sellQty else txTry),
                    commissionTry = commTry,
                    amountTry = txTry,
                    realizedPnlTry = salePnl,
                    dateMillis = dateMillis,
                    settlementDateMillis = settlementMillis,
                    isPendingSettlement = isPending,
                    note = tx.note,
                    accountId = tx.accountId,
                    accountName = tx.accountName,
                )
            }
        }
    }

    val openPositions = mutableListOf<BistHoldingPosition>()
    val closedPositions = mutableListOf<BistClosedPosition>()
    val stats = mutableListOf<BistTickerStat>()
    var totalInvestedAll = 0.0
    var totalProceedsAll = 0.0
    var totalRealizedCostBasis = 0.0
    var totalRealizedPnl = 0.0

    accumulators.values.forEach { acc ->
        totalInvestedAll += acc.totalBoughtTry
        totalProceedsAll += acc.totalSoldTry
        totalRealizedCostBasis += acc.realizedCostBasisTry
        totalRealizedPnl += acc.realizedPnlTry

        var openValue = 0.0
        var openUnrealizedPnl = 0.0

        if (acc.lotsHeld > 1e-6) {
            val avgCost = acc.remainingCostTry / acc.lotsHeld
            val liveQuote = liveQuotes[acc.ticker]
            val currentPrice = liveQuote?.priceTry?.takeIf { it > 0.0 }
                ?: acc.latestRecordedPriceTry.takeIf { it > 0.0 }
                ?: avgCost
            openValue = acc.lotsHeld * currentPrice
            openUnrealizedPnl = openValue - acc.remainingCostTry
            val pnlPct = if (acc.remainingCostTry > 0.0) (openUnrealizedPnl / acc.remainingCostTry) * 100.0 else 0.0
            openPositions += BistHoldingPosition(
                ticker = acc.ticker,
                totalLots = acc.lotsHeld,
                totalCostTry = acc.remainingCostTry,
                avgCostPerLotTry = avgCost,
                currentUnitPriceTry = currentPrice,
                currentValueTry = openValue,
                profitLossTry = openUnrealizedPnl,
                profitLossPercent = pnlPct,
                hasLiveQuote = liveQuote != null,
            )
        } else if (acc.totalBoughtTry > 0.0 || acc.totalSoldTry > 0.0) {
            val basis = acc.realizedCostBasisTry.takeIf { it > 0.0 } ?: acc.totalBoughtTry
            val pct = if (basis > 0.0) (acc.realizedPnlTry / basis) * 100.0 else 0.0
            closedPositions += BistClosedPosition(
                ticker = acc.ticker,
                totalBoughtTry = acc.totalBoughtTry,
                totalSoldTry = acc.totalSoldTry,
                realizedProfitLossTry = acc.realizedPnlTry,
                realizedProfitLossPercent = pct,
            )
        }

        val combinedPnl = acc.realizedPnlTry + openUnrealizedPnl
        val basisForTicker = (acc.remainingCostTry + acc.realizedCostBasisTry).takeIf { it > 0.0 } ?: acc.totalBoughtTry
        val pctForTicker = if (basisForTicker > 0.0) (combinedPnl / basisForTicker) * 100.0 else 0.0
        stats += BistTickerStat(
            ticker = acc.ticker,
            openLots = acc.lotsHeld,
            currentValueTry = openValue,
            totalBoughtTry = acc.totalBoughtTry,
            totalSoldTry = acc.totalSoldTry,
            totalCommissionsTry = acc.totalCommissionsTry,
            realizedProfitLossTry = acc.realizedPnlTry,
            unrealizedProfitLossTry = openUnrealizedPnl,
            totalProfitLossTry = combinedPnl,
            profitLossPercent = pctForTicker,
            tradeCount = acc.buyCount + acc.sellCount,
            buyCount = acc.buyCount,
            sellCount = acc.sellCount,
        )
    }

    val sortedHoldings = openPositions.sortedByDescending { it.currentValueTry }
    val sortedClosed = closedPositions.sortedByDescending { kotlin.math.abs(it.realizedProfitLossTry) }
    val sortedStats = stats.sortedByDescending { it.totalProfitLossTry }
    val totalOpenCost = sortedHoldings.sumOf { it.totalCostTry }
    val totalCurrent = sortedHoldings.sumOf { it.currentValueTry }
    val unrealizedPnl = totalCurrent - totalOpenCost
    val totalPnl = unrealizedPnl + totalRealizedPnl
    val basisForPct = (totalOpenCost + totalRealizedCostBasis).takeIf { it > 0.0 } ?: totalInvestedAll
    val totalPnlPct = if (basisForPct > 0.0) (totalPnl / basisForPct) * 100.0 else 0.0
    val safeCash = cashBalanceTry.coerceAtLeast(0.0)
    val safePending = pendingSettlementTry.coerceAtLeast(0.0)

    return BistPortfolioSummary(
        holdings = sortedHoldings,
        totalCostTry = totalOpenCost,
        totalCurrentValueTry = totalCurrent,
        totalProfitLossTry = totalPnl,
        totalProfitLossPercent = totalPnlPct,
        closedTrades = sortedClosed,
        totalInvestedTry = totalInvestedAll,
        totalProceedsTry = totalProceedsAll,
        realizedProfitLossTry = totalRealizedPnl,
        unrealizedProfitLossTry = unrealizedPnl,
        borsaCashBalanceTry = safeCash,
        pendingSettlementTry = safePending,
        totalPortfolioValueTry = totalCurrent + safeCash + safePending,
        totalCommissionsTry = totalCommissionsAll,
        tickerStats = sortedStats,
        tradeHistory = tradeLog.sortedByDescending { it.dateMillis },
        accountCashBalancesTry = accountCashBalances.mapValues { it.value.coerceAtLeast(0.0) },
    )
}

@Keep
@IgnoreExtraProperties
data class RecurringRuleRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val type: String = TransactionType.EXPENSE.name,
    val amount: Double = 0.0,
    val currency: String = CurrencyOption.TRY.code,
    val category: String = "",
    val merchant: String = "",
    val paymentMethod: String = PaymentMethod.CASH.label,
    val note: String? = null,
    val accountId: String? = null,
    val accountName: String? = null,
    val period: String = RecurrencePeriod.MONTHLY.code,
    val customIntervalValue: Int? = null,
    val customIntervalUnit: String? = null,
    val nextRunAt: Timestamp? = null,
    val lastGeneratedAt: Timestamp? = null,
    @get:PropertyName("isActive")
    @PropertyName("isActive")
    val isActive: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val parsedType: TransactionType
        get() = TransactionType.fromRaw(type)

    val parsedCurrency: CurrencyOption
        get() = CurrencyOption.fromCode(currency)

    val parsedPeriod: RecurrencePeriod
        get() = RecurrencePeriod.fromCode(period)

    val parsedCustomUnit: RecurrenceUnit
        get() = RecurrenceUnit.fromCode(customIntervalUnit)

    val displayPeriodLabel: String
        get() = RecurrencePeriod.formatLabel(parsedPeriod, customIntervalValue, customIntervalUnit)
}

@Keep
@IgnoreExtraProperties
data class AccountRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val group: String = AccountGroup.BANK.name,
    val initialBalance: Double = 0.0,
    val currency: String = CurrencyOption.TRY.code,
    val statementDay: Int? = null,
    val dueDay: Int? = null,
    val allowNegativeBalance: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val parsedGroup: AccountGroup
        get() = AccountGroup.fromRaw(group)

    val parsedCurrency: CurrencyOption
        get() = CurrencyOption.fromCode(currency)
}

@Keep
@IgnoreExtraProperties
data class DebtRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val personName: String = "",
    val direction: String = DebtDirection.MY_DEBT.name,
    val amount: Double = 0.0,
    val currency: String = CurrencyOption.TRY.code,
    val note: String? = null,
    @get:PropertyName("isSettled")
    @PropertyName("isSettled")
    val isSettled: Boolean = false,
    val linkedTransactionId: String? = null,
    val dueDate: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val parsedDirection: DebtDirection
        get() = DebtDirection.fromRaw(direction)

    val parsedCurrency: CurrencyOption
        get() = CurrencyOption.fromCode(currency)
}

@Keep
@IgnoreExtraProperties
data class UserSettings(
    @DocumentId val id: String = "",
    val userId: String = "",
    val currency: String = CurrencyOption.TRY.code,
    val reminderEnabled: Boolean = false,
    val reminderHour: Int = 21,
    val reminderMinute: Int = 0,
    val monthlyBudget: Double = 0.0,
    val categoryBudgets: Map<String, Double> = emptyMap(),
    val expenseCategoryOrder: List<String> = emptyList(),
    val incomeCategoryOrder: List<String> = emptyList(),
    val accountGroupOrder: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val displayName: String = "",
    val photoUrl: String? = null,
    val lastDevice: String? = null,
    val transactionCount: Int = 0,
    val accountCount: Int = 0,
    val debtCount: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val lastSeenAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

fun applyCategoryOrder(
    categories: List<CategoryOption>,
    savedOrder: List<String>,
): List<CategoryOption> {
    if (savedOrder.isEmpty()) return categories
    val rank = savedOrder
        .mapIndexed { idx, name -> name.trim().lowercase() to idx }
        .toMap()
    return categories.sortedWith(
        compareBy<CategoryOption>(
            { rank[it.name.trim().lowercase()] ?: Int.MAX_VALUE },
        )
    )
}

fun applyAccountGroupOrder(
    groups: List<AccountGroup>,
    savedOrder: List<String>,
): List<AccountGroup> {
    if (savedOrder.isEmpty()) return groups
    val rank = savedOrder
        .mapIndexed { idx, name -> name.trim().uppercase() to idx }
        .toMap()
    return groups.sortedWith(
        compareBy<AccountGroup>(
            { rank[it.name.uppercase()] ?: Int.MAX_VALUE },
            { groups.indexOf(it) },
        )
    )
}

fun computeAccountCurrentBalance(
    account: AccountRecord,
    transactions: List<TransactionRecord>,
    exchangeRates: ExchangeRates,
): Double {
    val accCur = account.parsedCurrency
    var delta = 0.0
    transactions.forEach { tx ->
        val txCur = tx.parsedCurrency
        when (tx.parsedType) {
            TransactionType.INCOME -> {
                if (tx.accountId == account.id) {
                    delta += exchangeRates.convert(tx.amount, txCur, accCur)
                }
            }
            TransactionType.EXPENSE -> {
                if (tx.accountId == account.id) {
                    delta -= exchangeRates.convert(tx.amount, txCur, accCur)
                }
            }
            TransactionType.TRANSFER -> {
                if (tx.accountId == account.id) {
                    val outTotal = tx.amount + (tx.commission ?: 0.0)
                    delta -= exchangeRates.convert(outTotal, txCur, accCur)
                }
                if (tx.toAccountId == account.id) {
                    delta += exchangeRates.convert(tx.amount, txCur, accCur)
                }
            }
        }
    }
    return account.initialBalance + delta
}

/**
 * Net Balance strictly equals settled investment cash balance plus balances of all
 * non-investment accounts (active stock holdings, unrealized P&L, and T+2 pending cash excluded).
 */
fun computeNetBalance(
    accounts: List<AccountRecord>,
    transactions: List<TransactionRecord>,
    borsaCashBalanceTry: Double,
    currency: CurrencyOption,
    exchangeRates: ExchangeRates,
): Double {
    val nonInvestmentBalance = accounts
        .filter { it.parsedGroup != AccountGroup.INVESTMENT }
        .sumOf { acc ->
            val bal = computeAccountCurrentBalance(acc, transactions, exchangeRates)
            exchangeRates.convert(bal, acc.parsedCurrency, currency)
        }
    val settledInvestmentCash = exchangeRates.convert(
        borsaCashBalanceTry.coerceAtLeast(0.0),
        CurrencyOption.TRY,
        currency,
    )
    return nonInvestmentBalance + settledInvestmentCash
}

object InstallmentHelper {
    val presetCounts = listOf(1, 2, 3, 4, 6, 9, 12)

    fun splitAmounts(totalAmount: Double, installmentCount: Int): List<Double> {
        val count = installmentCount.coerceIn(1, 36)
        if (count <= 1) return listOf(totalAmount)
        val totalCents = kotlin.math.round(totalAmount * 100.0).toLong()
        val baseCents = totalCents / count
        val remainder = totalCents - (baseCents * count)
        return List(count) { idx ->
            val cents = if (idx == 0) baseCents + remainder else baseCents
            cents / 100.0
        }
    }

    fun installmentDateMillis(baseMillis: Long, monthOffset: Int): Long {
        if (monthOffset <= 0) return baseMillis
        val cal = java.util.Calendar.getInstance().apply { timeInMillis = baseMillis }
        val originalDay = cal.get(java.util.Calendar.DAY_OF_MONTH)
        cal.set(java.util.Calendar.DAY_OF_MONTH, 1)
        cal.add(java.util.Calendar.MONTH, monthOffset)
        val maxDay = cal.getActualMaximum(java.util.Calendar.DAY_OF_MONTH)
        cal.set(java.util.Calendar.DAY_OF_MONTH, originalDay.coerceAtMost(maxDay))
        return cal.timeInMillis
    }

    fun nextDueDateMillis(dayOfMonth: Int, fromMillis: Long = System.currentTimeMillis()): Long {
        val targetDay = dayOfMonth.coerceIn(1, 31)
        val cal = java.util.Calendar.getInstance().apply { timeInMillis = fromMillis }
        val currentDay = cal.get(java.util.Calendar.DAY_OF_MONTH)
        cal.set(java.util.Calendar.HOUR_OF_DAY, 10)
        cal.set(java.util.Calendar.MINUTE, 0)
        cal.set(java.util.Calendar.SECOND, 0)
        cal.set(java.util.Calendar.MILLISECOND, 0)
        cal.set(java.util.Calendar.DAY_OF_MONTH, 1)
        val maxThisMonth = cal.getActualMaximum(java.util.Calendar.DAY_OF_MONTH)
        val clampedThis = targetDay.coerceAtMost(maxThisMonth)
        if (clampedThis >= currentDay) {
            cal.set(java.util.Calendar.DAY_OF_MONTH, clampedThis)
        } else {
            cal.add(java.util.Calendar.MONTH, 1)
            val maxNextMonth = cal.getActualMaximum(java.util.Calendar.DAY_OF_MONTH)
            cal.set(java.util.Calendar.DAY_OF_MONTH, targetDay.coerceAtMost(maxNextMonth))
        }
        return cal.timeInMillis
    }

    fun daysUntilDue(dayOfMonth: Int, fromMillis: Long = System.currentTimeMillis()): Int {
        val startCal = java.util.Calendar.getInstance().apply {
            timeInMillis = fromMillis
            set(java.util.Calendar.HOUR_OF_DAY, 0)
            set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val dueCal = java.util.Calendar.getInstance().apply {
            timeInMillis = nextDueDateMillis(dayOfMonth, fromMillis)
            set(java.util.Calendar.HOUR_OF_DAY, 0)
            set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val diff = dueCal.timeInMillis - startCal.timeInMillis
        return (diff / 86_400_000L).toInt().coerceAtLeast(0)
    }
}

@Keep
@IgnoreExtraProperties
data class CustomCategory(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val type: String = TransactionType.EXPENSE.name,
    val iconKey: String = "category",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

data class VoiceDraftTransaction(
    val tempId: String,
    val type: TransactionType = TransactionType.EXPENSE,
    val amount: Double = 0.0,
    val currency: CurrencyOption = CurrencyOption.TRY,
    val category: String = "Diğer Gider",
    val merchant: String = "",
    val paymentMethod: String = PaymentMethod.CASH.label,
    val accountId: String? = null,
    val accountName: String? = null,
    val toAccountId: String? = null,
    val toAccountName: String? = null,
    val dateTimeMillis: Long = System.currentTimeMillis(),
    val stockTicker: String? = null,
    val stockQuantity: Double? = null,
    val stockUnitPrice: Double? = null,
    val commission: Double? = null,
    val note: String? = null,
    val needsClarification: Boolean = false,
    val clarificationNote: String? = null,
)

data class VoiceParseResult(
    val assistantMessage: String,
    val missingInfoQuestions: List<String>,
    val drafts: List<VoiceDraftTransaction>,
)

data class PagedTransactions(
    val records: List<TransactionRecord>,
    val hasPendingWrites: Boolean,
    val hasMore: Boolean,
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

object LedgerDefaults {
    val expenseCategories = listOf(
        CategoryOption("Market", TransactionType.EXPENSE, "cart"),
        CategoryOption("Yemek", TransactionType.EXPENSE, "restaurant"),
        CategoryOption("Oyun", TransactionType.EXPENSE, "games"),
        CategoryOption("Ulaşım", TransactionType.EXPENSE, "bus"),
        CategoryOption("Fatura", TransactionType.EXPENSE, "receipt"),
        CategoryOption("Kira", TransactionType.EXPENSE, "home"),
        CategoryOption("Sağlık", TransactionType.EXPENSE, "health"),
        CategoryOption("Giyim", TransactionType.EXPENSE, "clothes"),
        CategoryOption("Eğlence", TransactionType.EXPENSE, "movie"),
        CategoryOption("Eğitim", TransactionType.EXPENSE, "school"),
        CategoryOption(CATEGORY_BIST_STOCK, TransactionType.EXPENSE, "trending"),
        CategoryOption(CATEGORY_DEBT, TransactionType.EXPENSE, "debt"),
        CategoryOption("Diğer Gider", TransactionType.EXPENSE, "category"),
    )

    val incomeCategories = listOf(
        CategoryOption("Maaş", TransactionType.INCOME, "work"),
        CategoryOption("Burs", TransactionType.INCOME, "school"),
        CategoryOption("Serbest İş", TransactionType.INCOME, "wallet"),
        CategoryOption(CATEGORY_BIST_STOCK, TransactionType.INCOME, "trending"),
        CategoryOption(CATEGORY_DEBT, TransactionType.INCOME, "debt"),
        CategoryOption("Hediye", TransactionType.INCOME, "gift"),
        CategoryOption("Diğer Gelir", TransactionType.INCOME, "category"),
    )

    val quickTemplates = listOf(
        QuickTemplate("Market", TransactionType.EXPENSE, "Market", "Yerel Market", PaymentMethod.CREDIT_CARD.label, "cart"),
        QuickTemplate("Oyun", TransactionType.EXPENSE, "Oyun", "Oyun Mağazası", PaymentMethod.CREDIT_CARD.label, "games"),
        QuickTemplate("Ulaşım", TransactionType.EXPENSE, "Ulaşım", "Toplu Taşıma", PaymentMethod.DEBIT_CARD.label, "bus"),
        QuickTemplate("Fatura", TransactionType.EXPENSE, "Fatura", "Fatura Ödemesi", PaymentMethod.TRANSFER.label, "receipt"),
        QuickTemplate("BIST Hisse", TransactionType.EXPENSE, CATEGORY_BIST_STOCK, "BIST: THYAO", PaymentMethod.TRANSFER.label, "trending"),
        QuickTemplate("Burs", TransactionType.INCOME, "Burs", "Burs Ödemesi", PaymentMethod.TRANSFER.label, "school"),
        QuickTemplate("Maaş", TransactionType.INCOME, "Maaş", "İşveren", PaymentMethod.TRANSFER.label, "work"),
    )

    val popularBistTickers = listOf(
        "THYAO", "ASELS", "BIMAS", "TUPRS", "SISE",
        "EREGL", "KCHOL", "SAHOL", "FROTO", "TOASO",
        "TCELL", "TTKOM", "PETKM", "ARCLK", "ENKAI",
        "PGSUS", "SOKM", "ASTOR", "EKGYO", "AKBNK",
        "GARAN", "ISCTR", "YKBNK", "ALARK", "GUBRF",
    )

    // 45 icons -> renders in exact 9 rows x 5 columns with zero orphan slots
    val iconPickerKeys = listOf(
        "cart", "restaurant", "games", "bus", "receipt",
        "home", "health", "clothes", "movie", "school",
        "pets", "trending", "work", "wallet", "gift",
        "debt", "car", "flight", "phone", "flash",
        "fitness", "music", "book", "gas", "water",
        "wifi", "tv", "build", "cleaning", "baby",
        "spa", "bike", "savings", "bank", "card",
        "laptop", "camera", "volunteer", "park", "star",
        "medicine", "medical", "tools", "subscription", "beach",
    )

    fun iconForKey(key: String?): ImageVector = when (key?.lowercase()) {
        "cart", "market" -> Icons.Rounded.ShoppingCart
        "restaurant", "yemek" -> Icons.Rounded.Restaurant
        "bus", "ulaşım", "ulasim" -> Icons.Rounded.DirectionsBus
        "receipt", "fatura" -> Icons.Rounded.ReceiptLong
        "home", "kira" -> Icons.Rounded.Home
        "health", "sağlık", "saglik" -> Icons.Rounded.LocalHospital
        "clothes", "giyim" -> Icons.Rounded.Checkroom
        "movie", "eğlence", "eglence" -> Icons.Rounded.Movie
        "school", "eğitim", "egitim", "burs" -> Icons.Rounded.School
        "pets", "evcil" -> Icons.Rounded.Pets
        "games", "oyun" -> Icons.Rounded.SportsEsports
        "work", "maaş", "maas" -> Icons.Rounded.Work
        "wallet", "serbest iş" -> Icons.Rounded.AccountBalanceWallet
        "trending", "yatırım", "yatirim", "borsa hissesi" -> Icons.Rounded.TrendingUp
        "gift", "hediye" -> Icons.Rounded.CardGiftcard
        "debt", "borç", "borc" -> Icons.Rounded.Handshake
        "car", "araç", "arac" -> Icons.Rounded.DirectionsCar
        "flight", "seyahat" -> Icons.Rounded.Flight
        "phone", "telefon", "internet" -> Icons.Rounded.Smartphone
        "flash", "enerji", "elektrik" -> Icons.Rounded.Bolt
        "fitness", "spor" -> Icons.Rounded.FitnessCenter
        "music", "müzik", "muzik" -> Icons.Rounded.MusicNote
        "book", "kitap" -> Icons.Rounded.MenuBook
        "gas", "yakıt", "yakit" -> Icons.Rounded.LocalGasStation
        "water", "su" -> Icons.Rounded.WaterDrop
        "wifi" -> Icons.Rounded.Wifi
        "tv" -> Icons.Rounded.Tv
        "build", "bakım", "bakim" -> Icons.Rounded.Build
        "cleaning", "temizlik" -> Icons.Rounded.CleaningServices
        "baby", "çocuk", "cocuk" -> Icons.Rounded.ChildCare
        "spa", "kişisel bakım" -> Icons.Rounded.Spa
        "bike", "bisiklet" -> Icons.Rounded.DirectionsBike
        "savings", "birikim" -> Icons.Rounded.Savings
        "bank", "banka" -> Icons.Rounded.AccountBalance
        "card", "kart" -> Icons.Rounded.CreditCard
        "laptop", "teknoloji" -> Icons.Rounded.Laptop
        "camera", "kamera" -> Icons.Rounded.PhotoCamera
        "volunteer", "bağış", "bagis" -> Icons.Rounded.VolunteerActivism
        "park", "doğa", "doga" -> Icons.Rounded.Park
        "star", "favori" -> Icons.Rounded.Star
        "medicine", "ilaç", "ilac" -> Icons.Rounded.Medication
        "medical", "doktor" -> Icons.Rounded.MedicalServices
        "tools", "tamirat" -> Icons.Rounded.Handyman
        "subscription", "abonelik" -> Icons.Rounded.Subscriptions
        "beach", "tatil" -> Icons.Rounded.BeachAccess
        "transfer", "hesap transferi" -> Icons.Rounded.SwapHoriz
        else -> Icons.Rounded.Category
    }

    fun builtInCategoryOverrideId(type: TransactionType, defaultName: String): String {
        val typeTag = if (type == TransactionType.EXPENSE) "exp" else "inc"
        val slug = defaultName.trim().lowercase(Locale("tr", "TR"))
            .replace("ç", "c")
            .replace("ğ", "g")
            .replace("ı", "i")
            .replace("i\u0307", "i")
            .replace("ö", "o")
            .replace("ş", "s")
            .replace("ü", "u")
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
        return "builtin_${typeTag}_${slug.ifEmpty { "cat" }}"
    }

    fun isSystemLockedCategoryName(name: String): Boolean =
        name.equals(CATEGORY_BIST_STOCK, ignoreCase = true) ||
            name.equals(CATEGORY_DEBT, ignoreCase = true)

    fun mergeCategoriesForType(
        type: TransactionType,
        customCategories: List<CustomCategory>,
    ): List<CategoryOption> {
        val defaults = if (type == TransactionType.EXPENSE) expenseCategories else incomeCategories
        val ofType = customCategories.filter { TransactionType.fromRaw(it.type) == type }
        val byId = ofType.associateBy { it.id }
        val overrideIds = mutableSetOf<String>()

        val mergedDefaults = defaults.map { def ->
            val ovId = builtInCategoryOverrideId(type, def.name)
            val override = byId[ovId]
            if (override != null) {
                overrideIds += ovId
                CategoryOption(
                    name = override.name,
                    type = type,
                    iconKey = override.iconKey,
                    isCustom = false,
                    customId = override.id,
                    isDefaultOverride = true,
                    originalDefaultName = def.name,
                )
            } else {
                def
            }
        }
        val pureCustom = ofType
            .filter { it.id !in overrideIds && !it.id.startsWith("builtin_") }
            .map {
                CategoryOption(
                    name = it.name,
                    type = type,
                    iconKey = it.iconKey,
                    isCustom = true,
                    customId = it.id,
                )
            }
        return mergedDefaults + pureCustom
    }

    fun iconForCategoryName(name: String, customCategories: List<CustomCategory> = emptyList()): ImageVector {
        if (name.equals(CATEGORY_TRANSFER, ignoreCase = true)) return Icons.Rounded.SwapHoriz
        val custom = customCategories.firstOrNull { it.name.equals(name, ignoreCase = true) }
        if (custom != null) return iconForKey(custom.iconKey)
        val builtIn = (expenseCategories + incomeCategories).firstOrNull {
            it.name.equals(name, ignoreCase = true)
        }
        return if (builtIn != null) iconForKey(builtIn.iconKey) else iconForKey(name)
    }
}
