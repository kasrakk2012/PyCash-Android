package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class AppLanguage(val code: String, val flag: String, val nativeName: String) {
    FA("fa", "🇮🇷", "فارسی"),
    EN("en", "🇬🇧", "English"),
    ZH("zh", "🇨🇳", "中文");

    fun next(): AppLanguage = entries[(ordinal + 1) % entries.size]

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code == code } ?: FA
    }
}

enum class CurrencyCode(
    val code: String,
    val flag: String,
    val symbol: String,
    val nameFa: String,
    val nameEn: String,
    val nameZh: String
) {
    IRR("IRR", "🇮🇷", "تومان", "تومان (ریال)", "Iranian Toman", "伊朗土曼"),
    USD("USD", "🇺🇸", "$", "دلار آمریکا", "US Dollar", "美元"),
    EUR("EUR", "🇪🇺", "€", "یورو", "Euro", "欧元"),
    GBP("GBP", "🇬🇧", "£", "پوند انگلیس", "British Pound", "英镑"),
    TRY("TRY", "🇹🇷", "₺", "لیر ترکیه", "Turkish Lira", "土耳其里拉"),
    CNY("CNY", "🇨🇳", "¥", "یوان چین", "Chinese Yuan", "人民币"),
    AED("AED", "🇦🇪", "د.إ", "درهم امارات", "UAE Dirham", "阿联酋迪拉姆"),
    CAD("CAD", "🇨🇦", "C$", "دلار کانادا", "Canadian Dollar", "加拿大元"),
    AUD("AUD", "🇦🇺", "A$", "دلار استرالیا", "Australian Dollar", "澳大利亚元"),
    JPY("JPY", "🇯🇵", "¥", "ین ژاپن", "Japanese Yen", "日元"),
    CHF("CHF", "🇨🇭", "CHF", "فرانک سوئیس", "Swiss Franc", "瑞士法郎"),
    RUB("RUB", "🇷🇺", "₽", "روبل روسیه", "Russian Ruble", "俄罗斯卢布"),
    INR("INR", "🇮🇳", "₹", "روپیه هند", "Indian Rupee", "印度卢比"),
    BRL("BRL", "🇧🇷", "R$", "رئال برزیل", "Brazilian Real", "巴西雷亚尔"),
    KRW("KRW", "🇰🇷", "₩", "وون کره", "South Korean Won", "韩元");

    fun displayName(lang: AppLanguage): String = when (lang) {
        AppLanguage.FA -> nameFa
        AppLanguage.EN -> nameEn
        AppLanguage.ZH -> nameZh
    }

    companion object {
        fun fromCode(code: String?): CurrencyCode =
            entries.firstOrNull { it.code == code } ?: IRR
    }
}

@Keep
@IgnoreExtraProperties
data class Income(
    @DocumentId val id: String = "",
    val userId: String = "",
    val amount: Double = 0.0,
    val description: String = "",
    val date: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Expense(
    @DocumentId val id: String = "",
    val userId: String = "",
    val amount: Double = 0.0,
    val category: String = "",
    val description: String = "",
    val date: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Loan(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val amount: Double = 0.0,
    val monthlyPayment: Double = 0.0,
    val remainingMonths: Int = 0,
    val interestRate: Double = 0.0,
    val startDate: String = "",
    val endDate: String = "",
    val status: String = STATUS_ACTIVE,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val active: Boolean get() = status == STATUS_ACTIVE && remainingMonths > 0

    companion object {
        const val STATUS_ACTIVE = "active"
        const val STATUS_COMPLETED = "completed"
    }
}

@Keep
@IgnoreExtraProperties
data class Goal(
    @DocumentId val id: String = "",
    val userId: String = "",
    val subject: String = "",
    val targetAmount: Double = 0.0,
    val achieved: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BudgetSettings(
    @DocumentId val id: String = "",
    val userId: String = "",
    val monthlyBudget: Double = 0.0,
    val baseCurrency: String = "IRR",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

enum class TransactionType {
    INCOME, EXPENSE, LOAN
}

enum class TransactionFilter {
    ALL, INCOME, EXPENSE, LOAN
}

enum class TransactionSort {
    DATE_DESC, DATE_ASC, AMOUNT_DESC, AMOUNT_ASC
}

data class UnifiedTransaction(
    val id: String,
    val type: TransactionType,
    val amount: Double,
    val categoryOrName: String,
    val description: String,
    val date: String,
    val loanStatus: String? = null,
    val remainingMonths: Int? = null,
    val monthlyPayment: Double? = null,
    val interestRate: Double? = null,
    val createdAtMillis: Long = 0L
)

data class FinancialSummary(
    val totalIncome: Double = 0.0,
    val totalExpense: Double = 0.0,
    val totalMonthlyLoanPayment: Double = 0.0,
    val balance: Double = 0.0,
    val expensesByCategory: Map<String, Double> = emptyMap(),
    val activeLoansCount: Int = 0,
    val completedLoansCount: Int = 0,
    val transactionCount: Int = 0
)

enum class PersonalityType {
    NO_DATA, SAVER, BIG_SPENDER, RISK_TAKER, BALANCED, INVESTOR
}

data class FinancialAnalysis(
    val hasData: Boolean = false,
    val incomeThisMonth: Double = 0.0,
    val expenseThisMonth: Double = 0.0,
    val loanMonthlyTotal: Double = 0.0,
    val incomeLastMonth: Double = 0.0,
    val expenseLastMonth: Double = 0.0,
    val savingsRate: Double = 0.0,
    val incomeGrowth: Double = 0.0,
    val expenseGrowth: Double = 0.0,
    val healthScore: Int = 0,
    val topCategory: String = "",
    val topCategoryAmount: Double = 0.0,
    val personality: PersonalityType = PersonalityType.NO_DATA,
    val recommendationKeys: List<String> = emptyList()
)

data class CurrencyRate(
    val code: CurrencyCode,
    val priceToman: Long,
    val isLive: Boolean,
    val updatedAtText: String
)

data class ChatMessage(
    val id: String,
    val text: String,
    val fromUser: Boolean,
    val isError: Boolean = false
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class ChartTab {
    COMPARISON, DISTRIBUTION, BALANCE
}

enum class AppDestination {
    TRANSACTIONS, CHARTS, REPORT, ANALYSIS, AI, CURRENCY, GOALS, PERSONALITY
}
