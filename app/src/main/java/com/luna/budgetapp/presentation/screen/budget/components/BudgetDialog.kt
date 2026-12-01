package com.luna.budgetapp.presentation.screen.budget.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.AndroidUiModes
import androidx.compose.ui.tooling.preview.Devices.PIXEL_7
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.luna.budgetapp.R
import com.luna.budgetapp.common.Constants
import com.luna.budgetapp.domain.model.Budget
import com.luna.budgetapp.domain.model.DateFilter
import com.luna.budgetapp.domain.model.Category
import com.luna.budgetapp.presentation.screen.components.CategoryCheckboxGrid
import com.luna.budgetapp.ui.theme.LazyWalletTheme
import java.time.LocalDate

private typealias SaveAction = (Long, String, String, DateFilter, Map<Category, Boolean>) -> Unit
private const val DEFAULT_BUDGET_NAME = "Budget"
private const val DEFAULT_AMOUNT = "0.00"
private val FieldShape = RoundedCornerShape(8.dp)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BudgetDialog(
    modifier: Modifier = Modifier,
    budget: Budget? = null,
    onDismissRequest: () -> Unit,
    onSave: SaveAction,
) {
    val nameState = rememberTextFieldState(budget?.name ?: Constants.EMPTY)
    val amountState = rememberTextFieldState(
        budget?.limit?.let { "%.2f".format(it / 100.0) } ?: Constants.EMPTY
    )
    var selectedOption by remember { mutableStateOf(initialFrequency(budget)) }
    var tempMap by remember {
        mutableStateOf(Category.entries.associateWith { budget?.interactors?.contains(it) == true  })
    }

    BasicAlertDialog(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        // The platform default caps the dialog at 320dp, too narrow for the two-column grid.
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = MaterialTheme.shapes.large,
            modifier = Modifier
                .padding(16.dp)
                .width(340.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp)
            ) {
                Text(
                    text = stringResource(
                        if (budget == null) R.string.create_budget else R.string.edit_budget
                    ),
                    style = MaterialTheme.typography.headlineSmall
                )

                Spacer(Modifier.height(12.dp))

                // Only this part scrolls; the title above and the actions below stay put.
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                ) {
                    OutlinedTextField(
                        state = nameState,
                        label = { Text(stringResource(R.string.form_name)) },
                        placeholder = { Text(stringResource(R.string.form_name_placeholder)) },
                        lineLimits = TextFieldLineLimits.SingleLine,
                        shape = FieldShape,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(Modifier.height(4.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            state = amountState,
                            label = { Text(stringResource(R.string.form_amount)) },
                            prefix = {
                                Text(
                                    text = "₱",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(end = 4.dp)
                                )
                            },
                            lineLimits = TextFieldLineLimits.SingleLine,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Decimal
                            ),
                            placeholder = {
                                Text(stringResource(R.string.form_amount_placeholder))
                            },
                            inputTransformation = InputTransformation {
                                val text = asCharSequence().toString()

                                val validExpression =
                                    Regex("^\\s*-?\\d*(\\.\\d*)?(?:[+-]\\d*(\\.\\d*)?)*\\s*$")

                                if (!validExpression.matches(text)) {
                                    revertAllChanges()
                                }
                            },
                            shape = FieldShape,
                            modifier = Modifier.weight(1f)
                        )

                        FrequencyDropdown(
                            selected = selectedOption,
                            onSelected = { selectedOption = it },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Spacer(Modifier.height(12.dp))

                    ScopeHeader(
                        count = checkedCount(tempMap),
                        allSelected = allChecked(tempMap),
                        onToggleAll = { tempMap = setAllCategories(!allChecked(tempMap)) }
                    )

                    Spacer(Modifier.height(4.dp))

                    CategoryCheckboxGrid(
                        selectedCategoryMap = tempMap,
                        onCheckedChange = { category, isChecked ->
                            tempMap = tempMap + (category to isChecked)
                        }
                    )
                }

                Spacer(Modifier.height(12.dp))

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onDismissRequest
                    ) {
                        Text(
                            text = stringResource(R.string.btn_cancel),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Button(
                        onClick = {
                            onSave(
                                budget?.id ?: 0,
                                nameState.text.toString().ifBlank { DEFAULT_BUDGET_NAME },
                                amountState.text.toString().ifBlank { DEFAULT_AMOUNT },
                                selectedOption,
                                tempMap
                            )
                        }
                    ) {
                        Text(
                            if (budget == null) stringResource(R.string.btn_save)
                            else stringResource(R.string.btn_update)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FrequencyDropdown(
    selected: DateFilter,
    onSelected: (DateFilter) -> Unit,
    modifier: Modifier = Modifier
) {
    var expanded by remember { mutableStateOf(false) }

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
        modifier = modifier
    ) {
        // The arrow is drawn over the field rather than passed as trailingIcon: the icon slot leaves
        // too little room for "Every 2 weeks" at this width. It takes no input, so taps reach the field.
        Box {
            OutlinedTextField(
                value = selected.getFriendlyName(),
                onValueChange = {},
                readOnly = true,
                singleLine = true,
                label = { Text(stringResource(R.string.form_frequency)) },
                shape = FieldShape,
                modifier = Modifier
                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable)
                    .fillMaxWidth()
            )
            Icon(
                imageVector = Icons.Default.ArrowDropDown,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                // The top padding centres it on the outline, which sits below the floating label.
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(top = 8.dp, end = 4.dp)
            )
        }

        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.widthIn(min = 150.dp),
            shape = RoundedCornerShape(12.dp),
            containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                .compositeOver(MaterialTheme.colorScheme.surface),
            shadowElevation = 2.dp
        ) {
            budgetFormFrequencies.forEach { option ->
                FrequencyMenuItem(
                    option = option,
                    isSelected = option == selected,
                    onClick = {
                        onSelected(option)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
private fun FrequencyMenuItem(
    option: DateFilter,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val contentColor =
        if (isSelected) MaterialTheme.colorScheme.primary
        else MaterialTheme.colorScheme.onSurface

    DropdownMenuItem(
        text = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (isSelected) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        tint = contentColor
                    )
                } else {
                    Spacer(Modifier.size(24.dp))
                }
                Text(text = option.getFriendlyName(), color = contentColor)
            }
        },
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 12.dp),
        modifier = Modifier
            .height(48.dp)
            .background(
                if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.20f)
                else Color.Transparent
            )
            .semantics { this.selected = isSelected }
    )
}

@Composable
private fun ScopeHeader(
    count: Int,
    allSelected: Boolean,
    onToggleAll: () -> Unit
) {
    val toggleDescription = stringResource(
        if (allSelected) R.string.cd_clear_all_categories else R.string.cd_select_all_categories
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = stringResource(R.string.form_scope),
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = stringResource(R.string.scope_count, count, Category.entries.size),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        TextButton(
            onClick = onToggleAll,
            contentPadding = PaddingValues(horizontal = 10.dp)
        ) {
            Text(
                text = stringResource(if (allSelected) R.string.btn_none else R.string.btn_all),
                modifier = Modifier.clearAndSetSemantics {
                    contentDescription = toggleDescription
                }
            )
        }
    }
}

@Preview(
    name = "Edit",
    device = PIXEL_7,
    uiMode = AndroidUiModes.UI_MODE_NIGHT_YES
)
@Composable
fun BudgetDialogEditPreview() {
    LazyWalletTheme {
        Surface (
            modifier = Modifier.fillMaxSize()
        ) {
            BudgetDialog(
                budget = Budget(
                    id = 1,
                    limit = 50000,
                    name = "Daily Budget",
                    frequency = DateFilter.Daily,
                    interactors = listOf(
                        Category.FOOD,
                        Category.BEVERAGE,
                        Category.COMMUTE,
                        Category.PERSONAL
                    ),
                    startDate = LocalDate.of(2026, 12, 1)
                ),
                onDismissRequest = {},
                onSave = { _, _, _, _, _ -> }
            )
        }
    }
}

@Preview(
    name = "Create",
    device = PIXEL_7,
    uiMode = AndroidUiModes.UI_MODE_NIGHT_YES
)
@Composable
fun BudgetDialogCreatePreview() {
    LazyWalletTheme {
        Surface (
            modifier = Modifier.fillMaxSize()
        ) {
            BudgetDialog(
                onDismissRequest = {},
                onSave = { _, _, _, _, _ -> }
            )
        }
    }
}
