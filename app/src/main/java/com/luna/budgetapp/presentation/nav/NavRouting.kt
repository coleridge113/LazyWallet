package com.luna.budgetapp.presentation.nav

import com.luna.budgetapp.presentation.model.NavOptions

/** The bottom-bar tab a route belongs to, or null when the bar is hidden on it. */
fun navOptionForRoute(route: String?): NavOptions? = when {
    route?.contains("ExpensePresetRoute") == true -> NavOptions.HOME
    route?.contains("ExpensesRoute") == true -> NavOptions.LIST
    route?.contains("BudgetRoute") == true -> NavOptions.BUDGET
    else -> null
}
