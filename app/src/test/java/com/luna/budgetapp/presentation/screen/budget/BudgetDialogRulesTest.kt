package com.luna.budgetapp.presentation.screen.budget

import com.google.common.truth.Truth.assertThat
import com.luna.budgetapp.domain.model.Budget
import com.luna.budgetapp.domain.model.Category
import com.luna.budgetapp.domain.model.DateFilter
import com.luna.budgetapp.presentation.screen.budget.components.allChecked
import com.luna.budgetapp.presentation.screen.budget.components.budgetFormFrequencies
import com.luna.budgetapp.presentation.screen.budget.components.checkedCount
import com.luna.budgetapp.presentation.screen.budget.components.initialFrequency
import com.luna.budgetapp.presentation.screen.budget.components.setAllCategories
import org.junit.Test
import java.time.LocalDate

class BudgetDialogRulesTest {

    @Test
    fun formOffersDailyWeeklyBiWeeklyMonthly() {
        assertThat(budgetFormFrequencies).containsExactly(
            DateFilter.Daily,
            DateFilter.Weekly,
            DateFilter.BiWeekly,
            DateFilter.Monthly
        ).inOrder()
    }

    @Test
    fun initialFrequencyIsDailyForNewBudget() {
        assertThat(initialFrequency(null)).isEqualTo(DateFilter.Daily)
    }

    @Test
    fun initialFrequencyKeepsHiddenFrequencyOfExistingBudget() {
        val budget = Budget(
            limit = 50000,
            name = "Quarter",
            frequency = DateFilter.Quarterly,
            interactors = emptyList(),
            startDate = LocalDate.of(2026, 12, 1)
        )

        assertThat(initialFrequency(budget)).isEqualTo(DateFilter.Quarterly)
    }

    @Test
    fun checkedCountCountsOnlyCheckedCategories() {
        val checked = setOf(Category.FOOD, Category.BEVERAGE, Category.COMMUTE, Category.PERSONAL)
        val map = Category.entries.associateWith { it in checked }

        assertThat(checkedCount(map)).isEqualTo(4)
    }

    @Test
    fun allCheckedIsTrueWhenEveryCategoryIsChecked() {
        assertThat(allChecked(setAllCategories(true))).isTrue()
    }

    @Test
    fun allCheckedIsFalseWhenOneCategoryIsUnchecked() {
        assertThat(allChecked(setAllCategories(true) + (Category.FOOD to false))).isFalse()
    }

    @Test
    fun allCheckedIsFalseWhenACategoryIsMissing() {
        assertThat(allChecked(setAllCategories(true) - Category.FOOD)).isFalse()
    }

    @Test
    fun clearingAllLeavesNothingChecked() {
        assertThat(checkedCount(setAllCategories(false))).isEqualTo(0)
    }

    @Test
    fun setAllCategoriesCoversEveryCategory() {
        assertThat(setAllCategories(true).keys).isEqualTo(Category.entries.toSet())
    }
}
