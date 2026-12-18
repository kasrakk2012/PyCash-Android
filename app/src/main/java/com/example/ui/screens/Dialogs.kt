package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.HelpOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.AppLanguage
import com.example.model.Expense
import com.example.model.Goal
import com.example.model.Income
import com.example.model.Loan
import com.example.ui.components.FormattedAmountField
import com.example.ui.theme.LocalPyCashColors
import com.example.util.NumberFormatter
import com.example.util.stringsFor

@Composable
fun ConfirmActionDialog(
    title: String,
    message: String,
    confirmLabel: String,
    cancelLabel: String,
    isDestructive: Boolean = false,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val ext = LocalPyCashColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = { Text(message) },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm()
                    onDismiss()
                },
                colors = if (isDestructive) ButtonDefaults.buttonColors(containerColor = ext.expense)
                else ButtonDefaults.buttonColors()
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(cancelLabel) }
        }
    )
}

@Composable
fun EditIncomeDialog(
    income: Income,
    language: AppLanguage,
    onSave: (amount: Double, description: String, date: String) -> Unit,
    onDismiss: () -> Unit,
    onValidationError: (String) -> Unit
) {
    val s = stringsFor(language)
    var amount by remember(income.id) { mutableStateOf(NumberFormatter.formatLiveIntegerInput(income.amount.toLong().toString())) }
    var description by remember(income.id) { mutableStateOf(income.description) }
    var date by remember(income.id) { mutableStateOf(income.date) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${s.edit} — ${s.income}", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FormattedAmountField(value = amount, onValueChange = { amount = it }, label = s.incomeAmount)
                OutlinedTextField(
                    value = description,
                    onValueChange = { if (it.length <= 200) description = it },
                    label = { Text(s.descriptionOptional) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = date,
                    onValueChange = { if (it.length <= 10) date = it },
                    label = { Text("YYYY-MM-DD") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                val parsed = NumberFormatter.parseAmount(amount)
                if (parsed == null) onValidationError(s.errorAmount)
                else {
                    onSave(parsed, description.trim(), date.trim().ifEmpty { income.date })
                    onDismiss()
                }
            }) { Text(s.save) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(s.cancel) } }
    )
}

@Composable
fun EditExpenseDialog(
    expense: Expense,
    language: AppLanguage,
    onSave: (amount: Double, category: String, description: String, date: String) -> Unit,
    onDismiss: () -> Unit,
    onValidationError: (String) -> Unit
) {
    val s = stringsFor(language)
    val ext = LocalPyCashColors.current
    var amount by remember(expense.id) { mutableStateOf(NumberFormatter.formatLiveIntegerInput(expense.amount.toLong().toString())) }
    var category by remember(expense.id) { mutableStateOf(expense.category) }
    var description by remember(expense.id) { mutableStateOf(expense.description) }
    var date by remember(expense.id) { mutableStateOf(expense.date) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${s.edit} — ${s.expense}", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FormattedAmountField(value = amount, onValueChange = { amount = it }, label = s.expenseAmount, accentColor = ext.expense)
                OutlinedTextField(
                    value = category,
                    onValueChange = { if (it.length <= 60) category = it },
                    label = { Text(s.category) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { if (it.length <= 200) description = it },
                    label = { Text(s.descriptionOptional) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = date,
                    onValueChange = { if (it.length <= 10) date = it },
                    label = { Text("YYYY-MM-DD") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                val parsed = NumberFormatter.parseAmount(amount)
                val cat = category.trim()
                when {
                    parsed == null -> onValidationError(s.errorAmount)
                    cat.isEmpty() -> onValidationError(s.errorCategory)
                    else -> {
                        onSave(parsed, cat, description.trim(), date.trim().ifEmpty { expense.date })
                        onDismiss()
                    }
                }
            }) { Text(s.save) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(s.cancel) } }
    )
}

@Composable
fun EditLoanDialog(
    loan: Loan,
    language: AppLanguage,
    onSave: (name: String, amount: Double, monthlyPayment: Double, remainingMonths: Int, interestRate: Double, startDate: String) -> Unit,
    onDismiss: () -> Unit,
    onValidationError: (String) -> Unit
) {
    val s = stringsFor(language)
    val ext = LocalPyCashColors.current
    var name by remember(loan.id) { mutableStateOf(loan.name) }
    var amount by remember(loan.id) { mutableStateOf(NumberFormatter.formatLiveIntegerInput(loan.amount.toLong().toString())) }
    var monthly by remember(loan.id) { mutableStateOf(NumberFormatter.formatLiveIntegerInput(loan.monthlyPayment.toLong().toString())) }
    var months by remember(loan.id) { mutableStateOf(loan.remainingMonths.toString()) }
    var interest by remember(loan.id) { mutableStateOf(if (loan.interestRate > 0) loan.interestRate.toString() else "") }
    var startDate by remember(loan.id) { mutableStateOf(loan.startDate) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${s.edit} — ${s.loan}", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 100) name = it },
                    label = { Text(s.loanNameOptional) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                FormattedAmountField(value = amount, onValueChange = { amount = it }, label = s.loanAmount, accentColor = ext.loan)
                FormattedAmountField(value = monthly, onValueChange = { monthly = it }, label = s.monthlyPayment, accentColor = ext.loan)
                OutlinedTextField(
                    value = months,
                    onValueChange = { months = NumberFormatter.normalizeDigits(it).filter { c -> c.isDigit() }.take(4) },
                    label = { Text(s.remainingMonths) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = interest,
                    onValueChange = { interest = NumberFormatter.normalizeDigits(it).take(6) },
                    label = { Text(s.interestRateOptional) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                val amt = NumberFormatter.parseAmount(amount)
                val mon = NumberFormatter.parseAmount(monthly)
                val mos = NumberFormatter.parseMonths(months)
                val rate = NumberFormatter.parseInterestRate(interest)
                when {
                    amt == null || mon == null -> onValidationError(s.errorAmount)
                    mos == null -> onValidationError(s.errorMonths)
                    rate == null -> onValidationError(s.errorInterest)
                    else -> {
                        onSave(name.trim().ifEmpty { s.loan }, amt, mon, mos, rate, startDate.ifEmpty { loan.startDate })
                        onDismiss()
                    }
                }
            }) { Text(s.save) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(s.cancel) } }
    )
}

@Composable
fun GoalCelebrationDialog(
    goal: Goal,
    language: AppLanguage,
    onDismiss: () -> Unit
) {
    val s = stringsFor(language)
    val ext = LocalPyCashColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Rounded.Celebration, contentDescription = null, tint = ext.income) },
        title = { Text(s.goalAchieved, fontWeight = FontWeight.Bold) },
        text = { Text(goal.subject, style = MaterialTheme.typography.titleMedium) },
        confirmButton = {
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = ext.income)
            ) { Text(s.ok) }
        }
    )
}

@Composable
fun InfoMessageDialog(
    title: String,
    text: String,
    okLabel: String,
    isHelp: Boolean = false,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                if (isHelp) Icons.Rounded.HelpOutline else Icons.Rounded.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = { Text(text, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = { Button(onClick = onDismiss) { Text(okLabel) } }
    )
}
