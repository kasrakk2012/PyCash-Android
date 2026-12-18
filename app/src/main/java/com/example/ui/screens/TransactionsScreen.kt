package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Percent
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.TrendingDown
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AppLanguage
import com.example.model.CurrencyCode
import com.example.model.CurrencyRate
import com.example.model.FinancialSummary
import com.example.model.TransactionType
import com.example.model.UnifiedTransaction
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FormattedAmountField
import com.example.ui.components.GlassCard
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalPyCashColors
import com.example.util.NumberFormatter
import com.example.util.stringsFor

@Composable
fun TransactionsScreen(
    language: AppLanguage,
    displayCurrency: CurrencyCode,
    rates: Map<CurrencyCode, CurrencyRate>,
    summary: FinancialSummary,
    recentTransactions: List<UnifiedTransaction>,
    isMutating: Boolean,
    onAddIncome: (Double, String, () -> Unit) -> Unit,
    onAddExpense: (Double, String, String, () -> Unit) -> Unit,
    onAddLoan: (String, Double, Double, Int, Double, () -> Unit) -> Unit,
    onValidationError: (String) -> Unit,
    onSeeAll: () -> Unit
) {
    val s = stringsFor(language)
    val ext = LocalPyCashColors.current
    var activeForm by rememberSaveable { mutableIntStateOf(0) } // 0=Income, 1=Expense, 2=Loan

    // Form states
    var incAmount by rememberSaveable { mutableStateOf("") }
    var incDesc by rememberSaveable { mutableStateOf("") }

    var expAmount by rememberSaveable { mutableStateOf("") }
    var expCat by rememberSaveable { mutableStateOf("") }
    var expDesc by rememberSaveable { mutableStateOf("") }

    var loanName by rememberSaveable { mutableStateOf("") }
    var loanAmount by rememberSaveable { mutableStateOf("") }
    var loanMonthly by rememberSaveable { mutableStateOf("") }
    var loanMonths by rememberSaveable { mutableStateOf("") }
    var loanInterest by rememberSaveable { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Column(
            modifier = Modifier.widthIn(max = 680.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Hero Net Balance Card
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.linearGradient(
                            colors = if (ext.isDark) {
                                listOf(Color(0xFF065F46), Color(0xFF0F2942), Color(0xFF1E1B4B))
                            } else {
                                listOf(Color(0xFF059669), Color(0xFF0284C7))
                            }
                        )
                    )
                    .padding(20.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = s.balance,
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White.copy(alpha = 0.80f)
                            )
                            Text(
                                text = NumberFormatter.formatMoney(summary.balance, displayCurrency, rates),
                                style = MaterialTheme.typography.headlineLarge.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.White.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null, tint = Color.White)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        HeroMiniPill(
                            label = s.totalIncome,
                            value = NumberFormatter.formatMoney(summary.totalIncome, displayCurrency, rates, showSymbol = false),
                            icon = Icons.Rounded.ArrowDownward,
                            tint = Color(0xFF6EE7B7),
                            modifier = Modifier.weight(1f)
                        )
                        HeroMiniPill(
                            label = s.totalExpense,
                            value = NumberFormatter.formatMoney(summary.totalExpense, displayCurrency, rates, showSymbol = false),
                            icon = Icons.Rounded.ArrowUpward,
                            tint = Color(0xFFFCA5A5),
                            modifier = Modifier.weight(1f)
                        )
                        HeroMiniPill(
                            label = s.monthlyPayment,
                            value = NumberFormatter.formatMoney(summary.totalMonthlyLoanPayment, displayCurrency, rates, showSymbol = false),
                            icon = Icons.Rounded.AccountBalance,
                            tint = Color(0xFFFCD34D),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Segmented Selector for Income / Expense / Loan
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FormTabPill(
                    label = s.income,
                    icon = Icons.Rounded.TrendingUp,
                    color = ext.income,
                    selected = activeForm == 0,
                    modifier = Modifier.weight(1f).testTag("tab_income"),
                    onClick = { activeForm = 0 }
                )
                FormTabPill(
                    label = s.expense,
                    icon = Icons.Rounded.TrendingDown,
                    color = ext.expense,
                    selected = activeForm == 1,
                    modifier = Modifier.weight(1f).testTag("tab_expense"),
                    onClick = { activeForm = 1 }
                )
                FormTabPill(
                    label = s.loan,
                    icon = Icons.Rounded.AccountBalance,
                    color = ext.loan,
                    selected = activeForm == 2,
                    modifier = Modifier.weight(1f).testTag("tab_loan"),
                    onClick = { activeForm = 2 }
                )
            }

            // Active Transaction Entry Card
            GlassCard {
                AnimatedContent(targetState = activeForm, label = "txForm") { formIndex ->
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        when (formIndex) {
                            0 -> {
                                Text(
                                    text = s.addIncome,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = ext.income
                                )
                                FormattedAmountField(
                                    value = incAmount,
                                    onValueChange = { incAmount = it },
                                    label = s.incomeAmount,
                                    leadingIcon = Icons.Rounded.TrendingUp,
                                    accentColor = ext.income,
                                    modifier = Modifier.testTag("income_amount_input")
                                )
                                OutlinedTextField(
                                    value = incDesc,
                                    onValueChange = { if (it.length <= 300) incDesc = it },
                                    label = { Text(s.descriptionOptional) },
                                    leadingIcon = { Icon(Icons.Rounded.Description, contentDescription = null) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth().testTag("income_desc_input")
                                )
                                Button(
                                    onClick = {
                                        val amount = NumberFormatter.parseAmount(incAmount)
                                        if (amount == null) {
                                            onValidationError(s.errorAmount)
                                        } else {
                                            onAddIncome(amount, incDesc) {
                                                incAmount = ""
                                                incDesc = ""
                                            }
                                        }
                                    },
                                    enabled = !isMutating,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("submit_income_button"),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = ext.income)
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text(s.addIncome, fontWeight = FontWeight.Bold)
                                }
                            }

                            1 -> {
                                Text(
                                    text = s.addExpense,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = ext.expense
                                )
                                FormattedAmountField(
                                    value = expAmount,
                                    onValueChange = { expAmount = it },
                                    label = s.expenseAmount,
                                    leadingIcon = Icons.Rounded.TrendingDown,
                                    accentColor = ext.expense,
                                    modifier = Modifier.testTag("expense_amount_input")
                                )
                                OutlinedTextField(
                                    value = expCat,
                                    onValueChange = { if (it.length <= 60) expCat = it },
                                    label = { Text(s.category) },
                                    leadingIcon = { Icon(Icons.Rounded.Category, contentDescription = null) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth().testTag("expense_category_input")
                                )
                                // Quick Category Chips (extra feature!)
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    s.quickCategories.forEach { cat ->
                                        val selected = expCat == cat
                                        FilterChip(
                                            selected = selected,
                                            onClick = { expCat = cat },
                                            label = { Text(cat, maxLines = 1) },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = ext.expense.copy(alpha = 0.16f),
                                                selectedLabelColor = ext.expense
                                            )
                                        )
                                    }
                                }
                                OutlinedTextField(
                                    value = expDesc,
                                    onValueChange = { if (it.length <= 300) expDesc = it },
                                    label = { Text(s.descriptionOptional) },
                                    leadingIcon = { Icon(Icons.Rounded.Description, contentDescription = null) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth().testTag("expense_desc_input")
                                )
                                Button(
                                    onClick = {
                                        val amount = NumberFormatter.parseAmount(expAmount)
                                        when {
                                            amount == null -> onValidationError(s.errorAmount)
                                            expCat.trim().isEmpty() -> onValidationError(s.errorCategory)
                                            else -> onAddExpense(amount, expCat.trim(), expDesc) {
                                                expAmount = ""
                                                expCat = ""
                                                expDesc = ""
                                            }
                                        }
                                    },
                                    enabled = !isMutating,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("submit_expense_button"),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = ext.expense)
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text(s.addExpense, fontWeight = FontWeight.Bold)
                                }
                            }

                            else -> {
                                Text(
                                    text = s.addLoan,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = ext.loan
                                )
                                OutlinedTextField(
                                    value = loanName,
                                    onValueChange = { if (it.length <= 100) loanName = it },
                                    label = { Text(s.loanNameOptional) },
                                    leadingIcon = { Icon(Icons.Rounded.AccountBalance, contentDescription = null, tint = ext.loan) },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth().testTag("loan_name_input")
                                )
                                FormattedAmountField(
                                    value = loanAmount,
                                    onValueChange = { loanAmount = it },
                                    label = s.loanAmount,
                                    accentColor = ext.loan,
                                    modifier = Modifier.testTag("loan_amount_input")
                                )
                                FormattedAmountField(
                                    value = loanMonthly,
                                    onValueChange = { loanMonthly = it },
                                    label = s.monthlyPayment,
                                    accentColor = ext.loan,
                                    modifier = Modifier.testTag("loan_monthly_input")
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    OutlinedTextField(
                                        value = loanMonths,
                                        onValueChange = { raw ->
                                            loanMonths = NumberFormatter.normalizeDigits(raw).filter { it.isDigit() }.take(4)
                                        },
                                        label = { Text(s.remainingMonths, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                        leadingIcon = { Icon(Icons.Rounded.Schedule, contentDescription = null) },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        singleLine = true,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.weight(1f).testTag("loan_months_input")
                                    )
                                    OutlinedTextField(
                                        value = loanInterest,
                                        onValueChange = { raw ->
                                            val clean = NumberFormatter.normalizeDigits(raw)
                                            if (clean.length <= 6 && clean.all { it.isDigit() || it == '.' }) {
                                                loanInterest = clean
                                            }
                                        },
                                        label = { Text(s.interestRateOptional, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                        leadingIcon = { Icon(Icons.Rounded.Percent, contentDescription = null) },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                        singleLine = true,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier.weight(1f).testTag("loan_interest_input")
                                    )
                                }
                                Button(
                                    onClick = {
                                        val amt = NumberFormatter.parseAmount(loanAmount)
                                        val monthly = NumberFormatter.parseAmount(loanMonthly)
                                        val months = NumberFormatter.parseMonths(loanMonths)
                                        val interest = NumberFormatter.parseInterestRate(loanInterest)
                                        when {
                                            amt == null || monthly == null -> onValidationError(s.errorAmount)
                                            months == null -> onValidationError(s.errorMonths)
                                            interest == null -> onValidationError(s.errorInterest)
                                            else -> onAddLoan(loanName, amt, monthly, months, interest) {
                                                loanName = ""
                                                loanAmount = ""
                                                loanMonthly = ""
                                                loanMonths = ""
                                                loanInterest = ""
                                            }
                                        }
                                    },
                                    enabled = !isMutating,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("submit_loan_button"),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = ext.loan)
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text(s.addLoan, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            // Recent Transactions Preview
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = s.recentTransactions,
                    style = MaterialTheme.typography.titleMedium
                )
                if (recentTransactions.isNotEmpty()) {
                    TextButton(onClick = onSeeAll) {
                        Text(s.seeAll)
                    }
                }
            }

            if (recentTransactions.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Rounded.AccountBalanceWallet,
                    message = s.noTransactions
                )
            } else {
                GlassCard {
                    Column(modifier = Modifier.padding(vertical = 6.dp)) {
                        recentTransactions.take(5).forEach { tx ->
                            val (tint, icon, label) = when (tx.type) {
                                TransactionType.INCOME -> Triple(
                                    ext.income,
                                    Icons.Rounded.TrendingUp,
                                    tx.description.ifBlank { s.income }
                                )
                                TransactionType.EXPENSE -> Triple(
                                    ext.expense,
                                    Icons.Rounded.TrendingDown,
                                    tx.categoryOrName.ifBlank { s.expense }
                                )
                                TransactionType.LOAN -> Triple(
                                    ext.loan,
                                    Icons.Rounded.AccountBalance,
                                    tx.categoryOrName.ifBlank { s.loan }
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(tint.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.SemiBold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (tx.type == TransactionType.EXPENSE && tx.description.isNotBlank()) {
                                            "${tx.description} • ${tx.date}"
                                        } else {
                                            tx.date
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = (if (tx.type == TransactionType.INCOME) "+" else "-") +
                                        NumberFormatter.formatMoney(tx.amount, displayCurrency, rates),
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = tint,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun HeroMiniPill(
    label: String,
    value: String,
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = Color.White.copy(alpha = 0.12f),
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(14.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.80f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun FormTabPill(
    label: String,
    icon: ImageVector,
    color: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(14.dp))
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) color else MaterialTheme.colorScheme.outline.copy(alpha = 0.5f),
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick),
        color = if (selected) color.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(14.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = if (selected) color else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) color else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
