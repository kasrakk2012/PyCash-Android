package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.Scale
import androidx.compose.material.icons.rounded.TrendingDown
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.AppLanguage
import com.example.model.ChartTab
import com.example.model.CurrencyCode
import com.example.model.CurrencyRate
import com.example.model.FinancialSummary
import com.example.ui.components.AnimatedBarChartCard
import com.example.ui.components.AnimatedDonutChartCard
import com.example.ui.components.BarDatum
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.KpiCard
import com.example.ui.theme.LocalPyCashColors
import com.example.util.NumberFormatter
import com.example.util.stringsFor

@Composable
fun ChartsScreen(
    language: AppLanguage,
    displayCurrency: CurrencyCode,
    rates: Map<CurrencyCode, CurrencyRate>,
    summary: FinancialSummary,
    activeTab: ChartTab,
    onSelectTab: (ChartTab) -> Unit
) {
    val s = stringsFor(language)
    val ext = LocalPyCashColors.current
    var selectedPieIndex by remember(summary.expensesByCategory) { mutableStateOf<Int?>(null) }

    val compactFmt: (Double) -> String = { v ->
        NumberFormatter.formatCompact(NumberFormatter.convertFromToman(v, displayCurrency, rates))
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Column(
            modifier = Modifier.widthIn(max = 680.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Chart Type Selector Chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = activeTab == ChartTab.COMPARISON,
                    onClick = { onSelectTab(ChartTab.COMPARISON) },
                    label = { Text(s.chartComparison, maxLines = 1) },
                    leadingIcon = { Icon(Icons.Rounded.BarChart, contentDescription = null) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ext.income.copy(alpha = 0.16f),
                        selectedLabelColor = ext.income,
                        selectedLeadingIconColor = ext.income
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).testTag("chart_tab_comparison")
                )
                FilterChip(
                    selected = activeTab == ChartTab.DISTRIBUTION,
                    onClick = { onSelectTab(ChartTab.DISTRIBUTION) },
                    label = { Text(s.chartDistribution, maxLines = 1) },
                    leadingIcon = { Icon(Icons.Rounded.PieChart, contentDescription = null) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ext.info.copy(alpha = 0.16f),
                        selectedLabelColor = ext.info,
                        selectedLeadingIconColor = ext.info
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).testTag("chart_tab_distribution")
                )
                FilterChip(
                    selected = activeTab == ChartTab.BALANCE,
                    onClick = { onSelectTab(ChartTab.BALANCE) },
                    label = { Text(s.chartBalance, maxLines = 1) },
                    leadingIcon = { Icon(Icons.Rounded.Scale, contentDescription = null) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = ext.loan.copy(alpha = 0.16f),
                        selectedLabelColor = ext.loan,
                        selectedLeadingIconColor = ext.loan
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f).testTag("chart_tab_balance")
                )
            }

            if (summary.transactionCount == 0) {
                EmptyStateCard(
                    icon = Icons.Rounded.BarChart,
                    message = s.noChartData
                )
            } else {
                when (activeTab) {
                    ChartTab.COMPARISON -> {
                        AnimatedBarChartCard(
                            bars = listOf(
                                BarDatum(s.totalIncome, summary.totalIncome, ext.income),
                                BarDatum(s.totalExpense, summary.totalExpense, ext.expense),
                                BarDatum(s.monthlyPayment, summary.totalMonthlyLoanPayment, ext.loan)
                            ),
                            formatValue = compactFmt
                        )
                    }

                    ChartTab.DISTRIBUTION -> {
                        if (summary.expensesByCategory.isEmpty()) {
                            EmptyStateCard(
                                icon = Icons.Rounded.PieChart,
                                message = s.noExpenseData
                            )
                        } else {
                            val segments = summary.expensesByCategory.entries.map { it.key to it.value }
                            val focused = selectedPieIndex?.let { segments.getOrNull(it) }
                            AnimatedDonutChartCard(
                                segments = segments,
                                selectedIndex = selectedPieIndex,
                                onSelectIndex = { selectedPieIndex = it },
                                centerTitle = focused?.first ?: s.totalExpense,
                                centerValue = compactFmt(focused?.second ?: summary.totalExpense),
                                formatAmount = { NumberFormatter.formatMoney(it, displayCurrency, rates) }
                            )
                        }
                    }

                    ChartTab.BALANCE -> {
                        AnimatedBarChartCard(
                            bars = listOf(
                                BarDatum(s.totalIncome, summary.totalIncome, ext.income),
                                BarDatum(s.totalExpense, summary.totalExpense, ext.expense),
                                BarDatum(s.monthlyPayment, summary.totalMonthlyLoanPayment, ext.loan),
                                BarDatum(s.balance, summary.balance, ext.info)
                            ),
                            formatValue = compactFmt
                        )
                    }
                }
            }

            // Quick Summary KPI Grid
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                KpiCard(
                    title = s.totalIncome,
                    valueText = NumberFormatter.formatMoney(summary.totalIncome, displayCurrency, rates),
                    icon = Icons.Rounded.TrendingUp,
                    accentColor = ext.income,
                    modifier = Modifier.weight(1f)
                )
                KpiCard(
                    title = s.totalExpense,
                    valueText = NumberFormatter.formatMoney(summary.totalExpense, displayCurrency, rates),
                    icon = Icons.Rounded.TrendingDown,
                    accentColor = ext.expense,
                    modifier = Modifier.weight(1f)
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                KpiCard(
                    title = s.monthlyPayment,
                    valueText = NumberFormatter.formatMoney(summary.totalMonthlyLoanPayment, displayCurrency, rates),
                    icon = Icons.Rounded.AccountBalance,
                    accentColor = ext.loan,
                    modifier = Modifier.weight(1f)
                )
                KpiCard(
                    title = s.balance,
                    valueText = NumberFormatter.formatMoney(summary.balance, displayCurrency, rates),
                    icon = Icons.Rounded.Scale,
                    accentColor = ext.info,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(Modifier.height(12.dp))
        }
    }
}
