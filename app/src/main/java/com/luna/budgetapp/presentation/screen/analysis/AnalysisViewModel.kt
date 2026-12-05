package com.luna.budgetapp.presentation.screen.analysis

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.luna.budgetapp.domain.model.Category
import com.luna.budgetapp.domain.model.Expense
import com.luna.budgetapp.domain.model.Granularity
import com.luna.budgetapp.domain.model.SpendingHistory
import com.luna.budgetapp.domain.usecase.ExpenseUseCases
import com.luna.budgetapp.domain.usecase.ProfileUseCases
import com.luna.budgetapp.domain.utils.change
import com.luna.budgetapp.domain.utils.periodStart
import com.luna.budgetapp.presentation.screen.analysis.model.buildDonut
import com.luna.budgetapp.presentation.screen.analysis.model.groupByDay
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime

private const val KEY_GRANULARITY = "granularity"
private const val KEY_SELECTED_START = "selected_start"
private const val KEY_DONUT_CATEGORY = "donut_category"
private const val ARG_FROM_GRANULARITY = "fromGranularity"
private const val ARG_FROM_END_DATE = "fromEndDate"

@OptIn(ExperimentalCoroutinesApi::class)
class AnalysisViewModel(
    private val savedStateHandle: SavedStateHandle,
    private val expenseUseCases: ExpenseUseCases,
    private val profileUseCases: ProfileUseCases
) : ViewModel() {

    /** Entry arguments from Expenses apply only on a fresh start, before any granularity has been saved. */
    private val isFreshStart = !savedStateHandle.contains(KEY_GRANULARITY)

    private val _granularity = MutableStateFlow(
        (if (isFreshStart) savedStateHandle.get<String>(ARG_FROM_GRANULARITY) else savedStateHandle.get<String>(KEY_GRANULARITY))
            ?.let { name -> Granularity.entries.firstOrNull { it.name == name } }
            ?: Granularity.DAY
    )

    /** Date the entry arguments point at; used while no period has been picked. The navigation arguments stay in the handle, so no extra saved key is needed. */
    private val _targetDate = MutableStateFlow<LocalDate?>(
        if (isFreshStart) {
            savedStateHandle.get<String>(ARG_FROM_END_DATE)
                ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
        } else {
            null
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

    /** Query key: the expenses reload only when the selected period or active categories change, not on donut select/clear. */
    private data class PeriodKey(val start: LocalDate?, val end: LocalDate?, val categories: List<String>)

    private fun HistoryState.periodKey(profileState: CategoryProfileState) =
        PeriodKey(selected?.start, selected?.end, profileState.activeCategories)

    private val _periodExpenses: Flow<Pair<PeriodKey, List<Expense>>> = combine(
        _historyState, _categoryProfileState
    ) { historyState, profileState -> historyState.periodKey(profileState) }
        .distinctUntilChanged()
        .flatMapLatest { key ->
            val expenses = if (key.start == null || key.end == null) {
                flowOf(emptyList())
            } else {
                expenseUseCases.getExpensesByDateRange(
                    categories = key.categories,
                    start = key.start.atStartOfDay(),
                    end = key.end.atTime(LocalTime.MAX)
                )
            }
            expenses.map { key to it }
        }

    private val _successState: Flow<UiState.Success> = combine(
        _historyState, _categoryProfileState, _periodExpenses, _donutCategory
    ) { historyState, profileState, (key, list), donutCategory ->
        // A selection the active profile no longer includes is dropped here, so no emission shows it.
        val effective = donutCategory?.takeIf { it.name in profileState.activeCategories }
        if (donutCategory != null && effective == null) setDonutCategory(null)
        // While the query for a new period/profile is still loading, skip the stale pairing.
        if (key != historyState.periodKey(profileState)) {
            null
        } else {
            UiState.Success(
                historyState = historyState,
                categoryProfileState = profileState,
                donutState = buildDonut(list, effective),
                dayGroups = groupByDay(list, effective)
            )
        }
    }.filterNotNull()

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
