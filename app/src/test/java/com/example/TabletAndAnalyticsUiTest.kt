package com.example

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.data.AccountGroup
import com.example.data.AccountRecord
import com.example.data.BistHoldingPosition
import com.example.data.BistPortfolioSummary
import com.example.data.CATEGORY_BIST_STOCK
import com.example.data.CategoryOption
import com.example.data.CurrencyOption
import com.example.data.ExchangeRates
import com.example.data.LedgerDefaults
import com.example.data.TransactionRecord
import com.example.data.TransactionType
import com.example.data.UiState
import com.example.ui.QuickEntryRequest
import com.example.ui.components.QuickEntrySheet
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.theme.CuzdanimTheme
import com.example.ui.theme.ThemeMode
import com.example.util.DraftPreferences
import com.example.util.EntryDraft
import com.google.firebase.Timestamp
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Date

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w800dp-h1280dp-xhdpi")
class TabletAndAnalyticsUiTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun quickEntrySheet_onTablet_supportsIntrinsics_categoryExpand_andModeSwitches() {
        val context = composeRule.activity
        DraftPreferences.saveDraft(
            context,
            EntryDraft(
                id = "d_tablet_1",
                type = TransactionType.EXPENSE,
                amountInput = "125",
                category = "Market",
                merchant = "Migros",
            ),
        )
        val extraCategories = LedgerDefaults.expenseCategories + listOf(
            CategoryOption(name = "Kahve", type = TransactionType.EXPENSE, iconKey = "coffee", isCustom = true),
            CategoryOption(name = "Evcil Hayvan", type = TransactionType.EXPENSE, iconKey = "pets", isCustom = true),
            CategoryOption(name = "Spor", type = TransactionType.EXPENSE, iconKey = "fitness", isCustom = true),
            CategoryOption(name = "Kitap", type = TransactionType.EXPENSE, iconKey = "book", isCustom = true),
        )
        val accounts = listOf(
            AccountRecord(id = "a1", name = "Nakit Cüzdan", group = AccountGroup.CASH.name, initialBalance = 1500.0),
            AccountRecord(id = "a2", name = "Garanti Banka", group = AccountGroup.BANK.name, initialBalance = 25000.0),
            AccountRecord(id = "a3", name = "Bonus Kart", group = AccountGroup.CREDIT_CARD.name, statementDay = 15, dueDay = 25),
            AccountRecord(id = "a4", name = "Midas Borsa", group = AccountGroup.INVESTMENT.name, initialBalance = 5000.0),
        )
        val portfolio = BistPortfolioSummary(
            holdings = listOf(
                BistHoldingPosition(
                    ticker = "THYAO",
                    totalLots = 10.0,
                    totalCostTry = 2800.0,
                    avgCostPerLotTry = 280.0,
                    currentUnitPriceTry = 300.0,
                    currentValueTry = 3000.0,
                    profitLossTry = 200.0,
                    profitLossPercent = 7.14,
                    hasLiveQuote = true,
                ),
            ),
            totalCostTry = 2800.0,
            totalCurrentValueTry = 3000.0,
            totalProfitLossTry = 200.0,
            totalProfitLossPercent = 7.14,
            borsaCashBalanceTry = 5000.0,
            accountCashBalancesTry = mapOf("a4" to 5000.0),
        )
        val txs = listOf(
            TransactionRecord(
                id = "t1",
                type = TransactionType.EXPENSE.name,
                amount = 2800.0,
                category = CATEGORY_BIST_STOCK,
                merchant = "BIST: THYAO",
                stockTicker = "THYAO",
                stockQuantity = 10.0,
                stockUnitPrice = 280.0,
                accountId = "a4",
                accountName = "Midas Borsa",
            ),
        )

        composeRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(baseDensity.density, fontScale = 1.35f),
            ) {
                CuzdanimTheme(themeMode = ThemeMode.DARK) {
                    Box(
                        modifier = Modifier
                            .width(640.dp)
                            .height(IntrinsicSize.Min),
                    ) {
                        QuickEntrySheet(
                            request = QuickEntryRequest(),
                            defaultCurrency = CurrencyOption.TRY,
                            exchangeRates = ExchangeRates(),
                            expenseCategories = extraCategories,
                            incomeCategories = LedgerDefaults.incomeCategories,
                            accounts = accounts,
                            bistPortfolio = portfolio,
                            recentMerchants = listOf("Migros", "BİM"),
                            isSaving = false,
                            isScanningReceipt = false,
                            scanError = null,
                            latestScannedReceipt = null,
                            isFetchingBistPrice = false,
                            bistError = null,
                            latestBistQuote = null,
                            onScanReceipt = {},
                            onClearScanError = {},
                            onRefreshRates = {},
                            onFetchBistPrice = {},
                            onClearBistError = {},
                            transactions = txs,
                            onSave = { _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _, _ -> },
                            onDismiss = {},
                        )
                    }
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("entry_categories_toggle_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("type_income_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("type_transfer_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("entry_toggle_borsa_mode").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("borsa_type_sell_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("entry_toggle_borsa_mode").performClick()
        composeRule.waitForIdle()
    }

    @Test
    fun analyticsScreen_doesNotShowRecurringTransactionsCard() {
        val now = Date()
        val sampleTransactions = listOf(
            TransactionRecord(
                id = "tx_inst_1",
                type = TransactionType.EXPENSE.name,
                amount = 1000.0,
                category = "Alışveriş",
                merchant = "Elektronik",
                paymentMethod = "Kredi Kartı",
                accountName = "Bonus",
                installmentGroupId = "grp_1",
                installmentIndex = 1,
                installmentCount = 3,
                transactionDate = Timestamp(now),
            ),
            TransactionRecord(
                id = "tx_inst_2",
                type = TransactionType.EXPENSE.name,
                amount = 1000.0,
                category = "Alışveriş",
                merchant = "Elektronik",
                paymentMethod = "Kredi Kartı",
                accountName = "Bonus",
                installmentGroupId = "grp_1",
                installmentIndex = 2,
                installmentCount = 3,
                transactionDate = Timestamp(Date(now.time + 30L * 86_400_000L)),
            ),
        )

        composeRule.setContent {
            CuzdanimTheme(themeMode = ThemeMode.LIGHT) {
                Box(modifier = Modifier.width(960.dp)) {
                    AnalyticsScreen(
                        transactionsState = UiState.Success(sampleTransactions),
                        currency = CurrencyOption.TRY,
                        exchangeRates = ExchangeRates(),
                        customCategories = emptyList(),
                        monthlyBudget = 10000.0,
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Aylık Özet Raporu").assertIsDisplayed()
        composeRule.onNodeWithText("Tekrarlanan İşlemler ve Taksitler").assertDoesNotExist()
        composeRule.onNodeWithText("Tekrarlanan İşlemler").assertDoesNotExist()
    }
}
