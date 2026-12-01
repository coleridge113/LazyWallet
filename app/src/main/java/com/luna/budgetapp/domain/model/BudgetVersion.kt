package com.luna.budgetapp.domain.model

import java.time.LocalDate
import java.util.Locale

/** The limit and categories a budget had from [startDate] on, until the next version. */
data class BudgetVersion(
    val startDate: LocalDate,
    val limit: Long,
    val interactors: List<Category>
)

/** Start date of a budget's first-ever entry when it predates history: "the beginning of time". */
val BUDGET_HISTORY_EPOCH: LocalDate = LocalDate.ofEpochDay(0)

/** The version in force when the period started; the earliest one for periods before any entry. */
fun List<BudgetVersion>.versionFor(periodStart: LocalDate): BudgetVersion? =
    filter { it.startDate <= periodStart }.maxByOrNull { it.startDate }
        ?: minByOrNull { it.startDate }

/** Adds [version], replacing it and anything after it. Sorted by start date. */
fun List<BudgetVersion>.withSaved(version: BudgetVersion): List<BudgetVersion> =
    (filter { it.startDate < version.startDate } + version).sortedBy { it.startDate }

fun DateFilter.periodStart(today: LocalDate, locale: Locale = Locale.getDefault()): LocalDate =
    resolve(today, locale).start.toLocalDate()

fun Budget.withVersion(version: BudgetVersion?): Budget =
    if (version == null) this else copy(limit = version.limit, interactors = version.interactors)
