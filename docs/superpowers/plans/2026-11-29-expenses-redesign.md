# F16 Expenses Redesign Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Rebuild the Expenses tab as a day-grouped timeline with a real top bar, range summary, category filter chips and a restyled filter dialog; remove the donut and search FAB.

**Architecture:** Data: three new Room queries that share one search-clause constant (summary count+total, per-day totals, per-category totals ignoring the category filter), exposed through repository + one use case each. VM: pure helpers for chip state/toggling and paging day separators; chip taps reuse the existing Custom-profile write path. UI: Route rewritten around a `LazyColumn` of paged `ExpenseListItem`s.

**Tech Stack:** Kotlin, Jetpack Compose + Material 3, Room, Paging 3 (`insertSeparators`), Koin, JUnit4 + Truth + Turbine + MockK + paging-testing.

**Spec:** `docs/superpowers/specs/2026-11-29-expenses-redesign-design.md` (read it; mockups referenced there carry exact dimensions).

## Global Constraints

- Branch `feat/expenses-redesign` (exists). Implementers never commit; the controller commits per task.
- Money is `Long` cents. Rows, header totals and the summary use `Long.toPeso()` ("₱1,234.56"); chip amounts use `Long.toWholePeso()` ("₱1,120").
- Colours via `MaterialTheme.colorScheme`; category colours only via `Category.color()` (Task 2). Don't edit `Theme.kt`.
- Don't change the look of ExpensePreset, Budget or BudgetDetails. `CategoryFilter` (used by `budget/components/BudgetDialog.kt`) stays unchanged.
- New user-visible text goes in `res/values/strings.xml` (escape apostrophes). Icon-only buttons get a `contentDescription`; touch targets ≥ 48dp.
- "All" is the literal profile name for no filtering (used as `"All"` in the codebase); `Constants.CUSTOM` = `"Custom"`.
- New use cases, repository methods: register in `di/appModule.kt`; extend `FakeExpenseRepository`; update every hand-built `ExpenseUseCases(...)` in tests: `ExpenseListViewModelTest`, `AnalysisViewModelTest`, `ExpensePresetViewModelTest`, `BudgetDetailsViewModelTest`, `BudgetViewModelTest`.
- Check after each task: `./gradlew testDebugUnitTest` and `./gradlew assembleDebug` both pass.
- VM tests: `launch { viewModel.uiState.collect {} }` then `runCurrent()`/`advanceUntilIdle()` before reading `.value` (see `tracker/Learnings.md`).

## Review Focus

1. Search active + chip selected with no matches: the selected chip stays at ₱0 and can be tapped off (Task 3 test `selected chip with no matching spend stays at zero`).
2. Two expenses on the same day split across pages, or a day header at a page boundary: exactly one header per day, newest day first (Task 3 test `day headers are inserted once per day in descending order`).
3. Expenses at 23:59 and 00:01 local time land under different day headers, matching the SQL `'localtime'` grouping (Task 3 test `day header uses local date of expense`, Task 1 fake grouping by `date.toLocalDate()`).
4. Removing the last selected chip returns to "All" and the list shows every category again (Task 3 test `removing last chip returns to All`).
5. Closing inline search clears the query and the summary/day totals return to unfiltered values (Task 4 manual check; Task 3 test `summary follows search query`).

---

### Task 1: Data layer: summary, per-day totals, per-category totals with search

**Files:**
- Modify: `app/src/main/java/com/luna/budgetapp/data/local/dao/ExpenseDao.kt`
- Create: `app/src/main/java/com/luna/budgetapp/domain/model/ExpenseSummary.kt`
- Modify: `app/src/main/java/com/luna/budgetapp/domain/repository/ExpenseRepository.kt`, `data/local/repository/ExpenseRepositoryImpl.kt`
- Create: `domain/usecase/expense/ObserveExpenseSummaryUseCase.kt`, `ObserveDailyTotalsInRangeUseCase.kt`, `ObserveCategoryTotalsMatchingUseCase.kt`
- Modify: `domain/usecase/ExpenseUseCases.kt`, `di/appModule.kt`
- Modify (tests): `app/src/test/.../domain/repository/FakeExpenseRepository.kt`, the five VM tests listed in Global Constraints
- Test: `app/src/test/java/com/luna/budgetapp/domain/usecase/expense/ExpenseRangeQueriesTest.kt`

