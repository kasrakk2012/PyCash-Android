package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Scale
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material.icons.rounded.TrendingDown
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.AssistChip
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AppLanguage
import com.example.model.CurrencyCode
import com.example.model.CurrencyRate
import com.example.model.FinancialSummary
import com.example.model.Loan
import com.example.model.TransactionFilter
import com.example.model.TransactionSort
import com.example.model.TransactionType
import com.example.model.UnifiedTransaction
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.GlassCard
import com.example.ui.components.KpiCard
import com.example.ui.theme.ChartPalette
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalPyCashColors
import com.example.util.NumberFormatter
import com.example.util.stringsFor

@Composable
fun ReportScreen(
    language: AppLanguage,
    displayCurrency: CurrencyCode,
    rates: Map<CurrencyCode, CurrencyRate>,
    summary: FinancialSummary,
    transactions: List<UnifiedTransaction>,
    searchQuery: String,
    filter: TransactionFilter,
    sort: TransactionSort,
    onSearchChange: (String) -> Unit,
    onFilterChange: (TransactionFilter) -> Unit,
    onSortChange: (TransactionSort) -> Unit,
    onClearLastMonth: () -> Unit,
    onDeleteCompletedLoans: () -> Unit,
    onExportJson: () -> Unit,
    onExportCsv: () -> Unit,
    onEditTransaction: (UnifiedTransaction) -> Unit,
    onPayLoanInstallment: (UnifiedTransaction) -> Unit,
    onDeleteTransaction: (UnifiedTransaction) -> Unit
) {
    val s = stringsFor(language)
    val ext = LocalPyCashColors.current
    var sortMenuOpen by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { Spacer(Modifier.height(4.dp)) }

            // 4 KPI Cards
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                }
            }

            // Management Actions Strip
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AssistChip(
                        onClick = onClearLastMonth,
                        label = { Text(s.clearLastMonth) },
                        leadingIcon = { Icon(Icons.Rounded.CleaningServices, contentDescription = null, tint = ext.expense) },
                        modifier = Modifier.testTag("clear_last_month_chip")
                    )
                    AssistChip(
                        onClick = onDeleteCompletedLoans,
                        label = { Text(s.deleteCompletedLoans) },
                        leadingIcon = { Icon(Icons.Rounded.DeleteSweep, contentDescription = null, tint = ext.loan) },
                        modifier = Modifier.testTag("delete_completed_loans_chip")
                    )
                    AssistChip(
                        onClick = onExportJson,
                        label = { Text(s.exportJson) },
                        leadingIcon = { Icon(Icons.Rounded.FileDownload, contentDescription = null, tint = ext.info) },
                        modifier = Modifier.testTag("export_json_chip")
                    )
                    AssistChip(
                        onClick = onExportCsv,
                        label = { Text(s.exportCsv) },
                        leadingIcon = { Icon(Icons.Rounded.FileDownload, contentDescription = null, tint = ext.income) },
                        modifier = Modifier.testTag("export_csv_chip")
                    )
                }
            }

            // Expense Breakdown by Category
            if (summary.expensesByCategory.isNotEmpty()) {
                item {
                    GlassCard {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = s.expenseDetails,
                                style = MaterialTheme.typography.titleMedium
                            )
                            val totalExp = summary.totalExpense.coerceAtLeast(1.0)
                            summary.expensesByCategory.entries.forEachIndexed { idx, (cat, amount) ->
                                val ratio = (amount / totalExp).toFloat().coerceIn(0f, 1f)
                                val col = ChartPalette[idx % ChartPalette.size]
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = cat,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium)
                                        )
                                        Text(
                                            text = "${NumberFormatter.formatMoney(amount, displayCurrency, rates)} (${NumberFormatter.formatPercent(ratio * 100.0)})",
                                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                            color = col
                                        )
                                    }
                                    LinearProgressIndicator(
                                        progress = { ratio },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(7.dp)
                                            .clip(RoundedCornerShape(4.dp)),
                                        color = col,
                                        trackColor = col.copy(alpha = 0.14f),
                                        strokeCap = StrokeCap.Round
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Search + Filter + Sort Header
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${s.transactionsList} (${transactions.size})",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Box {
                            OutlinedButton(
                                onClick = { sortMenuOpen = true },
                                modifier = Modifier.testTag("sort_button")
                            ) {
                                Icon(Icons.Rounded.Sort, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    when (sort) {
                                        TransactionSort.DATE_DESC -> s.sortDateDesc
                                        TransactionSort.DATE_ASC -> s.sortDateAsc
                                        TransactionSort.AMOUNT_DESC -> s.sortAmountDesc
                                        TransactionSort.AMOUNT_ASC -> s.sortAmountAsc
                                    },
                                    style = MaterialTheme.typography.labelMedium
                                )
                            }
                            DropdownMenu(
                                expanded = sortMenuOpen,
                                onDismissRequest = { sortMenuOpen = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text(s.sortDateDesc) },
                                    onClick = { onSortChange(TransactionSort.DATE_DESC); sortMenuOpen = false }
                                )
                                DropdownMenuItem(
                                    text = { Text(s.sortDateAsc) },
                                    onClick = { onSortChange(TransactionSort.DATE_ASC); sortMenuOpen = false }
                                )
                                DropdownMenuItem(
                                    text = { Text(s.sortAmountDesc) },
                                    onClick = { onSortChange(TransactionSort.AMOUNT_DESC); sortMenuOpen = false }
                                )
                                DropdownMenuItem(
                                    text = { Text(s.sortAmountAsc) },
                                    onClick = { onSortChange(TransactionSort.AMOUNT_ASC); sortMenuOpen = false }
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = onSearchChange,
                        placeholder = { Text(s.searchPlaceholder) },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("report_search_input")
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val chips = listOf(
                            TransactionFilter.ALL to s.filterAll,
                            TransactionFilter.INCOME to s.income,
                            TransactionFilter.EXPENSE to s.expense,
                            TransactionFilter.LOAN to s.loan
                        )
                        chips.forEach { (f, lbl) ->
                            FilterChip(
                                selected = filter == f,
                                onClick = { onFilterChange(f) },
                                label = { Text(lbl) }
                            )
                        }
                    }
                }
            }

            // Transaction Items
            if (transactions.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.ReceiptLong,
                        message = s.noTransactions
                    )
                }
            } else {
                items(transactions, key = { "${it.type.name}_${it.id}" }) { tx ->
                    val (tint, icon, title) = when (tx.type) {
                        TransactionType.INCOME -> Triple(ext.income, Icons.Rounded.TrendingUp, tx.description.ifBlank { s.income })
                        TransactionType.EXPENSE -> Triple(ext.expense, Icons.Rounded.TrendingDown, tx.categoryOrName.ifBlank { s.expense })
                        TransactionType.LOAN -> Triple(ext.loan, Icons.Rounded.AccountBalance, tx.categoryOrName.ifBlank { s.loan })
                    }
                    val isLoanActive = tx.type == TransactionType.LOAN &&
                        tx.loanStatus == Loan.STATUS_ACTIVE &&
                        (tx.remainingMonths ?: 0) > 0

                    GlassCard {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(CircleShape)
                                        .background(tint.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = title,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val sub = buildString {
                                        append(tx.date)
                                        if (tx.type == TransactionType.EXPENSE && tx.description.isNotBlank()) {
                                            append(" • ${tx.description}")
                                        }
                                        if (tx.type == TransactionType.LOAN) {
                                            val st = if (isLoanActive) s.activeStatus else s.completedStatus
                                            append(" • $st")
                                            if (isLoanActive) {
                                                append(" • ${s.monthsLeft(tx.remainingMonths ?: 0)}")
                                            }
                                        }
                                    }
                                    Text(
                                        text = sub,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = NumberFormatter.formatMoney(tx.amount, displayCurrency, rates),
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = tint,
                                    maxLines = 1
                                )
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (isLoanActive) {
                                    OutlinedButton(
                                        onClick = { onPayLoanInstallment(tx) },
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = ext.income),
                                        modifier = Modifier
                                            .padding(end = 4.dp)
                                            .testTag("pay_loan_${tx.id}")
                                    ) {
                                        Icon(Icons.Rounded.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(s.payInstallment, style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                                // Only active loans or incomes/expenses can be edited (completed loans are terminal-locked in rules)
                                if (tx.type != TransactionType.LOAN || isLoanActive) {
                                    IconButton(
                                        onClick = { onEditTransaction(tx) },
                                        modifier = Modifier.testTag("edit_tx_${tx.id}")
                                    ) {
                                        Icon(
                                            Icons.Rounded.Edit,
                                            contentDescription = s.edit,
                                            tint = ext.info,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { onDeleteTransaction(tx) },
                                    modifier = Modifier.testTag("delete_tx_${tx.id}")
                                ) {
                                    Icon(
                                        Icons.Rounded.Delete,
                                        contentDescription = s.delete,
                                        tint = ext.expense,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(20.dp)) }
        }
    }
}
