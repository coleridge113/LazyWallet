package com.luna.budgetapp.presentation.screen.expenselist.model

import com.luna.budgetapp.domain.model.DateFilter
import com.luna.budgetapp.domain.model.Granularity
import java.time.LocalDate
import java.util.Locale

/** The Analysis granularity and (unclamped) end date that match an Expenses date filter. */
fun DateFilter.toAnalysisEntry(now: LocalDate, locale: Locale): Pair<Granularity, LocalDate> {
    val end = resolve(now, locale).end.toLocalDate()
    return when (this) {
        DateFilter.Weekly -> Granularity.WEEK to end
        DateFilter.Monthly -> Granularity.MONTH to end
        is DateFilter.Custom -> Granularity.DAY to end
        else -> Granularity.DAY to now
    }
}
