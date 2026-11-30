package com.luna.budgetapp.presentation.screen.analysis

import com.google.common.truth.Truth.assertThat
import com.luna.budgetapp.domain.model.Category
import com.luna.budgetapp.domain.model.Expense
import com.luna.budgetapp.presentation.screen.analysis.model.CategorySlice
import com.luna.budgetapp.presentation.screen.analysis.model.DonutState
import com.luna.budgetapp.presentation.screen.analysis.model.buildDonut
import com.luna.budgetapp.presentation.screen.analysis.model.groupByDay
import java.time.LocalDate
import java.time.LocalDateTime
import org.junit.Test

class AnalysisBreakdownTest {
    private var nextId = 1L

    private fun e(amount: Long, category: Category, at: LocalDateTime) =
        Expense(id = nextId++, amount = amount, category = category, type = "t", date = at)

    private fun day(d: Int) = LocalDateTime.of(2026, 11, d, 12, 0)

    private val fixture = listOf(
        e(70_000, Category.FOOD, day(23)),
        e(42_000, Category.FOOD, day(24)),
        e(30_000, Category.BEVERAGE, day(24)),
        e(26_000, Category.BEVERAGE, day(25)),
        e(52_000, Category.DATE, day(25)),
        e(35_000, Category.COMMUTE, day(26)),
    )

    @Test
    fun `donut slices ordered by amount with whole percents`() {
        val donut = buildDonut(fixture, null)
        assertThat(donut.slices.map { it.category })
            .containsExactly(Category.FOOD, Category.BEVERAGE, Category.DATE, Category.COMMUTE).inOrder()
        assertThat(donut.slices.map { it.percent }).containsExactly(44, 22, 20, 14).inOrder()
        assertThat(donut.periodTotal).isEqualTo(255_000)
    }

    @Test
    fun `ties ordered by category declaration order`() {
        val donut = buildDonut(
            listOf(e(100, Category.COMMUTE, day(1)), e(100, Category.DATE, day(1))),
            null,
        )
        val expected = Category.entries.filter { it == Category.DATE || it == Category.COMMUTE }
        assertThat(donut.slices.map { it.category }).containsExactlyElementsIn(expected).inOrder()
    }

    @Test
    fun `selected category with no spend is kept at zero`() {
        val donut = buildDonut(fixture, Category.GROCERY)
        assertThat(donut.slices.last()).isEqualTo(CategorySlice(Category.GROCERY, 0, 0))
        assertThat(donut.selected).isEqualTo(Category.GROCERY)
    }

    @Test
    fun `empty period gives empty donut`() {
        assertThat(buildDonut(emptyList(), null)).isEqualTo(DonutState())
        val selected = buildDonut(emptyList(), Category.FOOD)
        assertThat(selected.slices).containsExactly(CategorySlice(Category.FOOD, 0, 0))
        assertThat(selected.periodTotal).isEqualTo(0)
    }

    @Test
    fun `groups by local day newest first`() {
        val late25 = e(100, Category.FOOD, LocalDateTime.of(2026, 11, 25, 23, 59))
        val early26 = e(200, Category.FOOD, LocalDateTime.of(2026, 11, 26, 0, 0))
        val eve26 = e(300, Category.FOOD, LocalDateTime.of(2026, 11, 26, 18, 5))
        val groups = groupByDay(listOf(late25, early26, eve26), null)
        assertThat(groups.map { it.date }).containsExactly(LocalDate.of(2026, 11, 26), LocalDate.of(2026, 11, 25)).inOrder()
        assertThat(groups[0].expenses).containsExactly(eve26, early26).inOrder()
        assertThat(groups[0].total).isEqualTo(500)
        assertThat(groups[1].total).isEqualTo(100)
    }

    @Test
    fun `day groups follow the selection`() {
        val groups = groupByDay(fixture, Category.FOOD)
        assertThat(groups.flatMap { it.expenses }.map { it.category }.toSet()).containsExactly(Category.FOOD)
        assertThat(groups.map { it.date }).containsExactly(LocalDate.of(2026, 11, 24), LocalDate.of(2026, 11, 23)).inOrder()
        assertThat(groups.map { it.total }).containsExactly(42_000L, 70_000L).inOrder()
    }
}
