package com.luna.budgetapp.presentation.screen.analysis

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.AndroidUiModes
import androidx.compose.ui.tooling.preview.Devices
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.luna.budgetapp.R
import com.luna.budgetapp.domain.model.Category
import com.luna.budgetapp.domain.model.Expense
import com.luna.budgetapp.domain.model.Granularity
import com.luna.budgetapp.domain.model.PeriodChange
import com.luna.budgetapp.domain.model.PeriodTotal
import com.luna.budgetapp.presentation.screen.analysis.components.DonutCard
import com.luna.budgetapp.presentation.screen.analysis.components.SpendingHistoryChart
import com.luna.budgetapp.presentation.screen.analysis.components.SummaryLabel
import com.luna.budgetapp.presentation.screen.analysis.components.cardPeriodLabel
import com.luna.budgetapp.presentation.screen.analysis.components.summaryLabel
import com.luna.budgetapp.presentation.screen.analysis.model.buildDonut
import com.luna.budgetapp.presentation.screen.analysis.model.groupByDay
import com.luna.budgetapp.presentation.screen.components.CategoryProfileSelectorDropdown
import com.luna.budgetapp.presentation.screen.components.ErrorContent
import com.luna.budgetapp.presentation.screen.components.LoadingContent
import com.luna.budgetapp.presentation.screen.expenselist.components.ExpenseDayHeader
import com.luna.budgetapp.presentation.screen.expenselist.components.ExpenseRow
import com.luna.budgetapp.presentation.screen.utils.toPeso
import com.luna.budgetapp.ui.theme.LazyWalletTheme
import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnalysisRoute(
    viewModel: AnalysisViewModel,
    onBack: () -> Unit
) {

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val onEvent = viewModel::onEvent

    when (val state = uiState) {
        is UiState.Loading -> LoadingContent()
        is UiState.Error -> ErrorContent(
            onRetry = { onEvent(Event.Retry) }
        )
        is UiState.Success -> {
            Column(modifier = Modifier.fillMaxSize()) {
                TopAppBar(
                    modifier = Modifier,
                    title = {},
                    windowInsets = WindowInsets(0, 0, 0, 0),
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.cd_back)
                            )
                        }
                    },
                    actions = {
                        CategoryProfileSelectorDropdown(
                            selectedProfile = state.categoryProfileState.activeProfile,
                            profileList = state.categoryProfileState.profileList,
                            onSelectedChange = {
                                onEvent(Event.SelectCategoryProfile(it))
                            }
                        )
                    }
                )

                AnalysisContent(
                    modifier = Modifier,
                    uiState = state,
                    onEvent = onEvent,
                )
            }
        }
    }
}

