package com.luna.budgetapp.presentation.screen.expenselist

import androidx.paging.PagingData
import androidx.paging.testing.asSnapshot
import com.google.common.truth.Truth.assertThat
import com.luna.budgetapp.domain.model.Category
import com.luna.budgetapp.domain.model.Expense
import com.luna.budgetapp.presentation.screen.expenselist.model.ExpenseListItem
import com.luna.budgetapp.presentation.screen.expenselist.model.withDayHeaders
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class ExpenseListItemTest {
    private fun e(id: Long, date: LocalDateTime) =
        Expense(id = id, amount = 100L, category = Category.FOOD, type = "x", date = date)

    private suspend fun snapshot(list: List<Expense>) =
        flowOf(PagingData.from(list)).map { it.withDayHeaders() }.asSnapshot()

    @Test
    fun `day headers are inserted once per day in descending order`() = runTest {
        val a = e(1, LocalDateTime.of(2026, 11, 26, 12, 0))
        val b = e(2, LocalDateTime.of(2026, 11, 26, 8, 0))
        val c = e(3, LocalDateTime.of(2026, 11, 25, 18, 0))
        val d = e(4, LocalDateTime.of(2026, 11, 25, 9, 0))
        assertThat(snapshot(listOf(a, b, c, d))).containsExactly(
            ExpenseListItem.DayHeader(LocalDate.of(2026, 11, 26)),
            ExpenseListItem.Row(a), ExpenseListItem.Row(b),
            ExpenseListItem.DayHeader(LocalDate.of(2026, 11, 25)),
            ExpenseListItem.Row(c), ExpenseListItem.Row(d),
        ).inOrder()
    }

    @Test
    fun `day header uses local date of expense`() = runTest {
        val a = e(1, LocalDateTime.of(2026, 11, 26, 0, 1))
        val b = e(2, LocalDateTime.of(2026, 11, 25, 23, 59))
        val items = snapshot(listOf(a, b))
        assertThat(items.filterIsInstance<ExpenseListItem.DayHeader>().map { it.date })
            .containsExactly(LocalDate.of(2026, 11, 26), LocalDate.of(2026, 11, 25)).inOrder()
    }
}
