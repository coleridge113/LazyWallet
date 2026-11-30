package com.luna.budgetapp.domain.usecase.expense

import com.luna.budgetapp.domain.model.CategoryTotalProjection
import com.luna.budgetapp.domain.repository.ExpenseRepository
import kotlinx.coroutines.flow.Flow
import java.time.LocalDateTime

class ObserveCategoryTotalsMatchingUseCase(
    private val repository: ExpenseRepository
) {
    operator fun invoke(start: LocalDateTime, end: LocalDateTime, query: String): Flow<List<CategoryTotalProjection>> = repository.getCategoryTotalsMatching(start, end, query)
}
