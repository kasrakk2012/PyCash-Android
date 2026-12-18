package com.example.util

import com.example.model.CurrencyCode
import com.example.model.CurrencyRate
import com.example.model.Expense
import com.example.model.Goal
import com.example.model.Income
import com.example.model.Loan
import org.json.JSONArray
import org.json.JSONObject
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object NumberFormatter {
    private val persianDigits = "۰۱۲۳۴۵۶۷۸۹"
    private val arabicDigits = "٠١٢٣٤٥٦٧٨٩"

    /** Converts Persian and Arabic digits to ASCII digits and normalizes decimal/grouping separators. */
    fun normalizeDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            val pIdx = persianDigits.indexOf(ch)
            val aIdx = arabicDigits.indexOf(ch)
            when {
                pIdx >= 0 -> sb.append('0' + pIdx)
                aIdx >= 0 -> sb.append('0' + aIdx)
                ch == '٬' || ch == '،' -> sb.append(',')
                else -> sb.append(ch)
            }
        }
        return sb.toString()
    }

    /** Formats numeric input as user types using dot/comma thousand separators (e.g. 1000000 -> 1,000,000). */
    fun formatLiveIntegerInput(raw: String): String {
        val digits = normalizeDigits(raw).filter { it.isDigit() }.trimStart('0').ifEmpty {
            if (normalizeDigits(raw).any { it == '0' }) "0" else ""
        }
        if (digits.isEmpty()) return ""
        val capped = digits.take(15)
        return buildString {
            val len = capped.length
            capped.forEachIndexed { idx, c ->
                append(c)
                val remaining = len - idx - 1
                if (remaining > 0 && remaining % 3 == 0) append(',')
            }
        }
    }

    /** Parses formatted numbers (with dots, commas, Persian or Arabic digits) into Double. */
    fun parseAmount(text: String): Double? {
        val clean = normalizeDigits(text).filter { it.isDigit() }
        if (clean.isEmpty()) return null
        val value = clean.toDoubleOrNull() ?: return null
        return if (value > 0.0 && value <= 1e15) value else null
    }

    /** Parses optional decimal numbers such as annual interest rate (0..200). */
    fun parseInterestRate(text: String): Double? {
        val trimmed = normalizeDigits(text).trim().replace(',', '.')
        if (trimmed.isEmpty()) return 0.0
        val value = trimmed.toDoubleOrNull() ?: return null
        return if (value in 0.0..200.0) value else null
    }

    /** Parses positive integer month counts (1..1200). */
    fun parseMonths(text: String): Int? {
        val digits = normalizeDigits(text).filter { it.isDigit() }
        val value = digits.toIntOrNull() ?: return null
        return if (value in 1..1200) value else null
    }

    /** Formats a monetary value converted to [displayCurrency] using live Toman rates (fixes Python BUG #6). */
    fun formatMoney(
        amountInToman: Double,
        displayCurrency: CurrencyCode = CurrencyCode.IRR,
        rates: Map<CurrencyCode, CurrencyRate> = emptyMap(),
        showSymbol: Boolean = true
    ): String {
        val converted = convertFromToman(amountInToman, displayCurrency, rates)
        val symbols = DecimalFormatSymbols(Locale.US)
        val formatted = if (displayCurrency == CurrencyCode.IRR || displayCurrency == CurrencyCode.KRW || displayCurrency == CurrencyCode.JPY) {
            DecimalFormat("#,##0", symbols).format(converted)
        } else {
            DecimalFormat("#,##0.##", symbols).format(converted)
        }
        return if (showSymbol) "$formatted ${displayCurrency.symbol}" else formatted
    }

    fun formatCompact(value: Double): String {
        val abs = kotlin.math.abs(value)
        val sign = if (value < 0) "-" else ""
        return when {
            abs >= 1_000_000_000 -> "${sign}${String.format(Locale.US, "%.1fB", abs / 1_000_000_000)}"
            abs >= 1_000_000 -> "${sign}${String.format(Locale.US, "%.1fM", abs / 1_000_000)}"
            abs >= 1_000 -> "${sign}${String.format(Locale.US, "%.1fK", abs / 1_000)}"
            else -> "${sign}${String.format(Locale.US, "%.0f", abs)}"
        }
    }

    fun convertFromToman(
        amountToman: Double,
        target: CurrencyCode,
        rates: Map<CurrencyCode, CurrencyRate>
    ): Double {
        if (target == CurrencyCode.IRR) return amountToman
        val rate = rates[target]?.priceToman?.toDouble() ?: return amountToman
        return if (rate > 0.0) amountToman / rate else amountToman
    }

    fun convertCurrency(
        amount: Double,
        from: CurrencyCode,
        to: CurrencyCode,
        rates: Map<CurrencyCode, CurrencyRate>
    ): Double {
        if (from == to) return amount
        val inToman = if (from == CurrencyCode.IRR) {
            amount
        } else {
            val fromRate = rates[from]?.priceToman?.toDouble() ?: return 0.0
            amount * fromRate
        }
        return convertFromToman(inToman, to, rates)
    }

    fun formatInteger(value: Long): String {
        return DecimalFormat("#,##0", DecimalFormatSymbols(Locale.US)).format(value)
    }

    fun formatPercent(value: Double, signed: Boolean = false): String {
        val fmt = if (signed) "%+.1f%%" else "%.1f%%"
        return String.format(Locale.US, fmt, value)
    }
}

