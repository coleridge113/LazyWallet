package com.luna.budgetapp.presentation.screen.expensepreset.components

import com.google.common.truth.Truth.assertThat
import com.luna.budgetapp.domain.model.Category
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.TimeZone
import org.junit.Test

class PresetSheetRulesTest {

    @Test
    fun `plainPesos has no grouping`() {
        assertThat(123456L.plainPesos()).isEqualTo("1234.56")
        assertThat(14000L.plainPesos()).isEqualTo("140.00")
        assertThat((-500L).plainPesos()).isEqualTo("-5.00")
    }

    @Test
    fun `blank amount falls back to the preset in pesos`() {
        assertThat(amountToSubmit("", 14000L)).isEqualTo("140.00")
        assertThat(amountCents("  ", 14000L)).isEqualTo(14000L)
    }

    @Test
    fun `blank amount without a preset is invalid`() {
        assertThat(amountToSubmit("", null)).isNull()
    }

    @Test
    fun `amount without digits is invalid`() {
        listOf("-", ".", "+", "-.").forEach { assertThat(amountToSubmit(it, 14000L)).isNull() }
    }

    @Test
    fun `typed amount is sent unchanged`() {
        assertThat(amountToSubmit("1234.56", 14000L)).isEqualTo("1234.56")
    }

    @Test
    fun `sum expression resolves for the button label`() {
        assertThat(amountCents("100+50", 14000L)).isEqualTo(15000L)
    }

    @Test
    fun `date chips`() {
        val today = LocalDate.of(2026, 11, 26)
        assertThat(dateChipFor(today, today)).isEqualTo(DateChip.TODAY)
        assertThat(dateChipFor(today.minusDays(1), today)).isEqualTo(DateChip.YESTERDAY)
        assertThat(dateChipFor(today.minusDays(3), today)).isEqualTo(DateChip.PICKED)
        assertThat(dateChipFor(today.plusDays(1), today)).isEqualTo(DateChip.PICKED)
    }

    @Test
    fun `picked date keeps the current time of day`() {
        val now = LocalDateTime.of(2026, 11, 26, 18, 5)
        val millis = LocalDate.of(2026, 11, 23).toPickerMillis()
        assertThat(pickedDateAt(millis, now)).isEqualTo(LocalDateTime.of(2026, 11, 23, 18, 5))
    }

    @Test
    fun `picker millis round-trip regardless of default zone`() {
        val original = TimeZone.getDefault()
        try {
            listOf("Asia/Manila", "America/Los_Angeles").forEach { id ->
                TimeZone.setDefault(TimeZone.getTimeZone(id))
                val d = LocalDate.of(2026, 1, 1)
                val picked = pickedDateAt(d.toPickerMillis(), LocalDateTime.of(2026, 5, 5, 0, 30))
                assertThat(picked.toLocalDate()).isEqualTo(d)
            }
        } finally {
            TimeZone.setDefault(original)
        }
    }

    @Test
    fun `category order puts Others last`() {
        assertThat(PresetSheetCategories).containsExactlyElementsIn(Category.entries)
        assertThat(PresetSheetCategories.first()).isEqualTo(Category.FOOD)
        assertThat(PresetSheetCategories.last()).isEqualTo(Category.OTHERS)
    }
}
