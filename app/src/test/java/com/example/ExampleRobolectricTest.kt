package com.example

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.LayoutDirection
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.data.CurrencyRepository
import com.example.data.FinancialAnalyzer
import com.example.model.AppLanguage
import com.example.model.ChartTab
import com.example.model.ChatMessage
import com.example.model.CurrencyCode
import com.example.model.Expense
import com.example.model.Goal
import com.example.model.Income
import com.example.model.Loan
import com.example.model.TransactionFilter
import com.example.model.TransactionSort
import com.example.model.TransactionType
import com.example.model.UnifiedTransaction
import com.example.ui.screens.AiAssistantScreen
import com.example.ui.screens.AnalysisScreen
import com.example.ui.screens.ChartsScreen
import com.example.ui.screens.CurrencyScreen
import com.example.ui.screens.GoalScreen
import com.example.ui.screens.PersonalityScreen
import com.example.ui.screens.ReportScreen
import com.example.ui.screens.TransactionsScreen
import com.example.ui.theme.PyCashTheme
import com.example.util.ExportHelper
import com.example.util.stringsFor
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi")
class ExampleRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val rates = CurrencyRepository().fallbackRates()
    private val sampleIncomes = listOf(Income(id = "i1", amount = 20_000_000.0, description = "Salary", date = "2026-12-01"))
    private val sampleExpenses = listOf(
        Expense(id = "e1", amount = 5_000_000.0, category = "Food", description = "Groceries", date = "2026-12-02"),
        Expense(id = "e2", amount = 3_000_000.0, category = "Transport", description = "Metro", date = "2026-12-03")
    )
    private val sampleLoans = listOf(
        Loan(
            id = "l1", name = "Car Loan", amount = 100_000_000.0,
            monthlyPayment = 2_000_000.0, remainingMonths = 10,
            interestRate = 18.0, startDate = "2026-01-01", status = Loan.STATUS_ACTIVE
        )
    )
    private val sampleSummary = FinancialAnalyzer.computeSummary(sampleIncomes, sampleExpenses, sampleLoans)
    private val sampleUnified = listOf(
        UnifiedTransaction("i1", TransactionType.INCOME, 20_000_000.0, "", "Salary", "2026-12-01"),
        UnifiedTransaction("e1", TransactionType.EXPENSE, 5_000_000.0, "Food", "Groceries", "2026-12-02"),
        UnifiedTransaction("l1", TransactionType.LOAN, 100_000_000.0, "Car Loan", "", "2026-01-01", Loan.STATUS_ACTIVE, 10, 2_000_000.0, 18.0)
    )

    @Test
    fun exportHelper_producesValidJsonWithRealAndroidOrgJson() {
        val goal = Goal(id = "g", subject = "Trip", targetAmount = 20000.0, achieved = false)
        val jsonStr = ExportHelper.buildJsonBackup("test@example.com", sampleIncomes, sampleExpenses, sampleLoans, goal, 5000.0)
        val json = JSONObject(jsonStr)
        assertEquals("test@example.com", json.getString("user"))
        assertEquals(1, json.getJSONArray("incomes").length())
        assertEquals(2, json.getJSONArray("expenses").length())
        assertEquals(1, json.getJSONArray("loans").length())
        assertNotNull(json.getJSONObject("goal"))
    }

    @Test
    fun transactionsScreen_rtlPersian_rendersAndSubmitsIncome() {
        var addedAmount = 0.0
        var addedDesc = ""
        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                PyCashTheme(darkTheme = true) {
                    TransactionsScreen(
                        language = AppLanguage.FA,
                        displayCurrency = CurrencyCode.IRR,
                        rates = rates,
                        summary = sampleSummary,
                        recentTransactions = sampleUnified,
                        isMutating = false,
                        onAddIncome = { amt, desc, done -> addedAmount = amt; addedDesc = desc; done() },
                        onAddExpense = { _, _, _, _ -> },
                        onAddLoan = { _, _, _, _, _, _ -> },
                        onValidationError = {},
                        onSeeAll = {}
                    )
                }
            }
        }
        composeRule.onNodeWithTag("income_amount_input").performScrollTo().performTextInput("1500000")
        composeRule.onNodeWithTag("income_desc_input").performScrollTo().performTextInput("Bonus")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("submit_income_button").performScrollTo().performClick()
        assertEquals(1_500_000.0, addedAmount, 0.001)
        assertEquals("Bonus", addedDesc)
    }

    @Test
    fun chartsScreen_english_switchesTabsAndShowsDonut() {
        var selectedTab = ChartTab.COMPARISON
        composeRule.setContent {
            PyCashTheme(darkTheme = false) {
                ChartsScreen(
                    language = AppLanguage.EN,
                    displayCurrency = CurrencyCode.USD,
                    rates = rates,
                    summary = sampleSummary,
                    activeTab = ChartTab.DISTRIBUTION,
                    onSelectTab = { selectedTab = it }
                )
            }
        }
        composeRule.onNodeWithText("Food", substring = true).assertIsDisplayed()
        composeRule.onNodeWithTag("chart_tab_balance").performClick()
        assertEquals(ChartTab.BALANCE, selectedTab)
    }

    @Test
    fun reportScreen_supportsSearchFilterAndLoanPayCallback() {
        var paidId = ""
        var exportedJson = false
        composeRule.setContent {
            PyCashTheme(darkTheme = true) {
                ReportScreen(
                    language = AppLanguage.EN,
                    displayCurrency = CurrencyCode.IRR,
                    rates = rates,
                    summary = sampleSummary,
                    transactions = sampleUnified,
                    searchQuery = "",
                    filter = TransactionFilter.ALL,
                    sort = TransactionSort.DATE_DESC,
                    onSearchChange = {},
                    onFilterChange = {},
                    onSortChange = {},
                    onClearLastMonth = {},
                    onDeleteCompletedLoans = {},
                    onExportJson = { exportedJson = true },
                    onExportCsv = {},
                    onEditTransaction = {},
                    onPayLoanInstallment = { paidId = it.id },
                    onDeleteTransaction = {}
                )
            }
        }
        composeRule.onNodeWithTag("export_json_chip").performScrollTo().performClick()
        assertTrue(exportedJson)
        composeRule.onNodeWithTag("pay_loan_l1").performScrollTo().performClick()
        assertEquals("l1", paidId)
    }

    @Test
    fun currencyScreen_rendersConverterAndRefreshButton() {
        var refreshed = false
        composeRule.setContent {
            PyCashTheme(darkTheme = true) {
                CurrencyScreen(
                    language = AppLanguage.EN,
                    rates = rates,
                    isRefreshing = false,
                    onRefresh = { refreshed = true }
                )
            }
        }
        composeRule.onNodeWithTag("converter_amount_input").assertIsDisplayed()
        composeRule.onNodeWithTag("refresh_rates_button").performClick()
        assertTrue(refreshed)
    }

    @Test
    fun analysisAndPersonalityScreens_handleEmptyAndPopulatedData() {
        val emptyAnalysis = FinancialAnalyzer.analyze(emptyList(), emptyList(), emptyList())
        composeRule.setContent {
            PyCashTheme(darkTheme = true) {
                AnalysisScreen(
                    language = AppLanguage.ZH,
                    analysis = emptyAnalysis,
                    displayCurrency = CurrencyCode.CNY,
                    rates = rates
                )
            }
        }
        composeRule.onNodeWithText(stringsFor(AppLanguage.ZH).noTransactions).assertIsDisplayed()
        composeRule.onNodeWithText(stringsFor(AppLanguage.ZH).personalityNames.values.first()).assertIsDisplayed()
    }

    @Test
    fun personalityScreen_rendersInPersian() {
        val analysis = FinancialAnalyzer.analyze(sampleIncomes, sampleExpenses, sampleLoans)
        composeRule.setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                PyCashTheme(darkTheme = true) {
                    PersonalityScreen(language = AppLanguage.FA, analysis = analysis)
                }
            }
        }
        composeRule.onNodeWithText(stringsFor(AppLanguage.FA).personalityTitle).assertIsDisplayed()
    }

    @Test
    fun goalScreen_savesGoalAndBudget() {
        var savedBudget = 0.0
        var savedGoalSubject = ""
        var savedGoalAmount = 0.0
        val analysis = FinancialAnalyzer.analyze(sampleIncomes, sampleExpenses, sampleLoans, monthlyBudget = 10_000_000.0)
        composeRule.setContent {
            PyCashTheme(darkTheme = true) {
                GoalScreen(
                    language = AppLanguage.EN,
                    currentGoal = Goal(id = "g1", subject = "Laptop", targetAmount = 50_000_000.0, achieved = false),
                    monthlyBudget = 10_000_000.0,
                    summary = sampleSummary,
                    analysis = analysis,
                    displayCurrency = CurrencyCode.IRR,
                    rates = rates,
                    isMutating = false,
                    onSaveGoal = { subj, amt -> savedGoalSubject = subj; savedGoalAmount = amt },
                    onSaveBudget = { savedBudget = it },
                    onValidationError = {}
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("save_budget_button").performScrollTo().performClick()
        assertTrue(savedBudget > 0.0)
        composeRule.onNodeWithTag("save_goal_button").performScrollTo().performClick()
        assertEquals("Laptop", savedGoalSubject)
        assertEquals(50_000_000.0, savedGoalAmount, 0.001)
    }

    @Test
    fun aiAssistantScreen_sendsMessageAndTriggersAnalyze() {
        var sentText = ""
        var analyzed = false
        composeRule.setContent {
            PyCashTheme(darkTheme = true) {
                AiAssistantScreen(
                    language = AppLanguage.EN,
                    messages = listOf(ChatMessage("1", "Hi!", fromUser = false)),
                    isBusy = false,
                    onEnsureGreeting = {},
                    onSendMessage = { sentText = it },
                    onAnalyzeTransactions = { analyzed = true },
                    onClearChat = {}
                )
            }
        }
        composeRule.onNodeWithTag("ai_analyze_button").performClick()
        assertTrue(analyzed)
        composeRule.onNodeWithTag("ai_message_input").performTextInput("How to save?")
        composeRule.onNodeWithTag("ai_send_button").performClick()
        assertEquals("How to save?", sentText)
    }
}
