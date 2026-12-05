package com.luna.budgetapp.presentation.screen.expensepreset.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.luna.budgetapp.R
import com.luna.budgetapp.domain.model.Category
import com.luna.budgetapp.domain.model.ExpensePreset
import com.luna.budgetapp.presentation.model.color
import com.luna.budgetapp.presentation.screen.components.CategoryIconCircle
import com.luna.budgetapp.presentation.screen.utils.toPeso
import com.luna.budgetapp.ui.theme.LazyWalletTheme
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.launch

enum class ExpenseFormAction {
    EDIT,
    ADD,
    CUSTOM
}

/** Accepts sums such as `100+50` while typing; anything else is reverted. */
private val AmountExpression = Regex("^\\s*-?\\d*(\\.\\d*)?(?:[+-]\\d*(\\.\\d*)?)*\\s*$")

/**
 * New preset (ADD), log a one-off expense from a preset (CUSTOM) or edit a preset (EDIT),
 * as one modal bottom sheet. Only CUSTOM has a date: a preset's date has no meaning.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpensePresetSheet(
    selectedPreset: ExpensePreset?,
    action: ExpenseFormAction,
    isSaving: Boolean,
    onDismissRequest: () -> Unit,
    onSavePreset: (id: Long?, category: Category, name: String, amountPesos: String) -> Unit,
    onLogCustom: (amountPesos: String, name: String, date: LocalDateTime) -> Unit,
    modifier: Modifier = Modifier,
    visible: Boolean = true,
    onHidden: () -> Unit = {},
    snackbarHost: @Composable () -> Unit = {},
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()
    val colors = MaterialTheme.colorScheme

    // The caller flips [visible] off when a save clears the form: slide down, then report it.
    LaunchedEffect(visible) {
        if (!visible) {
            sheetState.hide()
            onHidden()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismissRequest,
        sheetState = sheetState,
        modifier = modifier,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = colors.primary.copy(alpha = 0.11f).compositeOver(colors.surface),
    ) {
        ExpensePresetSheetContent(
            selectedPreset = selectedPreset,
            action = action,
            isSaving = isSaving || !visible,
            onClose = {
                scope.launch { sheetState.hide() }.invokeOnCompletion {
                    if (!sheetState.isVisible) onDismissRequest()
                }
            },
            onSavePreset = onSavePreset,
            onLogCustom = onLogCustom,
            snackbarHost = snackbarHost
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ExpensePresetSheetContent(
    selectedPreset: ExpensePreset?,
    action: ExpenseFormAction,
    isSaving: Boolean,
    onClose: () -> Unit,
    onSavePreset: (id: Long?, category: Category, name: String, amountPesos: String) -> Unit,
    onLogCustom: (amountPesos: String, name: String, date: LocalDateTime) -> Unit,
    modifier: Modifier = Modifier,
    snackbarHost: @Composable () -> Unit = {},
    initialDate: LocalDateTime = LocalDateTime.now(),
) {
    val prefilled = selectedPreset != null
    val amountState = rememberTextFieldState(selectedPreset?.amount?.plainPesos() ?: "")
    val nameState = rememberTextFieldState(selectedPreset?.type ?: "")
    var category by rememberSaveable { mutableStateOf(selectedPreset?.category ?: Category.FOOD) }
    var date by rememberSaveable { mutableStateOf(initialDate) }

    val amountText = amountState.text.toString()
    val amountPesos = amountToSubmit(amountText, selectedPreset?.amount)
    val buttonLabel = when (action) {
        ExpenseFormAction.ADD -> stringResource(R.string.preset_sheet_save)
        ExpenseFormAction.EDIT -> stringResource(R.string.preset_sheet_update)
        ExpenseFormAction.CUSTOM -> amountCents(amountText, selectedPreset?.amount)
            ?.let { stringResource(R.string.preset_sheet_add_amount, it.toPeso()) }
            ?: stringResource(R.string.preset_sheet_add)
    }
    val gutter = Modifier.padding(horizontal = 24.dp)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(top = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        SheetHeader(
            action = action,
            presetName = selectedPreset?.type,
            onClose = onClose,
            modifier = gutter
        )

        AmountHero(
            state = amountState,
            placeholder = selectedPreset?.amount?.plainPesos() ?: "0.00",
            autoFocus = action == ExpenseFormAction.ADD,
            clearOnFocus = prefilled,
            modifier = gutter
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionLabel(stringResource(R.string.preset_sheet_category), gutter)
            if (prefilled) {
                CategoryChip(
                    category = category,
                    selected = true,
                    locked = true,
                    onClick = null,
                    modifier = gutter
                )
            } else {
                CategoryChipRow(
                    selected = category,
                    onSelect = {
                        if (it != category) nameState.clearText()
                        category = it
                    }
                )
            }
        }

        OutlinedTextField(
            state = nameState,
            label = { Text(stringResource(R.string.preset_sheet_name)) },
            placeholder = selectedPreset?.let { { Text(it.type) } },
            shape = RoundedCornerShape(8.dp),
            lineLimits = TextFieldLineLimits.SingleLine,
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
            modifier = gutter
                .fillMaxWidth()
                .onFocusChanged { if (it.isFocused && prefilled) nameState.clearText() }
        )

        if (action == ExpenseFormAction.CUSTOM) {
            DateRow(date = date, onDateChange = { date = it }, modifier = gutter)
        }

        Button(
            onClick = {
                val amount = amountPesos ?: return@Button
                val name = nameState.text.toString().ifBlank { selectedPreset?.type ?: "" }
                if (action == ExpenseFormAction.CUSTOM) {
                    onLogCustom(amount, name, date)
                } else {
                    onSavePreset(selectedPreset?.id, category, name, amount)
                }
            },
            enabled = amountPesos != null && !isSaving,
            shape = CircleShape,
            modifier = gutter
                .fillMaxWidth()
                .height(56.dp)
        ) {
            Text(buttonLabel, style = MaterialTheme.typography.labelLarge.copy(fontSize = 16.sp))
        }

        snackbarHost()
    }
}

@Composable
private fun SheetHeader(
    action: ExpenseFormAction,
    presetName: String?,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(
                    when (action) {
                        ExpenseFormAction.ADD -> R.string.preset_sheet_title_add
                        ExpenseFormAction.EDIT -> R.string.preset_sheet_title_edit
                        ExpenseFormAction.CUSTOM -> R.string.preset_sheet_title_custom
                    }
                ),
                style = MaterialTheme.typography.titleLarge
            )
            if (action == ExpenseFormAction.CUSTOM && presetName != null) {
                Text(
                    text = stringResource(R.string.preset_sheet_from, presetName),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        IconButton(onClick = onClose) {
            Icon(Icons.Default.Close, contentDescription = stringResource(R.string.cd_close))
        }
    }
}

@Composable
private fun AmountHero(
    state: TextFieldState,
    placeholder: String,
    autoFocus: Boolean,
    clearOnFocus: Boolean,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme
    val focusRequester = remember { FocusRequester() }
    var focused by remember { mutableStateOf(false) }
    val amountLabel = stringResource(R.string.preset_sheet_amount)

    LaunchedEffect(autoFocus) {
        if (autoFocus) focusRequester.requestFocus()
    }

    val amountStyle = MaterialTheme.typography.displayMedium.copy(
        fontWeight = FontWeight.Bold,
        color = colors.onSurface
    )
    // Size the field to its text so the ₱ sits beside the number and the pair stays centred.
    val measurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val shownText = state.text.toString().ifEmpty { placeholder }
    val fieldWidth = with(density) {
        measurer.measure(shownText, amountStyle, maxLines = 1).size.width.toDp()
    } + 4.dp

    Column(modifier = modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                // One node for TalkBack: "Amount" plus the ₱ and the field's own text/edit actions.
                .semantics(mergeDescendants = true) { contentDescription = amountLabel }
                .pointerInput(Unit) { detectTapGestures { focusRequester.requestFocus() } }
        ) {
            Text(
                text = "₱",
                style = MaterialTheme.typography.headlineSmall,
                color = colors.onSurfaceVariant
            )
            Spacer(Modifier.width(4.dp))
            BasicTextField(
                state = state,
                textStyle = amountStyle,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                inputTransformation = InputTransformation {
                    if (!AmountExpression.matches(asCharSequence())) revertAllChanges()
                },
                lineLimits = TextFieldLineLimits.SingleLine,
                cursorBrush = SolidColor(colors.primary),
                decorator = { innerTextField ->
                    Box {
                        if (state.text.isEmpty()) {
                            Text(
                                text = placeholder,
                                style = amountStyle.copy(color = colors.onSurfaceVariant.copy(alpha = 0.4f))
                            )
                        }
                        innerTextField()
                    }
                },
                modifier = Modifier
                    .width(fieldWidth)
                    .focusRequester(focusRequester)
                    .onFocusChanged {
                        if (it.isFocused && !focused && clearOnFocus) state.clearText()
                        focused = it.isFocused
                    }
            )
        }
        Spacer(Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .width(200.dp)
                .height(1.dp)
                .background(if (focused) colors.primary else colors.onSurfaceVariant.copy(alpha = 0.4f))
        )
    }
}

@Composable
private fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(text = text, style = MaterialTheme.typography.titleSmall, modifier = modifier)
}

@Composable
private fun CategoryChipRow(
    selected: Category,
    onSelect: (Category) -> Unit,
) {
    val listState = rememberLazyListState()
    LaunchedEffect(Unit) {
        listState.scrollToItem(PresetSheetCategories.indexOf(selected).coerceAtLeast(0))
    }
    LazyRow(
        state = listState,
        contentPadding = PaddingValues(horizontal = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .selectableGroup()
    ) {
        items(PresetSheetCategories, key = { it.name }) { category ->
            CategoryChip(
                category = category,
                selected = category == selected,
                locked = false,
                onClick = { onSelect(category) }
            )
        }
    }
}

@Composable
private fun CategoryChip(
    category: Category,
    selected: Boolean,
    locked: Boolean,
    onClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val color = category.color()
    val lockedLabel = stringResource(R.string.preset_sheet_category_locked, category.getDisplayName())
    val interaction = if (onClick != null) {
        Modifier.selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
    } else {
        Modifier.clearAndSetSemantics { contentDescription = lockedLabel }
    }
    ChipFrame(
        selected = selected,
        accent = color,
        interaction = interaction,
        modifier = modifier,
        interactive = onClick != null,
        startPadding = 6
    ) {
        CategoryIconCircle(category = category, size = 28.dp)
        Spacer(Modifier.width(8.dp))
        Text(category.getDisplayName(), style = MaterialTheme.typography.labelLarge)
        if (locked) {
            Spacer(Modifier.width(6.dp))
            Icon(
                imageVector = Icons.Default.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

/** 40dp pill: unselected is a 1dp outline; selected fills with [accent] at 20% and a 1.5dp accent border. */
@Composable
private fun ChipFrame(
    selected: Boolean,
    accent: Color,
    interaction: Modifier,
    modifier: Modifier = Modifier,
    interactive: Boolean = true,
    startPadding: Int = 12,
    content: @Composable () -> Unit,
) {
    val outline = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        modifier = modifier
            .then(if (interactive) Modifier.minimumInteractiveComponentSize() else Modifier)
            .height(40.dp)
            .clip(CircleShape)
            .background(if (selected) accent.copy(alpha = 0.2f) else Color.Transparent)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) accent else outline,
                shape = CircleShape
            )
            .then(interaction)
            .padding(start = startPadding.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        content()
    }
}

