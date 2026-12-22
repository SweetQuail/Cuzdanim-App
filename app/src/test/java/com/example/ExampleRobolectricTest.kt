package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CandlestickChart
import com.example.data.AccountGroup
import com.example.data.AccountRecord
import com.example.data.AppLockMode
import com.example.data.AppLockTimeout
import com.example.data.BistOpeningHolding
import com.example.data.BistQuote
import com.example.data.BistTradeLogEntry
import com.example.data.BistTradeLogKind
import com.example.data.CATEGORY_BIST_STOCK
import com.example.data.CategoryOption
import com.example.data.CurrencyOption
import com.example.data.CustomCategory
import com.example.data.ExchangeRates
import com.example.data.InstallmentHelper
import com.example.data.LOCAL_USER_ID
import com.example.data.LedgerDefaults
import com.example.data.LedgerRepository
import com.example.data.LocalLedgerDatabase
import com.example.data.LocalRecurringEntity
import com.example.data.addBusinessDaysMillis
import com.example.data.RecurrencePeriod
import com.example.data.RecurrenceUnit
import com.example.data.RecurringRuleRecord
import com.example.data.TransactionRecord
import com.example.data.TransactionType
import com.example.data.applyAccountGroupOrder
import com.example.data.applyCategoryOrder
import com.example.data.computeBistPortfolio
import com.example.data.computeBistSellAvailability
import com.example.data.computeCreditCardInstallments
import com.example.data.computeNetBalance
import com.example.data.findBistTimelineConflict
import com.example.data.computeMonthlyReportSummary
import com.example.data.computeSpendingTrendForecast
import com.example.data.computeSubscriptionAnalytics
import com.example.data.decodeCategoryBudgets
import com.example.data.decodeStringList
import com.example.data.encodeCategoryBudgets
import com.example.data.encodeStringList
import com.example.data.SyncNetworkMode
import com.example.ui.AccountsSubTab
import com.example.ui.LedgerTab
import com.example.ui.PagerRoute
import com.example.ui.TransactionsSubTab
import com.example.ui.mainTabProgressFor
import com.example.ui.pageIndexFor
import com.example.util.AppLockPreferences
import com.example.util.NetworkStatus
import com.example.util.formatCompactAmount
import com.example.util.formatCurrency
import com.example.util.formatFullMonthLabel
import com.example.util.formatSignedAmount
import com.example.util.generateMonthlyXlsxReport
import com.google.firebase.Timestamp
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.util.Calendar
import java.util.zip.ZipFile

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun readStringFromContext_returnsNonBlankAppName() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertTrue("Expected non-blank app_name", appName.isNotBlank())
    }

    @Test
    fun appLockPreferences_hashesAndVerifiesPinProperly() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        AppLockPreferences.clearAll(context)
        assertEquals(AppLockMode.NONE, AppLockPreferences.loadMode(context))
        assertFalse(AppLockPreferences.hasPin(context))

        AppLockPreferences.savePin(context, "4829")
        AppLockPreferences.saveMode(context, AppLockMode.PIN)

        assertTrue(AppLockPreferences.hasPin(context))
        assertEquals(4, AppLockPreferences.getPinLength(context))
        assertEquals(AppLockMode.PIN, AppLockPreferences.loadMode(context))
        assertTrue(AppLockPreferences.verifyPin(context, "4829"))
        assertFalse(AppLockPreferences.verifyPin(context, "0000"))

        AppLockPreferences.savePin(context, "13579")
        assertEquals(5, AppLockPreferences.getPinLength(context))
        assertTrue(AppLockPreferences.verifyPin(context, "13579"))

        AppLockPreferences.savePin(context, "246810")
        assertEquals(6, AppLockPreferences.getPinLength(context))

        AppLockPreferences.savePassword(context, "GizliParola99")
        AppLockPreferences.saveMode(context, AppLockMode.PASSWORD)
        assertTrue(AppLockPreferences.hasPassword(context))
        assertEquals(AppLockMode.PASSWORD, AppLockPreferences.loadMode(context))
        assertTrue(AppLockPreferences.verifyPassword(context, "GizliParola99"))
        assertFalse(AppLockPreferences.verifyPassword(context, "Yanlis"))

        AppLockPreferences.clearAll(context)
        assertEquals(AppLockMode.NONE, AppLockPreferences.loadMode(context))
    }

    @Test
    fun appLockPreferences_enforcesTimeoutRulesOnResume() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        AppLockPreferences.clearAll(context)
        AppLockPreferences.saveMode(context, AppLockMode.PIN)
        AppLockPreferences.savePin(context, "1234")

        val baseTime = 1_700_000_000_000L

        AppLockPreferences.saveTimeout(context, AppLockTimeout.ON_APP_LAUNCH)
        assertEquals(AppLockTimeout.ON_APP_LAUNCH, AppLockPreferences.loadTimeout(context))
        AppLockPreferences.saveLastBackgroundMillis(context, baseTime)
        assertFalse(AppLockPreferences.shouldLockOnResume(context, baseTime + 10_000_000L))

        AppLockPreferences.saveTimeout(context, AppLockTimeout.IMMEDIATE)
        assertEquals(AppLockTimeout.IMMEDIATE, AppLockPreferences.loadTimeout(context))
        assertTrue(AppLockPreferences.shouldLockOnResume(context, baseTime))

        AppLockPreferences.saveTimeout(context, AppLockTimeout.AFTER_5_MIN)
        assertEquals(AppLockTimeout.AFTER_5_MIN, AppLockPreferences.loadTimeout(context))
        AppLockPreferences.saveLastBackgroundMillis(context, baseTime)
        assertFalse(AppLockPreferences.shouldLockOnResume(context, baseTime + 4 * 60_000L))
        assertTrue(AppLockPreferences.shouldLockOnResume(context, baseTime + 5 * 60_000L))

        AppLockPreferences.saveTimeout(context, AppLockTimeout.AFTER_1_HOUR)
        AppLockPreferences.saveLastBackgroundMillis(context, baseTime)
        assertFalse(AppLockPreferences.shouldLockOnResume(context, baseTime + 59 * 60_000L))
        assertTrue(AppLockPreferences.shouldLockOnResume(context, baseTime + 60 * 60_000L))

        AppLockPreferences.clearAll(context)
        assertEquals(AppLockTimeout.IMMEDIATE, AppLockPreferences.loadTimeout(context))
    }

    @Test
    fun appLockPreferences_enforces5AttemptEscalatingLockout() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        AppLockPreferences.clearAll(context)
        val t0 = 1_700_000_000_000L

        // 1..4 failed attempts should not lock yet
        for (attempt in 1..4) {
            val outcome = AppLockPreferences.recordFailedAttempt(context, nowMillis = t0)
            assertEquals(attempt, outcome.failedAttempts)
            assertEquals(5 - attempt, outcome.attemptsRemaining)
            assertEquals(0L, outcome.lockoutUntilMillis)
        }

        // 5th failed attempt triggers 30s lockout
        val fifth = AppLockPreferences.recordFailedAttempt(context, nowMillis = t0)
        assertEquals(AppLockPreferences.FIRST_LOCKOUT_MILLIS, fifth.lockoutDurationMillis)
        assertEquals(t0 + 30_000L, fifth.lockoutUntilMillis)
        assertEquals(1, fifth.lockoutStage)

        // Subsequent 5 failures after cooldown trigger 5m lockout
        val t1 = t0 + 35_000L
        repeat(4) {
            val outcome = AppLockPreferences.recordFailedAttempt(context, nowMillis = t1)
            assertEquals(0L, outcome.lockoutUntilMillis)
        }
        val tenth = AppLockPreferences.recordFailedAttempt(context, nowMillis = t1)
        assertEquals(AppLockPreferences.SECOND_LOCKOUT_MILLIS, tenth.lockoutDurationMillis)
        assertEquals(t1 + 5 * 60_000L, tenth.lockoutUntilMillis)
        assertEquals(2, tenth.lockoutStage)

        AppLockPreferences.resetLockoutState(context)
        assertEquals(0L, AppLockPreferences.getLockoutUntilMillis(context))
        assertEquals(0, AppLockPreferences.getFailedAttempts(context))
        assertEquals(0, AppLockPreferences.getLockoutStage(context))
    }

    @Test
    fun appLockPreferences_savesAndVerifiesSecurityQuestionCaseInsensitive() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        AppLockPreferences.clearAll(context)
        assertFalse(AppLockPreferences.hasSecurityQuestion(context))

        AppLockPreferences.saveSecurityQuestion(context, "Doğduğunuz şehir neresidir?", "İstanbul")
        assertTrue(AppLockPreferences.hasSecurityQuestion(context))
        assertEquals("Doğduğunuz şehir neresidir?", AppLockPreferences.getSecurityQuestion(context))
        assertTrue(AppLockPreferences.verifySecurityAnswer(context, "  istanbul "))
        assertFalse(AppLockPreferences.verifySecurityAnswer(context, "Ankara"))
    }

    @Test
    fun appLockPreferences_savesAndLoadsAutoSubmitPinPreference() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        AppLockPreferences.clearAll(context)
        assertTrue(AppLockPreferences.isAutoSubmitPinEnabled(context))
        AppLockPreferences.saveAutoSubmitPin(context, false)
        assertFalse(AppLockPreferences.isAutoSubmitPinEnabled(context))
        AppLockPreferences.saveAutoSubmitPin(context, true)
        assertTrue(AppLockPreferences.isAutoSubmitPinEnabled(context))
    }

    @Test
    fun formatters_placeTrySymbolOnRight() {
        assertEquals("800₺", formatCurrency(800.0, CurrencyOption.TRY))
        assertEquals("-800₺", formatCurrency(-800.0, CurrencyOption.TRY))
        assertEquals("-800₺", formatSignedAmount(800.0, TransactionType.EXPENSE, CurrencyOption.TRY))
        assertEquals("+800₺", formatSignedAmount(800.0, TransactionType.INCOME, CurrencyOption.TRY))
        assertEquals("15B₺", formatCompactAmount(15_000.0, CurrencyOption.TRY))
        assertEquals("$800", formatCurrency(800.0, CurrencyOption.USD))
    }

    @Test
    fun installmentHelper_splitsAmountsExactlyAndHandlesMonthRollover() {
        val parts = InstallmentHelper.splitAmounts(100.0, 3)
        assertEquals(3, parts.size)
        assertEquals(100.0, parts.sum(), 0.001)
        assertEquals(33.34, parts[0], 0.001)
        assertEquals(33.33, parts[1], 0.001)
        assertEquals(33.33, parts[2], 0.001)

        val jan31 = Calendar.getInstance().apply {
            set(2025, Calendar.JANUARY, 31, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val feb = Calendar.getInstance().apply {
            timeInMillis = InstallmentHelper.installmentDateMillis(jan31, 1)
        }
        assertEquals(Calendar.FEBRUARY, feb.get(Calendar.MONTH))
        assertEquals(28, feb.get(Calendar.DAY_OF_MONTH))
    }

    @Test
    fun categoryBudgets_jsonRoundTripPreservesPositiveEntries() {
        val source = mapOf("Market" to 5000.0, "Faturalar" to 2500.5, "Oyun" to 750.0)
        val encoded = encodeCategoryBudgets(source)
        val decoded = decodeCategoryBudgets(encoded)
        assertEquals(source, decoded)
    }

    @Test
    fun subscriptionAnalytics_calculatesMonthlyAndYearlyEquivalents() {
        val now = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 20, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val twoDaysLater = Timestamp(Calendar.getInstance().apply {
            timeInMillis = now
            add(Calendar.DAY_OF_YEAR, 2)
        }.time)
        val fiveDaysLater = Timestamp(Calendar.getInstance().apply {
            timeInMillis = now
            add(Calendar.DAY_OF_YEAR, 5)
        }.time)

        val rules = listOf(
            RecurringRuleRecord(
                id = "r1",
                type = TransactionType.EXPENSE.name,
                amount = 200.0,
                currency = CurrencyOption.TRY.code,
                category = "Abonelik",
                merchant = "Bulut",
                period = RecurrencePeriod.MONTHLY.code,
                nextRunAt = fiveDaysLater,
                isActive = true,
            ),
            RecurringRuleRecord(
                id = "r2",
                type = TransactionType.EXPENSE.name,
                amount = 1200.0,
                currency = CurrencyOption.TRY.code,
                category = "Abonelik",
                merchant = "Yıllık Plan",
                period = RecurrencePeriod.YEARLY.code,
                nextRunAt = twoDaysLater,
                isActive = true,
            ),
            RecurringRuleRecord(
                id = "r3",
                type = TransactionType.EXPENSE.name,
                amount = 500.0,
                currency = CurrencyOption.TRY.code,
                category = "Abonelik",
                merchant = "Duraklatılmış",
                period = RecurrencePeriod.MONTHLY.code,
                isActive = false,
            ),
        )

        val analytics = computeSubscriptionAnalytics(rules, CurrencyOption.TRY, ExchangeRates(), now)
        assertEquals(2, analytics.activeCount)
        assertEquals(1, analytics.pausedCount)
        assertEquals(300.0, analytics.monthlyExpenseTotal, 0.01)
        assertEquals(3600.0, analytics.yearlyExpenseTotal, 0.01)
        assertEquals("r2", analytics.upcomingRenewals.first().rule.id)
        assertEquals(2, analytics.upcomingRenewals.first().daysUntilNext)
    }

    @Test
    fun spendingTrendForecast_projectsMonthEndAndComparesToLastMonth() {
        val now = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 15, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val thisMonthDate = Timestamp(Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 10, 12, 0, 0)
        }.time)
        val lastMonthDate = Timestamp(Calendar.getInstance().apply {
            set(2026, Calendar.NOVEMBER, 10, 12, 0, 0)
        }.time)

        val records = listOf(
            TransactionRecord(
                id = "t1",
                type = TransactionType.EXPENSE.name,
                amount = 1500.0,
                currency = CurrencyOption.TRY.code,
                category = "Market",
                merchant = "Market",
                transactionDate = thisMonthDate,
            ),
            TransactionRecord(
                id = "t2",
                type = TransactionType.EXPENSE.name,
                amount = 2000.0,
                currency = CurrencyOption.TRY.code,
                category = "Market",
                merchant = "Market",
                transactionDate = lastMonthDate,
            ),
        )

        val forecast = computeSpendingTrendForecast(
            records = records,
            currency = CurrencyOption.TRY,
            exchangeRates = ExchangeRates(),
            monthlyBudget = 2500.0,
            now = now,
        )
        assertEquals(1500.0, forecast.spentSoFar, 0.01)
        assertEquals(100.0, forecast.dailyAverage, 0.01)
        assertEquals(3100.0, forecast.projectedMonthEnd, 0.01)
        assertEquals(2000.0, forecast.lastMonthTotal, 0.01)
        assertEquals(55.0, forecast.deltaVsLastMonthPercent ?: 0.0, 0.1)
        assertTrue(forecast.budgetWillExceed)
    }

    @Test
    fun monthlyReportExporter_createsValidXlsxArchiveWithThreeSheets() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val date = Timestamp(Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 10, 12, 0, 0)
        }.time)
        val records = listOf(
            TransactionRecord(
                id = "t1",
                type = TransactionType.INCOME.name,
                amount = 10000.0,
                currency = CurrencyOption.TRY.code,
                category = "Burs",
                merchant = "Burs",
                transactionDate = date,
            ),
            TransactionRecord(
                id = "t2",
                type = TransactionType.EXPENSE.name,
                amount = 2500.0,
                currency = CurrencyOption.TRY.code,
                category = "Market",
                merchant = "Süpermarket",
                transactionDate = date,
            ),
        )
        val summary = computeMonthlyReportSummary(
            records = records,
            year = 2026,
            month = Calendar.DECEMBER,
            currency = CurrencyOption.TRY,
            exchangeRates = ExchangeRates(),
        )
        val outFile = File(context.cacheDir, "test_report.xlsx")
        generateMonthlyXlsxReport(summary, outFile)
        assertTrue(outFile.exists() && outFile.length() > 0L)

        ZipFile(outFile).use { zip ->
            val names = zip.entries().toList().map { it.name }.toSet()
            assertTrue(names.contains("[Content_Types].xml"))
            assertTrue(names.contains("xl/workbook.xml"))
            assertTrue(names.contains("xl/worksheets/sheet1.xml"))
            assertTrue(names.contains("xl/worksheets/sheet2.xml"))
            assertTrue(names.contains("xl/worksheets/sheet3.xml"))
            val sheet1 = zip.getInputStream(zip.getEntry("xl/worksheets/sheet1.xml"))
                .bufferedReader().readText()
            assertTrue(sheet1.contains("Toplam Gelir"))
            assertTrue(sheet1.contains("10000.00"))
        }
        outFile.delete()
    }

    @Test
    fun categoryOrderAndStringListHelpers_preserveCustomOrder() {
        val defaults = listOf(
            CategoryOption("Market", TransactionType.EXPENSE, "cart"),
            CategoryOption("Faturalar", TransactionType.EXPENSE, "receipt"),
            CategoryOption("Ulaşım", TransactionType.EXPENSE, "car"),
            CategoryOption("Oyun", TransactionType.EXPENSE, "game"),
        )
        val savedOrder = listOf("Oyun", "Market")
        val ordered = applyCategoryOrder(defaults, savedOrder)
        assertEquals(listOf("Oyun", "Market", "Faturalar", "Ulaşım"), ordered.map { it.name })

        val encoded = encodeStringList(savedOrder)
        assertEquals(savedOrder, decodeStringList(encoded))
        assertTrue(decodeStringList(null).isEmpty())
    }

    @Test
    fun fullMonthLabelAndAccountGroups_formatProperly() {
        val label = formatFullMonthLabel(2026, Calendar.DECEMBER)
        assertEquals("Aralık 2026", label)
        assertEquals("Banka / EFT / Havale", AccountGroup.BANK.entryLabel)
        assertEquals("Yatırım Hesabı", AccountGroup.INVESTMENT.label)
        assertEquals("Yatırım", AccountGroup.INVESTMENT.toPaymentMethodLabel())
        assertEquals(AccountGroup.INVESTMENT, AccountGroup.defaultForPaymentMethod("Yatırım"))
        assertEquals(Icons.Rounded.CandlestickChart, AccountGroup.INVESTMENT.icon)
        assertTrue(AccountGroup.managementGroups.contains(AccountGroup.INVESTMENT))
        assertEquals(5, AccountGroup.managementGroups.size)
    }

    @Test
    fun bistPortfolio_tracksBuyAndSellRealizedProfitLossWithoutCountingAsCashSpendOrIncome() {
        val buyTime = Timestamp(Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 1, 10, 0, 0)
        }.time)
        val sellTime = Timestamp(Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 10, 14, 0, 0)
        }.time)

        val buyTx = TransactionRecord(
            id = "b1",
            type = TransactionType.EXPENSE.name,
            amount = 3000.0,
            currency = CurrencyOption.TRY.code,
            category = CATEGORY_BIST_STOCK,
            merchant = "THYAO",
            stockTicker = "THYAO",
            stockQuantity = 10.0,
            stockUnitPrice = 300.0,
            transactionDate = buyTime,
        )
        val sellTx = TransactionRecord(
            id = "s1",
            type = TransactionType.INCOME.name,
            amount = 5000.0,
            currency = CurrencyOption.TRY.code,
            category = CATEGORY_BIST_STOCK,
            merchant = "THYAO",
            stockTicker = "THYAO",
            stockQuantity = 10.0,
            stockUnitPrice = 500.0,
            transactionDate = sellTime,
        )

        assertTrue(buyTx.isBistBuy)
        assertTrue(buyTx.isBistAsset)
        assertFalse(buyTx.isCashExpense)

        assertTrue(sellTx.isBistSell)
        assertTrue(sellTx.isBistAsset)
        assertFalse(sellTx.isCashIncome)

        val summary = computeBistPortfolio(
            records = listOf(buyTx, sellTx),
            exchangeRates = ExchangeRates(),
            liveQuotes = emptyMap(),
        )
        assertTrue(summary.hasActivity)
        assertTrue(summary.holdings.isEmpty())
        assertEquals(1, summary.closedTrades.size)
        assertEquals("THYAO", summary.closedTrades.first().ticker)
        assertEquals(0.0, summary.totalCurrentValueTry, 0.01)
        assertEquals(2000.0, summary.realizedProfitLossTry, 0.01)
        assertEquals(2000.0, summary.totalProfitLossTry, 0.01)
    }

    @Test
    fun incomeCategories_removeYatirimButKeepBorsaHissesi() {
        val names = LedgerDefaults.incomeCategories.map { it.name }
        assertFalse(names.contains("Yatırım"))
        assertTrue(names.contains(CATEGORY_BIST_STOCK))
    }

    @Test
    fun bistPortfolio_replaysCashBalanceTransfersAndPreservesHistoryLog() {
        fun ts(day: Int, hour: Int = 12): Timestamp = Timestamp(
            Calendar.getInstance().apply {
                set(2026, Calendar.DECEMBER, day, hour, 0, 0)
            }.time
        )

        val borsaId = LedgerRepository.BORSA_ACCOUNT_ID
        val bankId = "bank_1"
        val borsaIds = setOf(borsaId)

        // 1. Buy 3000 -> cash 0 (never negative), stocks 3000, portfolio 3000
        val buy1 = TransactionRecord(
            id = "b1",
            type = TransactionType.EXPENSE.name,
            amount = 3000.0,
            currency = CurrencyOption.TRY.code,
            category = CATEGORY_BIST_STOCK,
            merchant = "THYAO",
            accountId = borsaId,
            stockTicker = "THYAO",
            stockQuantity = 10.0,
            stockUnitPrice = 300.0,
            transactionDate = ts(1),
        )
        val afterBuy1 = computeBistPortfolio(listOf(buy1), ExchangeRates(), emptyMap(), borsaIds)
        assertEquals(0.0, afterBuy1.borsaCashBalanceTry, 0.01)
        assertEquals(3000.0, afterBuy1.totalCurrentValueTry, 0.01)
        assertEquals(3000.0, afterBuy1.totalPortfolioValueTry, 0.01)

        // 2. Sell 5000 -> cash 5000, stocks 0, portfolio 5000, realized +2000
        val sell1 = TransactionRecord(
            id = "s1",
            type = TransactionType.INCOME.name,
            amount = 5000.0,
            currency = CurrencyOption.TRY.code,
            category = CATEGORY_BIST_STOCK,
            merchant = "THYAO",
            accountId = borsaId,
            stockTicker = "THYAO",
            stockQuantity = 10.0,
            stockUnitPrice = 500.0,
            transactionDate = ts(5),
        )
        val afterSell1 = computeBistPortfolio(listOf(buy1, sell1), ExchangeRates(), emptyMap(), borsaIds)
        assertEquals(5000.0, afterSell1.borsaCashBalanceTry, 0.01)
        assertEquals(0.0, afterSell1.totalCurrentValueTry, 0.01)
        assertEquals(5000.0, afterSell1.totalPortfolioValueTry, 0.01)
        assertEquals(2000.0, afterSell1.realizedProfitLossTry, 0.01)

        // 3. Transfer 5000 out of Borsa -> cash 0, portfolio 0, realized +2000 & log preserved
        val transferOut = TransactionRecord(
            id = "t_out",
            type = TransactionType.TRANSFER.name,
            amount = 5000.0,
            currency = CurrencyOption.TRY.code,
            category = "Transfer",
            accountId = borsaId,
            toAccountId = bankId,
            transactionDate = ts(6),
        )
        val afterOut = computeBistPortfolio(listOf(buy1, sell1, transferOut), ExchangeRates(), emptyMap(), borsaIds)
        assertEquals(0.0, afterOut.borsaCashBalanceTry, 0.01)
        assertEquals(0.0, afterOut.totalCurrentValueTry, 0.01)
        assertEquals(0.0, afterOut.totalPortfolioValueTry, 0.01)
        assertEquals(2000.0, afterOut.realizedProfitLossTry, 0.01)
        assertEquals(3, afterOut.tradeHistory.size)
        assertTrue(afterOut.tradeHistory.any { it.kind == BistTradeLogKind.TRANSFER_OUT })

        // 4. Transfer 10000 into Borsa + buy 4000 -> cash 6000, stocks 4000, portfolio 10000
        val transferIn = TransactionRecord(
            id = "t_in",
            type = TransactionType.TRANSFER.name,
            amount = 10000.0,
            currency = CurrencyOption.TRY.code,
            category = "Transfer",
            accountId = bankId,
            toAccountId = borsaId,
            transactionDate = ts(8),
        )
        val buy2 = TransactionRecord(
            id = "b2",
            type = TransactionType.EXPENSE.name,
            amount = 4000.0,
            currency = CurrencyOption.TRY.code,
            category = CATEGORY_BIST_STOCK,
            merchant = "ASELS",
            accountId = borsaId,
            stockTicker = "ASELS",
            stockQuantity = 20.0,
            stockUnitPrice = 200.0,
            transactionDate = ts(9),
        )
        val afterRebuy = computeBistPortfolio(
            listOf(buy1, sell1, transferOut, transferIn, buy2),
            ExchangeRates(),
            emptyMap(),
            borsaIds,
        )
        assertEquals(6000.0, afterRebuy.borsaCashBalanceTry, 0.01)
        assertEquals(4000.0, afterRebuy.totalCurrentValueTry, 0.01)
        assertEquals(10000.0, afterRebuy.totalPortfolioValueTry, 0.01)
        assertEquals(2000.0, afterRebuy.realizedProfitLossTry, 0.01)
        assertEquals(5, afterRebuy.tradeHistory.size)
    }

    @Test
    fun bistSettlement_skipsWeekendsAndSeparatesPendingVsSettledCash() {
        val cal = Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, 18, 12, 0, 0) } // Friday
        val fridayMillis = cal.timeInMillis
        val fridayPlus2 = Calendar.getInstance().apply { timeInMillis = addBusinessDaysMillis(fridayMillis, 2) }
        assertEquals(Calendar.TUESDAY, fridayPlus2.get(Calendar.DAY_OF_WEEK))
        assertEquals(22, fridayPlus2.get(Calendar.DAY_OF_MONTH))

        val borsaId = LedgerRepository.BORSA_ACCOUNT_ID
        val nowDec21 = Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, 21, 12, 0, 0) }.timeInMillis

        val buyTx = TransactionRecord(
            id = "b_t2",
            type = TransactionType.EXPENSE.name,
            amount = 3000.0,
            currency = CurrencyOption.TRY.code,
            category = CATEGORY_BIST_STOCK,
            merchant = "THYAO",
            accountId = borsaId,
            stockTicker = "THYAO",
            stockQuantity = 10.0,
            stockUnitPrice = 300.0,
            transactionDate = Timestamp(Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, 1, 12, 0, 0) }.time),
        )
        // Sale on Dec 21 with T+2 -> settles Dec 23 (pending on Dec 21)
        val pendingSell = TransactionRecord(
            id = "s_pending",
            type = TransactionType.INCOME.name,
            amount = 5000.0,
            currency = CurrencyOption.TRY.code,
            category = CATEGORY_BIST_STOCK,
            merchant = "THYAO",
            accountId = borsaId,
            stockTicker = "THYAO",
            stockQuantity = 10.0,
            stockUnitPrice = 500.0,
            transactionDate = Timestamp(java.util.Date(nowDec21)),
            settlementDate = Timestamp(java.util.Date(addBusinessDaysMillis(nowDec21, 2))),
        )
        val summaryPending = computeBistPortfolio(
            records = listOf(buyTx, pendingSell),
            exchangeRates = ExchangeRates(),
            liveQuotes = emptyMap(),
            borsaAccountIds = setOf(borsaId),
            nowMillis = nowDec21,
        )
        assertEquals(0.0, summaryPending.borsaCashBalanceTry, 0.01)
        assertEquals(5000.0, summaryPending.pendingSettlementTry, 0.01)
        assertEquals(5000.0, summaryPending.totalPortfolioValueTry, 0.01)
        assertTrue(summaryPending.tradeHistory.first { it.id == "s_pending" }.isPendingSettlement)

        // Past sale on Dec 10 with T+2 -> settled Dec 14 (<= Dec 21)
        val dec10 = Calendar.getInstance().apply { set(2026, Calendar.DECEMBER, 10, 12, 0, 0) }.timeInMillis
        val pastSell = pendingSell.copy(
            id = "s_past",
            transactionDate = Timestamp(java.util.Date(dec10)),
            settlementDate = Timestamp(java.util.Date(addBusinessDaysMillis(dec10, 2))),
        )
        val summarySettled = computeBistPortfolio(
            records = listOf(buyTx, pastSell),
            exchangeRates = ExchangeRates(),
            liveQuotes = emptyMap(),
            borsaAccountIds = setOf(borsaId),
            nowMillis = nowDec21,
        )
        assertEquals(5000.0, summarySettled.borsaCashBalanceTry, 0.01)
        assertEquals(0.0, summarySettled.pendingSettlementTry, 0.01)
        assertFalse(summarySettled.tradeHistory.first { it.id == "s_past" }.isPendingSettlement)

        // Active stock profit is excluded from net balance: cashNet + totalCostTry stays at original capital
        val liveQuote = BistQuote(ticker = "THYAO", priceTry = 450.0, currency = "TRY")
        val activeSummary = computeBistPortfolio(
            records = listOf(buyTx),
            exchangeRates = ExchangeRates(),
            liveQuotes = mapOf("THYAO" to liveQuote),
            borsaAccountIds = setOf(borsaId),
            nowMillis = nowDec21,
        )
        assertEquals(4500.0, activeSummary.totalCurrentValueTry, 0.01)
        assertEquals(3000.0, activeSummary.totalCostTry, 0.01)
        assertEquals(1500.0, activeSummary.unrealizedProfitLossTry, 0.01)
        val netBalanceFromSalary10k = (10000.0 - 3000.0) + (activeSummary.totalCostTry - activeSummary.pendingSettlementTry)
        assertEquals(10000.0, netBalanceFromSalary10k, 0.01)
    }

    @Test
    fun mergeCategoriesForType_replacesDefaultCategoryInPlace() {
        val ovId = LedgerDefaults.builtInCategoryOverrideId(TransactionType.EXPENSE, "Market")
        val overrides = listOf(
            CustomCategory(id = ovId, name = "Süpermarket", type = TransactionType.EXPENSE.name, iconKey = "bank"),
            CustomCategory(id = "custom_1", name = "Kahve", type = TransactionType.EXPENSE.name, iconKey = "restaurant"),
        )
        val merged = LedgerDefaults.mergeCategoriesForType(TransactionType.EXPENSE, overrides)
        val marketReplacement = merged.firstOrNull { it.originalDefaultName == "Market" }
        assertTrue(marketReplacement != null)
        assertEquals("Süpermarket", marketReplacement?.name)
        assertEquals("bank", marketReplacement?.iconKey)
        assertTrue(marketReplacement?.isDefaultOverride == true)
        assertFalse(merged.any { it.name == "Market" })
        assertTrue(merged.any { it.name == "Kahve" && it.isCustom })
    }

    @Test
    fun networkStatus_allowsSyncWhenVpnIsActive() {
        val vpnOnly = NetworkStatus(isOnline = true, isWifi = false, isCellular = false, isVpn = true)
        assertTrue(vpnOnly.allowsSync(SyncNetworkMode.WIFI_AND_CELLULAR))
        assertTrue(vpnOnly.allowsSync(SyncNetworkMode.WIFI_ONLY))
        assertFalse(vpnOnly.allowsSync(SyncNetworkMode.CELLULAR_ONLY))

        val vpnOnWifi = NetworkStatus(isOnline = true, isWifi = true, isCellular = false, isVpn = true)
        assertTrue(vpnOnWifi.allowsSync(SyncNetworkMode.WIFI_ONLY))
        assertTrue(vpnOnWifi.allowsSync(SyncNetworkMode.WIFI_AND_CELLULAR))

        val vpnOnCellular = NetworkStatus(isOnline = true, isWifi = false, isCellular = true, isVpn = true)
        assertFalse(vpnOnCellular.allowsSync(SyncNetworkMode.WIFI_ONLY))
        assertTrue(vpnOnCellular.allowsSync(SyncNetworkMode.CELLULAR_ONLY))
        assertTrue(vpnOnCellular.allowsSync(SyncNetworkMode.WIFI_AND_CELLULAR))

        val offlineVpn = NetworkStatus(isOnline = false, isWifi = false, isCellular = false, isVpn = true)
        assertFalse(offlineVpn.allowsSync(SyncNetworkMode.WIFI_AND_CELLULAR))
        assertFalse(offlineVpn.allowsSync(SyncNetworkMode.WIFI_ONLY))
    }

    @Test
    fun quickTileLabel_usesCleanLabel() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val tileLabel = context.getString(R.string.quick_tile_expense_label)
        assertEquals("Gider Ekle", tileLabel)
    }

    @Test
    fun unifiedPagerMapping_keepsNavIndicatorAlignedAcrossFourMainPages() {
        assertEquals(4, PagerRoute.entries.size)
        assertEquals(0, pageIndexFor(LedgerTab.OVERVIEW, TransactionsSubTab.LIST, AccountsSubTab.ACCOUNTS))
        assertEquals(1, pageIndexFor(LedgerTab.TRANSACTIONS, TransactionsSubTab.LIST, AccountsSubTab.ACCOUNTS))
        assertEquals(1, pageIndexFor(LedgerTab.TRANSACTIONS, TransactionsSubTab.ANALYTICS, AccountsSubTab.ACCOUNTS))
        assertEquals(2, pageIndexFor(LedgerTab.ACCOUNTS, TransactionsSubTab.LIST, AccountsSubTab.ACCOUNTS))
        assertEquals(2, pageIndexFor(LedgerTab.ACCOUNTS, TransactionsSubTab.LIST, AccountsSubTab.DEBTS))
        assertEquals(3, pageIndexFor(LedgerTab.SETTINGS, TransactionsSubTab.LIST, AccountsSubTab.ACCOUNTS))

        assertEquals(0f, mainTabProgressFor(-0.5f), 0.001f)
        assertEquals(0f, mainTabProgressFor(0f), 0.001f)
        assertEquals(0.5f, mainTabProgressFor(0.5f), 0.001f)
        assertEquals(1f, mainTabProgressFor(1f), 0.001f)
        assertEquals(1.5f, mainTabProgressFor(1.5f), 0.001f)
        assertEquals(2f, mainTabProgressFor(2f), 0.001f)
        assertEquals(2.5f, mainTabProgressFor(2.5f), 0.001f)
        assertEquals(3f, mainTabProgressFor(3f), 0.001f)
        assertEquals(3f, mainTabProgressFor(4f), 0.001f)
        assertEquals(PagerRoute.SETTINGS, PagerRoute.entries[3])
    }

    @Test
    fun bistSellAvailability_enforcesChronologicalLotOwnership() {
        fun dateMillis(day: Int, hour: Int = 12): Long = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, day, hour, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        // Case 1: Bought 100 on Dec 22 -> trying to sell on Dec 10 must allow 0 lots
        val historyFutureBuy = listOf(
            BistTradeLogEntry(
                id = "b_dec22",
                kind = BistTradeLogKind.BUY,
                ticker = "THYAO",
                quantity = 100.0,
                amountTry = 30000.0,
                dateMillis = dateMillis(22),
            )
        )
        val availDec10 = computeBistSellAvailability(historyFutureBuy, "THYAO", dateMillis(10))
        assertEquals(0.0, availDec10.heldAtDate, 0.001)
        assertEquals(0.0, availDec10.maxSellableLots, 0.001)
        assertEquals(dateMillis(22), availDec10.earliestBuyDateMillis)
        assertFalse(availDec10.constrainedByLaterSale)

        // Same day earlier hour also disallowed
        val availDec22Early = computeBistSellAvailability(historyFutureBuy, "THYAO", dateMillis(22, hour = 9))
        assertEquals(0.0, availDec22Early.maxSellableLots, 0.001)

        // Dec 22 later hour allows full 100 lots
        val availDec22After = computeBistSellAvailability(historyFutureBuy, "THYAO", dateMillis(22, hour = 15))
        assertEquals(100.0, availDec22After.maxSellableLots, 0.001)

        // Case 2: Bought 100 on Dec 1, sold 80 on Dec 15 -> Dec 10 sale capped at 20 lots
        val historyWithLaterSale = listOf(
            BistTradeLogEntry(
                id = "b_dec1",
                kind = BistTradeLogKind.BUY,
                ticker = "THYAO",
                quantity = 100.0,
                amountTry = 30000.0,
                dateMillis = dateMillis(1),
            ),
            BistTradeLogEntry(
                id = "s_dec15",
                kind = BistTradeLogKind.SELL,
                ticker = "THYAO",
                quantity = 80.0,
                amountTry = 28000.0,
                dateMillis = dateMillis(15),
            ),
        )
        val availBetween = computeBistSellAvailability(historyWithLaterSale, "THYAO", dateMillis(10))
        assertEquals(100.0, availBetween.heldAtDate, 0.001)
        assertEquals(20.0, availBetween.maxSellableLots, 0.001)
        assertTrue(availBetween.constrainedByLaterSale)

        // Editing s_dec15 itself excludes it so 100 lots remain available on Dec 15
        val availEditingSell = computeBistSellAvailability(
            historyWithLaterSale,
            "THYAO",
            dateMillis(15),
            excludeTransactionId = "s_dec15",
        )
        assertEquals(100.0, availEditingSell.maxSellableLots, 0.001)

        // Case 3: Moving b_dec1 to Dec 22 conflicts with existing s_dec15 sale (80 lot deficit)
        val moveBuyConflict = findBistTimelineConflict(
            tradeHistory = historyWithLaterSale,
            replacedTransactionId = "b_dec1",
            replacementTicker = "THYAO",
            replacementQuantity = 100.0,
            replacementDateMillis = dateMillis(22),
        )
        assertTrue(moveBuyConflict != null)
        assertEquals(80.0, moveBuyConflict?.deficitLots ?: 0.0, 0.001)
        assertEquals(dateMillis(15), moveBuyConflict?.conflictDateMillis)

        // Reducing b_dec1 to 50 lots also conflicts (30 lot deficit)
        val shrinkBuyConflict = findBistTimelineConflict(
            tradeHistory = historyWithLaterSale,
            replacedTransactionId = "b_dec1",
            replacementTicker = "THYAO",
            replacementQuantity = 50.0,
            replacementDateMillis = dateMillis(1),
        )
        assertTrue(shrinkBuyConflict != null)
        assertEquals(30.0, shrinkBuyConflict?.deficitLots ?: 0.0, 0.001)

        // Keeping b_dec1 at 90 lots on Dec 2 has no conflict
        val validBuyEdit = findBistTimelineConflict(
            tradeHistory = historyWithLaterSale,
            replacedTransactionId = "b_dec1",
            replacementTicker = "THYAO",
            replacementQuantity = 90.0,
            replacementDateMillis = dateMillis(2),
        )
        assertEquals(null, validBuyEdit)
    }

    @Test
    fun formatters_neverEmitSignedZero() {
        assertFalse(formatCurrency(-0.0, CurrencyOption.TRY).startsWith("-"))
        assertFalse(formatCurrency(-0.001, CurrencyOption.TRY).startsWith("-"))
        assertEquals("0₺", formatCurrency(-0.004, CurrencyOption.TRY))

        assertEquals("0₺", formatSignedAmount(0.0, TransactionType.EXPENSE, CurrencyOption.TRY))
        assertEquals("0₺", formatSignedAmount(-0.002, TransactionType.EXPENSE, CurrencyOption.TRY))
        assertEquals("0₺", formatSignedAmount(0.002, TransactionType.INCOME, CurrencyOption.TRY))

        assertEquals("0₺", formatCompactAmount(-0.0, CurrencyOption.TRY))
        assertEquals("0₺", formatCompactAmount(-0.001, CurrencyOption.TRY))
    }

    @Test
    fun computeNetBalance_countsOnlySettledInvestmentCashAndNonInvestmentAccounts() {
        val bank = AccountRecord(
            id = "bank_1",
            name = "Ziraat",
            group = AccountGroup.BANK.name,
            currency = CurrencyOption.TRY.code,
            initialBalance = 5000.0,
        )
        val cash = AccountRecord(
            id = "cash_1",
            name = "Nakit",
            group = AccountGroup.CASH.name,
            currency = CurrencyOption.TRY.code,
            initialBalance = 1200.0,
        )
        val borsa = AccountRecord(
            id = "bist_1",
            name = "Midas",
            group = AccountGroup.INVESTMENT.name,
            currency = CurrencyOption.TRY.code,
            initialBalance = 99999.0, // ignored in favor of settled cash parameter
        )
        val net = computeNetBalance(
            accounts = listOf(bank, cash, borsa),
            transactions = emptyList(),
            borsaCashBalanceTry = 3000.0,
            currency = CurrencyOption.TRY,
            exchangeRates = ExchangeRates(),
        )
        assertEquals(9200.0, net, 0.001)
    }

    @Test
    fun openingHoldings_integrateIntoPortfolioAndSellAvailability() {
        val dec1 = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 1, 10, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val dec10 = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 10, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val opening = BistOpeningHolding(
            id = "open_thyao",
            accountId = "bist_1",
            accountName = "Midas",
            ticker = "THYAO",
            lots = 20.0,
            avgCostPerLotTry = 250.0,
            createdAt = Timestamp(java.util.Date(dec1)),
        )
        val summary = computeBistPortfolio(
            records = emptyList(),
            exchangeRates = ExchangeRates(),
            liveQuotes = mapOf("THYAO" to BistQuote(ticker = "THYAO", priceTry = 300.0, currency = "TRY")),
            borsaAccountIds = setOf("bist_1"),
            borsaInitialBalanceTry = 0.0,
            nowMillis = dec10,
            openingHoldings = listOf(opening),
        )
        assertEquals(1, summary.holdings.size)
        assertEquals(20.0, summary.holdings.first().totalLots, 0.001)
        assertEquals(5000.0, summary.totalCostTry, 0.001)
        assertEquals(6000.0, summary.totalCurrentValueTry, 0.001)
        assertEquals(0.0, summary.borsaCashBalanceTry, 0.001)

        val openingLog = summary.tradeHistory.firstOrNull { it.isOpening }
        assertTrue(openingLog != null)
        val avail = computeBistSellAvailability(summary.tradeHistory, "THYAO", dec10)
        assertEquals(20.0, avail.maxSellableLots, 0.001)
    }

    @Test
    fun applyAccountGroupOrder_respectsSavedOrderAndKeepsUnlistedGroups() {
        val defaultGroups = AccountGroup.managementGroups
        val reordered = applyAccountGroupOrder(
            groups = defaultGroups,
            savedOrder = listOf(AccountGroup.INVESTMENT.name, AccountGroup.CASH.name),
        )
        assertEquals(AccountGroup.INVESTMENT, reordered[0])
        assertEquals(AccountGroup.CASH, reordered[1])
        assertEquals(defaultGroups.size, reordered.size)
    }

    @Test
    fun recurrenceNextOccurrenceMillis_advancesMonthlyRuleForEarlyExecute() {
        val jan22 = Calendar.getInstance().apply {
            set(2027, Calendar.JANUARY, 22, 9, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val feb22 = RecurrencePeriod.MONTHLY.nextOccurrenceMillis(jan22)
        val cal = Calendar.getInstance().apply { timeInMillis = feb22 }
        assertEquals(2027, cal.get(Calendar.YEAR))
        assertEquals(Calendar.FEBRUARY, cal.get(Calendar.MONTH))
        assertEquals(22, cal.get(Calendar.DAY_OF_MONTH))
    }

    @Test
    fun creditCardInstallments_trackRemainingAndAdvanceOnEarlyPay() {
        fun dayMillis(monthOffset: Int): Long = Calendar.getInstance().apply {
            set(2026, Calendar.DECEMBER, 22, 10, 0, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.MONTH, monthOffset)
        }.timeInMillis

        val now = dayMillis(0)
        val t1 = TransactionRecord(
            id = "inst_1",
            type = TransactionType.EXPENSE.name,
            amount = 1000.0,
            category = "Alışveriş",
            merchant = "Laptop",
            paymentMethod = "Kredi Kartı",
            accountName = "Bonus",
            installmentGroupId = "grp_1",
            installmentIndex = 1,
            installmentCount = 3,
            transactionDate = Timestamp(java.util.Date(dayMillis(-1))),
        )
        val t2 = TransactionRecord(
            id = "inst_2",
            type = TransactionType.EXPENSE.name,
            amount = 1000.0,
            category = "Alışveriş",
            merchant = "Laptop",
            paymentMethod = "Kredi Kartı",
            accountName = "Bonus",
            installmentGroupId = "grp_1",
            installmentIndex = 2,
            installmentCount = 3,
            transactionDate = Timestamp(java.util.Date(dayMillis(1))),
        )
        val t3 = TransactionRecord(
            id = "inst_3",
            type = TransactionType.EXPENSE.name,
            amount = 1000.0,
            category = "Alışveriş",
            merchant = "Laptop",
            paymentMethod = "Kredi Kartı",
            accountName = "Bonus",
            installmentGroupId = "grp_1",
            installmentIndex = 3,
            installmentCount = 3,
            transactionDate = Timestamp(java.util.Date(dayMillis(2))),
        )

        val initialAnalytics = computeSubscriptionAnalytics(
            rules = emptyList(),
            currency = CurrencyOption.TRY,
            exchangeRates = ExchangeRates(),
            nowMillis = now,
            transactions = listOf(t1, t2, t3),
        )
        assertEquals(1, initialAnalytics.installments.size)
        val plan1 = initialAnalytics.installments.first()
        assertEquals("inst_2", plan1.nextInstallment.id)
        assertEquals(2, plan1.nextIndex)
        assertEquals(3, plan1.totalCount)
        assertEquals(2, plan1.remainingCount)
        assertEquals(2000.0, plan1.remainingAmount, 0.001)

        // Simulate paying t2 early (moving its transactionDate to nowMillis)
        val paidT2 = t2.copy(transactionDate = Timestamp(java.util.Date(now)))
        val afterPayOne = computeCreditCardInstallments(listOf(t1, paidT2, t3), now)
        assertEquals(1, afterPayOne.size)
        assertEquals("inst_3", afterPayOne.first().nextInstallment.id)
        assertEquals(3, afterPayOne.first().nextIndex)
        assertEquals(1, afterPayOne.first().remainingCount)
        assertEquals(1000.0, afterPayOne.first().remainingAmount, 0.001)

        // Simulate paying final installment t3
        val paidT3 = t3.copy(transactionDate = Timestamp(java.util.Date(now)))
        val afterPayAll = computeCreditCardInstallments(listOf(t1, paidT2, paidT3), now)
        assertEquals(0, afterPayAll.size)
    }

    @Test
    fun recurringRule_localUpdatePersistsEditedFieldsAndCustomPeriod() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, LocalLedgerDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = db.ledgerDao()
            val t0 = 1_766_000_000_000L
            val initial = LocalRecurringEntity(
                id = "rule_1",
                type = TransactionType.EXPENSE.name,
                amount = 299.0,
                currency = CurrencyOption.TRY.code,
                category = "Abonelik",
                merchant = "Spotify",
                paymentMethod = "Kredi Kartı",
                note = "Aile",
                accountId = "acc_1",
                accountName = "Bonus",
                period = RecurrencePeriod.MONTHLY.code,
                customIntervalValue = null,
                customIntervalUnit = null,
                nextRunAtMillis = t0,
                lastGeneratedAtMillis = null,
                isActive = true,
                createdAtMillis = t0,
                updatedAtMillis = t0,
            )
            dao.upsertRecurringRule(initial)

            val updatedNext = t0 + 86_400_000L * 14
            dao.upsertRecurringRule(
                initial.copy(
                    type = TransactionType.INCOME.name,
                    amount = 1500.0,
                    currency = CurrencyOption.USD.code,
                    category = "Maaş",
                    merchant = "Freelance",
                    period = RecurrencePeriod.CUSTOM.code,
                    customIntervalValue = 2,
                    customIntervalUnit = RecurrenceUnit.WEEK.code,
                    nextRunAtMillis = updatedNext,
                    isActive = false,
                    updatedAtMillis = t0 + 5_000L,
                )
            )
            val saved = dao.getAllRecurringRules().first { it.id == "rule_1" }.toRecurringRuleRecord()
            assertEquals(LOCAL_USER_ID, saved.userId)
            assertEquals(TransactionType.INCOME, saved.parsedType)
            assertEquals(1500.0, saved.amount, 0.001)
            assertEquals(CurrencyOption.USD, saved.parsedCurrency)
            assertEquals("Freelance", saved.merchant)
            assertEquals(RecurrencePeriod.CUSTOM, saved.parsedPeriod)
            assertEquals(2, saved.customIntervalValue)
            assertEquals(RecurrenceUnit.WEEK, saved.parsedCustomUnit)
            assertEquals("Her 2 Hafta", saved.displayPeriodLabel)
            assertEquals(updatedNext, saved.nextRunAt?.toDate()?.time)
            assertFalse(saved.isActive)
        } finally {
            db.close()
        }
    }
}
