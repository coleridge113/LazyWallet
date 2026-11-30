package com.luna.budgetapp.presentation.screen.analysis

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.luna.budgetapp.domain.model.Category
import com.luna.budgetapp.domain.model.Granularity
import com.luna.budgetapp.domain.model.SpendingHistory
import com.luna.budgetapp.domain.usecase.ExpenseUseCases
import com.luna.budgetapp.domain.usecase.ProfileUseCases
import com.luna.budgetapp.domain.utils.change
import com.luna.budgetapp.domain.utils.periodStart
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import com.luna.budgetapp.presentation.screen.analysis.model.buildDonut
import com.luna.budgetapp.presentation.screen.analysis.model.groupByDay
import java.time.LocalDate
import java.time.LocalTime

private const val KEY_GRANULARITY = "granularity"
private const val KEY_SELECTED_START = "selected_start"
private const val KEY_DONUT_CATEGORY = "donut_category"
private const val KEY_TARGET_DATE = "target_date"
private const val ARG_FROM_GRANULARITY = "fromGranularity"
private const val ARG_FROM_END_DATE = "fromEndDate"

@OptIn(ExperimentalCoroutinesApi::class)
class AnalysisViewModel(
    private val savedStateHandle: SavedStateHandle,
    private val expenseUseCases: ExpenseUseCases,
    private val profileUseCases: ProfileUseCases
) : ViewModel() {

    /** Entry arguments from Expenses apply only on a fresh start, before any granularity has been saved. */
    private val _hasEntryArgs = !savedStateHandle.contains(KEY_GRANULARITY)

    private val _granularity = MutableStateFlow(
        (if (_hasEntryArgs) savedStateHandle.get<String>(ARG_FROM_GRANULARITY) else savedStateHandle.get<String>(KEY_GRANULARITY))
            ?.let { name -> Granularity.entries.firstOrNull { it.name == name } }
            ?: Granularity.DAY
    )

    /** Date the entry arguments point at; used while no period has been picked. Survives process death. */
    private val _targetDate = MutableStateFlow<LocalDate?>(
        if (_hasEntryArgs) {
            savedStateHandle.get<String>(ARG_FROM_END_DATE)
                ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
                ?.also { savedStateHandle[KEY_TARGET_DATE] = it.toEpochDay() }
        } else {
            savedStateHandle.get<Long>(KEY_TARGET_DATE)?.let { LocalDate.ofEpochDay(it) }
        }
    )

    private val _donutCategory = MutableStateFlow(
        savedStateHandle.get<String>(KEY_DONUT_CATEGORY)
            ?.let { name -> Category.entries.firstOrNull { it.name == name } }
    )

    /** Null means "the current (newest) period". A restored value is snapped to its period start. */
    private val _selectedStart = MutableStateFlow(
        savedStateHandle.get<Long>(KEY_SELECTED_START)
            ?.let { LocalDate.ofEpochDay(it).periodStart(_granularity.value) }
    )

    /** Bumped by [Event.Retry]; each bump restarts the load pipeline. */
    private val _retryTrigger = MutableStateFlow(0)

    private val _categoryProfileState = profileUseCases.observeCategoryProfileState()
        .map { snapshot ->
            CategoryProfileState(
                profileList = snapshot.profileList,
                activeProfile = snapshot.activeProfile,
                selectedCategoryMap = snapshot.categoryMap
            )
        }

    private val _history: Flow<Pair<Granularity, SpendingHistory>> = combine(
        _granularity,
        _categoryProfileState.map { it.activeCategories }.distinctUntilChanged()
    ) { granularity, categories -> granularity to categories }
        .flatMapLatest { (granularity, categories) ->
            expenseUseCases.observeSpendingHistory(categories, granularity)
                .map { granularity to it }
        }

    private val _historyState: Flow<HistoryState> = combine(
        _history, _selectedStart, _targetDate
    ) { (granularity, history), start, target ->
        val periods = history.periods
        val wanted = if (start != null) {
            periods.indexOfFirst { it.start == start }
        } else if (target != null) {
            val day = minOf(target, history.today)
            periods.indexOfFirst { day >= it.start && day <= it.end }
        } else {
            -1
        }
        val index = wanted.takeIf { it >= 0 } ?: periods.lastIndex
        val selected = periods.getOrNull(index)
        HistoryState(
            granularity = granularity,
            periods = periods,
            selected = selected,
            change = selected?.takeIf { index > 0 }?.let { change(it, periods[index - 1]) },
            today = history.today
        )
    }

    private val _successState = combine(
        _historyState, _categoryProfileState, _donutCategory
    ) { historyState, profileState, donutCategory ->
        Triple(historyState, profileState, donutCategory)
    }.flatMapLatest { (historyState, profileState, donutCategory) ->
        val selected = historyState.selected
        val expenses = if (selected == null) {
            flowOf(emptyList())
        } else {
            expenseUseCases.getExpensesByDateRange(
                categories = profileState.activeCategories,
                start = selected.start.atStartOfDay(),
                end = selected.end.atTime(LocalTime.MAX)
            )
        }
        expenses.map { list ->
            UiState.Success(
                historyState = historyState,
                expensesState = ExpensesState(filteredExpenses = list),
                categoryProfileState = profileState,
                donutState = buildDonut(list, donutCategory),
                dayGroups = groupByDay(list, donutCategory)
            )
        }
    }

    init {
        viewModelScope.launch {
            _categoryProfileState.collect { profile ->
                val selected = _donutCategory.value
                if (selected != null && selected.name !in profile.activeCategories) setDonutCategory(null)
            }
        }
    }

    val uiState: StateFlow<UiState> = _retryTrigger
        .flatMapLatest {
            _successState
                .map<UiState.Success, UiState> { it }
                .catch { e ->
                    if (e is CancellationException) throw e
                    emit(UiState.Error(e.message))
                }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = UiState.Loading
        )

    fun onEvent(event: Event) {
        when (event) {
            Event.Retry -> _retryTrigger.update { it + 1 }
            is Event.SelectGranularity -> selectGranularity(event.granularity)
            is Event.SelectPeriod -> setSelectedStart(event.start)
            is Event.ToggleDonutCategory ->
                setDonutCategory(event.category.takeIf { it != _donutCategory.value })
            Event.ClearDonutCategory -> setDonutCategory(null)
            is Event.SelectCategoryProfile -> setActiveCategoryProfile(event.profileName)
        }
    }

    private fun selectGranularity(granularity: Granularity) {
        savedStateHandle[KEY_GRANULARITY] = granularity.name
        savedStateHandle.remove<Long>(KEY_TARGET_DATE)
        _targetDate.value = null
        setSelectedStart(null)
        _granularity.value = granularity
    }

    private fun setSelectedStart(start: LocalDate?) {
        savedStateHandle[KEY_SELECTED_START] = start?.toEpochDay()
        _selectedStart.value = start
    }

    private fun setDonutCategory(category: Category?) {
        if (category == null) savedStateHandle.remove<String>(KEY_DONUT_CATEGORY)
        else savedStateHandle[KEY_DONUT_CATEGORY] = category.name
        _donutCategory.value = category
    }

    private fun setActiveCategoryProfile(profileName: String) {
        viewModelScope.launch {
            profileUseCases.setActiveCategoryProfile(profileName)
        }
    }
}
