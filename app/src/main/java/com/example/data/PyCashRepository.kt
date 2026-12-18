package com.example.data

import android.content.Context
import com.example.R
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.example.model.BudgetSettings
import com.example.model.Expense
import com.example.model.Goal
import com.example.model.Income
import com.example.model.Loan
import com.example.util.DateUtilsHelper
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class PyCashRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    fun observeIncomes(uid: String): Flow<List<Income>> = flow {
        require(uid.isNotBlank())
        val path = "users/$uid/incomes"
        emitAll(
            userDoc(uid).collection("incomes")
                .orderBy("date", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Income::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamError(error, uid, path)
                    throw error
                }
        )
    }

    fun observeExpenses(uid: String): Flow<List<Expense>> = flow {
        require(uid.isNotBlank())
        val path = "users/$uid/expenses"
        emitAll(
            userDoc(uid).collection("expenses")
                .orderBy("date", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Expense::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamError(error, uid, path)
                    throw error
                }
        )
    }

    fun observeLoans(uid: String): Flow<List<Loan>> = flow {
        require(uid.isNotBlank())
        val path = "users/$uid/loans"
        emitAll(
            userDoc(uid).collection("loans")
                .orderBy("startDate", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Loan::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamError(error, uid, path)
                    throw error
                }
        )
    }

    fun observeGoals(uid: String): Flow<List<Goal>> = flow {
        require(uid.isNotBlank())
        val path = "users/$uid/goals"
        emitAll(
            userDoc(uid).collection("goals")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Goal::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    logStreamError(error, uid, path)
                    throw error
                }
        )
    }

    fun observeBudgetSettings(uid: String): Flow<BudgetSettings?> = flow {
        require(uid.isNotBlank())
        val path = "users/$uid/settings/budget"
        emitAll(
            userDoc(uid).collection("settings").document("budget")
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(BudgetSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .catch { error ->
                    logStreamError(error, uid, path)
                    throw error
                }
        )
    }

    private fun logStreamError(error: Throwable, uid: String, path: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
        }
    }

    // ---- INCOME ----
    suspend fun addIncome(amount: Double, description: String, date: String = DateUtilsHelper.todayIso()): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/incomes"
        return try {
            val uid = requireUserId()
            require(amount > 0.0 && amount <= 1e15) { "Invalid income amount" }
            val cleanDesc = description.trim().take(300)
            val docRef = userDoc(uid).collection("incomes").document()
            docPath = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "amount" to amount,
                    "description" to cleanDesc,
                    "date" to date,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateIncome(id: String, amount: Double, description: String, date: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/incomes/$id"
        return try {
            val uid = requireUserId()
            require(id.isNotBlank() && amount > 0.0 && amount <= 1e15)
            val docRef = userDoc(uid).collection("incomes").document(id)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "amount" to amount,
                    "description" to description.trim().take(300),
                    "date" to date,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteIncome(id: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/incomes/$id"
        return try {
            val uid = requireUserId()
            val docRef = userDoc(uid).collection("incomes").document(id)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // ---- EXPENSE ----
    suspend fun addExpense(
        amount: Double,
        category: String,
        description: String,
        date: String = DateUtilsHelper.todayIso()
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/expenses"
        return try {
            val uid = requireUserId()
            val cleanCat = category.trim().take(60)
            require(amount > 0.0 && amount <= 1e15 && cleanCat.isNotEmpty())
            val docRef = userDoc(uid).collection("expenses").document()
            docPath = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "amount" to amount,
                    "category" to cleanCat,
                    "description" to description.trim().take(300),
                    "date" to date,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateExpense(id: String, amount: Double, category: String, description: String, date: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/expenses/$id"
        return try {
            val uid = requireUserId()
            val cleanCat = category.trim().take(60)
            require(id.isNotBlank() && amount > 0.0 && amount <= 1e15 && cleanCat.isNotEmpty())
            val docRef = userDoc(uid).collection("expenses").document(id)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "amount" to amount,
                    "category" to cleanCat,
                    "description" to description.trim().take(300),
                    "date" to date,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteExpense(id: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/expenses/$id"
        return try {
            val uid = requireUserId()
            val docRef = userDoc(uid).collection("expenses").document(id)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // ---- LOAN ----
    suspend fun addLoan(
        name: String,
        amount: Double,
        monthlyPayment: Double,
        remainingMonths: Int,
        interestRate: Double = 0.0,
        startDate: String = DateUtilsHelper.todayIso()
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/loans"
        return try {
            val uid = requireUserId()
            require(amount > 0.0 && amount <= 1e15 && monthlyPayment > 0.0 && monthlyPayment <= 1e15)
            require(remainingMonths in 1..1200 && interestRate in 0.0..200.0)
            val endDate = DateUtilsHelper.addMonthsIso(startDate, remainingMonths)
            val docRef = userDoc(uid).collection("loans").document()
            docPath = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "name" to name.trim().take(100),
                    "amount" to amount,
                    "monthlyPayment" to monthlyPayment,
                    "remainingMonths" to remainingMonths,
                    "interestRate" to interestRate,
                    "startDate" to startDate,
                    "endDate" to endDate,
                    "status" to Loan.STATUS_ACTIVE,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun payLoanInstallment(loan: Loan): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/loans/${loan.id}"
        return try {
            val uid = requireUserId()
            require(loan.id.isNotBlank() && loan.remainingMonths > 0 && loan.status == Loan.STATUS_ACTIVE)
            val newRemaining = (loan.remainingMonths - 1).coerceAtLeast(0)
            val newStatus = if (newRemaining == 0) Loan.STATUS_COMPLETED else Loan.STATUS_ACTIVE
            val newEnd = DateUtilsHelper.addMonthsIso(DateUtilsHelper.todayIso(), newRemaining)
            val docRef = userDoc(uid).collection("loans").document(loan.id)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "remainingMonths" to newRemaining,
                    "endDate" to newEnd,
                    "status" to newStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateLoan(
        id: String,
        name: String,
        amount: Double,
        monthlyPayment: Double,
        remainingMonths: Int,
        interestRate: Double,
        startDate: String
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/loans/$id"
        return try {
            val uid = requireUserId()
            require(id.isNotBlank() && amount > 0.0 && amount <= 1e15 && monthlyPayment > 0.0 && monthlyPayment <= 1e15)
            require(remainingMonths in 0..1200 && interestRate in 0.0..200.0)
            val status = if (remainingMonths == 0) Loan.STATUS_COMPLETED else Loan.STATUS_ACTIVE
            val endDate = DateUtilsHelper.addMonthsIso(startDate, remainingMonths)
            val docRef = userDoc(uid).collection("loans").document(id)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "name" to name.trim().take(100),
                    "amount" to amount,
                    "monthlyPayment" to monthlyPayment,
                    "remainingMonths" to remainingMonths,
                    "interestRate" to interestRate,
                    "endDate" to endDate,
                    "status" to status,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteLoan(id: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/loans/$id"
        return try {
            val uid = requireUserId()
            val docRef = userDoc(uid).collection("loans").document(id)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // ---- GOAL ----
    suspend fun setGoal(subject: String, targetAmount: Double): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/goals"
        return try {
            val uid = requireUserId()
            val cleanSubject = subject.trim().take(100)
            require(cleanSubject.isNotEmpty() && targetAmount > 0.0 && targetAmount <= 1e15)
            val docRef = userDoc(uid).collection("goals").document()
            docPath = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "subject" to cleanSubject,
                    "targetAmount" to targetAmount,
                    "achieved" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun markGoalAchieved(goalId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/goals/$goalId"
        return try {
            val uid = requireUserId()
            val docRef = userDoc(uid).collection("goals").document(goalId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "achieved" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // ---- BUDGET SETTINGS ----
    suspend fun saveBudgetSettings(monthlyBudget: Double, baseCurrency: String = "IRR"): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/settings/budget"
        return try {
            val uid = requireUserId()
            require(monthlyBudget >= 0.0 && monthlyBudget <= 1e15)
            val cleanCurrency = baseCurrency.uppercase().take(3).ifBlank { "IRR" }
            val docRef = userDoc(uid).collection("settings").document("budget")
            docPath = docRef.path
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "monthlyBudget" to monthlyBudget,
                        "baseCurrency" to cleanCurrency,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "monthlyBudget" to monthlyBudget,
                        "baseCurrency" to cleanCurrency,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    // ---- BULK MAINTENANCE (returns exact count — fixes Python BUG #10!) ----
    suspend fun clearLastMonthData(incomes: List<Income>, expenses: List<Expense>): Result<Int> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val prevYm = DateUtilsHelper.previousYearMonth()
        val incToDelete = incomes.filter { it.date.startsWith(prevYm) && it.id.isNotBlank() }
        val expToDelete = expenses.filter { it.date.startsWith(prevYm) && it.id.isNotBlank() }
        val total = incToDelete.size + expToDelete.size
        if (total == 0) return Result.success(0)

        return try {
            val batch = db.batch()
            incToDelete.forEach { batch.delete(userDoc(uid).collection("incomes").document(it.id)) }
            expToDelete.forEach { batch.delete(userDoc(uid).collection("expenses").document(it.id)) }
            batch.commit().await()
            Result.success(total)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$uid/*")
            Result.failure(e)
        }
    }

    suspend fun deleteCompletedLoans(loans: List<Loan>): Result<Int> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val toDelete = loans.filter { (it.remainingMonths <= 0 || it.status == Loan.STATUS_COMPLETED) && it.id.isNotBlank() }
        if (toDelete.isEmpty()) return Result.success(0)

        return try {
            val batch = db.batch()
            toDelete.forEach { batch.delete(userDoc(uid).collection("loans").document(it.id)) }
            batch.commit().await()
            Result.success(toDelete.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "users/$uid/loans")
            Result.failure(e)
        }
    }
}
