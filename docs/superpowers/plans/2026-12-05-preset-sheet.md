# Preset Sheet Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Replace the Home preset dialog (`ExpensePresetDialog`) with one modal bottom sheet for its three modes (ADD, CUSTOM, EDIT), with the Date row shown only in CUSTOM.

**Architecture:** The ViewModel keeps its events; it stops taking a date for presets (ADD stamps now, EDIT keeps `createdAt`). Form rules that can be tested without Compose (amount resolution, date chips, picker conversion, chip order) live in a small pure-Kotlin file. The sheet composable replaces the dialog file and calls those helpers.

**Tech Stack:** Kotlin, Jetpack Compose Material 3 (`ModalBottomSheet`, `DatePickerDialog`), JUnit4 + Truth + coroutines-test.

**Spec:** `docs/superpowers/specs/2026-12-05-preset-sheet-design.md`, which defers layout and behaviour to `docs/screens/redesign/expense-preset-modal/LAZY_WALLET_PRESET_SHEET_HANDOVER.md` (untracked; read both). Mockups: the two zips in that folder.

## Global Constraints

- Never commit anything under `docs/screens/`. No F0x/Pxx in commit messages. Never create worktrees. Branch: `feat/preset-sheet` (exists).
- Do not touch `presentation/screen/expenselist/components/ExpenseForm.kt` or `ui/theme/Theme.kt`.
- Colours: `MaterialTheme.colorScheme` roles; category colours via the existing `Category.color()` (`presentation/model`). Do not create `CategoryColors.kt`.
- Money is cents (`Long`). The amount string handed to the ViewModel is pesos; `parseAmountExpression` converts ("10" -> 1000L).
- `strings.xml`: escape apostrophes (`Couldn\'t`).
- UI copy is exactly the handover's (titles, subtitle "From preset · <name>", buttons "Save preset" / "Add ₱<amount>" / "Update", "Name", "Category", "Date", "Today", "Yesterday", "Pick date", "Close").
- Date row only in CUSTOM. Today = now; Yesterday = now minus 1 day; Pick date = picked day at the current time of day.
- Before UI work read `docs/compose-gotchas.md`.

## Review Focus

- **A prefilled preset of ₱1,000 or more.** Today the amount field is prefilled with `toCurrency()` ("1,234.56"), which `parseAmountExpression` reads as 1 + 234.56. Expect the saved/logged amount to equal the preset's. Pinned by `plainPesos` tests in Task 2; the sheet must prefill with `plainPesos`.
- **Clearing a prefilled amount and leaving it blank.** Today the fallback is `selectedPreset.amount.toString()` (cents as pesos, 100x too large). Expect the preset's amount. Pinned by `amountToSubmit` tests in Task 2.
- **Amount text with no digits ("-", ".", "+").** Expect the button disabled, not a ₱0 save. Pinned in Task 2.
- **Picking a date when the phone is not on UTC.** Expect the picked calendar day, at the current time (not 08:00, not the day before). Pinned by `pickedDateAt` tests in Task 2.
- **Keyboard open in the sheet.** Expect the button above the keyboard and the content scrollable. Not unit-testable: listed for the user's device check.

---

### Task 1: ViewModel stops taking a date for presets

**Files:**
- Modify: `app/src/main/java/com/luna/budgetapp/presentation/screen/expensepreset/ExpensePresetViewModel.kt` (`saveExpensePreset`, ~line 174)
- Modify: `app/src/main/java/com/luna/budgetapp/presentation/screen/expensepreset/ExpensePresetStateEvents.kt` (`Event.ConfirmExpenseFormDialog`: remove `date`)
- Test: `app/src/test/java/com/luna/budgetapp/presentation/screen/expensepreset/ExpensePresetViewModelTest.kt`

**Interfaces:**
- Produces: `Event.ConfirmExpenseFormDialog(id: Long?, category: Category, type: String, amount: String)` (no date). `Event.AddExpense(..., customDate: LocalDateTime?)` is unchanged.

- [ ] **Step 1: Write the failing tests** (the test clock is `2026-11-26T18:05Z`, UTC)

