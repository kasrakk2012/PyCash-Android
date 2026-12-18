package com.example

import com.example.data.CurrencyRepository
import com.example.data.FinancialAnalyzer
import com.example.model.AppLanguage
import com.example.model.CurrencyCode
import com.example.model.CurrencyRate
import com.example.model.Expense
import com.example.model.Goal
import com.example.model.Income
import com.example.model.Loan
import com.example.model.PersonalityType
import com.example.util.DateUtilsHelper
import com.example.util.ExportHelper
import com.example.util.NumberFormatter
import com.example.util.stringsFor
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class PyCashLogicTest {

    // -------- NumberFormatter Tests --------
    @Test
    fun normalizeDigits_convertsPersianAndArabicDigits() {
        assertEquals("1,234,567", NumberFormatter.normalizeDigits("۱٬۲۳۴٬۵۶۷"))
        assertEquals("9876543210", NumberFormatter.normalizeDigits("٩٨٧٦٥٤٣٢١٠"))
    }

    @Test
    fun formatLiveIntegerInput_handlesVariousInputsAndCapsLength() {
        assertEquals("", NumberFormatter.formatLiveIntegerInput(""))
        assertEquals("0", NumberFormatter.formatLiveIntegerInput("000"))
        assertEquals("1,000,000", NumberFormatter.formatLiveIntegerInput("۱۰٠٠۰۰۰"))
        assertEquals("123,456,789", NumberFormatter.formatLiveIntegerInput("123abc456def789"))
        // Capped at 15 digits
        val longDigits = "1".repeat(25)
        val formatted = NumberFormatter.formatLiveIntegerInput(longDigits)
        assertEquals(15, formatted.count { it.isDigit() })
    }

    @Test
    fun parseAmount_acceptsValidAndRejectsInvalid() {
        assertEquals(150000.0, NumberFormatter.parseAmount("۱۵۰,۰۰۰")!!, 0.001)
        assertEquals(2500.0, NumberFormatter.parseAmount("2,500")!!, 0.001)
        assertNull(NumberFormatter.parseAmount(""))
        assertNull(NumberFormatter.parseAmount("0"))
        assertNull(NumberFormatter.parseAmount("abc"))
    }

    @Test
    fun parseInterestRateAndMonths_enforceBounds() {
        assertEquals(0.0, NumberFormatter.parseInterestRate("")!!, 0.001)
        assertEquals(18.5, NumberFormatter.parseInterestRate("۱۸,۵")!!, 0.001)
        assertNull(NumberFormatter.parseInterestRate("-1"))
        assertNull(NumberFormatter.parseInterestRate("201"))

        assertEquals(12, NumberFormatter.parseMonths("۱۲"))
        assertNull(NumberFormatter.parseMonths("0"))
        assertNull(NumberFormatter.parseMonths("1201"))
    }

    @Test
    fun currencyConversion_convertsDisplayAmountsAccurately() {
        val rates = mapOf(
            CurrencyCode.USD to CurrencyRate(CurrencyCode.USD, 100_000L, true, "now"),
            CurrencyCode.EUR to CurrencyRate(CurrencyCode.EUR, 120_000L, true, "now")
        )
        // 500,000 Toman -> 5 USD
        assertEquals(5.0, NumberFormatter.convertFromToman(500_000.0, CurrencyCode.USD, rates), 0.0001)
        // 12 USD -> 1,200,000 Toman -> 10 EUR
        assertEquals(10.0, NumberFormatter.convertCurrency(12.0, CurrencyCode.USD, CurrencyCode.EUR, rates), 0.0001)
        assertEquals("5 $", NumberFormatter.formatMoney(500_000.0, CurrencyCode.USD, rates))
        assertEquals("1,250.5 $", NumberFormatter.formatMoney(1250.5, CurrencyCode.USD, emptyMap()))
        assertEquals("500,000 تومان", NumberFormatter.formatMoney(500_000.0, CurrencyCode.IRR, rates))
    }

    @Test
    fun formatCompact_handlesRanges() {
        assertEquals("1.5B", NumberFormatter.formatCompact(1_500_000_000.0))
        assertEquals("2.5M", NumberFormatter.formatCompact(2_500_000.0))
        assertEquals("-3.2K", NumberFormatter.formatCompact(-3_200.0))
        assertEquals("450", NumberFormatter.formatCompact(450.0))
    }

    // -------- DateUtilsHelper Tests (BUG #4 Regression) --------
    @Test
    fun previousYearMonth_handlesMarch31AndJanuary1Correctly() {
        val march31 = Calendar.getInstance().apply {
            set(2026, Calendar.MARCH, 31, 23, 59, 0)
        }.timeInMillis
        assertEquals("2026-03", DateUtilsHelper.currentYearMonth(march31))
        assertEquals("2026-02", DateUtilsHelper.previousYearMonth(march31))

        val jan1 = Calendar.getInstance().apply {
            set(2026, Calendar.JANUARY, 1, 0, 5, 0)
        }.timeInMillis
        assertEquals("2026-01", DateUtilsHelper.currentYearMonth(jan1))
        assertEquals("2025-12", DateUtilsHelper.previousYearMonth(jan1))
    }

    @Test
    fun addMonthsIso_rollsYearProperly() {
        assertEquals("2027-02-15", DateUtilsHelper.addMonthsIso("2026-11-15", 3))
    }

    // -------- CurrencyRepository Fallback & Parsing Tests (BUG #7 Regression) --------
    @Test
    fun fallbackRates_useIntegerTomanValuesNotDecimals() {
        val repo = CurrencyRepository()
        val fallbacks = repo.fallbackRates()
        assertEquals(14, fallbacks.size)
        // Python bug #7 had 174.990 float instead of 174,990 Toman
        assertEquals(174_990L, fallbacks[CurrencyCode.USD]!!.priceToman)
        assertTrue(fallbacks.values.all { !it.isLive && it.priceToman > 100L })
    }

    @Test
    fun parseTgjuHtml_convertsRialToTomanAndHandlesPersianDigits() {
        val repo = CurrencyRepository()
        val sampleHtml = """
            <tr data-market-row="price_dollar_rl"><td class="price">۱,۷۵۰,۰۰۰</td></tr>
            <tr data-market-row="price_eur"><td class="nf price">2,010,000</td></tr>
        """.trimIndent()
        val parsed = repo.parseTgjuHtml(sampleHtml)
        assertEquals(175_000L, parsed[CurrencyCode.USD]?.priceToman)
        assertEquals(true, parsed[CurrencyCode.USD]?.isLive)
        assertEquals(201_000L, parsed[CurrencyCode.EUR]?.priceToman)
    }

    // -------- FinancialAnalyzer Tests (BUG #8 & #17 Regressions) --------
    @Test
    fun analyze_emptyData_returnsNoDataPersonality() {
        val res = FinancialAnalyzer.analyze(emptyList(), emptyList(), emptyList())
        assertFalse(res.hasData)
        assertEquals(PersonalityType.NO_DATA, res.personality)
    }

    @Test
    fun analyze_includesLoanInstallmentsInSavingsRateAndDetectsHighDebt() {
        val now = Calendar.getInstance().apply { set(2026, Calendar.JUNE, 15) }.timeInMillis
        val incomes = listOf(Income(id = "1", amount = 10_000_000.0, date = "2026-06-01"))
        val expenses = listOf(Expense(id = "2", amount = 5_000_000.0, category = "Food", date = "2026-06-10"))
        val activeLoan = Loan(
            id = "3", name = "Car", amount = 100_000_000.0,
            monthlyPayment = 4_000_000.0, remainingMonths = 12, status = Loan.STATUS_ACTIVE
        )
        val paidLoan = Loan(
            id = "4", name = "Old", amount = 10_000_000.0,
            monthlyPayment = 2_000_000.0, remainingMonths = 0, status = Loan.STATUS_COMPLETED
        )

        val summary = FinancialAnalyzer.computeSummary(incomes, expenses, listOf(activeLoan, paidLoan))
        assertEquals(1_000_000.0, summary.balance, 0.001)
        assertEquals(1, summary.activeLoansCount)
        assertEquals(1, summary.completedLoansCount)

        val analysis = FinancialAnalyzer.analyze(incomes, expenses, listOf(activeLoan, paidLoan), monthlyBudget = 4_000_000.0, nowMillis = now)
        assertTrue(analysis.hasData)
        // Net savings = (10M - (5M + 4M)) / 10M = 10%
        assertEquals(10.0, analysis.savingsRate, 0.001)
        assertEquals(PersonalityType.RISK_TAKER, analysis.personality)
        assertTrue(analysis.recommendationKeys.contains("high_debt"))
        assertTrue(analysis.recommendationKeys.contains("budget_exceeded"))
        assertEquals("Food", analysis.topCategory)
    }

    @Test
    fun analyze_allPersonalityTypes() {
        val now = Calendar.getInstance().apply { set(2026, Calendar.JUNE, 15) }.timeInMillis
        val baseInc = listOf(Income(amount = 10_000_000.0, date = "2026-06-01"))

        val saver = FinancialAnalyzer.analyze(
            baseInc,
            listOf(Expense(amount = 5_000_000.0, category = "Food", date = "2026-06-02")),
            emptyList(),
            nowMillis = now
        )
        assertEquals(PersonalityType.SAVER, saver.personality)

        val bigSpender = FinancialAnalyzer.analyze(
            baseInc,
            listOf(Expense(amount = 12_000_000.0, category = "Shopping", date = "2026-06-02")),
            emptyList(),
            nowMillis = now
        )
        assertEquals(PersonalityType.BIG_SPENDER, bigSpender.personality)

        val balancedExpenses = listOf("Food", "Rent", "Transport", "Bills", "Health").mapIndexed { idx, cat ->
            Expense(id = "$idx", amount = 1_600_000.0, category = cat, date = "2026-06-05")
        }
        val balanced = FinancialAnalyzer.analyze(baseInc, balancedExpenses, emptyList(), nowMillis = now)
        assertEquals(PersonalityType.BALANCED, balanced.personality)

        val investor = FinancialAnalyzer.analyze(
            baseInc,
            listOf(Expense(amount = 8_000_000.0, category = "Invest", date = "2026-06-05")),
            emptyList(),
            nowMillis = now
        )
        assertEquals(PersonalityType.INVESTOR, investor.personality)
    }

    @Test
    fun analyze_momGrowthCalculatedCorrectly() {
        val now = Calendar.getInstance().apply { set(2026, Calendar.MARCH, 31) }.timeInMillis
        val incomes = listOf(
            Income(amount = 10_000_000.0, date = "2026-02-15"),
            Income(amount = 12_000_000.0, date = "2026-03-10")
        )
        val expenses = listOf(
            Expense(amount = 4_000_000.0, category = "Bills", date = "2026-02-20"),
            Expense(amount = 6_000_000.0, category = "Bills", date = "2026-03-20")
        )
        val analysis = FinancialAnalyzer.analyze(incomes, expenses, emptyList(), nowMillis = now)
        assertEquals(20.0, analysis.incomeGrowth, 0.001)
        assertEquals(50.0, analysis.expenseGrowth, 0.001)
        assertTrue(analysis.recommendationKeys.contains("spending_increase"))
    }

    // -------- ExportHelper CSV Test (JSON tested in Robolectric with real org.json) --------
    @Test
    fun exportHelper_producesEscapedCsv() {
        val incomes = listOf(Income(id = "1", amount = 5000.0, description = "Salary \"Main\"", date = "2026-06-01"))
        val expenses = listOf(Expense(id = "2", amount = 1200.0, category = "Food", description = "Pizza, Cola", date = "2026-06-02"))
        val loans = listOf(Loan(id = "3", name = "Home", amount = 90000.0, monthlyPayment = 3000.0, remainingMonths = 30, startDate = "2026-01-01", status = Loan.STATUS_ACTIVE))

        val csv = ExportHelper.buildCsvBackup(incomes, expenses, loans)
        assertTrue(csv.contains("type,amount,category_or_name"))
        assertTrue(csv.contains("\"Salary \"\"Main\"\"\""))
        assertTrue(csv.contains("\"Pizza, Cola\""))
        assertTrue(csv.contains("loan,90000.0"))
    }

    // -------- Multilingual Strings Completeness (BUG #12 Regression) --------
    @Test
    fun appStrings_allThreeLanguagesAreCompleteAndNonEmpty() {
        AppLanguage.entries.forEach { lang ->
            val s = stringsFor(lang)
            assertTrue(s.appTitle.isNotBlank())
            assertTrue(s.signInWithGoogle.isNotBlank())
            assertTrue(s.quickCategories.size >= 6)
            assertTrue(s.aiQuickPrompts.isNotEmpty())
            assertEquals(PersonalityType.entries.size, s.personalityNames.size)
            assertEquals(PersonalityType.entries.size, s.personalityDescs.size)
            assertTrue(s.clearedCount(3).contains("3"))
            assertTrue(s.deletedLoansCount(2).contains("2"))
            assertTrue(s.monthsLeft(12).contains("12"))
        }
    }
}
