package com.luna.budgetapp.data.mapper

import com.luna.budgetapp.data.local.entity.BudgetVersionEntity
import com.luna.budgetapp.data.local.entity.BudgetVersionWithCategories
import com.luna.budgetapp.domain.model.BudgetVersion

/** The categories are rows of their own, inserted once the version has its id. */
fun BudgetVersion.toEntity(budgetId: Long): BudgetVersionEntity {
    return BudgetVersionEntity(
        budgetId = budgetId,
        startDate = this.startDate,
        limit = this.limit
    )
}

fun BudgetVersionWithCategories.toModel(): BudgetVersion {
    return BudgetVersion(
        startDate = this.version.startDate,
        limit = this.version.limit,
        interactors = this.categories.map { it.category }
    )
}
