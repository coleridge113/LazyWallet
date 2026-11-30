package com.luna.budgetapp.presentation.nav

import kotlinx.serialization.Serializable

@Serializable
sealed interface Routes {

    @Serializable
    data object AuthRoute : Routes

    @Serializable
    data object MigrationRoute : Routes

    @Serializable
    data object ExpensePresetRoute : Routes

    @Serializable
    data object ExpensesRoute : Routes

    @Serializable
    data class AnalysisRoute(
        val fromGranularity: String? = null,
        val fromEndDate: String? = null
    ) : Routes

    @Serializable
    data object BudgetRoute : Routes

    @Serializable
    data class BudgetDetailsRoute(val budgetId: Long) : Routes
}
