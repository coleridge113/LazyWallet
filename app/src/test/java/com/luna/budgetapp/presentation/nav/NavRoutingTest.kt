package com.luna.budgetapp.presentation.nav

import com.google.common.truth.Truth.assertThat
import com.luna.budgetapp.presentation.model.NavOptions
import org.junit.Test

class NavRoutingTest {
    private val prefix = "com.luna.budgetapp.presentation.nav.Routes."

    @Test
    fun homeRouteSelectsHome() {
        assertThat(navOptionForRoute("${prefix}ExpensePresetRoute")).isEqualTo(NavOptions.HOME)
    }

    @Test
    fun expensesRouteSelectsList() {
        assertThat(navOptionForRoute("${prefix}ExpensesRoute")).isEqualTo(NavOptions.LIST)
    }

    @Test
    fun budgetRouteSelectsBudget() {
        assertThat(navOptionForRoute("${prefix}BudgetRoute")).isEqualTo(NavOptions.BUDGET)
    }

    @Test
    fun budgetDetailsSelectsNothing() {
        assertThat(navOptionForRoute("${prefix}BudgetDetailsRoute/{id}")).isNull()
    }

    @Test
    fun analysisSelectsNothing() {
        assertThat(
            navOptionForRoute("${prefix}AnalysisRoute?fromGranularity={fromGranularity}&fromEndDate={fromEndDate}")
        ).isNull()
    }

    @Test
    fun authAndNullSelectNothing() {
        assertThat(navOptionForRoute("${prefix}AuthRoute")).isNull()
        assertThat(navOptionForRoute(null)).isNull()
    }

    @Test
    fun tapIsIgnoredWhileBarIsHidden() {
        assertThat(shouldNavigateOnSelect(NavOptions.BUDGET, selectedOption = null)).isFalse()
    }

    @Test
    fun tapOnCurrentTabIsIgnored() {
        assertThat(shouldNavigateOnSelect(NavOptions.HOME, selectedOption = NavOptions.HOME)).isFalse()
    }

    @Test
    fun tapOnOtherTabNavigates() {
        assertThat(shouldNavigateOnSelect(NavOptions.LIST, selectedOption = NavOptions.HOME)).isTrue()
    }
}
