package com.example.data

import android.util.Log
import com.example.model.AppLanguage
import com.example.model.Expense
import com.example.model.Income
import com.example.model.Loan
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject

private const val TAG = "AiAssistantRepo"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable", "overloaded", "high demand", "resource exhausted",
    "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
)

class AiAssistantRepository {
    private val history = mutableListOf<Content>()

    private fun createModel(modelName: String, level: ThinkingLevel, systemText: String): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = content { text(systemText) }
        )

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) || TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun runStreamingWithFallback(
        systemText: String,
        prompt: String,
        useHistory: Boolean,
        onChunk: (String) -> Unit
    ): String {
        val primary = createModel("gemini-4-hydrogen", ThinkingLevel.LOW, systemText)
        val fallback = createModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, systemText)

        suspend fun execute(model: GenerativeModel): String {
            val acc = StringBuilder()
            val flow = if (useHistory) {
                model.startChat(history = history.toList()).sendMessageStream(prompt)
            } else {
                model.generateContentStream(prompt)
            }
            flow.collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    acc.append(delta)
                    onChunk(acc.toString())
                }
            }
            return acc.toString()
        }

        val result = try {
            withTimeout(PRIMARY_TIMEOUT_MS) { execute(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; falling back", e)
            withTimeout(FALLBACK_TIMEOUT_MS) { execute(fallback) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back", e)
            withTimeout(FALLBACK_TIMEOUT_MS) { execute(fallback) }
        }

        if (result.isNotBlank() && useHistory) {
            history.add(content("user") { text(prompt) })
            history.add(content("model") { text(result) })
            // Cap history size to keep requests fast
            while (history.size > 20) history.removeAt(0)
        }
        return result
    }

    fun clearHistory() {
        history.clear()
    }

    suspend fun chatStream(
        userMessage: String,
        language: AppLanguage,
        onChunk: (String) -> Unit
    ): String {
        val langInstruction = when (language) {
            AppLanguage.FA -> "Reply strictly in natural Persian (Farsi)."
            AppLanguage.ZH -> "Reply strictly in Simplified Chinese."
            AppLanguage.EN -> "Reply clearly in English."
        }
        val systemText = "You are PyCash AI, a friendly personal financial advisor. " +
            "Give concise, practical advice on budgeting, savings, and debt management. $langInstruction"
        return runStreamingWithFallback(systemText, userMessage, useHistory = true, onChunk = onChunk)
    }

    /**
     * Builds a safe JSON-serialized analysis prompt (fixes Python BUG #9 double-brace set syntax crash!)
     * and streams the response via Firebase AI Logic with automatic model failover.
     */
    suspend fun analyzeTransactionsStream(
        incomes: List<Income>,
        expenses: List<Expense>,
        loans: List<Loan>,
        monthlyBudget: Double,
        language: AppLanguage,
        onChunk: (String) -> Unit
    ): String {
        val totalIncome = incomes.sumOf { it.amount }
        val totalExpense = expenses.sumOf { it.amount }
        val activeLoans = loans.filter { it.active }
        val monthlyLoans = activeLoans.sumOf { it.monthlyPayment }
        val netBalance = totalIncome - totalExpense - monthlyLoans
        val savingsRate = if (totalIncome > 0) ((totalIncome - totalExpense - monthlyLoans) / totalIncome) * 100.0 else 0.0

        val categoriesJson = JSONObject()
        expenses.groupBy { it.category.trim().ifEmpty { "Other" } }
            .forEach { (cat, items) -> categoriesJson.put(cat, items.sumOf { it.amount }.toLong()) }

        val loansJson = JSONArray()
        activeLoans.forEach { l ->
            loansJson.put(JSONObject().apply {
                put("name", l.name.ifBlank { "Loan" })
                put("principal", l.amount.toLong())
                put("monthlyPayment", l.monthlyPayment.toLong())
                put("remainingMonths", l.remainingMonths)
                put("interestRate", l.interestRate)
            })
        }

        val langInstruction = when (language) {
            AppLanguage.FA -> "پاسخ را کاملاً به فارسی بنویس."
            AppLanguage.ZH -> "请完全用简体中文回答。"
            AppLanguage.EN -> "Reply clearly in English."
        }

        val prompt = """
            Analyze this PyCash user's financial data (amounts in Toman):
            - INCOME: ${incomes.size} records, Total: ${totalIncome.toLong()}
            - EXPENSES: ${expenses.size} records, Total: ${totalExpense.toLong()}
            - EXPENSE_CATEGORIES: $categoriesJson
            - ACTIVE_LOANS (${activeLoans.size}): $loansJson
            - MONTHLY_LOAN_OBLIGATION: ${monthlyLoans.toLong()}
            - MONTHLY_BUDGET_CAP: ${monthlyBudget.toLong()}
            - NET_BALANCE: ${netBalance.toLong()}
            - NET_SAVINGS_RATE: ${"%.1f".format(savingsRate)}%

            Provide:
            1. Financial Health Score (0-100) and status
            2. Top 3 key insights using the real numbers
            3. Risk areas (debt load, top category, budget)
            4. 3-5 concrete action steps
            5. A realistic savings goal suggestion

            $langInstruction Be encouraging, concise, and specific.
        """.trimIndent()

        val systemText = "You are an expert personal finance advisor inside the PyCash app. $langInstruction"
        return runStreamingWithFallback(systemText, prompt, useHistory = false, onChunk = onChunk)
    }
}
