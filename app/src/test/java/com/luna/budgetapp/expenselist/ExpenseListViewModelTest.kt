package com.luna.budgetapp.expenselist

import com.luna.budgetapp.domain.usecase.expense.ObserveExpenseSummaryUseCase
import com.luna.budgetapp.domain.usecase.expense.ObserveDailyTotalsInRangeUseCase
import com.luna.budgetapp.domain.usecase.expense.ObserveCategoryTotalsMatchingUseCase
import androidx.lifecycle.SavedStateHandle
import com.google.common.truth.Truth.assertThat
import com.luna.budgetapp.MainDispatcherRule
import com.luna.budgetapp.domain.model.Category
import com.luna.budgetapp.domain.model.CategoryFilter
import com.luna.budgetapp.domain.usecase.expense.GetPagingExpensesByDateRangeUseCase
import com.luna.budgetapp.domain.model.DateFilter
import com.luna.budgetapp.domain.model.Expense
import com.luna.budgetapp.domain.repository.FakeCategoryRepository
import com.luna.budgetapp.domain.repository.FakeExpensePresetRepository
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
import com.luna.budgetapp.domain.usecase.expense.AddExpenseUseCase
import com.luna.budgetapp.domain.usecase.expense.DeleteExpenseUseCase
import com.luna.budgetapp.domain.usecase.expense.DeleteLatestExpenseUseCase
import com.luna.budgetapp.domain.usecase.expense.EditExpenseUseCase
import com.luna.budgetapp.domain.usecase.expense.GetTotalAmountByDateRangeUseCase
import com.luna.budgetapp.domain.usecase.settings.GetActiveCategoryProfileUseCase
import com.luna.budgetapp.domain.usecase.settings.SetActiveCategoryProfileUseCase
import com.luna.budgetapp.presentation.screen.expenselist.DialogState
import com.luna.budgetapp.presentation.screen.expenselist.Event
import com.luna.budgetapp.presentation.screen.expenselist.ExpenseListViewModel
import com.luna.budgetapp.presentation.screen.expenselist.UiState
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ExpenseListViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private lateinit var fakeExpenseRepo: FakeExpenseRepository
    private lateinit var fakeSettingsRepo: FakeSettingsRepository
    private lateinit var fakeCategoryRepo: FakeCategoryRepository
    private lateinit var viewModel: ExpenseListViewModel
    private lateinit var expenseUseCases: ExpenseUseCases
    private lateinit var profileUseCases: ProfileUseCases

    val dummyExpense = Expense(
        id = 1L,
        amount = 1000L,
        category = Category.FOOD,
        type = "Lunch",
    )

    @Before
    fun setup() = runTest {
        fakeExpenseRepo = FakeExpenseRepository()
        fakeSettingsRepo = FakeSettingsRepository()
        fakeCategoryRepo = FakeCategoryRepository()

        expenseUseCases = ExpenseUseCases(
            addExpense = AddExpenseUseCase(fakeExpenseRepo),
            deleteExpense = DeleteExpenseUseCase(fakeExpenseRepo),
            deleteLatestExpense = DeleteLatestExpenseUseCase(fakeExpenseRepo),
            getAllExpenses = mockk(),
            getExpensesByCategory = mockk(),
            getExpensesByDateRange = mockk(),
            getTotalAmountByDateRange = GetTotalAmountByDateRangeUseCase(fakeExpenseRepo),
            getCategoryTotalsByDateRange = mockk(relaxed = true) {
                io.mockk.coEvery { this@mockk.invoke(any(), any(), any()) } returns flowOf(emptyList())
            },
            getPagingExpensesByDateRange = mockk(relaxed = true),
            getExpensesByType = mockk(),
            observeSpendingHistory = mockk(),
            observeAllDailyTotals = mockk(),
            observeExpenseSummary = ObserveExpenseSummaryUseCase(fakeExpenseRepo),
            observeDailyTotalsInRange = ObserveDailyTotalsInRangeUseCase(fakeExpenseRepo),
            observeCategoryTotalsMatching = ObserveCategoryTotalsMatchingUseCase(fakeExpenseRepo),
            editExpense = EditExpenseUseCase(fakeExpenseRepo),
        )
        profileUseCases = ProfileUseCases(
            getCategoryProfile = GetCategoryProfileUseCase(fakeCategoryRepo),
            getCategoryProfiles = GetCategoryProfilesUseCase(fakeCategoryRepo),
            saveCategoryProfile = SaveCategoryProfileUseCase(fakeCategoryRepo),
            deleteCategoryProfile = DeleteCategoryProfileUseCase(fakeCategoryRepo),
            initializeCategoryProfile = InitializeCategoryProfileUseCase(fakeCategoryRepo),
            getActiveCategoryProfile = GetActiveCategoryProfileUseCase(fakeSettingsRepo),
            setActiveCategoryProfile = SetActiveCategoryProfileUseCase(fakeSettingsRepo),
            observeCategoryProfileState = ObserveCategoryProfileStateUseCase(
                GetActiveCategoryProfileUseCase(fakeSettingsRepo),
                GetCategoryProfileUseCase(fakeCategoryRepo),
                GetCategoryProfilesUseCase(fakeCategoryRepo)
            ),
        )

        fakeCategoryRepo.initializeIfNeeded()
        fakeSettingsRepo.setActiveProfile("All")
        viewModel = ExpenseListViewModel(
            SavedStateHandle(),
            expenseUseCases,
            profileUseCases
        )

        advanceUntilIdle()
    }

    @Test
    fun `expense list is empty by default`() = runTest {
        val job = launch { viewModel.uiState.collect {} }
        advanceUntilIdle()
        val state = viewModel.uiState.value as UiState.Success
        assertThat(state.expensesState.totalAmount).isEqualTo(0L)
        job.cancel()
    }

    @Test
    fun `uiState becomes Error when the expense flow throws`() = runTest {
        fakeExpenseRepo.shouldThrow = true
        val job = launch { viewModel.uiState.collect {} }
        advanceUntilIdle()
        assertThat(viewModel.uiState.value).isInstanceOf(UiState.Error::class.java)
        job.cancel()
    }

    @Test
    fun `Retry after the fault clears restores Success`() = runTest {
        fakeExpenseRepo.shouldThrow = true
        val job = launch { viewModel.uiState.collect {} }
        advanceUntilIdle()
        assertThat(viewModel.uiState.value).isInstanceOf(UiState.Error::class.java)

        fakeExpenseRepo.shouldThrow = false
        viewModel.onEvent(Event.Retry)
        advanceUntilIdle()

        assertThat(viewModel.uiState.value).isInstanceOf(UiState.Success::class.java)
        job.cancel()
    }

    @Test
    fun `adding an expense updates the total amount`() = runTest {
        val job = launch {
            viewModel.uiState.collect {}
        }

        fakeExpenseRepo.addExpense(dummyExpense)
        advanceUntilIdle()

        val state = viewModel.uiState.value as UiState.Success
        assertThat(state.expensesState.totalAmount).isEqualTo(dummyExpense.amount)

        job.cancel()
    }

    @Test
    fun `deleting an expense by its id deletes it`() = runTest {
        val job = launch {
            viewModel.uiState.collect {}
        }

        fakeExpenseRepo.addExpense(dummyExpense)
        advanceUntilIdle()
        var state = viewModel.uiState.value as UiState.Success
        assertThat(state.expensesState.totalAmount).isEqualTo(dummyExpense.amount)

        viewModel.onEvent(Event.DeleteExpense(dummyExpense.id!!))
        advanceUntilIdle()

        state = viewModel.uiState.value as UiState.Success
        assertThat(state.expensesState.totalAmount).isEqualTo(0L)

        job.cancel()
    }

    @Test
    fun `invoking long press on an expense opens the delete confirmation dialog`() = runTest {
        val job = launch {
            viewModel.uiState.collect {}
        }

        fakeExpenseRepo.addExpense(dummyExpense)
        advanceUntilIdle()

        viewModel.onEvent(Event.ShowDeleteConfirmationDialog(dummyExpense.id!!))
        advanceUntilIdle()

        val state = viewModel.uiState.value as UiState.Success
        assertThat(state.dialogState).isInstanceOf(DialogState.ConfirmDeleteExpense::class.java)

        job.cancel()
    }

    private val d26 = java.time.LocalDate.of(2026, 11, 26)
    private val d25 = java.time.LocalDate.of(2026, 11, 25)

    private suspend fun seedRangeFixture() {
        fakeExpenseRepo.addExpense(Expense(amount = 25_000L, category = Category.FOOD, type = "Lunch", date = java.time.LocalDateTime.of(2026, 11, 26, 12, 30)))
        fakeExpenseRepo.addExpense(Expense(amount = 14_000L, category = Category.BEVERAGE, type = "Coffee", date = java.time.LocalDateTime.of(2026, 11, 26, 8, 15)))
        fakeExpenseRepo.addExpense(Expense(amount = 6_000L, category = Category.COMMUTE, type = "Jeepney", date = java.time.LocalDateTime.of(2026, 11, 25, 18, 5)))
        fakeExpenseRepo.addExpense(Expense(amount = 19_000L, category = Category.FOOD, type = "Lunch", date = java.time.LocalDateTime.of(2026, 11, 25, 12, 10)))
    }

    private fun selectFixtureRange() {
        val zone = java.time.ZoneId.systemDefault()
        viewModel.onEvent(
            Event.SelectDateRange(
                DateFilter.Custom(
                    d25.atStartOfDay(zone).toInstant().toEpochMilli(),
                    d26.atStartOfDay(zone).toInstant().toEpochMilli()
                )
            )
        )
    }

    @Test
    fun `summary follows categories and search query`() = runTest {
        seedRangeFixture()
        val job = launch { viewModel.uiState.collect {} }
        runCurrent()
        selectFixtureRange()
        runCurrent()
        var state = viewModel.uiState.value as UiState.Success
        assertThat(state.expensesState.count).isEqualTo(4)
        assertThat(state.expensesState.totalAmount).isEqualTo(64_000L)

        viewModel.onEvent(Event.SearchQueryChanged("lunch"))
        advanceTimeBy(301)
        runCurrent()
        state = viewModel.uiState.value as UiState.Success
        assertThat(state.expensesState.count).isEqualTo(2)
        assertThat(state.expensesState.totalAmount).isEqualTo(44_000L)
        job.cancel()
    }

    @Test
    fun `toggle chip under All applies Custom with only that category`() = runTest {
        seedRangeFixture()
        val job = launch { viewModel.uiState.collect {} }
        runCurrent()
        selectFixtureRange()
        runCurrent()

        viewModel.onEvent(Event.ToggleCategoryChip(Category.FOOD))
        runCurrent()

        val state = viewModel.uiState.value as UiState.Success
        assertThat(state.categoryProfileState.activeProfile).isEqualTo("Custom")
        assertThat(state.categoryProfileState.selectedCategoryMap.filterValues { it }.keys)
            .containsExactly(Category.FOOD)
        assertThat(state.categoryChips.first { it.category == Category.FOOD }.selected).isTrue()
        assertThat(state.expensesState.totalAmount).isEqualTo(44_000L)
        job.cancel()
    }

    @Test
    fun `removing last chip returns to All`() = runTest {
        seedRangeFixture()
        val job = launch { viewModel.uiState.collect {} }
        runCurrent()
        selectFixtureRange()
        viewModel.onEvent(Event.ToggleCategoryChip(Category.FOOD))
        runCurrent()
        viewModel.onEvent(Event.ToggleCategoryChip(Category.FOOD))
        runCurrent()

        val state = viewModel.uiState.value as UiState.Success
        assertThat(state.categoryProfileState.activeProfile).isEqualTo("All")
        assertThat(state.categoryChips.none { it.selected }).isTrue()
        val stored = fakeCategoryRepo.getProfile("Custom").first().filter { it.isActive }.map { it.category }
        assertThat(stored).containsExactly(Category.FOOD)
        job.cancel()
    }

    @Test
    fun `quick successive chip taps accumulate`() = runTest {
        fakeCategoryRepo.saveDelayMs = 100
        val job = launch { viewModel.uiState.collect {} }
        runCurrent()
        viewModel.onEvent(Event.ToggleCategoryChip(Category.FOOD))
        viewModel.onEvent(Event.ToggleCategoryChip(Category.BEVERAGE))
        advanceTimeBy(500)
        runCurrent()

        val state = viewModel.uiState.value as UiState.Success
        assertThat(state.categoryProfileState.activeProfile).isEqualTo("Custom")
        assertThat(state.categoryProfileState.selectedCategoryMap.filterValues { it }.keys)
            .containsExactly(Category.FOOD, Category.BEVERAGE)
        job.cancel()
    }

    @Test
    fun `chips use totals that ignore the category filter`() = runTest {
        seedRangeFixture()
        val job = launch { viewModel.uiState.collect {} }
        runCurrent()
        selectFixtureRange()
        viewModel.onEvent(Event.ToggleCategoryChip(Category.FOOD))
        runCurrent()

        val state = viewModel.uiState.value as UiState.Success
        assertThat(state.categoryChips.map { it.category })
            .containsAtLeast(Category.FOOD, Category.BEVERAGE, Category.COMMUTE)
        assertThat(state.categoryChips.first { it.category == Category.BEVERAGE }.total).isEqualTo(14_000L)
        job.cancel()
    }

    @Test
    fun `day totals follow filters`() = runTest {
        seedRangeFixture()
        val job = launch { viewModel.uiState.collect {} }
        runCurrent()
        selectFixtureRange()
        runCurrent()
        assertThat((viewModel.uiState.value as UiState.Success).dayTotals)
            .containsExactly(d26, 39_000L, d25, 25_000L)

        viewModel.onEvent(Event.ToggleCategoryChip(Category.FOOD))
        runCurrent()
        assertThat((viewModel.uiState.value as UiState.Success).dayTotals)
            .containsExactly(d26, 25_000L, d25, 19_000L)
        job.cancel()
    }

    @Test
    fun `applying category filter updates active profile and exposes the full category map in ui state`() = runTest {
        val job = launch {
            viewModel.uiState.collect {}
        }
        runCurrent()

        val customFilters = mapOf(Category.FOOD to true, Category.BEVERAGE to false)
        viewModel.onEvent(Event.ApplyCategoryFilters("Custom", customFilters))
        advanceUntilIdle()

        val state = viewModel.uiState.value as UiState.Success
        assertThat(state.categoryProfileState.activeProfile).isEqualTo("Custom")
        assertThat(state.categoryProfileState.selectedCategoryMap.keys)
            .containsAtLeastElementsIn(Category.entries)

        job.cancel()
    }

    private suspend fun saveWorkProfile() {
        fakeCategoryRepo.saveProfile(
            Category.entries.map {
                com.luna.budgetapp.domain.model.CategoryFilter("Work", it, it == Category.FOOD)
            }
        )
    }

    private suspend fun saveHomeProfile() {
        fakeCategoryRepo.saveProfile(
            Category.entries.map {
                com.luna.budgetapp.domain.model.CategoryFilter("Home", it, it == Category.HOUSE)
            }
        )
    }

    @Test
    fun `previewing a profile exposes its map and keeps the active profile`() = runTest {
        saveWorkProfile()
        val job = launch { viewModel.uiState.collect {} }
        runCurrent()

        viewModel.onEvent(Event.PreviewCategoryProfile("Work"))
        runCurrent()

        val state = viewModel.uiState.value as UiState.Success
        assertThat(state.categoryPreview?.profileName).isEqualTo("Work")
        assertThat(state.categoryPreview?.categoryMap?.get(Category.FOOD)).isTrue()
        assertThat(state.categoryPreview?.categoryMap?.get(Category.BEVERAGE)).isFalse()
        assertThat(state.categoryProfileState.activeProfile).isEqualTo("All")
        assertThat(state.categoryProfileState.selectedCategoryMap.values.all { it }).isTrue()

        job.cancel()
    }

    @Test
    fun `applying after a preview activates the previewed profile and clears the preview`() = runTest {
        saveWorkProfile()
        val job = launch { viewModel.uiState.collect {} }
        runCurrent()

        viewModel.onEvent(Event.PreviewCategoryProfile("Work"))
        runCurrent()
        val previewMap = (viewModel.uiState.value as UiState.Success).categoryPreview!!.categoryMap
        viewModel.onEvent(Event.ApplyCategoryFilters("Work", previewMap))
        runCurrent()

        val state = viewModel.uiState.value as UiState.Success
        assertThat(state.categoryProfileState.activeProfile).isEqualTo("Work")
        assertThat(state.categoryPreview).isNull()

        job.cancel()
    }

    @Test
    fun `clearing the preview leaves the active profile unchanged`() = runTest {
        saveWorkProfile()
        val job = launch { viewModel.uiState.collect {} }
        runCurrent()

        viewModel.onEvent(Event.PreviewCategoryProfile("Work"))
        runCurrent()
        viewModel.onEvent(Event.ClearCategoryPreview)
        runCurrent()

        val state = viewModel.uiState.value as UiState.Success
        assertThat(state.categoryPreview).isNull()
        assertThat(state.categoryProfileState.activeProfile).isEqualTo("All")

        job.cancel()
    }

    @Test
    fun `selecting a custom date range updates the date filter`() = runTest {
        val job = launch {
            viewModel.uiState.collect {}
        }
        runCurrent()

        val custom = DateFilter.Custom(start = 1_000L, end = 2_000L)
        viewModel.onEvent(Event.SelectDateRange(custom))
        advanceUntilIdle()

        val state = viewModel.uiState.value as UiState.Success
        assertThat(state.dateState.dateFilter).isEqualTo(custom)

        job.cancel()
    }

    @Test
    fun `search query and date filter are restored from saved state`() = runTest {
        val vm = ExpenseListViewModel(
            SavedStateHandle(mapOf("search_query" to "coffee", "date_filter" to "Monthly")),
            expenseUseCases,
            profileUseCases
        )
        assertThat(vm.searchQuery.value).isEqualTo("coffee")
        val job = launch { vm.uiState.collect {} }
        runCurrent()
        assertThat((vm.uiState.value as UiState.Success).dateState.dateFilter).isEqualTo(DateFilter.Monthly)
        job.cancel()
    }

    @Test
    fun `fresh install profile Default with all categories true shows no chip selected and first tap selects only that category`() = runTest {
        seedRangeFixture()
        fakeSettingsRepo.setActiveProfile("Default")
        val job = launch { viewModel.uiState.collect {} }
        runCurrent()
        selectFixtureRange()
        runCurrent()
        var state = viewModel.uiState.value as UiState.Success
        assertThat(state.categoryChips.none { it.selected }).isTrue()

        viewModel.onEvent(Event.ToggleCategoryChip(Category.FOOD))
        runCurrent()

        state = viewModel.uiState.value as UiState.Success
        assertThat(state.categoryProfileState.selectedCategoryMap.filterValues { it }.keys)
            .containsExactly(Category.FOOD)
        assertThat(state.expensesState.totalAmount).isEqualTo(44_000L)
        job.cancel()
    }

    @Test
    fun `paging uses the real profile categories on first load`() = runTest {
        seedRangeFixture()
        fakeCategoryRepo.saveProfile(
            Category.entries.map { CategoryFilter(profileName = "Custom", category = it, isActive = it == Category.FOOD) }
        )
        fakeSettingsRepo.setActiveProfile("Custom")
        val requested = mutableListOf<List<String>?>()
        val pagingUseCase = mockk<GetPagingExpensesByDateRangeUseCase>()
        io.mockk.every { pagingUseCase.invoke(any(), any(), any(), any()) } answers {
            requested += firstArg<List<String>?>()
            flowOf(androidx.paging.PagingData.empty())
        }
        val vm = ExpenseListViewModel(
            SavedStateHandle(),
            expenseUseCases.copy(getPagingExpensesByDateRange = pagingUseCase),
            profileUseCases
        )
        val job = launch { vm.expensesPagingFlow.collect {} }
        runCurrent()

        // Never a page for the placeholder (empty/all-category) profile: only the real one.
        assertThat(requested).isNotEmpty()
        assertThat(requested.distinct()).containsExactly(listOf("FOOD"))
        job.cancel()
    }

    @Test
    fun `Retry right after a profile read error restarts paging`() = runTest {
        val requested = mutableListOf<List<String>?>()
        val vm = viewModelRecordingPaging(requested)
        fakeCategoryRepo.shouldThrow = true
        var pages = 0
        val stateJob = launch { vm.uiState.collect {} }
        val pagingJob = launch { vm.expensesPagingFlow.collect { pages++ } }
        runCurrent()
        assertThat(vm.uiState.value).isInstanceOf(UiState.Error::class.java)
        assertThat(requested).isEmpty()

        // No virtual time passes: well inside any sharing timeout.
        fakeCategoryRepo.shouldThrow = false
        vm.onEvent(Event.Retry)
        runCurrent()

        assertThat(vm.uiState.value).isInstanceOf(UiState.Success::class.java)
        assertThat(requested).hasSize(1)
        assertThat(pages).isEqualTo(1)
        stateJob.cancel()
        pagingJob.cancel()
    }

    @Test
    fun `profile read error in the paging flow is not left uncaught`() = runTest {
        // runTest fails on an exception that escapes viewModelScope (a crash in the app).
        val vm = viewModelRecordingPaging(mutableListOf())
        fakeCategoryRepo.shouldThrow = true
        val job = launch { vm.expensesPagingFlow.collect {} }
        runCurrent()
        job.cancel()
    }

    @Test
    fun `editing an inactive profile does not restart paging`() = runTest {
        val other = Category.entries.map { CategoryFilter(profileName = "Work", category = it, isActive = true) }
        fakeCategoryRepo.saveProfile(other)
        val requested = mutableListOf<List<String>?>()
        val vm = viewModelRecordingPaging(requested)
        val job = launch { vm.expensesPagingFlow.collect {} }
        runCurrent()
        assertThat(requested).hasSize(1)

        // Re-emits the active profile unchanged, as a Room table invalidation does.
        fakeCategoryRepo.saveProfile(other.map { it.copy(isActive = false) })
        runCurrent()

        assertThat(requested).hasSize(1)
        job.cancel()
    }

    @Test
    fun `profile read error on a chip tap changes nothing and the next tap still works`() = runTest {
        // runTest fails on an exception that escapes viewModelScope (a crash in the app).
        val job = launch { viewModel.uiState.collect {} }
        runCurrent()

        fakeCategoryRepo.shouldThrow = true
        viewModel.onEvent(Event.ToggleCategoryChip(Category.FOOD))
        runCurrent()

        var state = viewModel.uiState.value as UiState.Success
        assertThat(state.categoryProfileState.activeProfile).isEqualTo("All")
        assertThat(fakeSettingsRepo.activeProfileFlow.first()).isEqualTo("All")

        // The chip lock was released, so a later tap is applied.
        fakeCategoryRepo.shouldThrow = false
        viewModel.onEvent(Event.ToggleCategoryChip(Category.BEVERAGE))
        runCurrent()

        state = viewModel.uiState.value as UiState.Success
        assertThat(state.categoryProfileState.activeProfile).isEqualTo("Custom")
        assertThat(state.categoryProfileState.selectedCategoryMap.filterValues { it }.keys)
            .containsExactly(Category.BEVERAGE)
        job.cancel()
    }

    @Test
    fun `profile read error on a preview shows no preview and keeps the screen`() = runTest {
        saveWorkProfile()
        val job = launch { viewModel.uiState.collect {} }
        runCurrent()

        fakeCategoryRepo.shouldThrow = true
        viewModel.onEvent(Event.PreviewCategoryProfile("Work"))
        runCurrent()

        val state = viewModel.uiState.value as UiState.Success
        assertThat(state.categoryPreview).isNull()
        assertThat(state.categoryProfileState.activeProfile).isEqualTo("All")
        job.cancel()
    }

    private val workMap get() = Category.entries.associateWith { it == Category.FOOD }

    private fun TestScope.collectUi() = launch { viewModel.uiState.collect {} }

    private fun success() = viewModel.uiState.value as UiState.Success

    @Test
    fun `deleting a non-active profile removes it and keeps the active one`() = runTest {
        saveWorkProfile()
        saveHomeProfile()
        val job = collectUi()
        runCurrent()
        viewModel.onEvent(
            Event.ApplyCategoryFilters("Home", Category.entries.associateWith { it == Category.HOUSE })
        )
        advanceUntilIdle()
        assertThat(success().categoryProfileState.activeProfile).isEqualTo("Home")

        viewModel.onEvent(Event.DeleteCategoryProfile("Work"))
        advanceUntilIdle()

        assertThat(success().categoryProfileState.profileList).doesNotContain("Work")
        assertThat(success().categoryProfileState.activeProfile).isEqualTo("Home")
        job.cancel()
    }

    @Test
    fun `deleting the active profile switches to All`() = runTest {
        saveWorkProfile()
        val job = collectUi()
        runCurrent()
        viewModel.onEvent(Event.ApplyCategoryFilters("Work", workMap))
        advanceUntilIdle()
        assertThat(success().categoryProfileState.activeProfile).isEqualTo("Work")

        viewModel.onEvent(Event.DeleteCategoryProfile("Work"))
        advanceUntilIdle()

        val state = success().categoryProfileState
        assertThat(state.activeProfile).isEqualTo("All")
        assertThat(state.profileList).doesNotContain("Work")
        assertThat(state.selectedCategoryMap.values.all { it }).isTrue()
        job.cancel()
    }

    @Test
    fun `deleting the previewed profile clears the preview`() = runTest {
        saveWorkProfile()
        val job = collectUi()
        runCurrent()
        viewModel.onEvent(Event.PreviewCategoryProfile("Work"))
        runCurrent()
        assertThat(success().categoryPreview).isNotNull()

        viewModel.onEvent(Event.ShowDeleteProfileDialog("Work"))
        runCurrent()
        assertThat(success().dialogState).isEqualTo(DialogState.ConfirmDeleteProfile("Work"))
        viewModel.onEvent(Event.DeleteCategoryProfile("Work"))
        advanceUntilIdle()

        assertThat(success().dialogState).isNull()
        assertThat(success().categoryPreview).isNull()
        assertThat(success().categoryProfileState.activeProfile).isEqualTo("All")
        job.cancel()
    }

    @Test
    fun `delete and update of All or Custom are ignored`() = runTest {
        val job = collectUi()
        runCurrent()

        viewModel.onEvent(Event.DeleteCategoryProfile("All"))
        viewModel.onEvent(Event.DeleteCategoryProfile("Custom"))
        viewModel.onEvent(Event.UpdateCategoryProfile("All", Category.entries.associateWith { false }))
        viewModel.onEvent(Event.ShowDeleteProfileDialog("All"))
        advanceUntilIdle()

        val state = success()
        assertThat(state.categoryProfileState.profileList).contains("All")
        assertThat(state.categoryProfileState.selectedCategoryMap.values.all { it }).isTrue()
        assertThat(state.dialogState).isNull()
        job.cancel()
    }

    @Test
    fun `show delete profile dialog sets the confirmation state`() = runTest {
        saveWorkProfile()
        val job = collectUi()
        runCurrent()

        viewModel.onEvent(Event.ShowDeleteProfileDialog("Work"))
        runCurrent()

        assertThat(success().dialogState).isEqualTo(DialogState.ConfirmDeleteProfile("Work"))
        job.cancel()
    }

    @Test
    fun `updating the active profile changes the filter and keeps its name`() = runTest {
        saveWorkProfile()
        val job = collectUi()
        runCurrent()
        viewModel.onEvent(Event.ApplyCategoryFilters("Work", workMap))
        advanceUntilIdle()
        viewModel.onEvent(Event.PreviewCategoryProfile("Work"))
        runCurrent()
        assertThat(success().categoryPreview).isNotNull()

        viewModel.onEvent(Event.UpdateCategoryProfile("Work", workMap + (Category.BEVERAGE to true)))
        advanceUntilIdle()

        assertThat(success().categoryPreview).isNull()
        val state = success().categoryProfileState
        assertThat(state.activeProfile).isEqualTo("Work")
        assertThat(state.selectedCategoryMap[Category.BEVERAGE]).isTrue()
        job.cancel()
    }

    @Test
    fun `updating a non-active profile leaves the active one`() = runTest {
        saveWorkProfile()
        val job = collectUi()
        runCurrent()

        viewModel.onEvent(Event.UpdateCategoryProfile("Work", workMap + (Category.BEVERAGE to true)))
        advanceUntilIdle()

        assertThat(success().categoryProfileState.activeProfile).isEqualTo("All")
        val saved = fakeCategoryRepo.getProfile("Work").first()
        assertThat(saved.first { it.category == Category.BEVERAGE }.isActive).isTrue()
        job.cancel()
    }

    @Test
    fun `save as new trims the name and refuses a taken one`() = runTest {
        val job = collectUi()
        runCurrent()

        viewModel.onEvent(Event.SaveCategoryProfile("  Weekends ", workMap))
        advanceUntilIdle()
        assertThat(success().categoryProfileState.profileList).contains("Weekends")

        saveWorkProfile()
        viewModel.onEvent(Event.SaveCategoryProfile("work", workMap + (Category.FOOD to false)))
        advanceUntilIdle()

        val work = fakeCategoryRepo.getProfile("Work").first()
        assertThat(work.first { it.category == Category.FOOD }.isActive).isTrue()
        assertThat(success().categoryProfileState.profileList).doesNotContain("work")
        job.cancel()
    }

    /** A ViewModel whose paging source records the categories of every restart. */
    private fun viewModelRecordingPaging(requested: MutableList<List<String>?>): ExpenseListViewModel {
        val pagingUseCase = mockk<GetPagingExpensesByDateRangeUseCase>()
        io.mockk.every { pagingUseCase.invoke(any(), any(), any(), any()) } answers {
            requested += firstArg<List<String>?>()
            flowOf(androidx.paging.PagingData.empty())
        }
        return ExpenseListViewModel(
            SavedStateHandle(),
            expenseUseCases.copy(getPagingExpensesByDateRange = pagingUseCase),
            profileUseCases
        )
    }
}
