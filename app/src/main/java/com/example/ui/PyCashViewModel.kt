package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiAssistantRepository
import com.example.data.CurrencyRepository
import com.example.data.FinancialAnalyzer
import com.example.data.PyCashRepository
import com.example.model.AppLanguage
import com.example.model.BudgetSettings
import com.example.model.ChartTab
import com.example.model.ChatMessage
import com.example.model.CurrencyCode
import com.example.model.CurrencyRate
import com.example.model.Expense
import com.example.model.FinancialAnalysis
import com.example.model.FinancialSummary
import com.example.model.Goal
import com.example.model.Income
import com.example.model.Loan
import com.example.model.TransactionFilter
import com.example.model.TransactionSort
import com.example.model.TransactionType
import com.example.model.UiState
import com.example.model.UnifiedTransaction
import com.example.util.DateUtilsHelper
import com.example.util.ExportHelper
import com.example.util.stringsFor
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

private const val TAG = "PyCashVM"

class PyCashViewModel(
    private val userId: String,
    private val userEmail: String?,
    private val repository: PyCashRepository,
    private val currencyRepository: CurrencyRepository = CurrencyRepository(),
    private val aiRepository: AiAssistantRepository = AiAssistantRepository()
) : ViewModel() {

    private fun unwrapFirestoreError(
        error: Throwable,
        fallback: String
    ): UiState.Error {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val root = firestoreError ?: error
        return UiState.Error(root.message ?: fallback)
    }

    val incomesState: StateFlow<UiState<List<Income>>> = repository.observeIncomes(userId)
        .map<List<Income>, UiState<List<Income>>> { UiState.Success(it) }
        .catch { emit(unwrapFirestoreError(it, "Failed to load incomes")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val expensesState: StateFlow<UiState<List<Expense>>> = repository.observeExpenses(userId)
        .map<List<Expense>, UiState<List<Expense>>> { UiState.Success(it) }
        .catch { emit(unwrapFirestoreError(it, "Failed to load expenses")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val loansState: StateFlow<UiState<List<Loan>>> = repository.observeLoans(userId)
        .map<List<Loan>, UiState<List<Loan>>> { UiState.Success(it) }
        .catch { emit(unwrapFirestoreError(it, "Failed to load loans")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val goalsState: StateFlow<UiState<List<Goal>>> = repository.observeGoals(userId)
        .map<List<Goal>, UiState<List<Goal>>> { UiState.Success(it) }
        .catch { emit(unwrapFirestoreError(it, "Failed to load goals")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val budgetState: StateFlow<UiState<BudgetSettings?>> = repository.observeBudgetSettings(userId)
        .map<BudgetSettings?, UiState<BudgetSettings?>> { UiState.Success(it) }
        .catch { emit(unwrapFirestoreError(it, "Failed to load budget")) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val summary: StateFlow<FinancialSummary> = combine(incomesState, expensesState, loansState) { inc, exp, loan ->
        val incomes = (inc as? UiState.Success)?.data.orEmpty()
        val expenses = (exp as? UiState.Success)?.data.orEmpty()
        val loans = (loan as? UiState.Success)?.data.orEmpty()
        FinancialAnalyzer.computeSummary(incomes, expenses, loans)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), FinancialSummary())

    val analysis: StateFlow<FinancialAnalysis> = combine(
        incomesState, expensesState, loansState, budgetState
    ) { inc, exp, loan, bud ->
        val incomes = (inc as? UiState.Success)?.data.orEmpty()
        val expenses = (exp as? UiState.Success)?.data.orEmpty()
        val loans = (loan as? UiState.Success)?.data.orEmpty()
        val monthlyBudget = (bud as? UiState.Success)?.data?.monthlyBudget ?: 0.0
        FinancialAnalyzer.analyze(incomes, expenses, loans, monthlyBudget)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), FinancialAnalysis())

    val currentGoal: StateFlow<Goal?> = goalsState.map { state ->
        (state as? UiState.Success)?.data?.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val monthlyBudget: StateFlow<Double> = budgetState.map { state ->
        (state as? UiState.Success)?.data?.monthlyBudget ?: 0.0
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), 0.0)

    val unifiedTransactions: StateFlow<List<UnifiedTransaction>> = combine(
        incomesState, expensesState, loansState
    ) { inc, exp, loan ->
        val list = mutableListOf<UnifiedTransaction>()
        (inc as? UiState.Success)?.data?.forEach {
            list.add(
                UnifiedTransaction(
                    id = it.id,
                    type = TransactionType.INCOME,
                    amount = it.amount,
                    categoryOrName = "",
                    description = it.description,
                    date = it.date,
                    createdAtMillis = it.createdAt?.toDate()?.time ?: 0L
                )
            )
        }
        (exp as? UiState.Success)?.data?.forEach {
            list.add(
                UnifiedTransaction(
                    id = it.id,
                    type = TransactionType.EXPENSE,
                    amount = it.amount,
                    categoryOrName = it.category,
                    description = it.description,
                    date = it.date,
                    createdAtMillis = it.createdAt?.toDate()?.time ?: 0L
                )
            )
        }
        (loan as? UiState.Success)?.data?.forEach {
            list.add(
                UnifiedTransaction(
                    id = it.id,
                    type = TransactionType.LOAN,
                    amount = it.amount,
                    categoryOrName = it.name,
                    description = "",
                    date = it.startDate,
                    loanStatus = it.status,
                    remainingMonths = it.remainingMonths,
                    monthlyPayment = it.monthlyPayment,
                    interestRate = it.interestRate,
                    createdAtMillis = it.createdAt?.toDate()?.time ?: 0L
                )
            )
        }
        list.sortedWith(compareByDescending<UnifiedTransaction> { it.date }.thenByDescending { it.createdAtMillis })
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    // Search, Filter, Sort state
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _filter = MutableStateFlow(TransactionFilter.ALL)
    val filter: StateFlow<TransactionFilter> = _filter.asStateFlow()

    private val _sort = MutableStateFlow(TransactionSort.DATE_DESC)
    val sort: StateFlow<TransactionSort> = _sort.asStateFlow()

    val filteredTransactions: StateFlow<List<UnifiedTransaction>> = combine(
        unifiedTransactions, _searchQuery, _filter, _sort
    ) { items, q, f, s ->
        val query = q.trim().lowercase()
        val filtered = items.filter { item ->
            val typeOk = when (f) {
                TransactionFilter.ALL -> true
                TransactionFilter.INCOME -> item.type == TransactionType.INCOME
                TransactionFilter.EXPENSE -> item.type == TransactionType.EXPENSE
                TransactionFilter.LOAN -> item.type == TransactionType.LOAN
            }
            val queryOk = query.isEmpty() ||
                item.categoryOrName.lowercase().contains(query) ||
                item.description.lowercase().contains(query) ||
                item.date.contains(query)
            typeOk && queryOk
        }
        when (s) {
            TransactionSort.DATE_DESC -> filtered.sortedWith(compareByDescending<UnifiedTransaction> { it.date }.thenByDescending { it.createdAtMillis })
            TransactionSort.DATE_ASC -> filtered.sortedWith(compareBy<UnifiedTransaction> { it.date }.thenBy { it.createdAtMillis })
            TransactionSort.AMOUNT_DESC -> filtered.sortedByDescending { it.amount }
            TransactionSort.AMOUNT_ASC -> filtered.sortedBy { it.amount }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    // Active Chart tab
    private val _chartTab = MutableStateFlow(ChartTab.COMPARISON)
    val chartTab: StateFlow<ChartTab> = _chartTab.asStateFlow()

    // Live currency rates
    private val _currencyRates = MutableStateFlow<Map<CurrencyCode, CurrencyRate>>(currencyRepository.fallbackRates())
    val currencyRates: StateFlow<Map<CurrencyCode, CurrencyRate>> = _currencyRates.asStateFlow()

    private val _isRefreshingRates = MutableStateFlow(false)
    val isRefreshingRates: StateFlow<Boolean> = _isRefreshingRates.asStateFlow()

    // Live clock string
    private val _clockText = MutableStateFlow(DateUtilsHelper.formatClock())
    val clockText: StateFlow<String> = _clockText.asStateFlow()

    // AI Chat state
    private val _chatMessages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val chatMessages: StateFlow<List<ChatMessage>> = _chatMessages.asStateFlow()

    private val _isAiBusy = MutableStateFlow(false)
    val isAiBusy: StateFlow<Boolean> = _isAiBusy.asStateFlow()

    // Goal achieved toast/dialog event
    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 16)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private val _goalCelebration = MutableStateFlow<Goal?>(null)
    val goalCelebration: StateFlow<Goal?> = _goalCelebration.asStateFlow()

    // Busy mutation flag
    private val _isMutating = MutableStateFlow(false)
    val isMutating: StateFlow<Boolean> = _isMutating.asStateFlow()

    init {
        refreshRates(silent = true)
        viewModelScope.launch {
            while (true) {
                _clockText.value = DateUtilsHelper.formatClock()
                delay(1000L)
            }
        }
        // Automatically monitor per-goal achievement (fixes Python BUG #14 global flag)
        viewModelScope.launch {
            combine(currentGoal, summary) { goal, sum -> goal to sum }
                .collect { (goal, sum) ->
                    if (goal != null && !goal.achieved && goal.id.isNotBlank() &&
                        goal.targetAmount > 0.0 && sum.balance >= goal.targetAmount
                    ) {
                        val res = repository.markGoalAchieved(goal.id)
                        if (res.isSuccess) {
                            _goalCelebration.value = goal.copy(achieved = true)
                        }
                    }
                }
        }
    }

    fun dismissGoalCelebration() {
        _goalCelebration.value = null
    }

    fun setSearchQuery(q: String) { _searchQuery.value = q }
    fun setFilter(f: TransactionFilter) { _filter.value = f }
    fun setSort(s: TransactionSort) { _sort.value = s }
    fun setChartTab(t: ChartTab) { _chartTab.value = t }

    fun refreshRates(silent: Boolean = false, language: AppLanguage = AppLanguage.FA) {
        if (_isRefreshingRates.value) return
        viewModelScope.launch {
            _isRefreshingRates.value = true
            try {
                _currencyRates.value = currencyRepository.fetchLiveRates()
                if (!silent) {
                    _events.tryEmit(stringsFor(language).ratesUpdated)
                }
            } finally {
                _isRefreshingRates.value = false
            }
        }
    }

    // ---- CRUD Actions ----
    fun addIncome(amount: Double, description: String, language: AppLanguage, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            _isMutating.value = true
            val res = repository.addIncome(amount, description)
            _isMutating.value = false
            if (res.isSuccess) {
                _events.tryEmit(stringsFor(language).successIncome)
                onDone()
            } else {
                _events.tryEmit(res.exceptionOrNull()?.localizedMessage ?: stringsFor(language).errorGeneric)
            }
        }
    }

    fun updateIncome(id: String, amount: Double, description: String, date: String, language: AppLanguage) {
        viewModelScope.launch {
            _isMutating.value = true
            val res = repository.updateIncome(id, amount, description, date)
            _isMutating.value = false
            _events.tryEmit(
                if (res.isSuccess) stringsFor(language).successUpdated
                else res.exceptionOrNull()?.localizedMessage ?: stringsFor(language).errorGeneric
            )
        }
    }

    fun addExpense(amount: Double, category: String, description: String, language: AppLanguage, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            _isMutating.value = true
            val res = repository.addExpense(amount, category, description)
            _isMutating.value = false
            if (res.isSuccess) {
                _events.tryEmit(stringsFor(language).successExpense)
                onDone()
            } else {
                _events.tryEmit(res.exceptionOrNull()?.localizedMessage ?: stringsFor(language).errorGeneric)
            }
        }
    }

    fun updateExpense(id: String, amount: Double, category: String, description: String, date: String, language: AppLanguage) {
        viewModelScope.launch {
            _isMutating.value = true
            val res = repository.updateExpense(id, amount, category, description, date)
            _isMutating.value = false
            _events.tryEmit(
                if (res.isSuccess) stringsFor(language).successUpdated
                else res.exceptionOrNull()?.localizedMessage ?: stringsFor(language).errorGeneric
            )
        }
    }

    fun addLoan(
        name: String,
        amount: Double,
        monthlyPayment: Double,
        remainingMonths: Int,
        interestRate: Double,
        language: AppLanguage,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isMutating.value = true
            val res = repository.addLoan(name, amount, monthlyPayment, remainingMonths, interestRate)
            _isMutating.value = false
            if (res.isSuccess) {
                _events.tryEmit(stringsFor(language).successLoan)
                onDone()
            } else {
                _events.tryEmit(res.exceptionOrNull()?.localizedMessage ?: stringsFor(language).errorGeneric)
            }
        }
    }

    fun updateLoan(
        id: String,
        name: String,
        amount: Double,
        monthlyPayment: Double,
        remainingMonths: Int,
        interestRate: Double,
        startDate: String,
        language: AppLanguage
    ) {
        viewModelScope.launch {
            _isMutating.value = true
            val res = repository.updateLoan(id, name, amount, monthlyPayment, remainingMonths, interestRate, startDate)
            _isMutating.value = false
            _events.tryEmit(
                if (res.isSuccess) stringsFor(language).successUpdated
                else res.exceptionOrNull()?.localizedMessage ?: stringsFor(language).errorGeneric
            )
        }
    }

    fun payLoanInstallment(loanId: String, language: AppLanguage) {
        val loan = (loansState.value as? UiState.Success)?.data?.firstOrNull { it.id == loanId } ?: return
        viewModelScope.launch {
            _isMutating.value = true
            val res = repository.payLoanInstallment(loan)
            _isMutating.value = false
            _events.tryEmit(
                if (res.isSuccess) stringsFor(language).installmentPaid
                else res.exceptionOrNull()?.localizedMessage ?: stringsFor(language).errorGeneric
            )
        }
    }

    fun deleteTransaction(item: UnifiedTransaction, language: AppLanguage) {
        viewModelScope.launch {
            _isMutating.value = true
            val res = when (item.type) {
                TransactionType.INCOME -> repository.deleteIncome(item.id)
                TransactionType.EXPENSE -> repository.deleteExpense(item.id)
                TransactionType.LOAN -> repository.deleteLoan(item.id)
            }
            _isMutating.value = false
            _events.tryEmit(
                if (res.isSuccess) stringsFor(language).successDeleted
                else res.exceptionOrNull()?.localizedMessage ?: stringsFor(language).errorGeneric
            )
        }
    }

    fun setGoal(subject: String, targetAmount: Double, language: AppLanguage, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            _isMutating.value = true
            val res = repository.setGoal(subject, targetAmount)
            _isMutating.value = false
            if (res.isSuccess) {
                _events.tryEmit(stringsFor(language).goalSaved)
                onDone()
            } else {
                _events.tryEmit(res.exceptionOrNull()?.localizedMessage ?: stringsFor(language).errorGeneric)
            }
        }
    }

    fun saveMonthlyBudget(budgetAmount: Double, currencyCode: CurrencyCode, language: AppLanguage) {
        viewModelScope.launch {
            _isMutating.value = true
            val res = repository.saveBudgetSettings(budgetAmount, currencyCode.code)
            _isMutating.value = false
            _events.tryEmit(
                if (res.isSuccess) stringsFor(language).budgetSaved
                else res.exceptionOrNull()?.localizedMessage ?: stringsFor(language).errorGeneric
            )
        }
    }

    fun clearLastMonthData(language: AppLanguage) {
        val incomes = (incomesState.value as? UiState.Success)?.data.orEmpty()
        val expenses = (expensesState.value as? UiState.Success)?.data.orEmpty()
        val s = stringsFor(language)
        viewModelScope.launch {
            _isMutating.value = true
            val res = repository.clearLastMonthData(incomes, expenses)
            _isMutating.value = false
            res.onSuccess { count ->
                _events.tryEmit(if (count > 0) s.clearedCount(count) else s.noPreviousData)
            }.onFailure {
                _events.tryEmit(it.localizedMessage ?: s.errorGeneric)
            }
        }
    }

    fun deleteCompletedLoans(language: AppLanguage) {
        val loans = (loansState.value as? UiState.Success)?.data.orEmpty()
        val s = stringsFor(language)
        viewModelScope.launch {
            _isMutating.value = true
            val res = repository.deleteCompletedLoans(loans)
            _isMutating.value = false
            res.onSuccess { count ->
                _events.tryEmit(if (count > 0) s.deletedLoansCount(count) else s.noCompletedLoans)
            }.onFailure {
                _events.tryEmit(it.localizedMessage ?: s.errorGeneric)
            }
        }
    }

    fun buildJsonBackup(): String {
        val incomes = (incomesState.value as? UiState.Success)?.data.orEmpty()
        val expenses = (expensesState.value as? UiState.Success)?.data.orEmpty()
        val loans = (loansState.value as? UiState.Success)?.data.orEmpty()
        return ExportHelper.buildJsonBackup(userEmail, incomes, expenses, loans, currentGoal.value, monthlyBudget.value)
    }

    fun buildCsvBackup(): String {
        val incomes = (incomesState.value as? UiState.Success)?.data.orEmpty()
        val expenses = (expensesState.value as? UiState.Success)?.data.orEmpty()
        val loans = (loansState.value as? UiState.Success)?.data.orEmpty()
        return ExportHelper.buildCsvBackup(incomes, expenses, loans)
    }

    // ---- AI Assistant ----
    fun ensureGreeting(language: AppLanguage) {
        if (_chatMessages.value.isEmpty()) {
            _chatMessages.value = listOf(
                ChatMessage(
                    id = "greeting",
                    text = stringsFor(language).aiGreeting,
                    fromUser = false
                )
            )
        }
    }

    fun clearAiChat(language: AppLanguage) {
        aiRepository.clearHistory()
        _chatMessages.value = listOf(
            ChatMessage(
                id = UUID.randomUUID().toString(),
                text = stringsFor(language).aiGreeting,
                fromUser = false
            )
        )
    }

    fun sendAiMessage(userText: String, language: AppLanguage) {
        val trimmed = userText.trim()
        if (trimmed.isEmpty() || _isAiBusy.value) return
        val s = stringsFor(language)

        val userMsg = ChatMessage(id = UUID.randomUUID().toString(), text = trimmed, fromUser = true)
        val assistantId = UUID.randomUUID().toString()
        _chatMessages.value = _chatMessages.value + userMsg
        _isAiBusy.value = true

        viewModelScope.launch {
            var assistantAdded = false
            try {
                val reply = aiRepository.chatStream(trimmed, language) { streamed ->
                    if (!assistantAdded) {
                        assistantAdded = true
                        _chatMessages.value = _chatMessages.value + ChatMessage(assistantId, streamed, fromUser = false)
                    } else {
                        _chatMessages.value = _chatMessages.value.map {
                            if (it.id == assistantId) it.copy(text = streamed) else it
                        }
                    }
                }
                if (!assistantAdded && reply.isBlank()) {
                    _chatMessages.value = _chatMessages.value + ChatMessage(
                        id = assistantId,
                        text = s.errorGeneric,
                        fromUser = false,
                        isError = true
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI chat timed out", e)
                appendOrReplaceError(assistantId, assistantAdded, s.aiTimeoutError)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI chat failed", e)
                appendOrReplaceError(assistantId, assistantAdded, "${s.aiErrorPrefix}${e.localizedMessage ?: s.errorGeneric}")
            } finally {
                _isAiBusy.value = false
            }
        }
    }

    fun analyzeTransactionsWithAi(language: AppLanguage) {
        if (_isAiBusy.value) return
        val s = stringsFor(language)
        val incomes = (incomesState.value as? UiState.Success)?.data.orEmpty()
        val expenses = (expensesState.value as? UiState.Success)?.data.orEmpty()
        val loans = (loansState.value as? UiState.Success)?.data.orEmpty()

        val userMsg = ChatMessage(UUID.randomUUID().toString(), s.aiAnalyzePromptUser, fromUser = true)
        _chatMessages.value = _chatMessages.value + userMsg

        if (incomes.isEmpty() && expenses.isEmpty() && loans.isEmpty()) {
            _chatMessages.value = _chatMessages.value + ChatMessage(
                UUID.randomUUID().toString(),
                s.aiNoTransactions,
                fromUser = false
            )
            return
        }

        val assistantId = UUID.randomUUID().toString()
        _isAiBusy.value = true

        viewModelScope.launch {
            var assistantAdded = false
            try {
                val reply = aiRepository.analyzeTransactionsStream(
                    incomes = incomes,
                    expenses = expenses,
                    loans = loans,
                    monthlyBudget = monthlyBudget.value,
                    language = language
                ) { streamed ->
                    if (!assistantAdded) {
                        assistantAdded = true
                        _chatMessages.value = _chatMessages.value + ChatMessage(assistantId, streamed, fromUser = false)
                    } else {
                        _chatMessages.value = _chatMessages.value.map {
                            if (it.id == assistantId) it.copy(text = streamed) else it
                        }
                    }
                }
                if (!assistantAdded && reply.isBlank()) {
                    _chatMessages.value = _chatMessages.value + ChatMessage(
                        assistantId, s.errorGeneric, fromUser = false, isError = true
                    )
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI analysis timed out", e)
                appendOrReplaceError(assistantId, assistantAdded, s.aiTimeoutError)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI analysis failed", e)
                appendOrReplaceError(assistantId, assistantAdded, "${s.aiErrorPrefix}${e.localizedMessage ?: s.errorGeneric}")
            } finally {
                _isAiBusy.value = false
            }
        }
    }

    private fun appendOrReplaceError(id: String, exists: Boolean, message: String) {
        if (exists) {
            _chatMessages.value = _chatMessages.value.map {
                if (it.id == id) it.copy(text = message, isError = true) else it
            }
        } else {
            _chatMessages.value = _chatMessages.value + ChatMessage(id, message, fromUser = false, isError = true)
        }
    }

    fun getRawIncome(id: String): Income? = (incomesState.value as? UiState.Success)?.data?.firstOrNull { it.id == id }
    fun getRawExpense(id: String): Expense? = (expensesState.value as? UiState.Success)?.data?.firstOrNull { it.id == id }
    fun getRawLoan(id: String): Loan? = (loansState.value as? UiState.Success)?.data?.firstOrNull { it.id == id }
}