private val PickedDateFormat: DateTimeFormatter
    get() = DateTimeFormatter.ofPattern("EEE, d MMM", Locale.getDefault())

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateRow(
    date: LocalDateTime,
    onDateChange: (LocalDateTime) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showPicker by rememberSaveable { mutableStateOf(false) }
    val chip = dateChipFor(date.toLocalDate(), LocalDate.now())
    val primary = MaterialTheme.colorScheme.primary

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionLabel(stringResource(R.string.preset_sheet_date))
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.selectableGroup()
        ) {
            DateChipButton(
                label = stringResource(R.string.preset_sheet_today),
                selected = chip == DateChip.TODAY,
                accent = primary,
                onClick = { onDateChange(LocalDateTime.now()) }
            )
            DateChipButton(
                label = stringResource(R.string.preset_sheet_yesterday),
                selected = chip == DateChip.YESTERDAY,
                accent = primary,
                onClick = { onDateChange(LocalDateTime.now().minusDays(1)) }
            )
            DateChipButton(
                label = if (chip == DateChip.PICKED) date.format(PickedDateFormat)
                else stringResource(R.string.preset_sheet_pick_date),
                selected = chip == DateChip.PICKED,
                accent = primary,
                icon = Icons.Default.CalendarMonth,
                onClick = { showPicker = true }
            )
        }
    }

    if (showPicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = date.toLocalDate().toPickerMillis()
        )
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let {
                        onDateChange(pickedDateAt(it, LocalDateTime.now()))
                    }
                    showPicker = false
                }) { Text(stringResource(R.string.btn_ok)) }
            },
            dismissButton = {
                TextButton(onClick = { showPicker = false }) {
                    Text(stringResource(R.string.btn_cancel))
                }
            }
        ) {
            DatePicker(state = pickerState, showModeToggle = false, title = null, headline = null)
        }
    }
}