**Interfaces:**
- Produces (domain): `data class ExpenseSummary(val count: Int, val total: Long)`.
- Produces (repository):
  - `fun getExpenseSummary(categories: List<String>, start: LocalDateTime, end: LocalDateTime, query: String): Flow<ExpenseSummary>`
  - `fun getDailyTotalsInRange(categories: List<String>, start: LocalDateTime, end: LocalDateTime, query: String): Flow<List<DailyTotal>>` (newest day first)
  - `fun getCategoryTotalsMatching(start: LocalDateTime, end: LocalDateTime, query: String): Flow<List<CategoryTotalProjection>>` (all categories, highest total first)
- Produces (use cases, `operator fun invoke` with the same parameters as the repository method): `ObserveExpenseSummaryUseCase`, `ObserveDailyTotalsInRangeUseCase`, `ObserveCategoryTotalsMatchingUseCase`; `ExpenseUseCases` fields `observeExpenseSummary`, `observeDailyTotalsInRange`, `observeCategoryTotalsMatching`.

- [ ] **Step 1: Write the failing tests** in `ExpenseRangeQueriesTest` against `FakeExpenseRepository` through the use cases. Fixture: Food 250.00 "Lunch" 2026-11-26 12:30, Beverage 140.00 "Coffee" 2026-11-26 08:15, Commute 60.00 "Jeepney" 2026-11-25 18:05, Food 190.00 "Lunch" 2026-11-25 12:10; range 2026-11-24 00:00 to 2026-11-26 23:59:59.
  - `summary counts and sums filtered rows`: categories = [FOOD, BEVERAGE], query "" → `ExpenseSummary(3, 58000L)`.
  - `summary follows search query`: all categories, query "lunch" → `ExpenseSummary(2, 44000L)`.
  - `daily totals are per local day newest first`: all categories, query "" → `[DailyTotal(2026-11-26, 39000), DailyTotal(2026-11-25, 25000)]`.
  - `daily totals follow categories and query`: categories = [FOOD], query "" → `[(26th, 25000), (25th, 19000)]`.
  - `category totals cover all categories and follow query`: query "" → FOOD 44000, BEVERAGE 14000, COMMUTE 6000 in that order; query "coffee" → only BEVERAGE 14000.
- [ ] **Step 2: Run** `./gradlew testDebugUnitTest --tests "*ExpenseRangeQueriesTest"`. Expected: FAIL (unresolved references).
- [ ] **Step 3: DAO.** Add a top-level `private const val SEARCH_CLAUSE` holding the existing search text (`(:query = '' OR type LIKE '%' || :query || '%' ESCAPE '\' OR name LIKE ... OR category LIKE ...)`) and use it, by string concatenation in `@Query`, in the two existing paged queries and the three new ones, so all filter identically. New queries:
  - `getExpenseSummary(categories, start, end, query): Flow<ExpenseSummaryProjection>` → `SELECT COUNT(*) AS count, COALESCE(SUM(amount), 0) AS total ... WHERE date BETWEEN :start AND :end AND category IN (:categories) AND $SEARCH_CLAUSE` (projection class in `data/local/` next to the others, or reuse the domain class if Room accepts it, as `CategoryTotalProjection` does).
  - `getDailyTotalsInRange(...)`: `strftime('%Y-%m-%d', date / 1000, 'unixepoch', 'localtime') AS day, SUM(amount) AS total`, same WHERE, `GROUP BY day ORDER BY day DESC` → `DailyTotalProjection`; map to `DailyTotal` the same way `getAllDailyTotals` does.
  - `getCategoryTotalsMatching(start, end, query)`: `category, SUM(amount) AS total`, date + search only, `GROUP BY category ORDER BY total DESC`.
