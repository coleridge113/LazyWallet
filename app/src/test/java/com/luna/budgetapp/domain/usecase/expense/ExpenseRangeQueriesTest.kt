package com.luna.budgetapp.domain.usecase.expense

import com.google.common.truth.Truth.assertThat
import com.luna.budgetapp.domain.model.Category
import com.luna.budgetapp.domain.model.CategoryTotalProjection
import com.luna.budgetapp.domain.model.DailyTotal
import com.luna.budgetapp.domain.model.Expense
import com.luna.budgetapp.domain.model.ExpenseSummary
import com.luna.budgetapp.domain.repository.FakeExpenseRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class ExpenseRangeQueriesTest {
    private val repo = FakeExpenseRepository()
    private val start = LocalDateTime.of(2026, 11, 24, 0, 0)
    private val end = LocalDateTime.of(2026, 11, 26, 23, 59, 59)
    private val all = Category.entries.map { it.name }
    private val d26 = LocalDate.of(2026, 11, 26)
    private val d25 = LocalDate.of(2026, 11, 25)

    @Before
    fun setUp() = kotlinx.coroutines.runBlocking {
        repo.addExpense(Expense(amount = 25_000L, category = Category.FOOD, type = "Lunch", date = LocalDateTime.of(2026, 11, 26, 12, 30)))
        repo.addExpense(Expense(amount = 14_000L, category = Category.BEVERAGE, type = "Coffee", date = LocalDateTime.of(2026, 11, 26, 8, 15)))
        repo.addExpense(Expense(amount = 6_000L, category = Category.COMMUTE, type = "Jeepney", date = LocalDateTime.of(2026, 11, 25, 18, 5)))
        repo.addExpense(Expense(amount = 19_000L, category = Category.FOOD, type = "Lunch", date = LocalDateTime.of(2026, 11, 25, 12, 10)))
    }

    @Test
    fun `summary counts and sums filtered rows`() = runTest {
        val s = ObserveExpenseSummaryUseCase(repo)(
            listOf(Category.FOOD.name, Category.BEVERAGE.name), start, end, ""
        ).first()
        assertThat(s).isEqualTo(ExpenseSummary(3, 58_000L))
    }

    @Test
    fun `summary follows search query`() = runTest {
        val s = ObserveExpenseSummaryUseCase(repo)(all, start, end, "lunch").first()
        assertThat(s).isEqualTo(ExpenseSummary(2, 44_000L))
    }

    @Test
    fun `daily totals are per local day newest first`() = runTest {
        val t = ObserveDailyTotalsInRangeUseCase(repo)(all, start, end, "").first()
        assertThat(t).containsExactly(DailyTotal(d26, 39_000L), DailyTotal(d25, 25_000L)).inOrder()
    }

    @Test
    fun `daily totals follow categories and query`() = runTest {
        val t = ObserveDailyTotalsInRangeUseCase(repo)(listOf(Category.FOOD.name), start, end, "").first()
        assertThat(t).containsExactly(DailyTotal(d26, 25_000L), DailyTotal(d25, 19_000L)).inOrder()
    }

    @Test
    fun `category totals cover all categories and follow query`() = runTest {
        val useCase = ObserveCategoryTotalsMatchingUseCase(repo)
        assertThat(useCase(start, end, "").first()).containsExactly(
            CategoryTotalProjection(Category.FOOD, 44_000L),
            CategoryTotalProjection(Category.BEVERAGE, 14_000L),
            CategoryTotalProjection(Category.COMMUTE, 6_000L),
        ).inOrder()
        assertThat(useCase(start, end, "coffee").first()).containsExactly(
            CategoryTotalProjection(Category.BEVERAGE, 14_000L),
        )
    }
}
