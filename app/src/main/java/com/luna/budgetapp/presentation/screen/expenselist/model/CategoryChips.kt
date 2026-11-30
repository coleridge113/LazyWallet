package com.luna.budgetapp.presentation.screen.expenselist.model

import com.luna.budgetapp.common.Constants
import com.luna.budgetapp.domain.model.Category
import com.luna.budgetapp.domain.model.CategoryTotalProjection
import com.luna.budgetapp.presentation.screen.expenselist.CategoryProfileState

data class CategoryChip(val category: Category, val total: Long, val selected: Boolean)

/** One chip per category with spend, then a zero chip for each selected category without spend. */
fun buildCategoryChips(
    totals: List<CategoryTotalProjection>,
    profile: CategoryProfileState
): List<CategoryChip> {
    val unfiltered = profile.isUnfiltered()
    fun isSelected(category: Category) = !unfiltered && profile.selectedCategoryMap[category] == true

    val withSpend = totals.filter { it.total > 0 }
        .map { CategoryChip(it.category, it.total, isSelected(it.category)) }
    val shown = withSpend.map { it.category }.toSet()
    val missing = Category.entries
        .filter { it !in shown && isSelected(it) }
        .map { CategoryChip(it, 0L, true) }
    return withSpend + missing
}

/** "All", or any profile (fresh-install "Default", a deleted one) with every category on, filters nothing. */
private fun CategoryProfileState.isUnfiltered(): Boolean =
    activeProfile == Constants.ALL || Category.entries.all { selectedCategoryMap[it] == true }

/**
 * New category map after tapping [category]'s chip: under "All" only that category; otherwise a flip.
 * Returns null when nothing would be left selected (caller switches back to "All").
 */
fun CategoryProfileState.toggle(category: Category): Map<Category, Boolean>? {
    val map = if (isUnfiltered()) {
        Category.entries.associateWith { it == category }
    } else {
        Category.entries.associateWith {
            val on = selectedCategoryMap[it] == true
            if (it == category) !on else on
        }
    }
    return map.takeIf { m -> m.values.any { it } }
}
