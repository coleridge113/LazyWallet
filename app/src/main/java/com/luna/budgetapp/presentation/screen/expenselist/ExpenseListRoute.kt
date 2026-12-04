package com.luna.budgetapp.presentation.screen.expenselist

import com.luna.budgetapp.presentation.screen.components.FloatingNavDefaults
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import com.luna.budgetapp.R
import com.luna.budgetapp.domain.model.DateFilter
import com.luna.budgetapp.domain.model.Granularity
import com.luna.budgetapp.presentation.screen.components.CategoryFilterDialog
import com.luna.budgetapp.presentation.screen.components.ConfirmationDialog
import com.luna.budgetapp.presentation.screen.components.DateRangePickerDialog
import com.luna.budgetapp.presentation.screen.components.ErrorContent
import com.luna.budgetapp.presentation.screen.components.LoadingContent
import com.luna.budgetapp.presentation.screen.expenselist.components.CategoryChipRow
import com.luna.budgetapp.presentation.screen.expenselist.components.ExpenseDayList
import com.luna.budgetapp.presentation.screen.expenselist.components.ExpenseForm
import com.luna.budgetapp.presentation.screen.expenselist.components.ExpenseSummaryHeader
import com.luna.budgetapp.presentation.screen.expenselist.components.ExpensesTopBar
import com.luna.budgetapp.presentation.screen.expenselist.model.ExpenseListItem
import com.luna.budgetapp.presentation.screen.expenselist.model.toAnalysisEntry
import java.time.LocalDate
import java.util.Locale

@Composable
fun ExpenseListRoute(
    viewModel: ExpenseListViewModel,
    onOpenAnalysis: (Granularity, LocalDate) -> Unit
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val expenses = viewModel.expensesPagingFlow.collectAsLazyPagingItems()
    // Picker visibility is pure UI state; the ViewModel only receives the picked result.
    var showCalendar by rememberSaveable { mutableStateOf(false) }
    var showCategoryFilter by rememberSaveable { mutableStateOf(false) }

    when (val state = uiState) {
        is UiState.Loading -> LoadingContent()
        is UiState.Error -> ErrorContent(
            onRetry = { viewModel.onEvent(Event.Retry) }
        )
        is UiState.Success -> {
            Column(modifier = Modifier.fillMaxSize()) {
                ExpensesTopBar(
                    dateFilter = state.dateState.dateFilter,
                    query = searchQuery,
                    onQueryChange = { viewModel.onEvent(Event.SearchQueryChanged(it)) },
                    onOpenAnalysis = {
                        val (granularity, endDate) = state.dateState.dateFilter
                            .toAnalysisEntry(LocalDate.now(), Locale.getDefault())
                        onOpenAnalysis(granularity, endDate)
                    },
                    onSelectDateFilter = {
                        when (it) {
                            DateFilter.Daily,
                            DateFilter.Weekly,
                            DateFilter.Monthly -> viewModel.onEvent(Event.SelectDateRange(it))
                            else -> showCalendar = true
                        }
                    }
                )
                ExpenseListContent(
                    modifier = Modifier.weight(1f),
                    uiState = state,
                    onEvent = viewModel::onEvent,
                    expenses = expenses,
                    searchQuery = searchQuery,
                    showCalendar = showCalendar,
                    onDismissCalendar = { showCalendar = false },
                    showCategoryFilter = showCategoryFilter,
                    onShowCategoryFilter = { showCategoryFilter = true },
                    onDismissCategoryFilter = { showCategoryFilter = false }
                )
            }
        }
    }
}

