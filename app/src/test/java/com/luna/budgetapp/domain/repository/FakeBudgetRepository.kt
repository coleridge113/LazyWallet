package com.luna.budgetapp.domain.repository

import com.luna.budgetapp.domain.model.Budget
import com.luna.budgetapp.domain.model.BudgetVersion
import com.luna.budgetapp.domain.model.withSaved
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.time.LocalDate

class FakeBudgetRepository : BudgetRepository {

    private val budgetsFlow = MutableStateFlow<List<Budget>>(emptyList())
    private val historyFlow = MutableStateFlow<Map<Long, List<BudgetVersion>>>(emptyMap())
    private var nextId = 1L

    override fun getBudgets(): Flow<List<Budget>> = budgetsFlow

    override fun getBudgetByName(name: String): Flow<Budget> =
        budgetsFlow.map { list -> list.first { it.name == name } }

    override fun getBudgetById(budgetId: Long): Flow<Budget> =
        budgetsFlow.map { list -> list.first { it.id == budgetId } }

    override fun getBudgetHistory(budgetId: Long): Flow<List<BudgetVersion>> =
        historyFlow.map { it[budgetId].orEmpty() }

    override suspend fun insertBudget(budget: Budget, versionStart: LocalDate) {
        val id = nextId++
        budgetsFlow.update { it + budget.copy(id = id) }
        saveVersion(id, budget, versionStart)
    }

    override suspend fun updateBudget(budget: Budget, versionStart: LocalDate) {
        budgetsFlow.update { list -> list.map { if (it.id == budget.id) budget else it } }
        saveVersion(budget.id, budget, versionStart)
    }

    override suspend fun deleteBudget(budget: Budget) {
        budgetsFlow.update { list -> list.filter { it.id != budget.id } }
        historyFlow.update { it - budget.id }
    }

    private fun saveVersion(id: Long, budget: Budget, versionStart: LocalDate) {
        val version = BudgetVersion(versionStart, budget.limit, budget.interactors)
        historyFlow.update { it + (id to it[id].orEmpty().withSaved(version)) }
    }
}
