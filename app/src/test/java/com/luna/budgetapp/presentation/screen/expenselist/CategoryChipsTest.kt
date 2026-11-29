package com.luna.budgetapp.presentation.screen.expenselist

import com.google.common.truth.Truth.assertThat
import com.luna.budgetapp.domain.model.Category
import com.luna.budgetapp.domain.model.CategoryTotalProjection
import com.luna.budgetapp.presentation.screen.expenselist.model.CategoryChip
import com.luna.budgetapp.presentation.screen.expenselist.model.buildCategoryChips
import com.luna.budgetapp.presentation.screen.expenselist.model.toggle
import org.junit.Test

class CategoryChipsTest {
    private val all = CategoryProfileState(
        selectedCategoryMap = Category.entries.associateWith { true },
        activeProfile = "All"
    )

    private fun custom(vararg on: Category) = CategoryProfileState(
        selectedCategoryMap = Category.entries.associateWith { it in on },
        activeProfile = "Custom"
    )

    private val totals = listOf(
        CategoryTotalProjection(Category.FOOD, 1000L),
        CategoryTotalProjection(Category.BEVERAGE, 500L),
        CategoryTotalProjection(Category.COMMUTE, 0L),
    )

    @Test
    fun `chips under All are all unselected`() {
        val chips = buildCategoryChips(totals, all)
        assertThat(chips).containsExactly(
            CategoryChip(Category.FOOD, 1000L, false),
            CategoryChip(Category.BEVERAGE, 500L, false),
        ).inOrder()
    }

    @Test
    fun `saved profile marks its categories selected`() {
        val chips = buildCategoryChips(totals, custom(Category.BEVERAGE))
        assertThat(chips).containsExactly(
            CategoryChip(Category.FOOD, 1000L, false),
            CategoryChip(Category.BEVERAGE, 500L, true),
        ).inOrder()
    }

    @Test
    fun `selected chip with no matching spend stays at zero`() {
        val chips = buildCategoryChips(
            listOf(CategoryTotalProjection(Category.FOOD, 1000L)),
            custom(Category.FOOD, Category.DATE)
        )
        assertThat(chips).containsExactly(
            CategoryChip(Category.FOOD, 1000L, true),
            CategoryChip(Category.DATE, 0L, true),
        ).inOrder()
    }

    @Test
    fun `toggle under All selects only that category`() {
        val map = all.toggle(Category.FOOD)!!
        assertThat(map.filterValues { it }.keys).containsExactly(Category.FOOD)
    }

    @Test
    fun `toggle adds and removes under Custom`() {
        val added = custom(Category.FOOD).toggle(Category.BEVERAGE)!!
        assertThat(added.filterValues { it }.keys).containsExactly(Category.FOOD, Category.BEVERAGE)
        val removed = custom(Category.FOOD, Category.BEVERAGE).toggle(Category.FOOD)!!
        assertThat(removed.filterValues { it }.keys).containsExactly(Category.BEVERAGE)
    }

    @Test
    fun `removing last chip returns null`() {
        assertThat(custom(Category.FOOD).toggle(Category.FOOD)).isNull()
    }

    private val defaultProfileAllOn = CategoryProfileState(
        selectedCategoryMap = Category.entries.associateWith { true },
        activeProfile = "Default"
    )

    @Test
    fun `profile Default with every category on selects no chip`() {
        val chips = buildCategoryChips(totals, defaultProfileAllOn)
        assertThat(chips).containsExactly(
            CategoryChip(Category.FOOD, 1000L, false),
            CategoryChip(Category.BEVERAGE, 500L, false),
        ).inOrder()
    }

    @Test
    fun `toggle with Default profile and every category on selects only that category`() {
        val map = defaultProfileAllOn.toggle(Category.FOOD)!!
        assertThat(map.filterValues { it }.keys).containsExactly(Category.FOOD)
    }
}
