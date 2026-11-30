package com.luna.budgetapp.presentation.screen.expenselist

import android.util.Log
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.paging.PagingData
import androidx.paging.cachedIn
import com.luna.budgetapp.common.Constants.ALL
import com.luna.budgetapp.common.Constants.CUSTOM
import com.luna.budgetapp.domain.model.Category
import com.luna.budgetapp.domain.model.CategoryFilter
import com.luna.budgetapp.domain.model.DateFilter
import com.luna.budgetapp.domain.model.toDateFilterFromSaved
import com.luna.budgetapp.domain.model.toSavedString
import com.luna.budgetapp.domain.model.Expense
import com.luna.budgetapp.domain.usecase.ExpenseUseCases
import com.luna.budgetapp.domain.usecase.ProfileUseCases
import com.luna.budgetapp.domain.utils.parseAmountExpression
import com.luna.budgetapp.domain.utils.toCategoryMap
import com.luna.budgetapp.presentation.screen.components.isSavedProfile
import com.luna.budgetapp.presentation.screen.components.profileNameError
import com.luna.budgetapp.presentation.screen.expenselist.model.CategoryChip
import com.luna.budgetapp.presentation.screen.expenselist.model.ExpenseListItem
import com.luna.budgetapp.presentation.screen.expenselist.model.buildCategoryChips
import com.luna.budgetapp.presentation.screen.expenselist.model.toggle
import com.luna.budgetapp.presentation.screen.expenselist.model.withDayHeaders
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import java.time.LocalDateTime

