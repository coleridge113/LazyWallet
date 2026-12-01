package com.luna.budgetapp.presentation.screen.budget.components

import com.luna.budgetapp.domain.model.Budget
import com.luna.budgetapp.domain.model.Category
import com.luna.budgetapp.domain.model.DateFilter

val budgetFormFrequencies: List<DateFilter> = listOf(
    DateFilter.Daily,
    DateFilter.Weekly,
    DateFilter.BiWeekly,
    DateFilter.Monthly
)

// A hidden frequency (e.g. Quarterly) is kept as is, never silently converted.
fun initialFrequency(budget: Budget?): DateFilter = budget?.frequency ?: DateFilter.Daily

fun checkedCount(map: Map<Category, Boolean>): Int = map.values.count { it }

fun allChecked(map: Map<Category, Boolean>): Boolean = Category.entries.all { map[it] == true }

fun setAllCategories(checked: Boolean): Map<Category, Boolean> =
    Category.entries.associateWith { checked }