object DateUtilsHelper {
    private val dateFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    fun todayIso(): String = dateFmt.format(Date())

    fun addMonthsIso(startIso: String, months: Int): String {
        val cal = Calendar.getInstance()
        try {
            val parsed = dateFmt.parse(startIso)
            if (parsed != null) cal.time = parsed
        } catch (_: Exception) {
            // fallback to now
        }
        cal.add(Calendar.MONTH, months.coerceAtLeast(0))
        return dateFmt.format(cal.time)
    }

    fun currentYearMonth(nowMillis: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val y = cal.get(Calendar.YEAR)
        val m = cal.get(Calendar.MONTH) + 1
        return String.format(Locale.US, "%04d-%02d", y, m)
    }

    /**
     * Proper calendar previous-month calculation (fixes Python BUG #4 where
     * `datetime.now() - timedelta(days=30)` landed in the same month on March 31 or 31-day months).
     */
    fun previousYearMonth(nowMillis: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, -1)
        }
        val y = cal.get(Calendar.YEAR)
        val m = cal.get(Calendar.MONTH) + 1
        return String.format(Locale.US, "%04d-%02d", y, m)
    }

    fun formatClock(nowMillis: Long = System.currentTimeMillis()): String {
        return SimpleDateFormat("yyyy/MM/dd  HH:mm:ss", Locale.US).format(Date(nowMillis))
    }

    fun formatTimestampShort(nowMillis: Long = System.currentTimeMillis()): String {
        return SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(nowMillis))
    }
}

object ExportHelper {
    fun buildJsonBackup(
        userEmail: String?,
        incomes: List<Income>,
        expenses: List<Expense>,
        loans: List<Loan>,
        goal: Goal?,
        monthlyBudget: Double
    ): String {
        val root = JSONObject()
        root.put("app", "PyCash Android v3.0")
        root.put("exportDate", DateUtilsHelper.formatTimestampShort())
        root.put("user", userEmail ?: "unknown")
        root.put("monthlyBudget", monthlyBudget)

        val incArr = JSONArray()
        incomes.forEach {
            incArr.put(JSONObject().apply {
                put("amount", it.amount)
                put("description", it.description)
                put("date", it.date)
            })
        }
        root.put("incomes", incArr)

        val expArr = JSONArray()
        expenses.forEach {
            expArr.put(JSONObject().apply {
                put("amount", it.amount)
                put("category", it.category)
                put("description", it.description)
                put("date", it.date)
            })
        }
        root.put("expenses", expArr)

        val loanArr = JSONArray()
        loans.forEach {
            loanArr.put(JSONObject().apply {
                put("name", it.name)
                put("amount", it.amount)
                put("monthlyPayment", it.monthlyPayment)
                put("remainingMonths", it.remainingMonths)
                put("interestRate", it.interestRate)
                put("startDate", it.startDate)
                put("endDate", it.endDate)
                put("status", it.status)
            })
        }
        root.put("loans", loanArr)

        if (goal != null) {
            root.put("goal", JSONObject().apply {
                put("subject", goal.subject)
                put("targetAmount", goal.targetAmount)
                put("achieved", goal.achieved)
            })
        }
        return root.toString(2)
    }

    fun buildCsvBackup(
        incomes: List<Income>,
        expenses: List<Expense>,
        loans: List<Loan>
    ): String {
        fun esc(s: String): String = "\"${s.replace("\"", "\"\"")}\""
        return buildString {
            appendLine("type,amount,category_or_name,description,date,status,remaining_months")
            incomes.forEach {
                appendLine("income,${it.amount},,${esc(it.description)},${it.date},,")
            }
            expenses.forEach {
                appendLine("expense,${it.amount},${esc(it.category)},${esc(it.description)},${it.date},,")
            }
            loans.forEach {
                appendLine("loan,${it.amount},${esc(it.name)},monthly=${it.monthlyPayment},${it.startDate},${it.status},${it.remainingMonths}")
            }
        }
    }
}
