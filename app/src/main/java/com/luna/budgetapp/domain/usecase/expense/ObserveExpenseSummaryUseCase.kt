package com.luna.budgetapp.domain.usecase.expense

import com.luna.budgetapp.domain.model.ExpenseSummary
import com.luna.budgetapp.domain.repository.ExpenseRepository
import kotlinx.coroutines.flow.Flow
import java.time.LocalDateTime

class ObserveExpenseSummaryUseCase(
    private val repository: ExpenseRepository
) {
    operator fun invoke(categories: List<String>, start: LocalDateTime, end: LocalDateTime, query: String): Flow<ExpenseSummary> = repository.getExpenseSummary(categories, start, end, query)
}
