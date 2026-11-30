package com.luna.budgetapp.domain.usecase.expense

import com.luna.budgetapp.domain.model.DailyTotal
import com.luna.budgetapp.domain.repository.ExpenseRepository
import kotlinx.coroutines.flow.Flow
import java.time.LocalDateTime

class ObserveDailyTotalsInRangeUseCase(
    private val repository: ExpenseRepository
) {
    operator fun invoke(categories: List<String>, start: LocalDateTime, end: LocalDateTime, query: String): Flow<List<DailyTotal>> = repository.getDailyTotalsInRange(categories, start, end, query)
}