- [ ] **Step 4: Repository, use cases, DI, fake.** Implement in `ExpenseRepositoryImpl` (Room reads only, no Firestore). Fake: filter its `expensesFlow` with the same rules it already uses for paging (`matches(query)`), group by `date.toLocalDate()`. Add the three use cases to `ExpenseUseCases` and `appModule.kt`; in the five VM tests add the new fields (`mockk(relaxed = true)` where the test doesn't care; real use cases on the fake in `ExpenseListViewModelTest`).
- [ ] **Step 5: Run** `./gradlew testDebugUnitTest` and `./gradlew assembleDebug`. Expected: all PASS, build OK (Room validates the new SQL at compile time).
- [ ] **Step 6: Commit** `feat(F16): range summary, day totals and searchable category totals`.

---

### Task 2: Shared category colour and icon circle

**Files:**
- Modify: `app/src/main/java/com/luna/budgetapp/presentation/model/CategoryUi.kt`
- Modify: `presentation/screen/expensepreset/components/LastLoggedStrip.kt`, `RecentlyAddedSheet.kt`, `PresetTileGrid.kt`
- Create: `presentation/screen/components/CategoryIconCircle.kt`
- Test: `app/src/test/java/com/luna/budgetapp/presentation/model/CategoryUiTest.kt`

**Interfaces:**
- Produces: `fun Category.color(): Color` and `fun Category.icon(): ImageVector` in `CategoryUi.kt` (both read `CategoryOptions`); `@Composable fun CategoryIconCircle(category: Category, size: Dp, modifier: Modifier = Modifier, iconSize: Dp = size * 0.5f)`: circle background `category.color().copy(alpha = 0.35f)`, icon tinted `category.color()`, `contentDescription = null` (rows describe themselves).

- [ ] **Step 1: Write the failing test** `every category has a colour and icon`: for each `Category.entries`, `color()` equals `CategoryOptions.valueOf(name).chartColor` and `icon()` equals its `icon`.
- [ ] **Step 2: Run** `./gradlew testDebugUnitTest --tests "*CategoryUiTest"`. Expected: FAIL.
- [ ] **Step 3: Implement** the two extensions; delete `internal fun Category.tileColor()` from `LastLoggedStrip.kt` and switch its three callers to `color()` (no visual change). Write `CategoryIconCircle` with a `@Preview` row of all 11 categories.
- [ ] **Step 4: Run** `./gradlew testDebugUnitTest` and `./gradlew assembleDebug`. Expected: PASS.
- [ ] **Step 5: Commit** `feat(F16): shared Category.color() and CategoryIconCircle`.

---

### Task 3: ViewModel: chips, summary, day totals, paged day headers

**Files:**
- Create: `app/src/main/java/com/luna/budgetapp/presentation/screen/expenselist/model/CategoryChips.kt`
- Create: `presentation/screen/expenselist/model/ExpenseListItem.kt`
- Modify: `expenselist/ExpenseListStateEvents.kt`, `expenselist/ExpenseListViewModel.kt`
- Test: `app/src/test/java/com/luna/budgetapp/presentation/screen/expenselist/CategoryChipsTest.kt`, `ExpenseListItemTest.kt`; modify `app/src/test/java/com/luna/budgetapp/expenselist/ExpenseListViewModelTest.kt`

**Interfaces:**
- Consumes: Task 1 use cases.
- Produces:
  - `data class CategoryChip(val category: Category, val total: Long, val selected: Boolean)`
  - `fun buildCategoryChips(totals: List<CategoryTotalProjection>, profile: CategoryProfileState): List<CategoryChip>`: one chip per total > 0 in the given order; `selected = profile.activeProfile != "All" && profile.selectedCategoryMap[category] == true`; then append, at the end, a ₱0 chip for each selected category missing from `totals`.
  - `fun CategoryProfileState.toggle(category: Category): Map<Category, Boolean>?`: under "All" → only `category` true; otherwise flip `category`; returns `null` when no category is left true (caller switches to "All").
  - `sealed interface ExpenseListItem { data class DayHeader(val date: LocalDate) ; data class Row(val expense: Expense) }` and `fun PagingData<Expense>.withDayHeaders(): PagingData<ExpenseListItem>` using `map { Row(it) }.insertSeparators { before, after -> DayHeader(after.date.toLocalDate()) when after != null && (before == null || before.date.toLocalDate() != after.date.toLocalDate()) }`.
  - `UiState.Success` fields: `expensesState: ExpensesState(totalAmount: Long, count: Int)`, `categoryChips: List<CategoryChip>`, `dayTotals: Map<LocalDate, Long>`; remove `chartDataState` / `ChartDataState`.
  - `Event.ToggleCategoryChip(val category: Category)`; remove `Event.ResetCategoryFilters` (and its test at `ExpenseListViewModelTest.kt:203`).
  - `val expensesPagingFlow: Flow<PagingData<ExpenseListItem>>`.

- [ ] **Step 1: Write the failing pure-function tests.**
  - `CategoryChipsTest`: `chips under All are all unselected`; `saved profile marks its categories selected`; `selected chip with no matching spend stays at zero` (profile Custom {FOOD, DATE}, totals [FOOD 1000] → chips [FOOD 1000 selected, DATE 0 selected]); `toggle under All selects only that category`; `toggle adds and removes under Custom`; `removing last chip returns null` (Custom {FOOD}, toggle FOOD → null).
  - `ExpenseListItemTest` (paging-testing `asSnapshot` on `flowOf(PagingData.from(list)).map { it.withDayHeaders() }`): `day headers are inserted once per day in descending order` (26th ×2, 25th ×2 → [H26, R, R, H25, R, R]); `day header uses local date of expense` (23:59 on 25th and 00:01 on 26th → two headers).
- [ ] **Step 2: Run** `./gradlew testDebugUnitTest --tests "*CategoryChipsTest" --tests "*ExpenseListItemTest"`. Expected: FAIL.
- [ ] **Step 3: Implement** the helpers in the two model files.
- [ ] **Step 4: Write the failing VM tests** in `ExpenseListViewModelTest` (Task 1 fixture style; set the date filter to Custom over the fixture days via `Event.SelectDateRange`):
  - `summary follows categories and search query` (counts and totals match Task 1's expected values after `SearchQueryChanged("lunch")`, after `advanceTimeBy(301)` for the debounce if the summary uses the debounced query).
  - `toggle chip under All applies Custom with only that category`: after `ToggleCategoryChip(FOOD)`, `categoryProfileState.activeProfile == "Custom"` and only FOOD true; `categoryChips` FOOD selected.
  - `removing last chip returns to All`: then `ToggleCategoryChip(FOOD)` again → activeProfile "All", no chip selected.
  - `chips use totals that ignore the category filter`: with Custom {FOOD}, chips still include BEVERAGE and COMMUTE.
  - `day totals follow filters` → `dayTotals` equals the Task 1 expected map for the same filter.
- [ ] **Step 5: Implement in the VM.** Build `_expensesState` from `observeExpenseSummary`, `categoryChips` from `observeCategoryTotalsMatching` + `_categoryProfileFlow` via `buildCategoryChips`, `dayTotals` from `observeDailyTotalsInRange` (`associate { it.date to it.total }`), all keyed on date range, active categories and the same debounced search query the paging flow uses (one shared `_debouncedQuery` flow). `ToggleCategoryChip` → `toggle()`; non-null → existing `applyCategoryFilters(CUSTOM, map)`; null → `setActiveCategoryProfile("All")`. Map the paging flow with `withDayHeaders()` before `cachedIn`. The `_successState` combine takes 7+ flows; keep the existing array-style combine.
- [ ] **Step 6: Run** `./gradlew testDebugUnitTest` and `./gradlew assembleDebug`. Expected: tests PASS; build may fail only in `ExpenseListRoute.kt` references to removed state, so in this task also make the minimal Route edits to compile (map `ExpenseListItem.Row` back to the existing table and drop `ExpenseChart` usage). Full UI comes in Task 4.
- [ ] **Step 7: Commit** `feat(F16): chip filter, summary and day headers in ExpenseListViewModel`.

---

### Task 4: Expenses screen UI

**Files:**
- Modify: `app/src/main/java/com/luna/budgetapp/presentation/screen/expenselist/ExpenseListRoute.kt`
- Create: `expenselist/components/ExpensesTopBar.kt` (title bar + inline search mode), `ExpenseSummary.kt` (composable `ExpenseSummaryHeader`), `CategoryChipRow.kt`, `ExpenseDayList.kt` (`DayHeader`, `ExpenseRow`, list)
- Delete: `expenselist/components/ExpandableSearchFab.kt`, `expenselist/components/ExpenseChart.kt`, `presentation/model/ChartData.kt` if unused after this, and `expenselist/components/ExpenseTable.kt` if unused
- Modify: `res/values/strings.xml`

**Interfaces:**
- Consumes: Task 2 `CategoryIconCircle`, `Category.color()`; Task 3 state, events, `ExpenseListItem`.
- Produces (reused read-only by F17): `@Composable fun ExpenseDayHeader(date: LocalDate, total: Long?, modifier: Modifier = Modifier)` and `@Composable fun ExpenseRow(expense: Expense, modifier: Modifier = Modifier)` in `ExpenseDayList.kt`, both `public`.

- [ ] **Step 1: Top bar + search.** `ExpensesTopBar(dateFilter, query, onQueryChange, onOpenAnalysis, onSelectDateFilter, onCustomRange)`; local `rememberSaveable` `searching` flag, initially `query.isNotEmpty()`. Normal mode: "Expenses" titleLarge, search `IconButton` (new string "Search expenses"), `bar_chart` (existing `cd_open_analysis`), `DateRangeSelectorDropdown`. Search mode: `TextField`/`OutlinedTextField` with focus requested on open, `close` icon (string "Close search") that calls `onQueryChange("")` and exits search mode. Remove the Route's tap-outside-FAB `pointerInput` and `fabCoords`.
- [ ] **Step 2: Summary.** Total `headlineMedium` bold via `toPeso()`; muted line `"<range> · <n> expenses"` with a plurals resource (`expense_count`: one "%d expense", other "%d expenses"); range text = `dateFilter.displayName()` lowercased for presets, or "d MMM – d MMM" for `Custom`.
- [ ] **Step 3: Chip row.** `LazyRow`, 8dp spacing, 16dp side padding. First the profile chip (1dp `outline` border, 32dp, `tune` + active profile name + `arrow_drop_down`, opens the dialog). Then `categoryChips`: dot (8dp, `color()`), name, `toWholePeso()`; selected = `color().copy(alpha = 0.20f)` fill + 1dp `color()` border, else 1dp `outline` border; `Modifier.minimumInteractiveComponentSize()`; `toggleable(value = selected, role = Role.Checkbox)` with `clearAndSetSemantics`-style description "Food, ₱1,120" (see Learnings on merged semantics).
- [ ] **Step 4: Day list.** `LazyColumn` over `LazyPagingItems<ExpenseListItem>` with `key` (header `"h-$date"`, row `"r-${id}"`) and `contentType`. `DayHeader`: "EEE, d MMM" labelLarge `onSurfaceVariant`, `dayTotals[date]?.toPeso()` right. `ExpenseRow` 56dp: `CategoryIconCircle(size = 40.dp)` (mockup value; brief says 48dp, 40 leaves row padding inside 56dp), name = `expense.name ?: expense.type` bodyLarge, time "h:mm a" bodySmall muted, amount `toPeso()` right; wrapped in `SwipeableTableItem` with the existing `ShowExpenseForm` / `ShowDeleteConfirmationDialog` events. Pinned header: implement with an overlay showing the header of the day of `firstVisibleItemIndex` (look back to the nearest `DayHeader` in `itemSnapshotList`); if it's unreliable, plain headers and say so in the report. Empty states keep `no_expenses_filtered_range` / `no_expenses_match_query`. Bottom padding stays as today (nav bar).
- [ ] **Step 5: Delete** the FAB, donut and now-unused files; `grep -rn "ExpenseChart\|ExpandableSearchFab\|ChartData" app/src` returns nothing.
- [ ] **Step 6: Previews** with the spec's sample data (Thu 26 Nov: Jeepney ₱60 6:05 PM, Lunch ₱250 12:30 PM, Coffee ₱140 8:15 AM; …) for top bar, chip row, day list. Never seed real data.
- [ ] **Step 7: Run** `./gradlew testDebugUnitTest` and `./gradlew assembleDebug`. Expected: PASS.
- [ ] **Step 8: Commit** `feat(F16): Expenses grouped timeline UI`.

---

### Task 5: Filter dialog restyle

**Files:**
- Modify: `app/src/main/java/com/luna/budgetapp/presentation/screen/components/CategoryFilter.kt` (`CategoryFilterDialog` only; `CategoryFilter` untouched for Budget)
- Modify: `res/values/strings.xml` if new text

**Interfaces:**
- Consumes: Task 2 `Category.color()`, `Category.icon()`. `CategoryFilterDialog`'s signature stays as is (Route call site unchanged).

- [ ] **Step 1: Restyle** per the dialog mockup: `CategoryProfileSelectorDropdown` at top, `HorizontalDivider`, then a new private `CategoryFilterGrid(selectedCategoryMap, onCheckedChange)`: 2 columns, 11 rows of 48dp, each a `toggleable(role = Role.Checkbox)` row with `Checkbox(onCheckedChange = null, colors = CheckboxDefaults.colors(checkedColor = primary, checkmarkColor = onPrimary))`, category icon tinted `color()`, name. Actions row: Cancel `TextButton` (`onSurface`), Apply `TextButton` (primary), Save `Button` only while profile is "Custom" (keep the existing Save → "Profile Name" flow and preview/delete behaviour). Dialog container colour as today.
- [ ] **Step 2: Check Budget is unchanged:** `git diff` shows `CategoryFilter` (the public composable) untouched and `MaterialBlue` still used there.
- [ ] **Step 3: Run** `./gradlew testDebugUnitTest` and `./gradlew assembleDebug`. Expected: PASS.
- [ ] **Step 4: Commit** `feat(F16): restyle category filter dialog`.

---

### Task 6: Device check list (controller)

- [ ] Install (`./gradlew installDebug`) and hand the user this list for the PR: chip tap under All shows only that category; profile chip opens dialog and shows "Custom" after chip taps; dialog Apply updates chips; last chip off → All; search open/close restores totals; swipe edit/delete still work; day headers (pinned or not) and totals match rows; Budget's category dialog looks unchanged; ExpensePreset tiles' colours unchanged; Analysis still opens from `bar_chart`.
