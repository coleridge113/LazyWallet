package com.luna.budgetapp.presentation.screen.expenselist.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListItemInfo
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.paging.PagingData
import androidx.paging.compose.LazyPagingItems
import androidx.paging.compose.collectAsLazyPagingItems
import com.luna.budgetapp.domain.model.Category
import com.luna.budgetapp.domain.model.Expense
import com.luna.budgetapp.presentation.screen.components.CategoryIconCircle
import com.luna.budgetapp.presentation.screen.components.SwipeableTableItem
import com.luna.budgetapp.presentation.screen.expenselist.model.ExpenseListItem
import com.luna.budgetapp.presentation.screen.utils.toPeso
import com.luna.budgetapp.ui.theme.LazyWalletTheme
import kotlinx.coroutines.flow.MutableStateFlow
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private const val HEADER_CONTENT_TYPE = "header"

@Composable
fun ExpenseDayHeader(date: LocalDate, total: Long?, modifier: Modifier = Modifier) {
    val locale = LocalConfiguration.current.locales[0]
    val dayFormatter = remember(locale) { DateTimeFormatter.ofPattern("EEE, d MMM", locale) }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(32.dp)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = date.format(dayFormatter),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (total != null) {
            Text(
                text = total.toPeso(),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun ExpenseRow(expense: Expense, modifier: Modifier = Modifier) {
    val locale = LocalConfiguration.current.locales[0]
    val timeFormatter = remember(locale) { DateTimeFormatter.ofPattern("h:mm a", locale) }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(56.dp)
            .padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CategoryIconCircle(category = expense.category, size = 40.dp)
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(start = 12.dp, end = 8.dp)
        ) {
            Text(
                text = expense.name ?: expense.type,
                style = MaterialTheme.typography.bodyLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = expense.date.format(timeFormatter),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(text = expense.amount.toPeso(), style = MaterialTheme.typography.bodyMedium)
    }
}

/**
 * How far (px, zero or negative) the pinned header moves up so the next day's header, arriving
 * from below, pushes it out instead of sliding under it.
 */
internal fun pinnedHeaderPushOffset(visibleItems: List<LazyListItemInfo>): Int {
    val next = visibleItems.firstOrNull { it.offset > 0 && it.contentType == HEADER_CONTENT_TYPE }
    return if (next == null) 0 else (next.offset - next.size).coerceAtMost(0)
}

/** Day-grouped paged list; the current day's header is pinned by an overlay at the top. */
@Composable
fun ExpenseDayList(
    items: LazyPagingItems<ExpenseListItem>,
    dayTotals: Map<LocalDate, Long>,
    onEdit: (Expense) -> Unit,
    onDelete: (Expense) -> Unit,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(),
    listState: LazyListState = rememberLazyListState()
) {
    // Header of the day whose rows are currently at the top edge (nearest header at or before it).
    val pinnedDate by remember(items, listState) {
        derivedStateOf {
            val top = listState.layoutInfo.visibleItemsInfo
                .lastOrNull { it.offset <= 0 }?.index
                ?: listState.firstVisibleItemIndex
            var i = top.coerceAtMost(items.itemCount - 1)
            var found: LocalDate? = null
            while (i >= 0 && found == null) {
                found = (items.peek(i) as? ExpenseListItem.DayHeader)?.date
                i--
            }
            found
        }
    }
    val pushOffset by remember(listState) {
        derivedStateOf { pinnedHeaderPushOffset(listState.layoutInfo.visibleItemsInfo) }
    }
    Box(modifier = modifier.clipToBounds()) {
        LazyColumn(state = listState, contentPadding = contentPadding) {
            items(
                count = items.itemCount,
                key = { index ->
                    when (val item = items.peek(index)) {
                        is ExpenseListItem.DayHeader -> "h-${item.date}"
                        is ExpenseListItem.Row -> "r-${item.expense.id ?: "local-${item.expense.hashCode()}"}"
                        null -> "p-$index"
                    }
                },
                contentType = { index ->
                    when (items.peek(index)) {
                        is ExpenseListItem.DayHeader -> HEADER_CONTENT_TYPE
                        is ExpenseListItem.Row -> "row"
                        null -> "placeholder"
                    }
                }
            ) { index ->
                when (val item = items[index]) {
                    is ExpenseListItem.DayHeader ->
                        ExpenseDayHeader(item.date, dayTotals[item.date])
                    is ExpenseListItem.Row -> SwipeableTableItem(
                        onClickEdit = { onEdit(item.expense) },
                        onClickDelete = { onDelete(item.expense) }
                    ) {
                        ExpenseRow(item.expense)
                    }
                    null -> {}
                }
            }
        }
        pinnedDate?.let { date ->
            ExpenseDayHeader(
                date = date,
                total = dayTotals[date],
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .offset { IntOffset(0, pushOffset) }
                    .background(MaterialTheme.colorScheme.background)
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun ExpenseDayListPreview() {
    val day = LocalDate.of(2026, 11, 26)
    val sample = listOf(
        Expense(id = 1, name = "Jeepney", amount = 6_000, category = Category.COMMUTE, type = "Jeepney",
            date = day.atTime(18, 5)),
        Expense(id = 2, name = "Lunch", amount = 25_000, category = Category.FOOD, type = "Lunch",
            date = day.atTime(12, 30)),
        Expense(id = 3, name = "Coffee", amount = 14_000, category = Category.BEVERAGE, type = "Coffee",
            date = day.atTime(8, 15))
    )
    val pages = remember {
        MutableStateFlow(
            PagingData.from(
                listOf<ExpenseListItem>(ExpenseListItem.DayHeader(day)) +
                    sample.map { ExpenseListItem.Row(it) }
            )
        )
    }
    LazyWalletTheme {
        Surface {
            ExpenseDayList(
                items = pages.collectAsLazyPagingItems(),
                dayTotals = mapOf(day to 45_000L),
                onEdit = {},
                onDelete = {}
            )
        }
    }
}
