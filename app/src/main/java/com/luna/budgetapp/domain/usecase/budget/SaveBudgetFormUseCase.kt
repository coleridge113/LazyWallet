package com.luna.budgetapp.domain.usecase.budget

import com.luna.budgetapp.domain.model.Budget
import com.luna.budgetapp.domain.model.Category
import com.luna.budgetapp.domain.model.DateFilter
import com.luna.budgetapp.domain.model.periodStart
import com.luna.budgetapp.domain.utils.parseAmountExpression
import kotlinx.coroutines.flow.first
import java.time.Clock
import java.time.LocalDate

/**
 * Builds a [Budget] from raw form input and inserts it (id == 0) or updates it (id != 0).
 */
class SaveBudgetFormUseCase(
    private val saveBudget: SaveBudgetUseCase,
    private val updateBudget: UpdateBudgetUseCase,
    private val getBudgetById: GetBudgetByIdUseCase,
    private val clock: Clock
) {
    fun build(
        id: Long,
        name: String,
        amount: String,
        frequency: DateFilter,
        categoryMap: Map<Category, Boolean>,
        startDate: LocalDate = LocalDate.now(clock)
    ): Budget = Budget(
        id = id,
        name = name,
        limit = parseAmountExpression(amount),
        frequency = frequency,
        interactors = categoryMap.filter { it.value }.keys.toList(),
        startDate = startDate
    )

    suspend operator fun invoke(
        id: Long,
        name: String,
        amount: String,
        frequency: DateFilter,
        categoryMap: Map<Category, Boolean>
    ) {
        val versionStart = frequency.periodStart(LocalDate.now(clock))
        if (id != 0L) {
            // An update keeps the budget's original start date; only create sets it to today.
            val existing = getBudgetById(id).first()
            updateBudget(build(id, name, amount, frequency, categoryMap, existing.startDate), versionStart)
        } else {
            saveBudget(build(id, name, amount, frequency, categoryMap), versionStart)
        }
    }
}
