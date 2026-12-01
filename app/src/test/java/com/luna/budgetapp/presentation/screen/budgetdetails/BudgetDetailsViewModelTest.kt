package com.luna.budgetapp.presentation.screen.budgetdetails

import androidx.lifecycle.SavedStateHandle
import com.google.common.truth.Truth.assertThat
import com.luna.budgetapp.MainDispatcherRule
import com.luna.budgetapp.domain.model.Budget
import com.luna.budgetapp.domain.model.Category
import com.luna.budgetapp.domain.model.Expense
import com.luna.budgetapp.domain.model.DateFilter
import com.luna.budgetapp.domain.repository.FakeBudgetRepository
import com.luna.budgetapp.domain.repository.FakeExpenseRepository
import com.luna.budgetapp.domain.usecase.BudgetUseCases
import com.luna.budgetapp.domain.usecase.budget.GetBudgetHistoryUseCase
import com.luna.budgetapp.domain.usecase.ExpenseUseCases
import com.luna.budgetapp.domain.usecase.budget.GetBudgetByIdUseCase
import com.luna.budgetapp.domain.usecase.expense.GetExpensesByDateRangeUseCase
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

@OptIn(ExperimentalCoroutinesApi::class)
class BudgetDetailsViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val budgetRepo = FakeBudgetRepository()
    private val expenseRepo = FakeExpenseRepository()

    private fun viewModel(extra: Map<String, Any?> = emptyMap()): BudgetDetailsViewModel {
        val budgetUseCases = BudgetUseCases(
            saveBudget = mockk(),
            saveBudgetForm = mockk(),
            getBudgetById = GetBudgetByIdUseCase(budgetRepo),
            updateBudget = mockk(),
            getAllBudget = mockk(),
            deleteBudget = mockk(),
            getBudgetHistory = GetBudgetHistoryUseCase(budgetRepo),
        )
        val expenseUseCases = ExpenseUseCases(
            addExpense = mockk(),
            deleteExpense = mockk(),
            deleteLatestExpense = mockk(),
            getAllExpenses = mockk(),
            getExpensesByCategory = mockk(),
            getExpensesByDateRange = GetExpensesByDateRangeUseCase(expenseRepo),
            getTotalAmountByDateRange = mockk(),
            getCategoryTotalsByDateRange = mockk(),
            getPagingExpensesByDateRange = mockk(),
            getExpensesByType = mockk(),
            observeSpendingHistory = mockk(),
            observeAllDailyTotals = mockk(),
            observeExpenseSummary = mockk(relaxed = true),
            observeDailyTotalsInRange = mockk(relaxed = true),
            observeCategoryTotalsMatching = mockk(relaxed = true),
            editExpense = mockk(),
        )
        return BudgetDetailsViewModel(
            SavedStateHandle(mapOf("budgetId" to 1L) + extra),
            budgetUseCases,
            expenseUseCases
        )
    }

    @Test
    fun `a failing read gives Error and Retry after the fault clears gives Success`() = runTest {
        // The budget does not exist yet, so the read flow throws.
        val vm = viewModel()
        val job = launch { vm.uiState.collect {} }
        runCurrent()
        assertThat(vm.uiState.value).isInstanceOf(UiState.Error::class.java)

        budgetRepo.insertBudget(Budget(name = "Food", limit = 1000L, frequency = DateFilter.Monthly, interactors = emptyList(), startDate = java.time.LocalDate.now()), java.time.LocalDate.now())
        vm.onEvent(Event.Retry)
        runCurrent()

        assertThat(vm.uiState.value).isInstanceOf(UiState.Success::class.java)
        job.cancel()
    }

    @Test
    fun `date range is restored from saved state`() = runTest {
        budgetRepo.insertBudget(Budget(name = "Food", limit = 1000L, frequency = DateFilter.Monthly, interactors = listOf(Category.FOOD), startDate = java.time.LocalDate.now()), java.time.LocalDate.now())
        expenseRepo.addExpense(Expense(amount = 100L, category = Category.FOOD, type = "Jan", date = java.time.LocalDateTime.of(2026, 1, 15, 12, 0)))
        val vm = viewModel(
            mapOf("range_start" to "2026-01-01T00:00", "range_end" to "2026-01-31T23:59:59.999999999")
        )
        val job = launch { vm.uiState.collect {} }
        runCurrent()
        val state = vm.uiState.value as UiState.Success
        assertThat(state.expenses.map { it.type }).containsExactly("Jan")
        job.cancel()
    }

    private val thisMonth = YearMonth.now()
    private val lastMonth = thisMonth.minusMonths(1)

    /** "Bills" was 15,000 for bills last month and is 10,000 for bills and house since this month. */
    private suspend fun insertBillsWithHistory() {
        val budget = Budget(name = "Bills", limit = 1_500_000L, frequency = DateFilter.Monthly, interactors = listOf(Category.BILLS), startDate = lastMonth.atDay(1))
        budgetRepo.insertBudget(budget, lastMonth.atDay(1))
        budgetRepo.updateBudget(
            budget.copy(id = 1L, limit = 1_000_000L, interactors = listOf(Category.BILLS, Category.HOUSE)),
            thisMonth.atDay(1)
        )
        addExpense("last bills", Category.BILLS, lastMonth.atDay(1))
        addExpense("last house", Category.HOUSE, lastMonth.atDay(1))
        addExpense("this bills", Category.BILLS, thisMonth.atDay(1))
        addExpense("this house", Category.HOUSE, thisMonth.atDay(1))
    }

    private suspend fun addExpense(type: String, category: Category, date: LocalDate) {
        expenseRepo.addExpense(Expense(amount = 100L, category = category, type = type, date = date.atTime(12, 0)))
    }

    private fun TestScope.successAfter(vararg events: Event): UiState.Success {
        val vm = viewModel()
        val job = launch { vm.uiState.collect {} }
        runCurrent()
        events.forEach { vm.onEvent(it) }
        runCurrent()
        val state = vm.uiState.value as UiState.Success
        job.cancel()
        return state
    }

    @Test
    fun `the current period shows the current setup`() = runTest {
        insertBillsWithHistory()

        val state = successAfter()

        assertThat(state.budget.limit).isEqualTo(1_000_000L)
        assertThat(state.expenses.map { it.type }).containsExactly("this bills", "this house")
    }

    @Test
    fun `a past month shows the setup it had`() = runTest {
        insertBillsWithHistory()

        val state = successAfter(Event.ConfirmYearMonth(lastMonth))

        assertThat(state.budget.limit).isEqualTo(1_500_000L)
        assertThat(state.budget.interactors).containsExactly(Category.BILLS)
        assertThat(state.expenses.map { it.type }).containsExactly("last bills")
    }

    @Test
    fun `a month before any entry uses the earliest setup`() = runTest {
        insertBillsWithHistory()

        val state = successAfter(Event.ConfirmYearMonth(thisMonth.minusMonths(3)))

        assertThat(state.budget.limit).isEqualTo(1_500_000L)
    }

    @Test
    fun `a past day of a daily budget shows the setup it had`() = runTest {
        val today = LocalDate.now()
        val yesterday = today.minusDays(1)
        val budget = Budget(name = "Food", limit = 500L, frequency = DateFilter.Daily, interactors = listOf(Category.FOOD), startDate = yesterday)
        budgetRepo.insertBudget(budget, yesterday)
        budgetRepo.updateBudget(budget.copy(id = 1L, limit = 300L, interactors = listOf(Category.HOUSE)), today)
        addExpense("yesterday food", Category.FOOD, yesterday)
        addExpense("yesterday house", Category.HOUSE, yesterday)
        addExpense("today house", Category.HOUSE, today)

        val current = successAfter()
        val past = successAfter(Event.ConfirmDate(yesterday))

        assertThat(current.budget.limit).isEqualTo(300L)
        assertThat(current.expenses.map { it.type }).containsExactly("today house")
        assertThat(past.budget.limit).isEqualTo(500L)
        assertThat(past.expenses.map { it.type }).containsExactly("yesterday food")
    }
}
