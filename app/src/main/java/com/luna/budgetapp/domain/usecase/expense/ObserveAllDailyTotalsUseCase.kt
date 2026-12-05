package com.luna.budgetapp.domain.usecase.expense

import com.luna.budgetapp.domain.model.DailyTotal
import com.luna.budgetapp.domain.repository.ExpenseRepository
import kotlinx.coroutines.flow.Flow
import java.time.LocalDateTime

class ObserveAllDailyTotalsUseCase(
    private val repository: ExpenseRepository
) {
    operator fun invoke(start: LocalDateTime, end: LocalDateTime): Flow<List<DailyTotal>> =
        repository.getAllDailyTotals(start, end)
}
