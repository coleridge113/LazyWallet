package com.luna.budgetapp.domain.model

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.time.LocalDate
import java.util.Locale

class BudgetVersionTest {

    private val nov = version(LocalDate.of(2026, 11, 1), 1_500_000L)
    private val dec = version(LocalDate.of(2026, 12, 1), 1_000_000L)
    private val history = listOf(nov, dec)

    @Test
    fun `versionFor picks the latest entry starting on or before the period start`() {
        assertThat(history.versionFor(LocalDate.of(2026, 11, 1))?.limit).isEqualTo(1_500_000L)
        assertThat(history.versionFor(LocalDate.of(2026, 11, 20))?.limit).isEqualTo(1_500_000L)
        assertThat(history.versionFor(LocalDate.of(2026, 12, 1))?.limit).isEqualTo(1_000_000L)
    }

    @Test
    fun `versionFor falls back to the earliest entry`() {
        assertThat(history.versionFor(LocalDate.of(2026, 10, 1))?.limit).isEqualTo(1_500_000L)
        assertThat(history.reversed().versionFor(LocalDate.of(2026, 10, 1))?.limit).isEqualTo(1_500_000L)
    }

    @Test
    fun `versionFor is null for an empty history`() {
        assertThat(emptyList<BudgetVersion>().versionFor(LocalDate.of(2026, 12, 1))).isNull()
    }

    @Test
    fun `withSaved drops entries starting on or after the saved one`() {
        val seed = version(BUDGET_HISTORY_EPOCH, 100L)
        val daily = listOf(
            seed,
            version(LocalDate.of(2026, 12, 3), 200L),
            version(LocalDate.of(2026, 12, 15), 300L)
        )
        val saved = version(LocalDate.of(2026, 12, 1), 400L)

        assertThat(daily.withSaved(saved)).containsExactly(seed, saved).inOrder()
    }

    @Test
    fun `withSaved replaces the entry with the same start date`() {
        val result = history.withSaved(version(LocalDate.of(2026, 12, 1), 900_000L))

        assertThat(result).hasSize(2)
        assertThat(result.last().limit).isEqualTo(900_000L)
    }

    @Test
    fun `history epoch is the first epoch day`() {
        assertThat(BUDGET_HISTORY_EPOCH).isEqualTo(LocalDate.of(1970, 1, 1))
    }

    @Test
    fun `periodStart is the first day of the current period`() {
        val midMonth = LocalDate.of(2026, 12, 15)
        val wednesday = LocalDate.of(2026, 12, 2)

        assertThat(DateFilter.Monthly.periodStart(midMonth)).isEqualTo(LocalDate.of(2026, 12, 1))
        assertThat(DateFilter.Daily.periodStart(midMonth)).isEqualTo(midMonth)
        assertThat(DateFilter.Weekly.periodStart(wednesday, Locale.US))
            .isEqualTo(LocalDate.of(2026, 11, 29))
        assertThat(DateFilter.Weekly.periodStart(wednesday, Locale.UK))
            .isEqualTo(LocalDate.of(2026, 11, 30))
    }

    @Test
    fun `withVersion keeps the budget when there is no version`() {
        assertThat(budget.withVersion(null)).isEqualTo(budget)
    }

    @Test
    fun `withVersion takes limit and categories from the version`() {
        val result = budget.withVersion(
            BudgetVersion(BUDGET_HISTORY_EPOCH, 700L, listOf(Category.BILLS))
        )

        assertThat(result).isEqualTo(budget.copy(limit = 700L, interactors = listOf(Category.BILLS)))
        assertThat(result.name).isEqualTo("Food")
        assertThat(result.frequency).isEqualTo(DateFilter.Monthly)
    }

    private val budget = Budget(
        id = 1L,
        name = "Food",
        limit = 100L,
        frequency = DateFilter.Monthly,
        interactors = listOf(Category.FOOD),
        startDate = LocalDate.of(2026, 12, 1)
    )

    private fun version(start: LocalDate, limit: Long) =
        BudgetVersion(start, limit, listOf(Category.FOOD))
}