```kotlin
@Test
fun `new preset is stamped with the clock`() = runTest {
    val job = launch { viewModel.uiState.collect {} }
    runCurrent()
    viewModel.onEvent(Event.AddExpensePreset(null, ExpenseFormAction.ADD))
    runCurrent()
    viewModel.onEvent(Event.ConfirmExpenseFormDialog(null, Category.FOOD, "New", "10"))
    runCurrent()
    assertThat(presets.single().createdAt).isEqualTo(LocalDateTime.of(2026, 11, 26, 18, 5))
    job.cancel()
}

@Test
fun `editing a preset keeps its createdAt`() = runTest {
    val created = LocalDateTime.of(2025, 1, 2, 3, 4)
    fakeExpensePresetRepo.addExpensePreset(dummyPreset.copy(createdAt = created))
    val job = launch { viewModel.uiState.collect {} }
    runCurrent()
    viewModel.onEvent(Event.EditExpensePreset(presets.single(), ExpenseFormAction.EDIT))
    runCurrent()
    viewModel.onEvent(Event.ConfirmExpenseFormDialog(presets.single().id, Category.FOOD, "Edited", "20"))
    runCurrent()
    assertThat(presets.single().createdAt).isEqualTo(created)
    assertThat(presets.single().amount).isEqualTo(2000L)
    job.cancel()
}
```

