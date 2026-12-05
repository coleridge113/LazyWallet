package com.luna.budgetapp.presentation.screen.expensepreset.components

import com.luna.budgetapp.domain.model.Category
import com.luna.budgetapp.domain.utils.parseAmountExpression
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.util.Locale

/** Chip order in the preset sheet: Others last. */
val PresetSheetCategories: List<Category> = listOf(
    Category.FOOD,
    Category.DATE,
    Category.BEVERAGE,
    Category.HOUSE,
    Category.COMMUTE,
    Category.BILLS,
    Category.GROCERY,
    Category.FITNESS,
    Category.PERSONAL,
    Category.LEISURE,
    Category.OTHERS,
)

/** Cents to a pesos string the amount parser reads back exactly: 123456 -> "1234.56". */
fun Long.plainPesos(): String = String.format(Locale.ROOT, "%.2f", this / 100.0)

/**
 * The pesos string to send for [text], or null when the form can't be submitted.
 * Blank text falls back to the preset's amount; text without a digit is invalid.
 */
fun amountToSubmit(text: String, fallbackCents: Long?): String? = when {
    text.isBlank() -> fallbackCents?.plainPesos()
    text.none { it.isDigit() } -> null
    else -> text
}

/** The amount [amountToSubmit] would send, in cents. */
fun amountCents(text: String, fallbackCents: Long?): Long? =
    amountToSubmit(text, fallbackCents)?.let(::parseAmountExpression)

enum class DateChip { TODAY, YESTERDAY, PICKED }

fun dateChipFor(date: LocalDate, today: LocalDate): DateChip = when (date) {
    today -> DateChip.TODAY
    today.minusDays(1) -> DateChip.YESTERDAY
    else -> DateChip.PICKED
}

/** The Material date picker works in UTC-midnight millis; keep the current time of day. */
fun pickedDateAt(utcMillis: Long, now: LocalDateTime): LocalDateTime =
    Instant.ofEpochMilli(utcMillis).atZone(ZoneOffset.UTC).toLocalDate().atTime(now.toLocalTime())

fun LocalDate.toPickerMillis(): Long =
    atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
