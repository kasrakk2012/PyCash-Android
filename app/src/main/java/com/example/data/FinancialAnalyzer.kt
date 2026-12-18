package com.example.data

import com.example.model.Expense
import com.example.model.FinancialAnalysis
import com.example.model.FinancialSummary
import com.example.model.Income
import com.example.model.Loan
import com.example.model.PersonalityType
import com.example.util.DateUtilsHelper

object FinancialAnalyzer {

    fun computeSummary(
        incomes: List<Income>,
        expenses: List<Expense>,
        loans: List<Loan>
    ): FinancialSummary {
        val totalIncome = incomes.sumOf { it.amount }
        val totalExpense = expenses.sumOf { it.amount }
        val activeLoans = loans.filter { it.active }
        val completedLoansCount = loans.count { !it.active }
        val totalMonthlyLoan = activeLoans.sumOf { it.monthlyPayment }
        val balance = totalIncome - totalExpense - totalMonthlyLoan

        val byCategory = mutableMapOf<String, Double>()
        expenses.forEach { exp ->
            val cat = exp.category.trim().ifEmpty { "Other" }
            byCategory[cat] = (byCategory[cat] ?: 0.0) + exp.amount
        }

        return FinancialSummary(
            totalIncome = totalIncome,
            totalExpense = totalExpense,
            totalMonthlyLoanPayment = totalMonthlyLoan,
            balance = balance,
            expensesByCategory = byCategory.entries
                .sortedByDescending { it.value }
                .associate { it.key to it.value },
            activeLoansCount = activeLoans.size,
            completedLoansCount = completedLoansCount,
            transactionCount = incomes.size + expenses.size + loans.size
        )
    }

    /**
     * Comprehensive spending & personality analysis.
     * Fixes Python BUG #8 (monthly loan payments now included in net savings rate)
     * and BUG #17 (returns PersonalityType.NO_DATA when user has no records).
     */
    fun analyze(
        incomes: List<Income>,
        expenses: List<Expense>,
        loans: List<Loan>,
        monthlyBudget: Double = 0.0,
        nowMillis: Long = System.currentTimeMillis()
    ): FinancialAnalysis {
        val currYm = DateUtilsHelper.currentYearMonth(nowMillis)
        val prevYm = DateUtilsHelper.previousYearMonth(nowMillis)

        val currIncome = incomes.filter { it.date.startsWith(currYm) }.sumOf { it.amount }
        val currExpense = expenses.filter { it.date.startsWith(currYm) }.sumOf { it.amount }
        val prevIncome = incomes.filter { it.date.startsWith(prevYm) }.sumOf { it.amount }
        val prevExpense = expenses.filter { it.date.startsWith(prevYm) }.sumOf { it.amount }
        val loanMonthly = loans.filter { it.active }.sumOf { it.monthlyPayment }

        val hasAnyData = incomes.isNotEmpty() || expenses.isNotEmpty() || loans.isNotEmpty()
        if (!hasAnyData) {
            return FinancialAnalysis(hasData = false, personality = PersonalityType.NO_DATA)
        }

        // Fall back to all-time totals if user hasn't logged anything in the current month yet
        val basisIncome = if (currIncome > 0 || currExpense > 0) currIncome else incomes.sumOf { it.amount }
        val basisExpense = if (currIncome > 0 || currExpense > 0) currExpense else expenses.sumOf { it.amount }

        val incomeGrowth = if (prevIncome > 0) ((currIncome - prevIncome) / prevIncome) * 100.0 else 0.0
        val expenseGrowth = if (prevExpense > 0) ((currExpense - prevExpense) / prevExpense) * 100.0 else 0.0

        val totalOutflow = basisExpense + loanMonthly
        val savingsRate = if (basisIncome > 0) ((basisIncome - totalOutflow) / basisIncome) * 100.0 else if (totalOutflow > 0) -100.0 else 0.0

        var score = 50
        score += when {
            savingsRate >= 30 -> 35
            savingsRate >= 20 -> 25
            savingsRate >= 10 -> 12
            savingsRate >= 0 -> 0
            else -> -25
        }
        val debtRatio = if (basisIncome > 0) loanMonthly / basisIncome else if (loanMonthly > 0) 1.0 else 0.0
        if (debtRatio > 0.3) score -= 15
        if (monthlyBudget > 0 && currExpense > monthlyBudget) score -= 10
        score = score.coerceIn(0, 100)

        val categorySource = expenses.filter { it.date.startsWith(currYm) }.ifEmpty { expenses }
        val categoryTotals = categorySource.groupBy { it.category.trim().ifEmpty { "Other" } }
            .mapValues { (_, list) -> list.sumOf { it.amount } }
        val topEntry = categoryTotals.maxByOrNull { it.value }

        val allCategoriesCount = expenses.map { it.category.trim().lowercase() }.filter { it.isNotEmpty() }.toSet().size
        val personality = when {
            savingsRate >= 30.0 -> PersonalityType.SAVER
            savingsRate < 0.0 -> PersonalityType.BIG_SPENDER
            debtRatio > 0.3 -> PersonalityType.RISK_TAKER
            allCategoriesCount >= 5 -> PersonalityType.BALANCED
            else -> PersonalityType.INVESTOR
        }

        val recommendations = buildList {
            if (savingsRate < 10.0) add("low_savings")
            if (score < 70) add("improve_spending")
            if (expenseGrowth > 20.0) add("spending_increase")
            if (debtRatio > 0.3) add("high_debt")
            if (monthlyBudget > 0 && currExpense > monthlyBudget) add("budget_exceeded")
        }

        return FinancialAnalysis(
            hasData = true,
            incomeThisMonth = currIncome,
            expenseThisMonth = currExpense,
            loanMonthlyTotal = loanMonthly,
            incomeLastMonth = prevIncome,
            expenseLastMonth = prevExpense,
            savingsRate = savingsRate,
            incomeGrowth = incomeGrowth,
            expenseGrowth = expenseGrowth,
            healthScore = score,
            topCategory = topEntry?.key ?: "",
            topCategoryAmount = topEntry?.value ?: 0.0,
            personality = personality,
            recommendationKeys = recommendations
        )
    }
}
