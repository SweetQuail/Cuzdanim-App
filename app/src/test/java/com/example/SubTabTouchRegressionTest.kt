package com.example

import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import com.example.data.AccountGroup
import com.example.data.AccountRecord
import com.example.data.BistHoldingPosition
import com.example.data.BistPortfolioSummary
import com.example.data.CurrencyOption
import com.example.data.ExchangeRates
import com.example.data.TransactionRecord
import com.example.data.TransactionType
import com.example.data.UiState
import com.example.ui.AccountsSubTab
import com.example.ui.TransactionsSubTab
import com.example.ui.screens.AccountsAndDebtsScreen
import com.example.ui.screens.TransactionsScreen
import com.example.ui.theme.CuzdanimTheme
import com.example.ui.theme.ThemeMode
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Date

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xhdpi")
class SubTabTouchRegressionTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun transactionsFirstSubTab_rightSideClickAndScrollWork() {
        var clickedRecord: TransactionRecord? = null
        val now = Date()
        val sampleTxs = (1..15).map { idx ->
            TransactionRecord(
                id = "tx_$idx",
                type = TransactionType.EXPENSE.name,
                amount = 100.0 * idx,
                category = "Market",
                merchant = "Mağaza $idx",
                paymentMethod = "Nakit",
                transactionDate = Timestamp(Date(now.time - idx * 3_600_000L)),
            )
        }

        composeRule.setContent {
            CuzdanimTheme(themeMode = ThemeMode.LIGHT) {
                Box(modifier = Modifier.width(412.dp).height(915.dp)) {
                    TransactionsScreen(
                        activeSubTab = TransactionsSubTab.LIST,
                        onSelectSubTab = {},
                        transactionsState = UiState.Success(sampleTxs),
                        currency = CurrencyOption.TRY,
                        exchangeRates = ExchangeRates(),
                        customCategories = emptyList(),
                        selectedTransaction = null,
                        onSelectTransaction = {},
                        onEditTransaction = { clickedRecord = it },
                        onDeleteTransaction = {},
                        onQuickAdd = {},
                    )
                }
            }
        }
        composeRule.waitForIdle()

        // Tap on the RIGHT edge (85% across) of the first transaction card where invisible page 1 used to overlap
        composeRule.onNodeWithTag("transaction_item_tx_1").performTouchInput {
            click(Offset(width * 0.85f, centerY))
        }
        composeRule.waitForIdle()
        assertEquals("tx_1", clickedRecord?.id)

        // Vertical scroll along the right side of the pager should scroll the list
        composeRule.onNodeWithTag("transactions_subtab_pager").performTouchInput {
            swipeUp(startY = bottom * 0.8f, endY = top + 120f)
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("transaction_item_tx_12").assertIsDisplayed()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w1280dp-h800dp-xhdpi")
    fun accountsFirstSubTab_tabletLandscape_bistCardClickOpensDetailSheet() {
        val accounts = listOf(
            AccountRecord(id = "a1", name = "Garanti", group = AccountGroup.BANK.name, initialBalance = 10000.0),
            AccountRecord(id = "a2", name = "Midas", group = AccountGroup.INVESTMENT.name, initialBalance = 5000.0),
        )
        val portfolio = BistPortfolioSummary(
            holdings = listOf(
                BistHoldingPosition(
                    ticker = "THYAO",
                    totalLots = 10.0,
                    totalCostTry = 2800.0,
                    avgCostPerLotTry = 280.0,
                    currentUnitPriceTry = 310.0,
                    currentValueTry = 3100.0,
                    profitLossTry = 300.0,
                    profitLossPercent = 10.7,
                    hasLiveQuote = true,
                ),
            ),
            totalCostTry = 2800.0,
            totalCurrentValueTry = 3100.0,
            totalProfitLossTry = 300.0,
            totalProfitLossPercent = 10.7,
            borsaCashBalanceTry = 5000.0,
            accountCashBalancesTry = mapOf("a2" to 5000.0),
        )

        composeRule.setContent {
            CuzdanimTheme(themeMode = ThemeMode.LIGHT) {
                Box(modifier = Modifier.fillMaxSize()) {
                    AccountsAndDebtsScreen(
                        activeSubTab = AccountsSubTab.ACCOUNTS,
                        onSelectSubTab = {},
                        accounts = accounts,
                        debts = emptyList(),
                        bistPortfolio = portfolio,
                        isRefreshingPortfolio = false,
                        transactionsState = UiState.Success(emptyList()),
                        defaultCurrency = CurrencyOption.TRY,
                        exchangeRates = ExchangeRates(),
                        onAddAccount = { _, _, _, _, _, _, _ -> },
                        onUpdateAccount = { _, _, _, _, _, _, _, _ -> },
                        onDeleteAccount = {},
                        onOpenTransfer = {},
                        onRefreshPortfolio = {},
                        onAddDebt = { _, _, _, _, _, _ -> },
                        onToggleDebtSettled = {},
                        onDeleteDebt = {},
                    )
                }
            }
        }
        composeRule.waitForIdle()

        // Tap right half of the BIST card (placed in right column on tablet landscape)
        composeRule.onNodeWithTag("bist_portfolio_card").performTouchInput {
            click(Offset(width * 0.75f, centerY))
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("bist_portfolio_detail_sheet").assertIsDisplayed()
        composeRule.onNodeWithText("Dağılım, analiz ve işlem geçmişi").assertIsDisplayed()
        composeRule.onAllNodesWithText("THYAO").onFirst().assertIsDisplayed()
    }
}