private const val TAG = "ExpenseList"
private const val KEY_SEARCH_QUERY = "search_query"
private const val KEY_DATE_FILTER = "date_filter"

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class ExpenseListViewModel(
    private val savedStateHandle: SavedStateHandle,
    private val expenseUseCases: ExpenseUseCases,
    private val profileUseCases: ProfileUseCases
) : ViewModel() {

    /** Bumped by [Event.Retry]; each bump restarts the load pipeline. */
    private val _retryTrigger = MutableStateFlow(0)
    private val _dialogState = MutableStateFlow<DialogState?>(null)
    private val _categoryPreview = MutableStateFlow<CategoryProfilePreview?>(null)
    private val _dateState = MutableStateFlow(
        DateState(
            dateFilter = savedStateHandle.get<String>(KEY_DATE_FILTER)?.toDateFilterFromSaved()
                ?: DateFilter.Daily
        )
    )
    private val _searchQuery: StateFlow<String> = savedStateHandle.getStateFlow(KEY_SEARCH_QUERY, "")
    val searchQuery: StateFlow<String> = _searchQuery
    // Cold: collected inside the uiState and paging pipelines, so Retry reads the profile again.
    private val _categoryProfileFlow = profileUseCases.observeCategoryProfileState()
        .map { snapshot ->
            CategoryProfileState(
                profileList = snapshot.profileList,
                activeProfile = snapshot.activeProfile,
                selectedCategoryMap = snapshot.categoryMap
            )
        }

    /** One debounced query shared by paging, summary, day totals and chips so all numbers agree. */
    private val _debouncedQuery: Flow<String> = flow {
        // Emit the current query at once so the first load is not held back by the debounce.
        emit(_searchQuery.value)
        emitAll(_searchQuery.debounce(300))
    }.distinctUntilChanged()

    /** Date range, active categories and query: the key every range-based number is built on. */
    private val _filters = combine(
        _dateState,
        _categoryProfileFlow,
        _debouncedQuery
    ) { dateState, categoryProfileState, query ->
        Triple(dateState, categoryProfileState, query)
    }

    private val _expensesState: Flow<ExpensesState> = _filters
        .flatMapLatest { (dateState, categoryProfileState, query) ->
            val (start, end) = dateState.dateRange
            expenseUseCases.observeExpenseSummary(
                categories = categoryProfileState.activeCategories,
                start = start,
                end = end,
                query = query
            ).map { ExpensesState(totalAmount = it.total, count = it.count) }
        }

    private val _categoryChips: Flow<List<CategoryChip>> = _filters
        .flatMapLatest { (dateState, categoryProfileState, query) ->
            val (start, end) = dateState.dateRange
            expenseUseCases.observeCategoryTotalsMatching(start, end, query)
                .map { totals -> buildCategoryChips(totals, categoryProfileState) }
        }

    private val _dayTotals: Flow<Map<LocalDate, Long>> = _filters
        .flatMapLatest { (dateState, categoryProfileState, query) ->
            val (start, end) = dateState.dateRange
            expenseUseCases.observeDailyTotalsInRange(
                categories = categoryProfileState.activeCategories,
                start = start,
                end = end,
                query = query
            ).map { totals -> totals.associate { it.date to it.total } }
        }

    private val _successState = combine(
        _dialogState,
        _categoryPreview,
        _dateState,
        _categoryProfileFlow,
        _expensesState,
        _categoryChips,
        _dayTotals
    ) { values ->
        val dialogState = values[0] as DialogState?
        val categoryPreview = values[1] as CategoryProfilePreview?
        val dateState = values[2] as DateState
        val categoryProfileState = values[3] as CategoryProfileState
        val expensesState = values[4] as ExpensesState
        @Suppress("UNCHECKED_CAST")
        val categoryChips = values[5] as List<CategoryChip>
        @Suppress("UNCHECKED_CAST")
        val dayTotals = values[6] as Map<LocalDate, Long>
        UiState.Success(
            dialogState = dialogState,
            categoryPreview = categoryPreview,
            dateState = dateState,
            categoryProfileState = categoryProfileState,
            expensesState = expensesState,
            categoryChips = categoryChips,
            dayTotals = dayTotals
        )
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
            Event.DismissDialog -> dismissDialog()
            Event.Retry -> _retryTrigger.update { it + 1 }
            is Event.ToggleCategoryChip -> toggleCategoryChip(event.category)
            is Event.ShowExpenseForm -> showExpenseForm(event.selectedExpense)
            is Event.EditExpense -> editExpense(event.expenseId, event.type, event.amount, event.date)
            is Event.DeleteExpense -> deleteExpense(event.expenseId)
            is Event.SearchQueryChanged -> savedStateHandle[KEY_SEARCH_QUERY] = event.query
            is Event.SelectDateRange -> selectDateRange(event.selectedRange)
            is Event.ShowDeleteConfirmationDialog -> showDeleteConfirmationDialog(event.expenseId)
            is Event.ApplyCategoryFilters -> applyCategoryFilters(event.profileName, event.selectedCategoryMap)
            is Event.PreviewCategoryProfile -> previewCategoryProfile(event.profileName)
            Event.ClearCategoryPreview -> _categoryPreview.value = null
            is Event.SaveCategoryProfile -> saveCategoryProfile(event.profileName, event.selectedCategoryMap)
            is Event.DeleteCategoryProfile -> deleteCategoryProfile(event.profileName)
            is Event.ShowDeleteProfileDialog -> showDeleteProfileDialog(event.profileName)
            is Event.UpdateCategoryProfile -> updateCategoryProfile(event.profileName, event.selectedCategoryMap)
        }
    }

    // No page until the real profile arrives (no all-categories first page); restarts on Retry.
    val expensesPagingFlow: Flow<PagingData<ExpenseListItem>> = _retryTrigger
        .flatMapLatest {
            combine(
                _dateState,
                // A read failure must not crash viewModelScope; uiState shows the error.
                // Caught inside flatMapLatest so that Retry still works. Room re-emits
                // unchanged profiles, which must not restart paging.
                _categoryProfileFlow
                    .distinctUntilChanged()
                    .catch { e -> if (e is CancellationException) throw e },
                _debouncedQuery
            ) { dateState, categoryProfileState, query ->
                Triple(dateState, categoryProfileState, query)
            }
        }
        .flatMapLatest { (dateState, categoryProfileState, query) ->
            val (start, end) = dateState.dateRange
            expenseUseCases.getPagingExpensesByDateRange(
                categories = categoryProfileState.activeCategories,
                start = start,
                end = end,
                query = query
            ).map { it.withDayHeaders() }
        }
        .cachedIn(viewModelScope)

    private fun showDeleteConfirmationDialog(expenseId: Long) {
        _dialogState.update {
            DialogState.ConfirmDeleteExpense(expenseId)
        }
    }

    private fun dismissDialog() {
        _dialogState.update { null }
    }

    private fun deleteExpense(expenseId: Long) {
        viewModelScope.launch {
            expenseUseCases.deleteExpense(expenseId)
            dismissDialog()
        }
    }

    private fun selectDateRange(selectedFilter: DateFilter) {
        savedStateHandle[KEY_DATE_FILTER] = selectedFilter.toSavedString()
        _dateState.update {
            it.copy(
                dateFilter = selectedFilter
            )
        }
        dismissDialog()
    }

    private fun applyCategoryFilters(profileName: String, filters: Map<Category, Boolean>) {
        viewModelScope.launch {
            activateProfile(profileName, filters)
        }
        _categoryPreview.value = null
        dismissDialog()
    }

    private fun previewCategoryProfile(profileName: String) {
        viewModelScope.launch {
            val filters = readProfileOrNull {
                profileUseCases.getCategoryProfile(profileName).first()
            } ?: return@launch
            _categoryPreview.value = CategoryProfilePreview(profileName, filters.toCategoryMap())
        }
    }

    /** A one-off profile read for a user action. Null (logged) on error, so the action is skipped. */
    private suspend fun <T> readProfileOrNull(read: suspend () -> T): T? =
        try {
            read()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to read category profile", e)
            null
        }

    /** Shared write path for the filter dialog and the chips, so they cannot diverge. */
    private suspend fun activateProfile(profileName: String, filters: Map<Category, Boolean>) {
        if (profileName == CUSTOM) saveCategoryProfileInternal(profileName, filters)
        profileUseCases.setActiveCategoryProfile(profileName)
    }

    /** Serializes chip taps so a quick second tap sees the first tap's write. */
    private val chipToggleMutex = Mutex()

    private fun toggleCategoryChip(category: Category) {
        viewModelScope.launch {
            chipToggleMutex.withLock {
                // Reads the saved profile, not the one last shown in uiState.
                val profileState = readProfileOrNull { _categoryProfileFlow.first() }
                    ?: return@withLock
                val newMap = profileState.toggle(category)
                if (newMap != null) {
                    activateProfile(CUSTOM, newMap)
                } else {
                    profileUseCases.setActiveCategoryProfile(ALL)
                }
            }
        }
    }

    private fun saveCategoryProfile(
        profileName: String,
        categoryMap: Map<Category, Boolean>
    ) {
        viewModelScope.launch {
            val existing = readProfileOrNull { profileUseCases.getCategoryProfiles().first() }
                ?: return@launch
            if (profileNameError(profileName, existing) != null) return@launch
            saveCategoryProfileInternal(profileName.trim(), categoryMap)
            dismissDialog()
        }
    }

    private fun updateCategoryProfile(
        profileName: String,
        categoryMap: Map<Category, Boolean>
    ) {
        if (!isSavedProfile(profileName)) return
        viewModelScope.launch {
            saveCategoryProfileInternal(profileName, categoryMap)
        }
        _categoryPreview.value = null
    }

    private fun showDeleteProfileDialog(profileName: String) {
        if (!isSavedProfile(profileName)) return
        _dialogState.update { DialogState.ConfirmDeleteProfile(profileName) }
    }

    private suspend fun saveCategoryProfileInternal(
        profileName: String,
        categoryMap: Map<Category, Boolean>
    ) {
        val filters = categoryMap.map { (category, isActive) ->
            CategoryFilter(
                profileName = profileName,
                category = category,
                isActive = isActive
            )
        }

        profileUseCases.saveCategoryProfile(filters)
    }

    private fun deleteCategoryProfile(profileName: String) {
        if (!isSavedProfile(profileName)) return
        viewModelScope.launch {
            try {
                val active = readProfileOrNull { profileUseCases.getActiveCategoryProfile().first() }
                    ?: return@launch
                // Switch away first so the active profile never points at a deleted one.
                if (active == profileName) profileUseCases.setActiveCategoryProfile(ALL)
                profileUseCases.deleteCategoryProfile(profileName)
                _categoryPreview.value = null
            } finally {
                dismissDialog()
            }
        }
    }

    private fun showExpenseForm(selectedExpense: Expense) {
        _dialogState.update {
            DialogState.ExpenseForm(selectedExpense)
        }
    }

    private fun editExpense(expenseId: Long, type: String, amount: String, date: LocalDateTime) {
        viewModelScope.launch {
            expenseUseCases.editExpense(
                id = expenseId,
                type = type,
                amount = parseAmountExpression(amount),
                date = date
            )
        }

        dismissDialog()
    }
}