@Composable
private fun DateChipButton(
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    icon: ImageVector? = null,
) {
    ChipFrame(
        selected = selected,
        accent = accent,
        interaction = Modifier.selectable(selected = selected, role = Role.RadioButton, onClick = onClick),
        startPadding = if (icon != null) 8 else 12
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(label, style = MaterialTheme.typography.labelLarge)
    }
}

private val CoffeePreset = ExpensePreset(
    id = 1,
    amount = 14000L,
    category = Category.BEVERAGE,
    type = "Coffee"
)

@Composable
private fun SheetPreview(content: @Composable () -> Unit) {
    LazyWalletTheme {
        val colors = MaterialTheme.colorScheme
        Surface(color = colors.primary.copy(alpha = 0.11f).compositeOver(colors.surface)) {
            content()
        }
    }
}

@Preview
@Composable
private fun ExpensePresetSheetAddPreview() = SheetPreview {
    ExpensePresetSheetContent(
        selectedPreset = null,
        action = ExpenseFormAction.ADD,
        isSaving = false,
        onClose = {},
        onSavePreset = { _, _, _, _ -> },
        onLogCustom = { _, _, _ -> }
    )
}

@Preview
@Composable
private fun ExpensePresetSheetCustomPreview() = SheetPreview {
    ExpensePresetSheetContent(
        selectedPreset = CoffeePreset,
        action = ExpenseFormAction.CUSTOM,
        isSaving = false,
        onClose = {},
        onSavePreset = { _, _, _, _ -> },
        onLogCustom = { _, _, _ -> }
    )
}

@Preview
@Composable
private fun ExpensePresetSheetEditPreview() = SheetPreview {
    ExpensePresetSheetContent(
        selectedPreset = CoffeePreset,
        action = ExpenseFormAction.EDIT,
        isSaving = false,
        onClose = {},
        onSavePreset = { _, _, _, _ -> },
        onLogCustom = { _, _, _ -> }
    )
}
