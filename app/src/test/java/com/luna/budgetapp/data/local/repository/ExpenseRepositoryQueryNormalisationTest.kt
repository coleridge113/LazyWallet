package com.luna.budgetapp.data.local.repository

import com.luna.budgetapp.data.local.dao.ExpenseDao
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.flow.flowOf
import org.junit.Test
import java.time.LocalDateTime

/** The summary, chips and day totals must search with the same normalised query as the paged rows. */
class ExpenseRepositoryQueryNormalisationTest {
    private val dao = mockk<ExpenseDao>(relaxed = true)
    private val repo = ExpenseRepositoryImpl(dao, mockk(), mockk(), mockk(), mockk())
    private val start = LocalDateTime.of(2026, 11, 1, 0, 0)
    private val end = LocalDateTime.of(2026, 11, 30, 0, 0)

    @Test
    fun `getExpenseSummary trims and escapes the query`() {
        every { dao.getExpenseSummary(any(), any(), any(), any()) } returns flowOf()
        repo.getExpenseSummary(listOf("FOOD"), start, end, " 50%_off\\ ")
        verify { dao.getExpenseSummary(listOf("FOOD"), start, end, "50\\%\\_off\\\\") }
    }

    @Test
    fun `getDailyTotalsInRange trims and escapes the query`() {
        every { dao.getDailyTotalsInRange(any(), any(), any(), any()) } returns flowOf()
        repo.getDailyTotalsInRange(listOf("FOOD"), start, end, "lunch ")
        verify { dao.getDailyTotalsInRange(listOf("FOOD"), start, end, "lunch") }
    }

    @Test
    fun `getCategoryTotalsMatching trims and escapes the query`() {
        every { dao.getCategoryTotalsMatching(any(), any(), any()) } returns flowOf()
        repo.getCategoryTotalsMatching(start, end, "a_b ")
        verify { dao.getCategoryTotalsMatching(start, end, "a\\_b") }
    }
}