@Composable
fun AnalysisContent(
    modifier: Modifier,
    uiState: UiState.Success,
    onEvent: (Event) -> Unit,
) {
    val history = uiState.historyState
    val selected = history.selected
    val locale = LocalConfiguration.current.locales[0]
    // The list rows and day headers carry their own 16dp inset, so only the other items are padded here.
    val edge = Modifier.padding(horizontal = 16.dp)

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 16.dp, bottom = 24.dp)
    ) {
        item(key = "granularity", contentType = "granularity") {
            GranularityPicker(
                selected = history.granularity,
                onSelect = { onEvent(Event.SelectGranularity(it)) },
                modifier = edge.padding(bottom = 16.dp)
            )
        }
        if (selected != null && history.today != null) {
            item(key = "summary", contentType = "summary") {
                SpendingSummary(
                    period = selected,
                    granularity = history.granularity,
                    today = history.today,
                    change = history.change,
                    modifier = edge.padding(bottom = 16.dp)
                )
            }
        }
        item(key = "history", contentType = "history") {
            SpendingHistoryChart(
                periods = history.periods,
                granularity = history.granularity,
                selectedStart = selected?.start,
                onSelect = { onEvent(Event.SelectPeriod(it)) },
                modifier = edge.padding(bottom = 16.dp)
            )
        }
        item(key = "donut", contentType = "donut") {
            DonutCard(
                state = uiState.donutState,
                periodLabel = selected?.let { cardPeriodLabel(it, history.granularity, locale) },
                onToggle = { onEvent(Event.ToggleDonutCategory(it)) },
                onClear = { onEvent(Event.ClearDonutCategory) },
                modifier = edge
            )
        }
        if (uiState.dayGroups.isEmpty()) {
            item(key = "empty", contentType = "empty") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.analysis_no_spending),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            uiState.dayGroups.forEach { group ->
                item(key = "day-${group.date.toEpochDay()}", contentType = "dayHeader") {
                    ExpenseDayHeader(
                        date = group.date,
                        total = group.total,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                items(group.expenses, key = { "expense-${it.id}" }, contentType = { "expenseRow" }) { expense ->
                    ExpenseRow(expense = expense)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GranularityPicker(
    selected: Granularity,
    onSelect: (Granularity) -> Unit,
    modifier: Modifier = Modifier,
) {
    val options = listOf(
        Granularity.DAY to R.string.analysis_day,
        Granularity.WEEK to R.string.analysis_week,
        Granularity.MONTH to R.string.analysis_month,
    )
    SingleChoiceSegmentedButtonRow(modifier = modifier.fillMaxWidth()) {
        options.forEachIndexed { index, (granularity, label) ->
            SegmentedButton(
                selected = granularity == selected,
                onClick = { onSelect(granularity) },
                shape = SegmentedButtonDefaults.itemShape(index, options.size),
                colors = SegmentedButtonDefaults.colors(
                    activeContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.20f)
                )
            ) {
                Text(stringResource(label))
            }
        }
    }
}

@Composable
private fun SpendingSummary(
    period: PeriodTotal,
    granularity: Granularity,
    today: LocalDate,
    change: PeriodChange?,
    modifier: Modifier = Modifier,
) {
    val locale = LocalConfiguration.current.locales[0]
    val label = when (val l = summaryLabel(period, granularity, today, locale)) {
        SummaryLabel.Today -> stringResource(R.string.analysis_today)
        SummaryLabel.ThisWeek -> stringResource(R.string.analysis_this_week)
        SummaryLabel.ThisMonth -> stringResource(R.string.analysis_this_month)
        is SummaryLabel.Text -> l.value
    }
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = period.total.toPeso(),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )
        if (change != null) {
            Spacer(Modifier.height(2.dp))
            Text(
                text = changeText(change),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** "▲ ₱120.00 (+15%) vs previous"; the percentage is omitted when there is nothing to compare against. */
@Composable
private fun changeText(change: PeriodChange): String {
    val amount = abs(change.amount).toPeso()
    val percent = change.percent?.let { abs(it.roundToInt()) }
    return when {
        change.amount > 0 ->
            if (percent != null) stringResource(R.string.analysis_change_up_pct, amount, percent)
            else stringResource(R.string.analysis_change_up, amount)
        change.amount < 0 ->
            if (percent != null) stringResource(R.string.analysis_change_down_pct, amount, percent)
            else stringResource(R.string.analysis_change_down, amount)
        else -> stringResource(R.string.analysis_change_none)
    }
}

private fun previewState(): UiState.Success {
    val today = LocalDate.of(2026, 11, 26)
    val totals = listOf(270_000L, 310_000L, 288_000L, 325_000L, 434_000L, 255_000L)
    val periods = totals.mapIndexed { i, total ->
        val start = today.minusDays(6).minusWeeks((totals.size - 1 - i).toLong())
        PeriodTotal(start, start.plusDays(6), total)
    }
    val expenses = listOf(
        Expense(1L, "Lunch", 25_000, Category.FOOD, "Expense", today.atTime(12, 30)),
        Expense(2L, "Lunch", 19_000, Category.FOOD, "Expense", today.minusDays(1).atTime(12, 10)),
        Expense(3L, "Lunch", 20_000, Category.FOOD, "Expense", today.minusDays(2).atTime(12, 15)),
    )
    return UiState.Success(
        historyState = HistoryState(
            granularity = Granularity.WEEK,
            periods = periods,
            selected = periods.last(),
            change = PeriodChange(-179_000, -41.2),
            today = today
        ),
        donutState = buildDonut(expenses, null),
        dayGroups = groupByDay(expenses, null)
    )
}

@Preview(
    showSystemUi = true,
    device = Devices.PIXEL_7,
    uiMode = AndroidUiModes.UI_MODE_NIGHT_NO
)
@Composable
private fun AnalysisContentPreviewLight() {
    LazyWalletTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            AnalysisContent(modifier = Modifier, uiState = previewState(), onEvent = {})
        }
    }
}

@Preview(
    showSystemUi = true,
    device = Devices.PIXEL_7,
    uiMode = AndroidUiModes.UI_MODE_NIGHT_YES
)
@Composable
private fun AnalysisContentPreviewDark() {
    LazyWalletTheme {
        Surface(color = MaterialTheme.colorScheme.background) {
            AnalysisContent(modifier = Modifier, uiState = previewState(), onEvent = {})
        }
    }
}
