package com.luna.budgetapp.domain.usecase.budget

import com.luna.budgetapp.domain.model.BudgetVersion
import com.luna.budgetapp.domain.repository.BudgetRepository
import kotlinx.coroutines.flow.Flow

class GetBudgetHistoryUseCase(
    private val repository: BudgetRepository
) {
    operator fun invoke(budgetId: Long): Flow<List<BudgetVersion>> {
        return repository.getBudgetHistory(budgetId)
    }
}
