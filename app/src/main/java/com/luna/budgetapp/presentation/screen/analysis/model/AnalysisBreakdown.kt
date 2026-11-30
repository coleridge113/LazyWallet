package com.luna.budgetapp.presentation.screen.analysis.model

import com.luna.budgetapp.domain.model.Category
import com.luna.budgetapp.domain.model.Expense
import java.time.LocalDate

data class CategorySlice(val category: Category, val amount: Long, val percent: Int)

data class DonutState(
    val periodTotal: Long = 0,
    val slices: List<CategorySlice> = emptyList(),
    val selected: Category? = null,
)

data class DayGroup(val date: LocalDate, val total: Long, val expenses: List<Expense>)

fun buildDonut(expenses: List<Expense>, selected: Category?): DonutState {
    val periodTotal = expenses.sumOf { it.amount }
    val slices = expenses
        .groupBy { it.category }
        .map { (category, rows) -> category to rows.sumOf { it.amount } }
        .filter { it.second > 0 }
        .sortedWith(compareByDescending<Pair<Category, Long>> { it.second }.thenBy { it.first.ordinal })
        .map { (category, amount) ->
            val percent = if (periodTotal == 0L) 0 else Math.round(amount * 100.0 / periodTotal).toInt()
            CategorySlice(category, amount, percent)
        }
        .let { list ->
            if (selected != null && list.none { it.category == selected }) {
                list + CategorySlice(selected, 0, 0)
            } else {
                list
            }
        }
    return DonutState(periodTotal, slices, selected)
}

fun groupByDay(expenses: List<Expense>, selected: Category?): List<DayGroup> =
    expenses
        .filter { selected == null || it.category == selected }
        .groupBy { it.date.toLocalDate() }
        .map { (date, rows) ->
            val sorted = rows.sortedByDescending { it.date }
            DayGroup(date, sorted.sumOf { it.amount }, sorted)
        }
        .sortedByDescending { it.date }
