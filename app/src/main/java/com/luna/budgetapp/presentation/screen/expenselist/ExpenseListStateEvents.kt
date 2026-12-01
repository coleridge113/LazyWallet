package com.luna.budgetapp.presentation.screen.expenselist

import com.luna.budgetapp.domain.model.DateFilter
import com.luna.budgetapp.presentation.screen.expenselist.model.CategoryChip
import com.luna.budgetapp.domain.model.Category
import com.luna.budgetapp.domain.model.Expense
import java.time.LocalDate
import java.time.LocalDateTime

sealed interface UiState {
    data object Loading : UiState
    data class Error(val message: String? = null) : UiState
    data class Success(
        val dialogState: DialogState? = null,
        val categoryPreview: CategoryProfilePreview? = null,
        val dateState: DateState = DateState(),
        val categoryProfileState: CategoryProfileState = CategoryProfileState(),
        val expensesState: ExpensesState = ExpensesState(),
        val categoryChips: List<CategoryChip> = emptyList(),
        val dayTotals: Map<LocalDate, Long> = emptyMap()
    ) : UiState
}

data class ExpensesState(
    val totalAmount: Long = 0L,
    val count: Int = 0
)

data class DateState(
    val dateFilter: DateFilter = DateFilter.Daily
) {
    val dateRange = dateFilter.resolve()
}

/** A saved profile being previewed in the category filter dialog; not yet the active profile. */
data class CategoryProfilePreview(
    val profileName: String,
    val categoryMap: Map<Category, Boolean>
)

data class CategoryProfileState(
    val selectedCategoryMap: Map<Category, Boolean> = Category.entries.associateWith { true },
    val activeProfile: String = "",
    val profileList: List<String> = emptyList()
) {
    val activeCategories: List<String> = selectedCategoryMap
        .filterValues { it }
        .keys
        .map { it.name }
}

sealed interface DialogState {
    data class ConfirmDeleteExpense(val expenseId: Long) : DialogState
    data class ConfirmDeleteProfile(val profileName: String) : DialogState
    data class ExpenseForm(
        val selectedExpense: Expense,
        val isSaving: Boolean = false
    ) : DialogState
}

sealed interface Event {
    data object Retry : Event
    data object DismissDialog : Event
    data class ToggleCategoryChip(val category: Category) : Event
    data class ShowDeleteConfirmationDialog(val expenseId: Long) : Event
    data class DeleteExpense(val expenseId: Long) : Event
    data class SearchQueryChanged(val query: String) : Event
    data class SelectDateRange(val selectedRange: DateFilter) : Event
    data class PreviewCategoryProfile(val profileName: String) : Event
    data object ClearCategoryPreview : Event
    data class DeleteCategoryProfile(val profileName: String) : Event
    data class ShowDeleteProfileDialog(val profileName: String) : Event
    data class UpdateCategoryProfile(
        val profileName: String,
        val selectedCategoryMap: Map<Category, Boolean>
    ) : Event
    data class ShowExpenseForm(val selectedExpense: Expense) : Event
    data class EditExpense(
        val expenseId: Long,
        val type: String,
        val amount: String,
        val date: LocalDateTime
    ) : Event
    data class SaveCategoryProfile(
        val profileName: String,
        val selectedCategoryMap: Map<Category, Boolean>
    ) : Event
    data class ApplyCategoryFilters(
        val profileName: String,
        val selectedCategoryMap: Map<Category, Boolean>
    ) : Event
}

