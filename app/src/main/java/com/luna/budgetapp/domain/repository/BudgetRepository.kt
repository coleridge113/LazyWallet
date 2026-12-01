package com.luna.budgetapp.domain.repository

import com.luna.budgetapp.domain.model.Budget
import com.luna.budgetapp.domain.model.BudgetVersion
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

interface BudgetRepository {

    fun getBudgets(): Flow<List<Budget>>

    fun getBudgetByName(name: String): Flow<Budget>

    fun getBudgetById(budgetId: Long): Flow<Budget>

    /** Ascending by start date. */
    fun getBudgetHistory(budgetId: Long): Flow<List<BudgetVersion>>

    /** Also starts the budget's history with its limit and categories at [versionStart]. */
    suspend fun insertBudget(budget: Budget, versionStart: LocalDate)

    /** Also saves the limit and categories to the history at [versionStart]. */
    suspend fun updateBudget(budget: Budget, versionStart: LocalDate)

    suspend fun deleteBudget(budget: Budget)
}
