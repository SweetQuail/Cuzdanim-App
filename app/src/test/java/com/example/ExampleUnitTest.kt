package com.example

import com.example.data.BistQuote
import com.example.data.CATEGORY_BIST_STOCK
import com.example.data.CurrencyOption
import com.example.data.ExchangeRates
import com.example.data.LedgerDefaults
import com.example.data.RecurrencePeriod
import com.example.data.RecurrenceUnit
import com.example.data.TransactionRecord
import com.example.data.TransactionType
import com.example.data.computeBistPortfolio
import com.example.util.CalculatorEvaluator
import com.example.util.buildTransactionsCsv
import com.example.util.parseTransactionsCsv
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.Date

class ExampleUnitTest {
    @Test
    fun csvExportAndImport_roundTripsTransfersAndQuotedFields() {
        val records = listOf(
            TransactionRecord(
                id = "1",
                type = TransactionType.EXPENSE.name,
                amount = 245.50,
                currency = CurrencyOption.TRY.code,
                category = "Market",
                merchant = "BİM, Şube 4",
                paymentMethod = "Kredi Kartı",
                note = "Haftalık alışveriş",
                deviceLabel = "Telefon",
                accountName = "World Kart",
                transactionDate = Timestamp(Date(1730000000000L)),
            ),
            TransactionRecord(
                id = "2",
                type = TransactionType.TRANSFER.name,
                amount = 1500.0,
                currency = CurrencyOption.TRY.code,
                category = "Hesap Transferi",
                merchant = "VakıfBank → Yapı Kredi",
                paymentMethod = "Havale / EFT",
                deviceLabel = "Tablet",
                accountName = "VakıfBank",
                toAccountName = "Yapı Kredi",
                commission = 4.25,
                transactionDate = Timestamp(Date(1730003600000L)),
            ),
        )

        val csv = buildTransactionsCsv(records)
        val parsed = parseTransactionsCsv(csv)

        assertEquals(2, parsed.size)
        assertEquals(TransactionType.EXPENSE, parsed[0].type)
        assertEquals(245.50, parsed[0].amount, 0.001)
        assertEquals("BİM, Şube 4", parsed[0].merchant)
        assertEquals("World Kart", parsed[0].accountName)

        assertEquals(TransactionType.TRANSFER, parsed[1].type)
        assertEquals(1500.0, parsed[1].amount, 0.001)
        assertEquals("VakıfBank", parsed[1].accountName)
        assertEquals("Yapı Kredi", parsed[1].toAccountName)
        assertEquals(4.25, parsed[1].commission ?: 0.0, 0.001)
    }

    @Test
    fun csvImport_supportsSemicolonAndLegacyColumns() {
        val raw = """
            Tarih;Tür;Tutar;Konu;Nereden;Ödeme Yöntemi;Cihaz;Not
            2025-03-14 10:30;Gelir;12500,50;Burs;KYK;Havale / EFT;Telefon;Mart ayı bursu
        """.trimIndent()

        val parsed = parseTransactionsCsv(raw)
        assertEquals(1, parsed.size)
        assertEquals(TransactionType.INCOME, parsed[0].type)
        assertEquals(12500.50, parsed[0].amount, 0.001)
        assertEquals("Burs", parsed[0].category)
        assertNull(parsed[0].commission)
    }

    @Test
    fun iconPickerKeys_fills5ColumnGridEvenly() {
        assertTrue(LedgerDefaults.iconPickerKeys.size >= 20)
        assertEquals(0, LedgerDefaults.iconPickerKeys.size % 5)
    }

    @Test
    fun calculatorEvaluator_evaluatesTurkishExpressions() {
        assertEquals(150.5, CalculatorEvaluator.evaluate("100,5+50") ?: 0.0, 0.001)
        assertEquals(250.0, CalculatorEvaluator.evaluate("500÷2") ?: 0.0, 0.001)
    }

    @Test
    fun recurrencePeriod_computesNextOccurrences() {
        val baseCal = Calendar.getInstance().apply {
            set(2026, Calendar.JANUARY, 15, 10, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val base = baseCal.timeInMillis

        val nextMonthly = Calendar.getInstance().apply {
            timeInMillis = RecurrencePeriod.MONTHLY.nextOccurrenceMillis(base)
        }
        assertEquals(Calendar.FEBRUARY, nextMonthly.get(Calendar.MONTH))
        assertEquals(15, nextMonthly.get(Calendar.DAY_OF_MONTH))

        val nextDaily = RecurrencePeriod.DAILY.nextOccurrenceMillis(base)
        assertEquals(24L * 60L * 60L * 1000L, nextDaily - base)

        val nextCustomDays = RecurrencePeriod.CUSTOM.nextOccurrenceMillis(base, 3, RecurrenceUnit.DAY)
        assertEquals(3L * 24L * 60L * 60L * 1000L, nextCustomDays - base)

        val nextCustomWeeks = RecurrencePeriod.CUSTOM.nextOccurrenceMillis(base, 2, RecurrenceUnit.WEEK)
        assertEquals(14L * 24L * 60L * 60L * 1000L, nextCustomWeeks - base)

        val nextCustomMonths = Calendar.getInstance().apply {
            timeInMillis = RecurrencePeriod.CUSTOM.nextOccurrenceMillis(base, 3, RecurrenceUnit.MONTH)
        }
        assertEquals(Calendar.APRIL, nextCustomMonths.get(Calendar.MONTH))

        val nextCustomYears = Calendar.getInstance().apply {
            timeInMillis = RecurrencePeriod.CUSTOM.nextOccurrenceMillis(base, 2, RecurrenceUnit.YEAR)
        }
        assertEquals(2028, nextCustomYears.get(Calendar.YEAR))

        assertEquals(
            "Her 2 Hafta",
            RecurrencePeriod.formatLabel(RecurrencePeriod.CUSTOM, 2, RecurrenceUnit.WEEK.code),
        )
    }

    @Test
    fun bistPortfolio_excludesStockFromCashExpenseAndComputesLivePnL() {
        val stockTx = TransactionRecord(
            id = "s1",
            type = TransactionType.EXPENSE.name,
            amount = 2000.0,
            currency = CurrencyOption.TRY.code,
            category = CATEGORY_BIST_STOCK,
            merchant = "BIST: THYAO",
            stockTicker = "THYAO",
            stockQuantity = 10.0,
            stockUnitPrice = 200.0,
        )
        val foodTx = TransactionRecord(
            id = "e1",
            type = TransactionType.EXPENSE.name,
            amount = 350.0,
            currency = CurrencyOption.TRY.code,
            category = "Yemek",
            merchant = "Lokanta",
        )
        assertTrue(stockTx.isBistAsset)
        assertFalse(stockTx.isCashExpense)
        assertFalse(foodTx.isBistAsset)
        assertTrue(foodTx.isCashExpense)

        val portfolio = computeBistPortfolio(
            records = listOf(stockTx, foodTx),
            exchangeRates = ExchangeRates(),
            liveQuotes = mapOf("THYAO" to BistQuote("THYAO", 250.0)),
        )
        assertEquals(1, portfolio.holdings.size)
        val thyao = portfolio.holdings.first()
        assertEquals(10.0, thyao.totalLots, 0.001)
        assertEquals(2500.0, thyao.currentValueTry, 0.001)
        assertEquals(500.0, thyao.profitLossTry, 0.001)
        assertEquals(25.0, thyao.profitLossPercent, 0.001)
        assertTrue(thyao.hasLiveQuote)
    }
}
