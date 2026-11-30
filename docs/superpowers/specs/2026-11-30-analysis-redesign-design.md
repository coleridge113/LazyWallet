# F17: Analysis screen redesign (donut card + day-grouped list + entry from Expenses)

Date: 2026-11-30 · Feature: F17 · Status: Approved

## Intent

Rebuild the Analysis screen to match the accepted "Analysis · with donut" design. Below the existing summary and bar history, add a donut card that breaks the selected bar's period down by category, and show that period's expenses grouped by day, with the same look as the new Expenses list (F16). The donut moved off Expenses in F16 and comes back here, where it answers "what did this period go on?". Opening Analysis from Expenses lands on the matching range.

References (git-ignored, owner only; don't commit):
- Brief: `docs/screens/redesign/LAZY_WALLET_REDESIGN_EXPENSES_ANALYSIS.md` §4. Layout and behaviour win; the code and the decisions below win where they differ.
- Mockup: `docs/screens/redesign/analysis/analysis-with-donut/AnalysisAltD.dc.html`. Exact sizes, colours, radii and spacing are in its inline styles; serve the folder with `python3 -m http.server` to view.

## Goals

1. **One scrolling page** (`LazyColumn`; no bottom nav, as today), in order: top bar → Day/Week/Month segmented control → summary → bar history → donut card → day-grouped list.
2. **Top bar:** back arrow and title as today; the existing `CategoryProfileSelectorDropdown` stays on the right (the mockup has none; decided 2026-11-29).
3. **Segmented control:** unchanged behaviour; the selected segment uses `primary` at 20%, set in this screen only (don't change `Theme.kt`).
4. **Summary:** unchanged (period label, total, "▲/▼ ₱x (±y%) vs previous").
5. **Bar history:** behaviour unchanged (tap a bar to select its period, dashed average line). Bars are single colour: unselected `onSurfaceVariant` at 35% (replaces today's `secondaryContainer`), selected `primary`. Week-range labels may wrap to two lines.
6. **Donut card** for the selected bar's period:
   - Card: `primary` at 10%, radius 16, padding 16. Top-left: a small muted period label ("20–26 Nov"). Top-right: a "Clear" text button, only while a category is selected.
   - Donut ≈200dp, stroke 24dp, 2° gaps between slices, starting at −90°, in category colours (`Category.color()`), one slice per category with spend in the period.
   - With a category selected: its slice is drawn at a 30dp stroke and the others at 45% alpha.
   - Centre, nothing selected: "Total" (bodySmall, muted) over the period total (titleLarge, bold). Selected: the category icon (20dp, in its colour), its amount (titleLarge, bold), then "<Category> · <pct>%" (bodySmall, muted).
   - Legend: a 2-column grid of buttons, one per category with spend, ordered by amount, highest first. Each has a `CategoryIconCircle` (28dp), the name, and "₱amount · pct%" (muted). The selected one gets its category colour at 20% with radius 12.
   - Tapping a legend item or a slice selects that category; tapping it again or tapping Clear deselects it. Single-select. Slice taps use `pointerInput` and angle maths; taps in the hole or outside the ring do nothing.
7. **List:** the selected period's expenses, filtered by the donut selection (all of the profile's categories when nothing is selected), grouped by day, newest first. Reuse F16's `ExpenseDayHeader` (day + day total) and `ExpenseRow` (56dp) read-only: no swipe, no dialogs, no pinned header.
8. **Entry from Expenses:** the `bar_chart` button opens Analysis on the Expenses range (see "Entry from Expenses").
9. **Accessibility:** legend items are toggleable buttons that read "Food, ₱1,120, 44%" with their selected state; Clear and the back arrow have labels; touch targets ≥ 48dp. The donut itself is decorative for TalkBack (the legend carries the same actions).

## Decided (with the user, 2026-11-29 and 2026-11-30)

- **Two-layer category filter.** The active category profile (shared and saved, also used by Expenses) is the outer filter: the bars, summary, donut, legend and list only include its categories. The donut selection is single-select, local to Analysis, never saved to the profile, and narrows only the list.
- **The donut selection narrows only the list** (option A). The bars and the summary keep showing the whole profile, so selecting a slice doesn't move the rest of the screen. A category's trend is already available by choosing a profile with just that category.
- **One source for the card and the list** (approach 1, see Approaches).
- Range mapping from Expenses: Today → Day, Week → Week, Month → Month, Custom → Day; select the bar containing the Expenses end date (see "Entry from Expenses" for the clamp).

## Behaviour (proposed by me, accepted by the user 2026-11-30)

1. **Changing bars keeps the selected category.** If it has no spend in the new period, its legend item stays at "₱0 · 0%" (so it can be cleared) and the list shows the empty message.
2. **Changing the profile clears the selection** if the new profile doesn't include that category.
3. **A period with no spending** keeps the card: an empty ring (a full circle in `onSurfaceVariant` at 20% or similar), the centre showing "Total" and ₱0.00, no legend, and the existing "No spending" message where the list goes. If there is no selected period at all (no history loaded), the card shows the same empty state with no period label. (My call, after the builder check.)
7. **A selected category with ₱0 in the period** draws no slice; the other slices stay at 45% alpha, and the centre shows its icon, ₱0.00 and "<Category> · 0%". (My call, after the builder check.)
4. **Day headers show the day's total for what the list shows:** the selected category, or all of the profile's categories when nothing is selected.
5. **Arguments from Expenses apply when Analysis opens.** Analysis is reached only from the Expenses `bar_chart` button (the bottom bar filters `NavOptions.ANALYSIS` out), and each tap pushes a new back-stack entry with its own ViewModel, so every open starts from the current Expenses range. Within one open, rotation and process death keep what was chosen inside Analysis (the existing `SavedStateHandle` keys win once set). Nothing flows back to Expenses.
6. The selected-segment colour is local to this screen (goal 3).

## Approaches (how the card and list get their numbers)

- **1. Compute everything from the period's list in the ViewModel (chosen).** The screen already loads every expense in the selected period (`expenseUseCases.getExpensesByDateRange` with the profile's categories). The ViewModel groups that one list by category (donut and legend: amount, % of the period total) and, after the donut filter, by local day (headers and rows). The card, legend, headers and rows come from the same rows, so they can't disagree. Cost: a month of expenses in memory, which the screen already holds today.
- 2. Database totals queries (reuse F16's per-category and per-day queries). More queries, and a second source that must filter exactly like the list; only pays off for long ranges, and Analysis never goes past a month. Rejected.
- A separate ViewModel or state holder for the donut. The donut, legend and list all depend on the same period and selection. Rejected.

## Entry from Expenses

- `Routes.AnalysisRoute` changes from a `data object` to a `data class` with optional arguments: the granularity (`Granularity?`, or its name) and the end date (epoch day, `Long?`). Both null (or absent) means today's behaviour: Day, newest period. The bottom bar's `NavOptions.ANALYSIS` mapping in `NavGraph` (unreachable: `BottomNavBar` filters it out) passes none.
- `ExpenseListRoute`'s `onOpenAnalysis` becomes `(Granularity, LocalDate) -> Unit`. The route builds the two values from `UiState.Success.dateFilter` with a pure function in `expenselist/` (e.g. `DateFilter.toAnalysisArgs(today, locale)`), so the mapping is testable without the ViewModel; `NavGraph` turns them into the route. For `Custom` the end date is the custom range's **end** (a multi-week custom range lands on its last day; accepted). The mapping: `Daily` → DAY, `Weekly` → WEEK, `Monthly` → MONTH, `Custom` → DAY. Any other `DateFilter` value (not offered by the Expenses menu today) → DAY.
- The selected bar is the period containing **min(end date, today)**. Expenses' Week and Month ranges end in the future (e.g. Saturday, the 30th); clamping to today keeps the selection on the current bar. If no bar contains that date (outside the loaded history), fall back to the newest period, as the ViewModel already does for an unknown start (accepted: an old custom range opens on today's bar).
- **Known difference, accepted:** Expenses' Week follows the device locale's first day of the week (Sunday in the Philippines), while Analysis weeks start on Monday (`periodStart`). The Analysis week can differ from the Expenses week by a day at each edge. Aligning the two week definitions is out of scope; note it in the PR.
- `getExpensesByDateRange` is Room-only (`dao.getExpensesByDateRange`); no remote call is involved.
- Read the arguments in `AnalysisViewModel` through `SavedStateHandle` (type-safe navigation puts route arguments there), and only when its own `KEY_GRANULARITY` / `KEY_SELECTED_START` are unset (behaviour 5).

## State (shape is the builder's call)

- New in the ViewModel: the selected donut category (`Category?`), stored in `SavedStateHandle`, not persisted elsewhere.
- `UiState.Success` gains the donut data (period total, per-category amount and %, ordered by amount, plus the selected category kept at ₱0 when it has no spend) and the grouped list (day → rows and day total, newest first). `ExpensesState.filteredExpenses` and its use of `components/ExpenseTable` on this screen go away; `ExpenseTable` stays for BudgetDetails.
- New events: select/deselect a donut category, clear.

## Shared pieces

- Reuse from F16: `Category.color()`, `Category.icon()` (`presentation/model/CategoryUi.kt`), `CategoryIconCircle`, `ExpenseDayHeader`, `ExpenseRow`. Don't change how they look on Expenses.
- The donut drawing: adapt from the deleted `presentation/screen/expenselist/components/ExpenseChart.kt` (last present at commit `71d3529`; `git show 71d3529:app/src/main/java/com/luna/budgetapp/presentation/screen/expenselist/components/ExpenseChart.kt`). New file under `analysis/components/`.

## Non-goals

- Changing what the bars or summary count (they ignore the donut selection).
- Aligning the Expenses and Analysis week start.
- Passing anything back from Analysis to Expenses, or carrying the Expenses search query into Analysis.
- Changing other screens, the theme, or the bottom bar (F05).
- Light-theme tuning (F04); use colour roles.

## Anti-goals

- The donut, legend, day headers and rows disagreeing about the same period.
- Selecting a slice changing the shared saved profile, or what Expenses shows.
- Tapping bars or slices making the layout jump (card appearing and disappearing).
- Changing Expenses' or BudgetDetails' look.

## Constraints

- Compose + Material 3, Gruvbox theme via `MaterialTheme.colorScheme`; don't change `Theme.kt`.
- Money in cents (`Long`); convert at the UI: `toPeso()` (2 decimals) for the summary, the donut centre and the rows; whole pesos `toWholePeso()` for legend amounts (as the mockup: "₱1,120 · 44%"). Percentages are whole numbers of the period total; rounding means they may not sum to exactly 100.
- New strings in `strings.xml` (escape apostrophes).
- VM tests use the fakes (`FakeExpenseRepository`, profile fakes, `ProfileUseCases` built by hand); extend them for anything new. Register new use cases (if any) in `di/appModule.kt`.
- Work on `feat/analysis-redesign` from `master`; usual flow (task-runner implements, controller commits). Commit messages carry no feature or ticket numbers.

## Tests

- VM: donut totals and % from a mixed fixture match the rows; select → list narrows and headers follow; select again / Clear → back to all; selection kept across a period change, with a ₱0 legend entry when absent; selection cleared when a profile without it becomes active; empty period → empty donut data, no legend.
- VM: navigation arguments → granularity and selected bar (Week end in the future clamps to today; unknown date falls back to newest); saved state wins over arguments; no arguments → Day, newest.
- Slice hit-testing (angle → category, hole and outside → none) as a pure function test.
- Expenses → Analysis mapping of `DateFilter` to arguments as a pure function test.

## Left to the builder

Exact state class names and shapes; how the route arguments are typed; the slice angle maths; how the empty ring is drawn; exact dimensions from the mockup's inline styles; previews with the brief's sample data (never seed real data); whether a single-category profile shows a one-slice donut (it should simply work).