(Use the preset's actual id as stored by the fake; adjust `dummyPreset` seeding to whatever the fake assigns.)

- [ ] **Step 2: Run and confirm the edit test fails** (createdAt overwritten with now)

Run: `./gradlew testDebugUnitTest --tests "*ExpensePresetViewModelTest*"`
Expected: `editing a preset keeps its createdAt` FAILS.

- [ ] **Step 3: Implement**

Remove `date` from `ConfirmExpenseFormDialog` and from `saveExpensePreset(id, category, type, amount)`. `createdAt = if (id == null) LocalDateTime.now(clock) else (dialog.selectedPreset?.createdAt ?: LocalDateTime.now(clock))`. Update the `onEvent` branch. The Route call site will not compile until Task 3; in this task, change the Route's `ConfirmExpenseFormDialog(...)` calls to drop `date` (keep the old dialog otherwise), so the build stays green.

- [ ] **Step 4: Run tests**

Run: `./gradlew testDebugUnitTest --tests "*ExpensePresetViewModelTest*"`
Expected: all PASS.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/luna/budgetapp/presentation/screen/expensepreset/ app/src/test/java/com/luna/budgetapp/presentation/screen/expensepreset/ExpensePresetViewModelTest.kt
git commit -m "fix: keep a preset's creation date when editing it"
```

---

### Task 2: Pure form rules for the sheet

**Files:**
- Create: `app/src/main/java/com/luna/budgetapp/presentation/screen/expensepreset/components/PresetSheetRules.kt`
- Test: `app/src/test/java/com/luna/budgetapp/presentation/screen/expensepreset/components/PresetSheetRulesTest.kt`

**Interfaces:**
- Produces (all top-level, `internal` or public):
  - `val PresetSheetCategories: List<Category>` = FOOD, DATE, BEVERAGE, HOUSE, COMMUTE, BILLS, GROCERY, FITNESS, PERSONAL, LEISURE, OTHERS.
  - `fun Long.plainPesos(): String` — cents to pesos with 2 decimals, no grouping, `Locale.ROOT` (14000L -> "140.00", 123456L -> "1234.56", -500L -> "-5.00").
  - `fun amountToSubmit(text: String, fallbackCents: Long?): String?` — the pesos string to send to the ViewModel, or null when the form is invalid. Blank text -> `fallbackCents?.plainPesos()`. Non-blank text with no digit -> null. Otherwise the text unchanged.
  - `fun amountCents(text: String, fallbackCents: Long?): Long?` = `amountToSubmit(...)?.let(::parseAmountExpression)` (for the CUSTOM button label).
  - `enum class DateChip { TODAY, YESTERDAY, PICKED }`
  - `fun dateChipFor(date: LocalDate, today: LocalDate): DateChip`
  - `fun pickedDateAt(utcMillis: Long, now: LocalDateTime): LocalDateTime` — the picker's millis read as a UTC date, at `now`'s time of day.
  - `fun LocalDate.toPickerMillis(): Long` — UTC midnight of this date.

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test fun `plainPesos has no grouping`() {
    assertThat(123456L.plainPesos()).isEqualTo("1234.56")
    assertThat(14000L.plainPesos()).isEqualTo("140.00")
}
@Test fun `blank amount falls back to the preset in pesos`() {
    assertThat(amountToSubmit("", 14000L)).isEqualTo("140.00")
    assertThat(amountCents("  ", 14000L)).isEqualTo(14000L)
}
@Test fun `blank amount without a preset is invalid`() {
    assertThat(amountToSubmit("", null)).isNull()
}
@Test fun `amount without digits is invalid`() {
    listOf("-", ".", "+", "-.").forEach { assertThat(amountToSubmit(it, 14000L)).isNull() }
}
@Test fun `sum expression resolves for the button label`() {
    assertThat(amountCents("100+50", 14000L)).isEqualTo(15000L)
}
@Test fun `date chips`() {
    val today = LocalDate.of(2026, 11, 26)
    assertThat(dateChipFor(today, today)).isEqualTo(DateChip.TODAY)
    assertThat(dateChipFor(today.minusDays(1), today)).isEqualTo(DateChip.YESTERDAY)
    assertThat(dateChipFor(today.minusDays(3), today)).isEqualTo(DateChip.PICKED)
    assertThat(dateChipFor(today.plusDays(1), today)).isEqualTo(DateChip.PICKED)
}
@Test fun `picked date keeps the current time of day`() {
    val now = LocalDateTime.of(2026, 11, 26, 18, 5)
    val millis = LocalDate.of(2026, 11, 23).toPickerMillis()
    assertThat(pickedDateAt(millis, now)).isEqualTo(LocalDateTime.of(2026, 11, 23, 18, 5))
}
@Test fun `picker millis round-trip regardless of default zone`() {
    val original = TimeZone.getDefault()
    try {
        listOf("Asia/Manila", "America/Los_Angeles").forEach { id ->
            TimeZone.setDefault(TimeZone.getTimeZone(id))
            val d = LocalDate.of(2026, 1, 1)
            assertThat(pickedDateAt(d.toPickerMillis(), LocalDateTime.of(2026, 5, 5, 0, 30)).toLocalDate()).isEqualTo(d)
        }
    } finally { TimeZone.setDefault(original) }
}
@Test fun `category order puts Others last`() {
    assertThat(PresetSheetCategories).containsExactlyElementsIn(Category.entries)
    assertThat(PresetSheetCategories.last()).isEqualTo(Category.OTHERS)
    assertThat(PresetSheetCategories.first()).isEqualTo(Category.FOOD)
}
```

- [ ] **Step 2: Run and confirm they fail** (unresolved references)

Run: `./gradlew testDebugUnitTest --tests "*PresetSheetRulesTest*"`
Expected: compilation FAIL.

- [ ] **Step 3: Implement the functions above in `PresetSheetRules.kt`**

No `ZoneId.systemDefault()` anywhere in this file; use `ZoneOffset.UTC` for picker conversion.

- [ ] **Step 4: Run tests**

Run: `./gradlew testDebugUnitTest --tests "*PresetSheetRulesTest*"`
Expected: all PASS.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/luna/budgetapp/presentation/screen/expensepreset/components/PresetSheetRules.kt app/src/test/java/com/luna/budgetapp/presentation/screen/expensepreset/components/PresetSheetRulesTest.kt
git commit -m "feat: add form rules for the preset sheet"
```

---

### Task 3: The bottom sheet

**Files:**
- Create: `app/src/main/java/com/luna/budgetapp/presentation/screen/expensepreset/components/ExpensePresetSheet.kt`
- Delete: `app/src/main/java/com/luna/budgetapp/presentation/screen/expensepreset/components/ExpensePresetDialog.kt` (move `enum class ExpenseFormAction { EDIT, ADD, CUSTOM }` into the new file, same package)
- Modify: `app/src/main/java/com/luna/budgetapp/presentation/screen/expensepreset/ExpensePresetRoute.kt` (the `DialogState.ExpenseForm` branch, ~line 229)
- Modify: `app/src/main/res/values/strings.xml`

**Interfaces:**
- Consumes: Task 1 `ConfirmExpenseFormDialog(id, category, type, amount)`; Task 2 rules; existing `Event.AddExpense(preset, customAmount, customType, customDate)`; `Category.color()`, `getCategoryIcon`-style helper used by `CategoryIconCircle`.
- Produces:

```kotlin
@Composable
fun ExpensePresetSheet(
    selectedPreset: ExpensePreset?,
    action: ExpenseFormAction,
    isSaving: Boolean,
    onDismissRequest: () -> Unit,
    onSavePreset: (id: Long?, category: Category, name: String, amountPesos: String) -> Unit,
    onLogCustom: (amountPesos: String, name: String, date: LocalDateTime) -> Unit,
    modifier: Modifier = Modifier,
)
```

Route wiring: ADD -> `ConfirmExpenseFormDialog(null, …)`; EDIT -> `ConfirmExpenseFormDialog(id, …)`; CUSTOM -> `Event.AddExpense(dialog.selectedPreset!!, amountPesos, name, date)`.

- [ ] **Step 1: Build the sheet to the handover, sections 1 to 4**, with these specifics:
  - `rememberModalBottomSheetState(skipPartiallyExpanded = true)`; container `primary` at 11% composited over `surface` (opaque); top corners 28dp; standard drag handle; padding 24/16/24 + navigation-bar inset; `imePadding()`; content `verticalScroll`.
  - Close button: `sheetState.hide()` then `onDismissRequest()` (so it animates); scrim/swipe call `onDismissRequest` directly.
  - Amount: `rememberTextFieldState(selectedPreset?.amount?.plainPesos() ?: "")`, keep today's input filter regex (`^\s*-?\d*(\.\d*)?(?:[+-]\d*(\.\d*)?)*\s*$`) and clear-on-focus in CUSTOM and EDIT. Autofocus only in ADD (`FocusRequester` in a `LaunchedEffect`).
  - Name: `selectedPreset?.type ?: ""`, clear-on-focus in CUSTOM and EDIT; in ADD selecting a category clears it. Submitted name = text if not blank, else `selectedPreset?.type ?: ""` (the ViewModel turns "" into the category name).
  - Button: enabled when `amountToSubmit(text, selectedPreset?.amount) != null && !isSaving`. CUSTOM label "Add " + `amountCents(...)?.toPeso()` (falls back to "Add" when null); content description equals the label.
  - Category chips from `PresetSheetCategories`; ADD default `FOOD`; prefilled modes show the preset's category locked (semantics "Category <name>, locked"). Scroll the selected chip into view on open.
  - Date row (CUSTOM only): state `var date by rememberSaveable { mutableStateOf(LocalDateTime.now()) }`. Today -> `LocalDateTime.now()`; Yesterday -> `now().minusDays(1)`; Pick date opens M3 `DatePickerDialog` with `initialSelectedDateMillis = date.toLocalDate().toPickerMillis()`, confirm -> `pickedDateAt(millis, LocalDateTime.now())`. Selected chip = `dateChipFor(date.toLocalDate(), LocalDate.now())`; when PICKED the third chip reads `date.format("EEE, d MMM")` (default locale) in the selected style.
  - Previews per handover §6 (ADD, CUSTOM, EDIT).
- [ ] **Step 2: Strings.** Add new keys for every new copy item in Global Constraints plus "From preset · %1$s", "Add %1$s" and "Category %1$s, locked". Remove `add_expense_preset`, `edit_expense_preset`, `add_custom_expense`, `select_category`, `cd_dropdown_arrow`, `form_type`, `select_date`, `form_date` only if `grep -rn "R.string.<key>" app/src/main` shows no other use.
- [ ] **Step 3: Wire the Route and delete the old dialog file.**
- [ ] **Step 4: Verify**

Run: `./gradlew testDebugUnitTest assembleDebug`
Expected: BUILD SUCCESSFUL, all tests pass. `grep -rn "ExpensePresetDialog" app/src` prints nothing.

- [ ] **Step 5: Commit**

```bash
git add app/src/main/java/com/luna/budgetapp/presentation/screen/expensepreset/ app/src/main/res/values/strings.xml
git commit -m "feat: turn the preset dialog into a bottom sheet"
```

- [ ] **Step 6: Device check (user).** On an emulator or the user's device: each mode's wording and locks; ADD autofocuses the amount; keyboard never covers the button; dismiss by scrim, swipe and close; CUSTOM with Yesterday and a picked date shows the right day and time in Recently added; a ₱1,000+ preset logs the right amount; TalkBack reads chips and the locked category.
