package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.TrendingDown
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AppLanguage
import com.example.model.CurrencyCode
import com.example.model.CurrencyRate
import com.example.model.FinancialAnalysis
import com.example.model.PersonalityType
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.HealthGauge
import com.example.ui.components.KpiCard
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalPyCashColors
import com.example.util.NumberFormatter
import com.example.util.stringsFor

@Composable
fun AnalysisScreen(
    language: AppLanguage,
    analysis: FinancialAnalysis,
    displayCurrency: CurrencyCode,
    rates: Map<CurrencyCode, CurrencyRate>
) {
    val s = stringsFor(language)
    val ext = LocalPyCashColors.current

    fun fmt(v: Double): String = NumberFormatter.formatMoney(v, displayCurrency, rates)

    val statusText = when {
        !analysis.hasData -> s.personalityNames[PersonalityType.NO_DATA].orEmpty()
        analysis.healthScore >= 80 -> s.statusExcellent
        analysis.healthScore >= 60 -> s.statusGood
        else -> s.statusNeedImprovement
    }

    val recommendations = analysis.recommendationKeys.mapNotNull { key ->
        when (key) {
            "low_savings" -> s.recLowSavings
            "improve_spending" -> s.recImproveSpending
            "spending_increase" -> s.recSpendingIncrease
            "high_debt" -> s.recHighDebt
            "budget_exceeded" -> s.recBudgetExceeded
            else -> null
        }
    }

    val personalityName = s.personalityNames[analysis.personality].orEmpty()
    val personalityDesc = s.personalityDescs[analysis.personality].orEmpty()
    val personalityColor = when (analysis.personality) {
        PersonalityType.NO_DATA -> MaterialTheme.colorScheme.onSurfaceVariant
        PersonalityType.SAVER -> ext.income
        PersonalityType.BIG_SPENDER -> ext.expense
        PersonalityType.RISK_TAKER -> ext.loan
        PersonalityType.BALANCED -> ext.info
        PersonalityType.INVESTOR -> ext.aiAccent
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize()
                .padding(horizontal = 16.dp)
                .testTag("analysis_list"),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item { Spacer(Modifier.height(4.dp)) }

            if (!analysis.hasData) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.AutoAwesome,
                        message = s.noTransactions
                    )
                }
            } else {
                // Health Gauge Card
                item {
                    GlassCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = s.healthScore,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            HealthGauge(
                                score = analysis.healthScore,
                                statusText = statusText,
                                modifier = Modifier.testTag("health_score_gauge")
                            )
                        }
                    }
                }

                // MoM KPI Grid
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            KpiCard(
                                title = s.thisMonthIncome,
                                valueText = fmt(analysis.incomeThisMonth),
                                icon = Icons.Rounded.TrendingUp,
                                accentColor = ext.income,
                                modifier = Modifier.weight(1f)
                            )
                            KpiCard(
                                title = s.thisMonthExpense,
                                valueText = fmt(analysis.expenseThisMonth),
                                icon = Icons.Rounded.TrendingDown,
                                accentColor = ext.expense,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            KpiCard(
                                title = s.lastMonthIncome,
                                valueText = fmt(analysis.incomeLastMonth),
                                icon = Icons.Rounded.TrendingUp,
                                accentColor = ext.info,
                                modifier = Modifier.weight(1f)
                            )
                            KpiCard(
                                title = s.lastMonthExpense,
                                valueText = fmt(analysis.expenseLastMonth),
                                icon = Icons.Rounded.TrendingDown,
                                accentColor = ext.loan,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            KpiCard(
                                title = s.savingsRate,
                                valueText = NumberFormatter.formatPercent(analysis.savingsRate),
                                icon = Icons.Rounded.Savings,
                                accentColor = if (analysis.savingsRate >= 20) ext.income else if (analysis.savingsRate >= 0) ext.loan else ext.expense,
                                modifier = Modifier.weight(1f)
                            )
                            KpiCard(
                                title = s.expenseGrowth,
                                valueText = NumberFormatter.formatPercent(analysis.expenseGrowth, signed = true),
                                icon = Icons.Rounded.TrendingUp,
                                accentColor = if (analysis.expenseGrowth > 20) ext.expense else ext.info,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Income Growth + Top Category
                item {
                    GlassCard {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = s.incomeGrowth,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = NumberFormatter.formatPercent(analysis.incomeGrowth, signed = true),
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = if (analysis.incomeGrowth >= 0) ext.income else ext.expense
                                )
                            }
                            if (analysis.topCategory.isNotBlank()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(ext.expense.copy(alpha = 0.14f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(Icons.Rounded.Category, contentDescription = null, tint = ext.expense)
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = s.topCategory,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = analysis.topCategory,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = fmt(analysis.topCategoryAmount),
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = ext.expense
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Financial Personality Summary Card (always visible, honors NO_DATA)
            item {
                GlassCard {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(personalityColor.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Psychology, contentDescription = null, tint = personalityColor, modifier = Modifier.size(28.dp))
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = s.personalityTitle,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = personalityName,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = personalityColor
                            )
                            Text(
                                text = personalityDesc,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Smart Recommendations
            if (analysis.hasData) {
                item {
                    Text(
                        text = s.recommendations,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                if (recommendations.isEmpty()) {
                    item {
                        GlassCard {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = ext.income)
                                Text(
                                    text = s.statusExcellent,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = ext.income
                                )
                            }
                        }
                    }
                } else {
                    items(recommendations) { rec ->
                        Surface(
                            color = ext.loan.copy(alpha = 0.10f),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    Icons.Rounded.Lightbulb,
                                    contentDescription = null,
                                    tint = ext.loan,
                                    modifier = Modifier.size(22.dp)
                                )
                                Text(
                                    text = rec,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(20.dp)) }
        }
    }
}
