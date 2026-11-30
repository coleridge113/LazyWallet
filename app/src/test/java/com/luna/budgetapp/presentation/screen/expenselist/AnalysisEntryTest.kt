package com.luna.budgetapp.presentation.screen.expenselist

import com.google.common.truth.Truth.assertThat
import com.luna.budgetapp.domain.model.DateFilter
import com.luna.budgetapp.domain.model.Granularity
import com.luna.budgetapp.presentation.screen.expenselist.model.toAnalysisEntry
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.util.Locale

class AnalysisEntryTest {

    private val now = LocalDate.of(2026, 11, 26)
    private val locale = Locale("en", "PH")

    private fun millis(date: LocalDate) =
        date.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

    @Test
    fun `daily maps to day and today`() {
        assertThat(DateFilter.Daily.toAnalysisEntry(now, locale))
            .isEqualTo(Granularity.DAY to LocalDate.of(2026, 11, 26))
    }

    @Test
    fun `weekly maps to week and its resolved end`() {
        assertThat(DateFilter.Weekly.toAnalysisEntry(now, locale))
            .isEqualTo(Granularity.WEEK to DateFilter.Weekly.resolve(now, locale).end.toLocalDate())
    }

    @Test
    fun `monthly maps to month and month end`() {
        assertThat(DateFilter.Monthly.toAnalysisEntry(now, locale))
            .isEqualTo(Granularity.MONTH to LocalDate.of(2026, 11, 30))
    }

    @Test
    fun `custom maps to day and its end`() {
        val custom = DateFilter.Custom(
            start = millis(LocalDate.of(2026, 10, 1)),
            end = millis(LocalDate.of(2026, 10, 20))
        )
        val expectedEnd = custom.resolve(now, locale).end.toLocalDate()
        assertThat(expectedEnd).isEqualTo(LocalDate.of(2026, 10, 20))
        assertThat(custom.toAnalysisEntry(now, locale)).isEqualTo(Granularity.DAY to expectedEnd)
    }

    @Test
    fun `other filters map to day`() {
        assertThat(DateFilter.Last7Days.toAnalysisEntry(now, locale))
            .isEqualTo(Granularity.DAY to LocalDate.of(2026, 11, 26))
    }
}
