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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.AppLanguage
import com.example.model.CurrencyCode
import com.example.model.CurrencyRate
import com.example.model.FinancialAnalysis
import com.example.model.FinancialSummary
import com.example.model.Goal
import com.example.ui.components.FormattedAmountField
import com.example.ui.components.GlassCard
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalPyCashColors
import com.example.util.NumberFormatter
import com.example.util.stringsFor

@Composable
fun GoalScreen(
    language: AppLanguage,
    currentGoal: Goal?,
    monthlyBudget: Double,
    summary: FinancialSummary,
    analysis: FinancialAnalysis,
    displayCurrency: CurrencyCode,
    rates: Map<CurrencyCode, CurrencyRate>,
    isMutating: Boolean,
    onSaveGoal: (subject: String, targetAmount: Double) -> Unit,
    onSaveBudget: (budgetAmount: Double) -> Unit,
    onValidationError: (String) -> Unit
) {
    val s = stringsFor(language)
    val ext = LocalPyCashColors.current
    fun fmt(v: Double): String = NumberFormatter.formatMoney(v, displayCurrency, rates)

    var budgetInput by rememberSaveable {
        mutableStateOf(
            if (monthlyBudget > 0.0) NumberFormatter.formatLiveIntegerInput(monthlyBudget.toLong().toString()) else ""
        )
    }
    var goalSubjectInput by rememberSaveable { mutableStateOf(currentGoal?.subject.orEmpty()) }
    var goalAmountInput by rememberSaveable {
        mutableStateOf(
            if (currentGoal != null && currentGoal.targetAmount > 0.0) {
                NumberFormatter.formatLiveIntegerInput(currentGoal.targetAmount.toLong().toString())
            } else ""
        )
    }

    LaunchedEffect(monthlyBudget) {
        if (monthlyBudget > 0.0 && budgetInput.isBlank()) {
            budgetInput = NumberFormatter.formatLiveIntegerInput(monthlyBudget.toLong().toString())
        }
    }
    LaunchedEffect(currentGoal?.id, currentGoal?.subject, currentGoal?.targetAmount) {
        if (currentGoal != null && goalSubjectInput.isBlank() && goalAmountInput.isBlank()) {
            goalSubjectInput = currentGoal.subject
            goalAmountInput = NumberFormatter.formatLiveIntegerInput(currentGoal.targetAmount.toLong().toString())
        }
    }

    val spentThisMonth = analysis.expenseThisMonth
    val budgetRatio = if (monthlyBudget > 0.0) (spentThisMonth / monthlyBudget).toFloat().coerceIn(0f, 1f) else 0f
    val budgetExceeded = monthlyBudget > 0.0 && spentThisMonth > monthlyBudget

    val goalTarget = currentGoal?.targetAmount ?: 0.0
    val goalProgressRatio = if (goalTarget > 0.0) (summary.balance / goalTarget).toFloat().coerceIn(0f, 1f) else 0f
    val goalPercent = if (goalTarget > 0.0) (summary.balance / goalTarget * 100.0).coerceIn(0.0, 100.0) else 0.0
    val goalRemaining = (goalTarget - summary.balance).coerceAtLeast(0.0)

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // ---- Monthly Spending Budget Card (Extra Feature) ----
            GlassCard {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(ext.info.copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null, tint = ext.info)
                        }
                        Text(s.monthlyBudgetTitle, style = MaterialTheme.typography.titleMedium)
                    }

                    if (monthlyBudget > 0.0) {
                        val barColor = if (budgetExceeded) ext.expense else if (budgetRatio > 0.8f) ext.loan else ext.income
                        Surface(
                            color = barColor.copy(alpha = 0.10f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        if (budgetExceeded) Icons.Rounded.WarningAmber else Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = barColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = if (budgetExceeded) s.budgetExceeded else s.budgetOnTrack,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = barColor
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { budgetRatio },
                                    color = barColor,
                                    trackColor = barColor.copy(alpha = 0.2f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(10.dp)
                                        .clip(RoundedCornerShape(5.dp))
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "${s.spentThisMonth}: ${fmt(spentThisMonth)}",
                                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${s.budgetRemaining}: ${fmt((monthlyBudget - spentThisMonth).coerceAtLeast(0.0))}",
                                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                        color = barColor
                                    )
                                }
                            }
                        }
                    }

                    FormattedAmountField(
                        value = budgetInput,
                        onValueChange = { budgetInput = it },
                        label = s.monthlyBudgetHint,
                        accentColor = ext.info,
                        modifier = Modifier.testTag("budget_amount_input")
                    )

                    Button(
                        onClick = {
                            val parsed = NumberFormatter.parseAmount(budgetInput)
                            if (parsed == null) onValidationError(s.errorAmount)
                            else onSaveBudget(parsed)
                        },
                        enabled = !isMutating,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ext.info),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("save_budget_button")
                    ) {
                        Text(s.saveBudget, fontWeight = FontWeight.Bold)
                    }
                }
            }

            // ---- Savings Goal Card ----
            GlassCard {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(ext.income.copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Flag, contentDescription = null, tint = ext.income)
                        }
                        Text(s.goalTitle, style = MaterialTheme.typography.titleMedium)
                    }

                    if (currentGoal == null) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = s.noGoalYet,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    } else {
                        val achievedNow = currentGoal.achieved || summary.balance >= currentGoal.targetAmount
                        Surface(
                            color = (if (achievedNow) ext.income else ext.aiAccent).copy(alpha = 0.12f),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = currentGoal.subject,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                    )
                                    Text(
                                        text = NumberFormatter.formatPercent(goalPercent),
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = if (achievedNow) ext.income else ext.aiAccent
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { goalProgressRatio },
                                    color = if (achievedNow) ext.income else ext.aiAccent,
                                    trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(12.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "${s.balance}: ${fmt(summary.balance)}",
                                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily)
                                    )
                                    Text(
                                        text = "${s.goalRemaining}: ${fmt(goalRemaining)}",
                                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily)
                                    )
                                }
                                if (achievedNow) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(Icons.Rounded.Savings, contentDescription = null, tint = ext.income)
                                        Text(
                                            text = s.goalAchieved,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = ext.income
                                        )
                                    }
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = goalSubjectInput,
                        onValueChange = { if (it.length <= 120) goalSubjectInput = it },
                        label = { Text(s.goalSubject) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("goal_subject_input")
                    )

                    FormattedAmountField(
                        value = goalAmountInput,
                        onValueChange = { goalAmountInput = it },
                        label = s.goalAmount,
                        accentColor = ext.income,
                        modifier = Modifier.testTag("goal_amount_input")
                    )

                    Button(
                        onClick = {
                            val subj = goalSubjectInput.trim()
                            val amt = NumberFormatter.parseAmount(goalAmountInput)
                            when {
                                subj.isEmpty() -> onValidationError(s.goalSubject)
                                amt == null -> onValidationError(s.errorAmount)
                                else -> onSaveGoal(subj, amt)
                            }
                        },
                        enabled = !isMutating,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ext.income),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("save_goal_button")
                    ) {
                        Text(s.setGoal, fontWeight = FontWeight.Bold)
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}
