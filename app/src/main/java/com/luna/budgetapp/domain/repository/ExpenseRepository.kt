package com.luna.budgetapp.domain.repository

import androidx.paging.PagingData
import com.luna.budgetapp.domain.model.Expense
import com.luna.budgetapp.domain.model.CategoryTotalProjection
import com.luna.budgetapp.common.Resource
import com.luna.budgetapp.domain.model.DailyTotal
import com.luna.budgetapp.domain.model.ExpenseSummary
import kotlinx.coroutines.flow.Flow
import java.time.LocalDateTime

interface ExpenseRepository {
    fun getAllExpenses(): Flow<PagingData<Expense>>

    fun getExpensesByCategory(category: String): Flow<Resource<List<Expense>>>

    fun getExpensesByType(type: String): Flow<Resource<List<Expense>>>

    fun getExpensesByDateRange(
        start: LocalDateTime,
        end: LocalDateTime
    ): Flow<List<Expense>>

    fun getExpensesByCategories(
        categories: List<String>,
        start: LocalDateTime,
        end: LocalDateTime
    ): Flow<List<Expense>>

    fun getPagingExpensesByDateRange(
        start: LocalDateTime,
        end: LocalDateTime,
        query: String = ""
    ): Flow<PagingData<Expense>>

    fun getPagingExpensesByCategories(
        categories: List<String>,
        start: LocalDateTime,
        end: LocalDateTime,
        query: String = ""
    ): Flow<PagingData<Expense>>

    fun getTotalAmountByDateRange(
        start: LocalDateTime,
        end: LocalDateTime
    ): Flow<Long>

    fun getCategoryTotalsByDateRange(
        start: LocalDateTime,
        end: LocalDateTime
    ): Flow<List<CategoryTotalProjection>>

    fun getCategoryTotalsByCategory(
        categories: List<String>,
        start: LocalDateTime,
        end: LocalDateTime
    ): Flow<List<CategoryTotalProjection>>

    fun getDailyTotals(categories: List<String>): Flow<List<DailyTotal>>

    fun getAllDailyTotals(start: LocalDateTime, end: LocalDateTime): Flow<List<DailyTotal>>

    fun getExpenseSummary(
        categories: List<String>,
        start: LocalDateTime,
        end: LocalDateTime,
        query: String
    ): Flow<ExpenseSummary>

    fun getDailyTotalsInRange(
        categories: List<String>,
        start: LocalDateTime,
        end: LocalDateTime,
        query: String
    ): Flow<List<DailyTotal>>

    fun getCategoryTotalsMatching(
        start: LocalDateTime,
        end: LocalDateTime,
        query: String
    ): Flow<List<CategoryTotalProjection>>

    fun getTotalAmountByCategories(
        categories: List<String>,
        start: LocalDateTime,
        end: LocalDateTime
    ): Flow<Long>

    suspend fun addExpense(expense: Expense)

    suspend fun addExpenses(expenses: List<Expense>)

    suspend fun updateExpense(expense: Expense)

    suspend fun deleteExpenseById(expenseId: Long)

    suspend fun deleteLatestExpense()

    suspend fun editExpenseById(
        expenseId: Long,
        amount: Long,
        type: String,
        date: LocalDateTime
    )
}
