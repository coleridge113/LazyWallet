# Analysis Redesign Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Rebuild the Analysis screen with a donut card for the selected period, a day-grouped read-only list filtered by the donut, and an entry from Expenses that lands on the matching range.

**Architecture:** `AnalysisViewModel` keeps loading the selected period's expenses as one list (filtered by the shared profile) and derives the donut and the day groups from it with pure functions, so card and list can't disagree. The donut selection is a single `Category?` in `SavedStateHandle`. `Routes.AnalysisRoute` gets two optional string arguments that seed granularity and the target date on first open.

**Tech Stack:** Kotlin, Jetpack Compose + Material 3, type-safe Navigation Compose, Koin, Flow; JUnit4, Truth, Turbine, coroutines-test, hand-written fakes.

**Spec:** `docs/superpowers/specs/2026-11-30-analysis-redesign-design.md`

## Global Constraints

- Compose + Material 3, Gruvbox theme via `MaterialTheme.colorScheme`; don't change `Theme.kt`.
- Money in cents (`Long`); convert at the UI: `toPeso()` (2 decimals) for the summary, the donut centre and the rows; `toWholePeso()` for legend amounts ("₱1,120 · 44%"). Percentages are whole numbers of the period total; they may not sum to exactly 100.
- New strings in `strings.xml` (escape apostrophes).
- VM tests use the fakes (`FakeExpenseRepository`, `FakeCategoryRepository`, `FakeSettingsRepository`, `ProfileUseCases` built by hand), as `AnalysisViewModelTest` already does; extend them for anything new.
- Reuse F16's `Category.color()`, `Category.icon()`, `CategoryIconCircle`, `ExpenseDayHeader`, `ExpenseRow` without changing how they look on Expenses. `components/ExpenseTable.kt` stays (BudgetDetails uses it).
- Don't change Expenses' or BudgetDetails' look, other screens, the theme or the bottom bar.
- Branch `feat/analysis-redesign`. task-runner implements and never commits; the controller commits. Commit messages carry no feature or ticket numbers (no `F17`, no `Pxx`).

## Review Focus

1. A profile with one category gives one slice covering the whole ring: it must draw as a full ring and a tap anywhere on the ring selects it (Task 3 test `single slice hit anywhere on ring`).
2. A very small slice next to a large one (e.g. 0.5%) must still be tappable on its own arc, even though the 2° gap swallows its drawn sweep (Task 3 test `tiny slice is hit on its raw arc`).
3. Expenses at 23:59 and 00:00 must land in their own local days, and rows within a day must be newest first (Task 1 test `groups by local day newest first`).
4. After process death, a period the user picked inside Analysis must win over the Expenses arguments (Task 2 test `saved selection wins over navigation arguments`).
5. A Week or Month range from Expenses ends in the future; the selected bar must be the current one, not the newest-period fallback by accident (Task 2 test `future end date clamps to today`), including on a Sunday when Expenses' locale week has already started a new week (same test, second case).

---

### Task 1: Donut and day-group model (pure functions)

**Files:**
- Create: `app/src/main/java/com/luna/budgetapp/presentation/screen/analysis/model/AnalysisBreakdown.kt`
- Test: `app/src/test/java/com/luna/budgetapp/presentation/screen/analysis/AnalysisBreakdownTest.kt`

**Interfaces:**
- Produces:
  - `data class CategorySlice(val category: Category, val amount: Long, val percent: Int)`
  - `data class DonutState(val periodTotal: Long = 0, val slices: List<CategorySlice> = emptyList(), val selected: Category? = null)`; `slices` have `amount > 0` except a selected category with no spend, appended last at `amount = 0, percent = 0`.
  - `data class DayGroup(val date: LocalDate, val total: Long, val expenses: List<Expense>)`
  - `fun buildDonut(expenses: List<Expense>, selected: Category?): DonutState`
  - `fun groupByDay(expenses: List<Expense>, selected: Category?): List<DayGroup>`

