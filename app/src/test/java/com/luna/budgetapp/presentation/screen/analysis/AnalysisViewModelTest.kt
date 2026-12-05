package com.luna.budgetapp.presentation.screen.analysis

import androidx.lifecycle.SavedStateHandle
import com.google.common.truth.Truth.assertThat
import com.luna.budgetapp.MainDispatcherRule
import com.luna.budgetapp.MutableClock
import com.luna.budgetapp.domain.model.Category
import com.luna.budgetapp.domain.model.CategoryFilter
import com.luna.budgetapp.domain.model.Expense
import com.luna.budgetapp.domain.model.Granularity
import com.luna.budgetapp.domain.model.PeriodChange
import com.luna.budgetapp.domain.repository.FakeCategoryRepository
import com.luna.budgetapp.domain.repository.FakeExpenseRepository
import com.luna.budgetapp.domain.repository.FakeSettingsRepository
import com.luna.budgetapp.domain.usecase.ExpenseUseCases
import com.luna.budgetapp.domain.usecase.ProfileUseCases
import com.luna.budgetapp.domain.usecase.category.DeleteCategoryProfileUseCase
import com.luna.budgetapp.domain.usecase.category.GetCategoryProfileUseCase
import com.luna.budgetapp.domain.usecase.category.GetCategoryProfilesUseCase
import com.luna.budgetapp.domain.usecase.category.InitializeCategoryProfileUseCase
import com.luna.budgetapp.domain.usecase.category.ObserveCategoryProfileStateUseCase
import com.luna.budgetapp.domain.usecase.category.SaveCategoryProfileUseCase
import com.luna.budgetapp.domain.usecase.expense.GetExpensesByDateRangeUseCase
import com.luna.budgetapp.domain.usecase.expense.ObserveSpendingHistoryUseCase
import com.luna.budgetapp.domain.usecase.settings.GetActiveCategoryProfileUseCase
import com.luna.budgetapp.domain.usecase.settings.SetActiveCategoryProfileUseCase
import com.luna.budgetapp.presentation.screen.analysis.model.CategorySlice
import io.mockk.mockk
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AnalysisViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val expenseRepo = FakeExpenseRepository()
    private val settingsRepo = FakeSettingsRepository()
    private val categoryRepo = FakeCategoryRepository()
    private val clock = MutableClock(Instant.parse("2026-11-26T10:00:00Z"))

    private fun d(day: Int, month: Int = 11) = LocalDate.of(2026, month, day)

    private fun expense(id: Long, amount: Long, date: LocalDate, category: Category = Category.FOOD) =
        Expense(id = id, amount = amount, category = category, type = "t$id", date = date.atTime(12, 0))

    private suspend fun seed(vararg expenses: Expense) = expenses.forEach { expenseRepo.addExpense(it) }

    private suspend fun newViewModel(saved: SavedStateHandle = SavedStateHandle()): AnalysisViewModel {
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
            observeSpendingHistory = ObserveSpendingHistoryUseCase(expenseRepo, clock),
            observeAllDailyTotals = mockk(),
            observeExpenseSummary = mockk(relaxed = true),
            observeDailyTotalsInRange = mockk(relaxed = true),
            observeCategoryTotalsMatching = mockk(relaxed = true),
            editExpense = mockk(),
        )
        val profileUseCases = ProfileUseCases(
            getCategoryProfile = GetCategoryProfileUseCase(categoryRepo),
            getCategoryProfiles = GetCategoryProfilesUseCase(categoryRepo),
            saveCategoryProfile = SaveCategoryProfileUseCase(categoryRepo),
            deleteCategoryProfile = DeleteCategoryProfileUseCase(categoryRepo),
            initializeCategoryProfile = InitializeCategoryProfileUseCase(categoryRepo),
            getActiveCategoryProfile = GetActiveCategoryProfileUseCase(settingsRepo),
            setActiveCategoryProfile = SetActiveCategoryProfileUseCase(settingsRepo),
            observeCategoryProfileState = ObserveCategoryProfileStateUseCase(
                GetActiveCategoryProfileUseCase(settingsRepo),
                GetCategoryProfileUseCase(categoryRepo),
                GetCategoryProfilesUseCase(categoryRepo)
            ),
        )
        categoryRepo.initializeIfNeeded()
        settingsRepo.setActiveProfile("All")
        return AnalysisViewModel(saved, expenseUseCases, profileUseCases)
    }

    private fun TestScope.success(vm: AnalysisViewModel): UiState.Success {
        runCurrent()
        return vm.uiState.value as UiState.Success
    }

    @Test
    fun `defaults dayGranularity currentPeriodSelected`() = runTest {
        seed(expense(1, 4000, d(24)))
        val vm = newViewModel()
        val job = launch { vm.uiState.collect {} }
        val state = success(vm)
        assertThat(state.historyState.granularity).isEqualTo(Granularity.DAY)
        assertThat(state.historyState.selected?.start).isEqualTo(d(26))
        job.cancel()
    }

    @Test
    fun `selectPeriod selectsAndLoadsItsExpenses`() = runTest {
        seed(
            expense(1, 4000, d(23)),
            expense(2, 10000, d(24)),
            expense(3, 7000, d(26)),
        )
        val vm = newViewModel()
        val job = launch { vm.uiState.collect {} }
        runCurrent()
        vm.onEvent(Event.SelectPeriod(d(24)))
        val state = success(vm)
        assertThat(state.historyState.selected?.start).isEqualTo(d(24))
        assertThat(state.dayGroups.flatMap { g -> g.expenses.map { it.id } }).containsExactly(2L)
        assertThat(state.historyState.change).isEqualTo(PeriodChange(6000, 150.0))
        job.cancel()
    }

    @Test
    fun `selectGranularity resetsToCurrentPeriod`() = runTest {
        seed(expense(1, 10000, d(24)), expense(2, 7000, d(26)))
        val handle = SavedStateHandle()
        val vm = newViewModel(handle)
        val job = launch { vm.uiState.collect {} }
        runCurrent()
        vm.onEvent(Event.SelectPeriod(d(24)))
        runCurrent()
        vm.onEvent(Event.SelectGranularity(Granularity.WEEK))
        val state = success(vm)
        assertThat(state.historyState.granularity).isEqualTo(Granularity.WEEK)
        assertThat(state.historyState.selected?.start).isEqualTo(d(23))
        assertThat(state.historyState.selected?.end).isEqualTo(d(29))
        assertThat(handle.get<String>("granularity")).isEqualTo("WEEK")
        assertThat(handle.get<Long>("selected_start")).isNull()
        job.cancel()
    }

    @Test
    fun `weekSelection listsWholeWeek`() = runTest {
        seed(
            expense(1, 100, d(15)),
            expense(2, 200, d(16)),
            expense(3, 300, d(22)),
            expense(4, 400, d(23)),
        )
        val vm = newViewModel(SavedStateHandle(mapOf("granularity" to "WEEK")))
        val job = launch { vm.uiState.collect {} }
        runCurrent()
        vm.onEvent(Event.SelectPeriod(d(16)))
        val state = success(vm)
        assertThat(state.dayGroups.flatMap { g -> g.expenses.map { it.id } }).containsExactly(3L, 2L)
        job.cancel()
    }

    @Test
    fun `emptyProfile showsZeroBars`() = runTest {
        seed(expense(1, 4000, d(24)), expense(2, 5000, d(26)))
        val vm = newViewModel()
        categoryRepo.saveProfile(
            Category.entries.map { CategoryFilter(profileName = "Off", category = it, isActive = false) }
        )
        settingsRepo.setActiveProfile("Off")
        val job = launch { vm.uiState.collect {} }
        val state = success(vm)
        assertThat(state.historyState.periods).isNotEmpty()
        assertThat(state.historyState.periods.map { it.total }.distinct()).containsExactly(0L)
        assertThat(state.dayGroups).isEmpty()
        job.cancel()
    }

    @Test
    fun `restore normalisesSelectionToPeriodStart`() = runTest {
        seed(expense(1, 4000, d(12)))
        val vm = newViewModel(
            SavedStateHandle(mapOf("granularity" to "WEEK", "selected_start" to d(18).toEpochDay()))
        )
        val job = launch { vm.uiState.collect {} }
        val state = success(vm)
        assertThat(state.historyState.selected?.start).isEqualTo(d(16))
        job.cancel()
    }

    @Test
    fun `error then retry restores success`() = runTest {
        expenseRepo.shouldThrow = true
        val vm = newViewModel()
        val job = launch { vm.uiState.collect {} }
        runCurrent()
        assertThat(vm.uiState.value).isInstanceOf(UiState.Error::class.java)

        expenseRepo.shouldThrow = false
        vm.onEvent(Event.Retry)
        runCurrent()
        assertThat(vm.uiState.value).isInstanceOf(UiState.Success::class.java)
        job.cancel()
    }

    @Test
    fun `emptyProfile stillSelectsCurrentPeriod`() = runTest {
        seed(expense(1, 4000, d(24)))
        val vm = newViewModel()
        categoryRepo.saveProfile(
            Category.entries.map { CategoryFilter(profileName = "Off", category = it, isActive = false) }
        )
        settingsRepo.setActiveProfile("Off")
        val job = launch { vm.uiState.collect {} }
        val state = success(vm)
        assertThat(state.historyState.selected?.start).isEqualTo(d(26))
        assertThat(state.historyState.selected?.total).isEqualTo(0L)
        job.cancel()
    }

    @Test
    fun `unknownSelection fallsBackToNewest`() = runTest {
        seed(expense(1, 4000, d(24)))
        val vm = newViewModel(SavedStateHandle(mapOf("selected_start" to d(1, 1).toEpochDay())))
        val job = launch { vm.uiState.collect {} }
        val state = success(vm)
        assertThat(state.historyState.selected?.start).isEqualTo(d(26))
        job.cancel()
    }

    @Test
    fun `oldestPeriod hasNullChange`() = runTest {
        seed(expense(1, 4000, d(24)), expense(2, 7000, d(26)))
        val vm = newViewModel()
        val job = launch { vm.uiState.collect {} }
        runCurrent()
        val oldest = (vm.uiState.value as UiState.Success).historyState.periods.first().start
        vm.onEvent(Event.SelectPeriod(oldest))
        val state = success(vm)
        assertThat(state.historyState.selected?.start).isEqualTo(oldest)
        assertThat(state.historyState.change).isNull()
        job.cancel()
    }

    private fun TestScope.started(vm: AnalysisViewModel) = backgroundScope.launch { vm.uiState.collect {} }

    @Test
    fun `toggle selects and narrows day groups`() = runTest {
        seed(
            expense(1, 4000, d(26), Category.FOOD),
            expense(2, 6000, d(26), Category.COMMUTE),
        )
        val vm = newViewModel()
        started(vm)
        runCurrent()
        vm.onEvent(Event.SelectGranularity(Granularity.WEEK))
        runCurrent()
        vm.onEvent(Event.ToggleDonutCategory(Category.FOOD))
        val state = success(vm)
        assertThat(state.donutState.selected).isEqualTo(Category.FOOD)
        assertThat(state.dayGroups.flatMap { it.expenses }.map { it.category }.distinct())
            .containsExactly(Category.FOOD)
        assertThat(state.donutState.slices.map { it.category })
            .containsExactly(Category.COMMUTE, Category.FOOD).inOrder()
    }

    @Test
    fun `toggle same category or clear deselects`() = runTest {
        seed(
            expense(1, 4000, d(26), Category.FOOD),
            expense(2, 6000, d(26), Category.COMMUTE),
        )
        val vm = newViewModel()
        started(vm)
        runCurrent()
        vm.onEvent(Event.ToggleDonutCategory(Category.FOOD))
        runCurrent()
        vm.onEvent(Event.ToggleDonutCategory(Category.FOOD))
        var state = success(vm)
        assertThat(state.donutState.selected).isNull()
        assertThat(state.dayGroups.flatMap { it.expenses }).hasSize(2)

        vm.onEvent(Event.ToggleDonutCategory(Category.FOOD))
        runCurrent()
        vm.onEvent(Event.ClearDonutCategory)
        state = success(vm)
        assertThat(state.donutState.selected).isNull()
        assertThat(state.dayGroups.flatMap { it.expenses }).hasSize(2)
    }

    @Test
    fun `donut select and clear do not re-run the period query`() = runTest {
        seed(
            expense(1, 4000, d(26), Category.FOOD),
            expense(2, 6000, d(26), Category.COMMUTE),
        )
        val vm = newViewModel()
        started(vm)
        runCurrent()
        val before = expenseRepo.dateRangeReadCount
        assertThat(before).isGreaterThan(0)
        vm.onEvent(Event.ToggleDonutCategory(Category.FOOD))
        runCurrent()
        assertThat((vm.uiState.value as UiState.Success).donutState.selected).isEqualTo(Category.FOOD)
        vm.onEvent(Event.ClearDonutCategory)
        runCurrent()
        assertThat((vm.uiState.value as UiState.Success).donutState.selected).isNull()
        assertThat(expenseRepo.dateRangeReadCount).isEqualTo(before)
    }

    @Test
    fun `selection kept across period change`() = runTest {
        seed(
            expense(1, 4000, d(26), Category.FOOD),
            expense(2, 6000, d(25), Category.COMMUTE),
        )
        val vm = newViewModel()
        started(vm)
        runCurrent()
        vm.onEvent(Event.ToggleDonutCategory(Category.FOOD))
        runCurrent()
        vm.onEvent(Event.SelectPeriod(d(25)))
        val state = success(vm)
        assertThat(state.donutState.selected).isEqualTo(Category.FOOD)
        assertThat(state.donutState.slices.last()).isEqualTo(CategorySlice(Category.FOOD, 0, 0))
        assertThat(state.dayGroups).isEmpty()
    }

    @Test
    fun `selection cleared when profile drops the category`() = runTest {
        seed(expense(1, 4000, d(26), Category.FOOD), expense(2, 6000, d(26), Category.COMMUTE))
        val handle = SavedStateHandle()
        val vm = newViewModel(handle)
        started(vm)
        runCurrent()
        vm.onEvent(Event.ToggleDonutCategory(Category.FOOD))
        runCurrent()
        val seen = mutableListOf<Category?>()
        backgroundScope.launch {
            vm.uiState.collect { (it as? UiState.Success)?.let { s -> seen += s.donutState.selected } }
        }
        runCurrent()
        seen.clear()
        categoryRepo.saveProfile(
            Category.entries.map { CategoryFilter("NoFood", it, it != Category.FOOD) }
        )
        settingsRepo.setActiveProfile("NoFood")
        val state = success(vm)
        assertThat(state.donutState.selected).isNull()
        assertThat(handle.get<String>("donut_category")).isNull()
        assertThat(seen).doesNotContain(Category.FOOD)
    }

    @Test
    fun `selection restored from saved state`() = runTest {
        seed(expense(1, 4000, d(26), Category.FOOD))
        val vm = newViewModel(SavedStateHandle(mapOf("donut_category" to "FOOD")))
        started(vm)
        assertThat(success(vm).donutState.selected).isEqualTo(Category.FOOD)
    }

    @Test
    fun `navigation arguments select granularity and bar`() = runTest {
        seed(expense(1, 4000, d(10)), expense(2, 4000, d(24)), expense(3, 4000, d(26)))
        val vm = newViewModel(SavedStateHandle(mapOf("fromGranularity" to "WEEK", "fromEndDate" to "2026-11-24")))
        started(vm)
        val state = success(vm)
        assertThat(state.historyState.granularity).isEqualTo(Granularity.WEEK)
        assertThat(state.historyState.selected?.start).isEqualTo(d(23))
    }

    @Test
    fun `future end date clamps to today`() = runTest {
        seed(expense(1, 4000, d(10)), expense(2, 4000, d(24)), expense(3, 4000, d(26)))
        val vm = newViewModel(SavedStateHandle(mapOf("fromGranularity" to "WEEK", "fromEndDate" to "2026-11-28")))
        started(vm)
        assertThat(success(vm).historyState.selected?.start).isEqualTo(d(23))
    }

    @Test
    fun `sunday today with sunday-start week end clamps into current week`() = runTest {
        clock.current = Instant.parse("2026-11-29T10:00:00Z")
        seed(expense(1, 4000, d(10)), expense(2, 4000, d(24)), expense(3, 4000, d(29)))
        val vm = newViewModel(SavedStateHandle(mapOf("fromGranularity" to "WEEK", "fromEndDate" to "2026-12-05")))
        started(vm)
        assertThat(success(vm).historyState.selected?.start).isEqualTo(d(23))
    }

    @Test
    fun `unknown date falls back to newest`() = runTest {
        seed(expense(1, 4000, d(24)))
        val vm = newViewModel(SavedStateHandle(mapOf("fromGranularity" to "DAY", "fromEndDate" to "2025-01-01")))
        started(vm)
        assertThat(success(vm).historyState.selected?.start).isEqualTo(d(26))
    }

    @Test
    fun `saved selection wins over navigation arguments`() = runTest {
        seed(expense(1, 4000, d(10)), expense(2, 4000, d(24)))
        val vm = newViewModel(
            SavedStateHandle(
                mapOf("fromGranularity" to "WEEK", "fromEndDate" to "2026-11-24", "granularity" to "MONTH")
            )
        )
        started(vm)
        val state = success(vm)
        assertThat(state.historyState.granularity).isEqualTo(Granularity.MONTH)
        assertThat(state.historyState.selected?.start).isEqualTo(d(1))

        val vm2 = newViewModel(
            SavedStateHandle(
                mapOf(
                    "fromGranularity" to "WEEK",
                    "fromEndDate" to "2026-11-24",
                    "selected_start" to d(9).toEpochDay()
                )
            )
        )
        started(vm2)
        val state2 = success(vm2)
        assertThat(state2.historyState.granularity).isEqualTo(Granularity.WEEK)
        assertThat(state2.historyState.selected?.start).isEqualTo(d(9))
    }

    @Test
    fun `no arguments opens on day and newest`() = runTest {
        seed(expense(1, 4000, d(24)))
        val vm = newViewModel()
        started(vm)
        val state = success(vm)
        assertThat(state.historyState.granularity).isEqualTo(Granularity.DAY)
        assertThat(state.historyState.selected?.start).isEqualTo(d(26))
    }

    @Test
    fun `profile read error shows error state`() = runTest {
        seed(expense(1, 4000, d(26)))
        val vm = newViewModel()
        categoryRepo.shouldThrow = true
        started(vm)
        runCurrent()
        assertThat(vm.uiState.value).isInstanceOf(UiState.Error::class.java)
    }
}