@Composable
fun ExpenseListContent(
    modifier: Modifier,
    uiState: UiState.Success,
    onEvent: (Event) -> Unit,
    expenses: LazyPagingItems<ExpenseListItem>,
    searchQuery: String,
    showCalendar: Boolean,
    onDismissCalendar: () -> Unit,
    showCategoryFilter: Boolean,
    onShowCategoryFilter: () -> Unit,
    onDismissCategoryFilter: () -> Unit
) {
    Column(modifier = modifier.fillMaxSize()) {
        ExpenseSummaryHeader(
            totalAmount = uiState.expensesState.totalAmount,
            count = uiState.expensesState.count,
            dateFilter = uiState.dateState.dateFilter
        )
        CategoryChipRow(
            profileName = uiState.categoryPreview?.profileName
                ?: uiState.categoryProfileState.activeProfile,
            chips = uiState.categoryChips,
            onOpenProfile = onShowCategoryFilter,
            onToggle = { onEvent(Event.ToggleCategoryChip(it)) }
        )
        when {
            expenses.itemCount <= 0 -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Text(
                        text = if (searchQuery.isBlank()) {
                            stringResource(R.string.no_expenses_filtered_range)
                        } else {
                            stringResource(R.string.no_expenses_match_query, searchQuery.trim())
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(top = 48.dp)
                    )
                }
            }
            else -> {
                ExpenseDayList(
                    modifier = Modifier.padding(top = 4.dp),
                    items = expenses,
                    dayTotals = uiState.dayTotals,
                    onEdit = { onEvent(Event.ShowExpenseForm(it)) },
                    onDelete = { onEvent(Event.ShowDeleteConfirmationDialog(it.id!!)) },
                    contentPadding = PaddingValues(bottom = FloatingNavDefaults.ContentPadding)
                )
            }
        }

        if (showCalendar) {
            DateRangePickerDialog(
                onDismiss = onDismissCalendar,
                onConfirm = { start, end ->
                    if (start != null) {
                        onEvent(Event.SelectDateRange(DateFilter.Custom(start, end)))
                    }
                    onDismissCalendar()
                }
            )
        }
        if (showCategoryFilter) {
            CategoryFilterDialog(
                selectedCategoryMap = uiState.categoryPreview?.categoryMap
                    ?: uiState.categoryProfileState.selectedCategoryMap,
                selectedProfile = uiState.categoryPreview?.profileName
                    ?: uiState.categoryProfileState.activeProfile,
                profileList = uiState.categoryProfileState.profileList,
                onDismiss = {
                    onEvent(Event.ClearCategoryPreview)
                    onDismissCategoryFilter()
                },
                onApply = { profileName, filters ->
                    onEvent(Event.ApplyCategoryFilters(profileName, filters))
                    onDismissCategoryFilter()
                },
                onSelectedChange = { profileName ->
                    onEvent(Event.PreviewCategoryProfile(profileName))
                },
                onSave = { newProfileName, filters ->
                    onEvent(Event.SaveCategoryProfile(newProfileName, filters))
                },
                onUpdate = { profileName, filters ->
                    onEvent(Event.UpdateCategoryProfile(profileName, filters))
                    onDismissCategoryFilter()
                },
                onDelete = { profileName ->
                    onEvent(Event.ShowDeleteProfileDialog(profileName))
                }
            )
        }

        when (val dialog = uiState.dialogState) {
            is DialogState.ConfirmDeleteExpense ->
                ConfirmationDialog(
                    message = stringResource(R.string.confirm_delete_expense),
                    confirmText = stringResource(R.string.btn_delete),
                    isDestructive = true,
                    onDismiss = { onEvent(Event.DismissDialog) },
                    onConfirm = { onEvent(Event.DeleteExpense(dialog.expenseId)) }
                )

            is DialogState.ConfirmDeleteProfile ->
                ConfirmationDialog(
                    message = stringResource(R.string.confirm_delete_profile, dialog.profileName),
                    confirmText = stringResource(R.string.btn_delete),
                    isDestructive = true,
                    onDismiss = { onEvent(Event.DismissDialog) },
                    onConfirm = { onEvent(Event.DeleteCategoryProfile(dialog.profileName)) }
                )

            is DialogState.ExpenseForm ->
                ExpenseForm(
                    selectedExpense = dialog.selectedExpense,
                    onDismissRequest = { onEvent(Event.DismissDialog) },
                    onConfirm = { expenseId, type, amount, date ->
                        onEvent(Event.EditExpense(expenseId, type, amount, date))
                    },
                    isSaving = dialog.isSaving
                )

            else -> {}
        }
    }
}