- [ ] **Step 1: Write the failing tests** in `AnalysisBreakdownTest` (fixture: the brief's week, Food 112_000, Beverage 56_000, Date 52_000, Commute 35_000 cents, spread over several expenses and days):
  - `donut slices ordered by amount with whole percents`: slices are FOOD, BEVERAGE, DATE, COMMUTE; percents 44, 22, 20, 14; `periodTotal == 255_000`.
  - `ties ordered by category declaration order`: two categories with equal amounts appear in `Category.entries` order.
  - `selected category with no spend is kept at zero`: `buildDonut(fixture, Category.GROCERY).slices.last() == CategorySlice(GROCERY, 0, 0)` and `selected == GROCERY`.
  - `empty period gives empty donut`: `buildDonut(emptyList(), null) == DonutState()`; with `selected = FOOD` the only slice is `CategorySlice(FOOD, 0, 0)` and `periodTotal == 0`.
  - `groups by local day newest first`: expenses at 2026-11-25 23:59 and 2026-11-26 00:00 and 2026-11-26 18:05 → two groups, 26 Nov first with its two rows ordered 18:05 then 00:00, then 25 Nov; each `total` is the sum of its rows.
  - `day groups follow the selection`: `groupByDay(fixture, FOOD)` contains only FOOD rows and its totals are FOOD-only; days with no FOOD are absent.
- [ ] **Step 2: Run to see them fail**
  Run: `./gradlew testDebugUnitTest --tests "*AnalysisBreakdownTest"` — Expected: FAIL (unresolved references).
- [ ] **Step 3: Implement** the four declarations. Percent is `Math.round(amount * 100.0 / periodTotal).toInt()`, 0 when `periodTotal == 0`. Day is `expense.date.toLocalDate()`.
- [ ] **Step 4: Run to see them pass** — same command, Expected: PASS.
- [ ] **Step 5: Commit** — `feat: donut and day-group breakdown for Analysis`

### Task 2: ViewModel — donut selection and entry arguments

**Files:**
- Modify: `app/src/main/java/com/luna/budgetapp/presentation/nav/Routes.kt` (`AnalysisRoute`)
- Modify: `app/src/main/java/com/luna/budgetapp/presentation/screen/analysis/AnalysisStateEvents.kt`
- Modify: `app/src/main/java/com/luna/budgetapp/presentation/screen/analysis/AnalysisViewModel.kt`
- Modify: `app/src/main/java/com/luna/budgetapp/presentation/nav/NavGraph.kt` (only the two `Routes.AnalysisRoute` references, now `Routes.AnalysisRoute()`)
- Test: `app/src/test/java/com/luna/budgetapp/presentation/screen/analysis/AnalysisViewModelTest.kt`

**Interfaces:**
- Consumes: Task 1's `buildDonut`, `groupByDay`, `DonutState`, `DayGroup`.
- Produces:
  - `@Serializable data class AnalysisRoute(val fromGranularity: String? = null, val fromEndDate: String? = null) : Routes` — `fromGranularity` is a `Granularity.name`, `fromEndDate` an ISO `LocalDate` string. Names must not be `granularity` or `selected_start`: those are the ViewModel's own `SavedStateHandle` keys and type-safe navigation stores route arguments under their property names.
  - `UiState.Success` gains `donutState: DonutState = DonutState()` and `dayGroups: List<DayGroup> = emptyList()`. `expensesState` stays for now (Task 4 removes it).
  - `Event.ToggleDonutCategory(val category: Category)` (select; same category again deselects) and `Event.ClearDonutCategory`.

Behaviour:
- Selection is stored under a new `SavedStateHandle` key (`"donut_category"`, a `Category.name`) and restored on construction.
- When the active profile no longer includes the selected category, clear it (and its saved key).
- Navigation arguments apply only when the handle has no `KEY_GRANULARITY` yet: then granularity = `fromGranularity` (unknown or null → DAY) and a target date = `fromEndDate` is kept (saved under its own key so it survives process death). While no period has been picked (`_selectedStart == null`), the selected period is the one containing `min(target, history.today)`; if none contains it, the newest. `SelectGranularity` drops the target. `SelectPeriod` wins over it.

- [ ] **Step 1: Write the failing tests** (extend the existing class; seed the fixture through `expenseRepo`, clock fixed at 2026-11-26, a Thursday):
  - `toggle selects and narrows day groups`: after `ToggleDonutCategory(FOOD)`, `donutState.selected == FOOD`, every row in `dayGroups` is FOOD, and `donutState.slices` still lists every category with spend.
  - `toggle same category or clear deselects`: toggling FOOD twice → `selected == null`; FOOD then `ClearDonutCategory` → `selected == null`; both restore all rows.
  - `selection kept across period change`: select FOOD, `SelectPeriod` to a day without FOOD → `selected == FOOD`, last slice is `CategorySlice(FOOD, 0, 0)`, `dayGroups` empty.
  - `selection cleared when profile drops the category`: select FOOD, save and activate a profile without FOOD through `categoryRepo`/`settingsRepo` → `selected == null`.
  - `selection restored from saved state`: `SavedStateHandle(mapOf("donut_category" to "FOOD"))` → `selected == FOOD`.
  - `navigation arguments select granularity and bar`: `fromGranularity = "WEEK"`, `fromEndDate = "2026-11-24"` → granularity WEEK, selected period starts Mon 2026-11-23.
  - `future end date clamps to today`: `"WEEK"`, `"2026-11-28"` (Saturday) → selected start 2026-11-23. Second case with the clock on Sunday 2026-11-29 and `fromEndDate = "2026-12-05"` (Expenses' Sunday-start week) → the week starting 2026-11-23, which contains today.
  - `unknown date falls back to newest`: `"DAY"`, `"2025-01-01"` (older than the history) → the newest period.
  - `saved selection wins over navigation arguments`: handle with both the arguments and `KEY_GRANULARITY = "MONTH"` → MONTH, and no target applied. Second case: `fromGranularity = "WEEK"`, `fromEndDate = "2026-11-24"` plus `KEY_SELECTED_START` = epoch day of 2026-11-09 and no `KEY_GRANULARITY` → WEEK with the week of 9 Nov selected.
  - `no arguments opens on day and newest`: unchanged default behaviour.
- [ ] **Step 2: Run to see them fail**
  Run: `./gradlew testDebugUnitTest --tests "*AnalysisViewModelTest"` — Expected: FAIL (unresolved `donutState`, `ToggleDonutCategory`, `fromGranularity`).
- [ ] **Step 3: Implement** the route change, the state and events, and the ViewModel behaviour above. Build `donutState` from the period's full list and `dayGroups` with the selection; both come from the same `expenses` emission as `expensesState`.
- [ ] **Step 4: Run to see them pass** — same command, plus `./gradlew assembleDebug`. Expected: PASS, BUILD SUCCESSFUL.
- [ ] **Step 5: Commit** — `feat: Analysis donut selection and entry arguments`

### Task 3: Donut card composables

**Files:**
- Create: `app/src/main/java/com/luna/budgetapp/presentation/screen/analysis/components/DonutGeometry.kt`
- Create: `app/src/main/java/com/luna/budgetapp/presentation/screen/analysis/components/DonutCard.kt`
- Modify: `app/src/main/res/values/strings.xml`
- Test: `app/src/test/java/com/luna/budgetapp/presentation/screen/analysis/DonutGeometryTest.kt`

**Interfaces:**
- Consumes: Task 1's `DonutState`, `CategorySlice`; F16's `Category.color()`, `Category.icon()`, `CategoryIconCircle`.
- Produces:
  - `internal fun sliceIndexAt(x: Float, y: Float, width: Float, height: Float, ringWidth: Float, fractions: List<Float>): Int?` — angles start at −90° (12 o'clock) and run clockwise; `fractions` are each slice's share of the total (zero-amount slices have 0 and are never hit); a point counts when its distance from the centre is within `[outer − ringWidth, outer]`, `outer = min(width, height) / 2`. Uses the raw (gap-free) sweep.
  - `@Composable fun DonutCard(state: DonutState, periodLabel: String?, onToggle: (Category) -> Unit, onClear: () -> Unit, modifier: Modifier = Modifier)`
- Strings: `analysis_donut_total` "Total", `analysis_donut_clear` "Clear", `cd_donut_legend_item` "%1$s, %2$s, %3$d%%" (name, whole-peso amount, percent).

Visual values (spec goal 6): card `primary` @10%, radius 16, padding 16; period label top-left (muted, small), Clear text button top-right only while `selected != null`; donut ~200dp, stroke 24dp, selected slice 30dp, others 45% alpha while one is selected; 2° gaps (a single slice draws a full ring with no gap; a slice with spend always draws at least 1° so it stays visible); empty state draws a full ring in `onSurfaceVariant` @20% with "Total" and `0L.toPeso()` and no legend. Centre and legend as the spec. Legend: 2-column grid (not lazy; it sits inside the screen's `LazyColumn`), item uses `toggleable(role = Role.Checkbox)` with the `cd_donut_legend_item` description, selected = category colour @20% radius 12, ≥48dp tall. The donut `Canvas` handles taps via `pointerInput` + `sliceIndexAt` and is cleared from TalkBack semantics. Adapt the drawing from `git show 71d3529:app/src/main/java/com/luna/budgetapp/presentation/screen/expenselist/components/ExpenseChart.kt`. Previews use the brief's sample week (never real data).

- [ ] **Step 1: Write the failing tests** in `DonutGeometryTest` (200×200 box, `ringWidth = 40f`, so the ring band is radius 60–100):
  - `top of ring hits first slice`: point (100, 5) with `[0.5f, 0.5f]` → 0.
  - `clockwise order`: (195, 100) (3 o'clock) with `[0.25f, 0.75f]` → 1; (100, 195) (6 o'clock) with `[0.6f, 0.4f]` → 0.
  - `hole and outside miss`: (100, 100) → null; (100, 50) (radius 50) → null; (0, 0) → null.
  - `single slice hit anywhere on ring`: `[1f]` at (5, 100) and (100, 195) → 0.
  - `tiny slice is hit on its raw arc`: `[0.995f, 0.005f]`, a point at angle −90° − 0.9° (just left of 12 o'clock, on the ring) → 1.
  - `zero slices are never hit`: `[0f, 1f]` at (100, 5) → 1.
- [ ] **Step 2: Run to see them fail**
  Run: `./gradlew testDebugUnitTest --tests "*DonutGeometryTest"` — Expected: FAIL (unresolved `sliceIndexAt`).
- [ ] **Step 3: Implement** `sliceIndexAt`, then `DonutCard` and the strings.
- [ ] **Step 4: Run** the test command and `./gradlew assembleDebug`. Expected: PASS, BUILD SUCCESSFUL.
- [ ] **Step 5: Commit** — `feat: Analysis donut card`

### Task 4: Analysis screen layout

**Files:**
- Modify: `app/src/main/java/com/luna/budgetapp/presentation/screen/analysis/AnalysisRoute.kt`
- Modify: `app/src/main/java/com/luna/budgetapp/presentation/screen/analysis/components/SpendingHistoryChart.kt` (colours, label lines)
- Modify: `app/src/main/java/com/luna/budgetapp/presentation/screen/analysis/AnalysisStateEvents.kt`, `AnalysisViewModel.kt` (remove `ExpensesState`)
- Modify: `app/src/test/java/com/luna/budgetapp/presentation/screen/analysis/AnalysisViewModelTest.kt` (any assertions on `expensesState` move to `dayGroups`)

**Interfaces:**
- Consumes: Task 2's `UiState.Success.donutState`, `dayGroups`, `Event.ToggleDonutCategory`, `Event.ClearDonutCategory`; Task 3's `DonutCard`; F16's `ExpenseDayHeader(date, total)`, `ExpenseRow(expense)`.

Changes:
- `AnalysisContent` becomes one `LazyColumn` (16dp horizontal padding, 16dp spacing as today): granularity picker, summary, bar history, `DonutCard` (always present; period label from a new `fun cardPeriodLabel(period: PeriodTotal, granularity: Granularity, locale: Locale): String` in `PeriodLabels.kt`: DAY "26 Nov" (`d MMM`), WEEK "20–26 Nov" or across months "30 Nov–6 Dec", MONTH "November 2026"; pin these four in a test `PeriodLabelsTest` with `Locale.ENGLISH` (extend it if it exists). The Week bars use the same WEEK text (as the mockup), Day and Month bar labels stay as they are, null when none), then per `DayGroup` a header item (`ExpenseDayHeader(group.date, group.total)`) and one item per row (`ExpenseRow`), with stable keys; when `dayGroups` is empty, the existing `analysis_no_spending` message instead. No swipe, no dialogs, no pinned header.
- Segmented control: `SegmentedButtonDefaults.colors(activeContainerColor = primary.copy(alpha = 0.20f))` in this screen only.
- Bars: unselected `onSurfaceVariant.copy(alpha = 0.35f)` (replaces `secondaryContainer`), selected `primary`; period labels `maxLines = 2`.
- Remove `ExpensesState`/`filteredExpenses` and this screen's `ExpenseTable` import. Update the previews to the brief's sample week.

- [ ] **Step 1: Update the tests** that read `expensesState` to read `dayGroups`; run `./gradlew testDebugUnitTest --tests "*AnalysisViewModelTest"` — Expected: FAIL to compile until Step 2 lands, then PASS.
- [ ] **Step 2: Implement** the layout and the removals.
- [ ] **Step 3: Run** `./gradlew testDebugUnitTest` and `./gradlew assembleDebug`. Expected: all PASS, BUILD SUCCESSFUL.
- [ ] **Step 4: Commit** — `feat: Analysis screen with donut card and day-grouped list`

### Task 5: Open Analysis from Expenses with its range

**Files:**
- Create: `app/src/main/java/com/luna/budgetapp/presentation/screen/expenselist/model/AnalysisEntry.kt`
- Modify: `app/src/main/java/com/luna/budgetapp/presentation/screen/expenselist/ExpenseListRoute.kt` (`onOpenAnalysis` signature and call)
- Modify: `app/src/main/java/com/luna/budgetapp/presentation/nav/NavGraph.kt` (Expenses destination's `onOpenAnalysis`)
- Test: `app/src/test/java/com/luna/budgetapp/presentation/screen/expenselist/AnalysisEntryTest.kt`

**Interfaces:**
- Consumes: Task 2's `Routes.AnalysisRoute(fromGranularity, fromEndDate)`.
- Produces: `fun DateFilter.toAnalysisEntry(now: LocalDate, locale: Locale): Pair<Granularity, LocalDate>`; `ExpenseListRoute(viewModel, onOpenAnalysis: (Granularity, LocalDate) -> Unit)`.

- [ ] **Step 1: Write the failing tests** (`now = 2026-11-26`, `Locale("en", "PH")`):
  - `daily maps to day and today`: `DateFilter.Daily` → `DAY to 2026-11-26`.
  - `weekly maps to week and its resolved end`: `Weekly` → `WEEK to Weekly.resolve(now, locale).end.toLocalDate()`.
  - `monthly maps to month and month end`: `MONTH to 2026-11-30`.
  - `custom maps to day and its end`: `DateFilter.Custom(start, end)` (epoch-millis fields; build them the way `DateRangePickerDialog` does) for 2026-10-01..2026-10-20 → `DAY to Custom.resolve(now, locale).end.toLocalDate()`, which must be 2026-10-20.
  - `other filters map to day`: `DateFilter.Last7Days` → `DAY to 2026-11-26`.
- [ ] **Step 2: Run to see them fail**
  Run: `./gradlew testDebugUnitTest --tests "*AnalysisEntryTest"` — Expected: FAIL (unresolved `toAnalysisEntry`).
- [ ] **Step 3: Implement** the function; in `ExpenseListRoute` call `onOpenAnalysis` with `toAnalysisEntry(LocalDate.now(), Locale.getDefault())` of the current `UiState.Success.dateFilter` (`DateFilter.Daily` when not Success); in `NavGraph`, navigate to `Routes.AnalysisRoute(fromGranularity = g.name, fromEndDate = d.toString())`.
- [ ] **Step 4: Run** `./gradlew testDebugUnitTest` and `./gradlew assembleDebug`. Expected: all PASS, BUILD SUCCESSFUL.
- [ ] **Step 5: Commit** — `feat: open Analysis on the Expenses range`

### Task 6: Device check list (controller)

- [ ] Install (`./gradlew installDebug`) and hand the user this list for the PR: from Expenses on Today/Week/Month/Custom, Analysis opens on Day/Week/Month/Day with the right bar; legend tap and slice tap select and narrow the list; tap again and Clear deselect; switching bars keeps the selection (₱0 entry when absent); changing the profile drops a category it excludes; an empty period keeps the card; one-category profile draws a full ring; the whole page scrolls smoothly; TalkBack reads legend items with state; Expenses and BudgetDetails look unchanged. Note in the PR: Expenses' week follows the locale (Sunday start) while Analysis weeks start on Monday.
