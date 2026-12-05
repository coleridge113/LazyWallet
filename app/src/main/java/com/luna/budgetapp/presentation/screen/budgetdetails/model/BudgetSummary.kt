package com.luna.budgetapp.presentation.screen.budgetdetails.model

import com.luna.budgetapp.domain.model.Category
import com.luna.budgetapp.domain.model.DateRange
import com.luna.budgetapp.domain.model.Expense
import java.time.Duration
import java.time.LocalDateTime
import kotlin.math.abs

/** Spend in one of the budget's categories over the viewed period, in cents. */
data class CategorySpend(val category: Category, val amount: Long)

/** Spend per category in [interactors] order; categories with no positive spend are left out. */
fun categorySpend(interactors: List<Category>, expenses: List<Expense>): List<CategorySpend> {
    val totals = expenses.groupBy { it.category }.mapValues { (_, list) -> list.sumOf { it.amount } }
    return interactors.mapNotNull { category ->
        totals[category]?.takeIf { it > 0 }?.let { CategorySpend(category, it) }
    }
}

/** How far [now] is through [range] (0..1), or null when [now] is outside it (a past or future period). */
fun paceFraction(range: DateRange, now: LocalDateTime): Float? {
    if (now.isBefore(range.start) || now.isAfter(range.end)) return null
    val length = Duration.between(range.start, range.end).toNanos().toDouble()
    if (length <= 0.0) return null
    val elapsed = Duration.between(range.start, now).toNanos().toDouble()
    return (elapsed / length).toFloat().coerceIn(0f, 1f)
}

/** The hero line in whole pesos: amount left (rounded down) or over (rounded up), and the limit. */
data class Hero(val amountPesos: Long, val limitPesos: Long, val over: Boolean)

fun hero(limit: Long, spent: Long): Hero {
    val over = spent > limit
    // Over is positive here, so (x + 99) / 100 rounds up; Math.ceilDiv needs API 34+.
    val amount = if (over) (spent - limit + 99) / 100 else Math.floorDiv(limit - spent, 100L)
    return Hero(amountPesos = amount, limitPesos = Math.floorDiv(limit, 100L), over = over)
}

/** Whole pesos with thousands grouping: 1234 -> "₱1,234". */
fun Long.toWholePeso(): String = "₱%,d".format(this)

/** Positions as fractions of the bar width. [tick] is the pace tick, [limitMarker] the overspent limit line. */
data class BarGeometry(val segments: List<Float>, val tick: Float?, val limitMarker: Float?)

fun barGeometry(limit: Long, spent: Long, spend: List<CategorySpend>, pace: Float?): BarGeometry {
    // A refund in another category lowers [spent] but not the drawn segments, so scale to whichever is larger.
    val drawn = spend.sumOf { it.amount }
    val scale = maxOf(limit, spent, drawn, 1L).toFloat()
    val overspent = spent > limit
    return BarGeometry(
        segments = spend.map { it.amount / scale },
        tick = if (pace != null && !overspent) pace * limit / scale else null,
        limitMarker = if (overspent) limit / scale else null
    )
}

/**
 * Which segment icons to draw: segments at least [minWidth] wide, larger segments first,
 * dropping any icon whose centre is closer than [iconSize] to one already kept.
 */
fun visibleIcons(centers: List<Float>, widths: List<Float>, minWidth: Float, iconSize: Float): Set<Int> {
    val kept = mutableListOf<Int>()
    widths.indices
        .filter { widths[it] >= minWidth }
        .sortedWith(compareByDescending<Int> { widths[it] }.thenBy { it })
        .forEach { i -> if (kept.none { abs(centers[it] - centers[i]) < iconSize }) kept += i }
    return kept.toSet()
}
