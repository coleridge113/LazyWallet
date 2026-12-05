package com.luna.budgetapp.presentation.nav

import com.luna.budgetapp.presentation.model.NavOptions

/** The bottom-bar tab a route belongs to, or null when the bar is hidden on it. */
fun navOptionForRoute(route: String?): NavOptions? = when {
    route?.contains("ExpensePresetRoute") == true -> NavOptions.HOME
    route?.contains("ExpensesRoute") == true -> NavOptions.LIST
    route?.contains("BudgetRoute") == true -> NavOptions.BUDGET
    else -> null
}

/**
 * Whether a bar tap should navigate. The bar keeps accepting touches while it animates out,
 * so a null [selectedOption] (bar hidden) and a tap on the current tab are both ignored.
 */
fun shouldNavigateOnSelect(option: NavOptions, selectedOption: NavOptions?): Boolean =
    selectedOption != null && option != selectedOption
