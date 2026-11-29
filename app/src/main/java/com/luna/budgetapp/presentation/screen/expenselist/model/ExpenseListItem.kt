package com.luna.budgetapp.presentation.screen.expenselist.model

import androidx.paging.PagingData
import androidx.paging.insertSeparators
import androidx.paging.map
import com.luna.budgetapp.domain.model.Expense
import java.time.LocalDate

sealed interface ExpenseListItem {
    data class DayHeader(val date: LocalDate) : ExpenseListItem
    data class Row(val expense: Expense) : ExpenseListItem
}

fun PagingData<Expense>.withDayHeaders(): PagingData<ExpenseListItem> =
    map<Expense, ExpenseListItem> { ExpenseListItem.Row(it) }
        .insertSeparators { before, after ->
            val afterDate = (after as? ExpenseListItem.Row)?.expense?.date?.toLocalDate()
            val beforeDate = (before as? ExpenseListItem.Row)?.expense?.date?.toLocalDate()
            if (afterDate != null && (before == null || beforeDate != afterDate)) {
                ExpenseListItem.DayHeader(afterDate)
            } else {
                null
            }
        }
