package com.luna.budgetapp.presentation.screen.expenselist.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.luna.budgetapp.R
import com.luna.budgetapp.domain.model.DateFilter
import com.luna.budgetapp.presentation.screen.components.displayName
import com.luna.budgetapp.presentation.screen.utils.toPeso
import com.luna.budgetapp.ui.theme.LazyWalletTheme
import java.time.format.DateTimeFormatter

@Composable
fun ExpenseSummaryHeader(
    totalAmount: Long,
    count: Int,
    dateFilter: DateFilter,
    modifier: Modifier = Modifier
) {
    val locale = LocalConfiguration.current.locales[0]
    val rangeFormatter = remember(locale) { DateTimeFormatter.ofPattern("d MMM", locale) }
    val range = if (dateFilter is DateFilter.Custom) {
        val r = dateFilter.resolve()
        val start = r.start.toLocalDate().format(rangeFormatter)
        val end = r.end.toLocalDate().format(rangeFormatter)
        "$start – $end"
    } else {
        dateFilter.displayName().lowercase()
    }
    Row(
        modifier = modifier.padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 12.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = totalAmount.toPeso(),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = stringResource(
                R.string.expense_summary_range_count,
                range,
                pluralStringResource(R.plurals.expense_count, count, count)
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 4.dp)
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun ExpenseSummaryHeaderPreview() {
    LazyWalletTheme {
        Surface {
            ExpenseSummaryHeader(totalAmount = 1_570_000L, count = 14, dateFilter = DateFilter.Weekly)
        }
    }
}
