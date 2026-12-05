package com.luna.budgetapp.presentation.screen.budgetdetails

import com.google.common.truth.Truth.assertThat
import com.luna.budgetapp.domain.model.Category
import com.luna.budgetapp.domain.model.Category.BEVERAGE
import com.luna.budgetapp.domain.model.Category.COMMUTE
import com.luna.budgetapp.domain.model.Category.FOOD
import com.luna.budgetapp.domain.model.Category.PERSONAL
import com.luna.budgetapp.domain.model.DateRange
import com.luna.budgetapp.domain.model.Expense
import com.luna.budgetapp.presentation.screen.budgetdetails.model.CategorySpend
import com.luna.budgetapp.presentation.screen.budgetdetails.model.Hero
import com.luna.budgetapp.presentation.screen.budgetdetails.model.barGeometry
import com.luna.budgetapp.presentation.screen.budgetdetails.model.categorySpend
import com.luna.budgetapp.presentation.screen.budgetdetails.model.hero
import com.luna.budgetapp.presentation.screen.budgetdetails.model.paceFraction
import com.luna.budgetapp.presentation.screen.budgetdetails.model.toWholePeso
import com.luna.budgetapp.presentation.screen.budgetdetails.model.visibleIcons
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import org.junit.Test

class BudgetSummaryTest {

    private fun exp(c: Category, a: Long) =
        Expense(amount = a, category = c, type = "x", date = LocalDateTime.of(2026, 12, 5, 12, 0))

    @Test
    fun `category spend keeps budget order and skips zero and negative`() {
        val e = listOf(exp(FOOD, 25000), exp(BEVERAGE, 14000), exp(COMMUTE, 4200), exp(FOOD, 0), exp(PERSONAL, -500))
        assertThat(categorySpend(listOf(BEVERAGE, FOOD, PERSONAL, COMMUTE), e)).containsExactly(
            CategorySpend(BEVERAGE, 14000), CategorySpend(FOOD, 25000), CategorySpend(COMMUTE, 4200)
        ).inOrder()
    }

    @Test
    fun `pace inside and outside the period`() {
        val d = LocalDate.of(2026, 12, 5)
        val day = DateRange(d.atStartOfDay(), d.atTime(LocalTime.MAX))
        assertThat(paceFraction(day, LocalDateTime.of(2026, 12, 5, 18, 0))!!).isWithin(0.001f).of(0.75f)
        assertThat(paceFraction(day, LocalDateTime.of(2026, 12, 6, 0, 1))).isNull()
        assertThat(paceFraction(day, LocalDateTime.of(2026, 12, 4, 23, 59))).isNull()
    }

    @Test
    fun `hero rounds left down and over up`() {
        assertThat(hero(50000, 43250)).isEqualTo(Hero(67, 500, false))
        assertThat(hero(50000, 50040)).isEqualTo(Hero(1, 500, true))
        assertThat(hero(50000, 50000)).isEqualTo(Hero(0, 500, false))
        assertThat(hero(0, 0)).isEqualTo(Hero(0, 0, false))
    }

    @Test
    fun `whole peso groups thousands`() {
        assertThat(1234L.toWholePeso()).isEqualTo("₱1,234")
    }

    @Test
    fun `geometry normal case`() {
        val g = barGeometry(
            50000, 43200,
            listOf(CategorySpend(FOOD, 25000), CategorySpend(BEVERAGE, 14000), CategorySpend(COMMUTE, 4200)),
            0.75f
        )
        assertThat(g.segments[0]).isWithin(1e-4f).of(0.5f)
        assertThat(g.tick!!).isWithin(1e-4f).of(0.75f)
        assertThat(g.limitMarker).isNull()
    }

    @Test
    fun `geometry overspent scales to spent, marker and no tick`() {
        val g = barGeometry(
            50000, 62000,
            listOf(CategorySpend(FOOD, 38000), CategorySpend(BEVERAGE, 14000), CategorySpend(COMMUTE, 10000)),
            0.5f
        )
        assertThat(g.segments.sum()).isWithin(1e-4f).of(1f)
        assertThat(g.tick).isNull()
        assertThat(g.limitMarker!!).isWithin(1e-4f).of(50000f / 62000f)
    }

    @Test
    fun `geometry zero limit does not divide by zero`() {
        val g = barGeometry(0, 0, emptyList(), null)
        assertThat(g.segments).isEmpty()
        assertThat(g.tick).isNull()
        assertThat(g.limitMarker).isNull()
    }

    @Test
    fun `icons hide narrow segments and resolve overlap by width`() {
        val shown = visibleIcons(
            centers = listOf(50f, 108f, 140f, 150f),
            widths = listOf(100f, 15f, 30f, 28f),
            minWidth = 20f,
            iconSize = 18f
        )
        assertThat(shown).containsExactly(0, 2)
    }

    @Test
    fun `a refund in another category never overfills the bar`() {
        // Food 600, Personal -200: spent is 400 but the drawn Food segment is 600.
        val g = barGeometry(50000, 40000, listOf(CategorySpend(FOOD, 60000)), 0.5f)
        assertThat(g.segments.sum()).isAtMost(1f)
        assertThat(g.limitMarker).isNull()
        // Overspent with a refund elsewhere: the limit marker sits on the same scale as the segments.
        val over = barGeometry(50000, 55000, listOf(CategorySpend(FOOD, 75000)), null)
        assertThat(over.segments.sum()).isAtMost(1f)
        assertThat(over.limitMarker!!).isWithin(1e-4f).of(50000f / 75000f)
    }
}
