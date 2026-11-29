# F16: Expenses screen redesign (grouped timeline + filter chips + dialog restyle)

Date: 2026-11-29 · Feature: F16 · Status: Designing

## Intent

Rebuild the Expenses tab to match the accepted "Alt A · Grouped timeline" design: a real top bar, a range summary, a row of category filter chips, and a list grouped by day with day totals. The donut chart leaves this screen (it is rebuilt on Analysis in F17). The goal is a screen you can scan by day and filter with one tap, instead of a chart-first screen with a hidden filter (legend tap) and a floating search FAB.

References (git-ignored, owner only; don't commit):
- Brief: `docs/screens/redesign/LAZY_WALLET_REDESIGN_EXPENSES_ANALYSIS.md` §0–3 (layout and behaviour win; the code wins on data model and architecture, see "Brief vs code").
- Mockups: `docs/screens/redesign/expenses/expenses-alt-a/ExpensesAltA.dc.html` (screen) and `expenses-alt-a-category-dialog/ExpensesAltAFilter.dc.html` (dialog). Exact sizes, colours, radii and spacing are in their inline styles; serve the folder with `python3 -m http.server` to view.

## Goals

1. Top bar: title "Expenses" (titleLarge) left; right: search `IconButton`, `bar_chart` `IconButton` (contentDescription "Analysis", opens Analysis as today), and the existing `DateRangeSelectorDropdown` (Today/Week/Month/Custom → `DateRangePickerDialog`).
2. Inline search: the search icon swaps the top bar for a text field with a close button. Close clears the query and restores the bar. Reuses `Event.SearchQueryChanged` and the `SavedStateHandle` query. `ExpandableSearchFab` is deleted, along with the Route's tap-outside-FAB focus handling.
3. Summary: range total (headlineMedium, bold) and a muted line "<range label> · <n> expenses" ("this week · 7 expenses").
4. Chip row (`LazyRow`, horizontal scroll):
   - **Profile chip first:** outlined (1dp `outline`), 32dp tall, `tune` icon, active profile name ("All", a saved profile, or "Custom"), `arrow_drop_down`. Opens the filter dialog.
   - **Category chips:** one per category with spend in the range, ordered by amount, highest first (as the mockup). Each: coloured dot, name, amount (whole pesos, as the mockup "₱1,120").
   - Selected: category colour @20% fill + 1dp border in that colour. Unselected: 1dp `outline` border.
5. Day-grouped list: sticky day headers ("Thu, 26 Nov", labelLarge, muted, with the day total right-aligned), 56dp rows: `CategoryIconCircle` (the brief says 48dp; follow the mockup if it's smaller and still fits 56dp), name (bodyLarge), time ("6:05 PM", bodySmall, muted), amount right-aligned (2 decimals). Swipe left reveals Edit/Delete via `SwipeableTableItem`; the existing `ExpenseForm` and "Delete this expense?" `ConfirmationDialog` are unchanged.
6. Filter dialog restyle (`CategoryFilterDialog` in `presentation/screen/components/CategoryFilter.kt`): profile selector at top + divider; 11 category rows in 2 columns, 48dp each (checkbox, category icon in its colour, name); checkbox checked = `primary` with `onPrimary` check (replaces `MaterialBlue` here); actions Cancel (text, `onSurface`), Apply (text, primary), Save (filled, only while "Custom"). Existing behaviour kept: profile list, preview on select, Apply, Save → "Profile Name" field, delete profile if it exists today.
7. Accessibility: icon-only buttons have `contentDescription`; touch targets ≥ 48dp (the 32dp chips get a 48dp touch area via `minimumInteractiveComponentSize`); chips expose selected state (`Role.Checkbox`/`toggleableState` or `FilterChip` semantics) and read "Food, ₱1,120".

## Chip behaviour (decided with the user 2026-11-29)

The chips and the dialog edit the **same shared, saved filter**: the active category profile (`profileUseCases.observeCategoryProfileState` / `setActiveCategoryProfile`), which Analysis also uses.

- Profile "All": no chip is shown selected. Tapping Food → show only Food (profile becomes "Custom" = {Food}).
- Further taps toggle categories in or out of the selection; the profile stays "Custom".
- Removing the last selected category → back to "All".
- A saved profile (e.g. "Daily needs") is active: its categories' chips show selected; any toggle makes it "Custom" with the new set (the saved profile itself is unchanged).
- Writing "Custom" reuses the existing path (`applyCategoryFilters(CUSTOM, map)` → `saveCategoryProfileInternal` + `setActiveCategoryProfile`), so chips and dialog can't diverge.
- Chips are built from per-category totals for the range **plus the search query, ignoring the category filter** (a new query: the existing `GROUP BY category` totals with the paged list's search clause). Using category-filtered totals would make unselected chips vanish; including search keeps chip amounts in line with the rows shown. Categories with zero matching spend get no chip; a selected category with zero matching spend still gets a chip (amount ₱0) so it can be removed. (Our call.)
- Removing the last chip sets the profile to "All" and leaves the stored "Custom" set as it was (the next chip tap or dialog Apply overwrites it anyway). (Our call.)

## Approaches (list grouping)

- **A. Keep Paging 3 and add day headers between rows (chosen by the user).** `expensesPagingFlow` gets `insertSeparators` emitting a day-header item where the date changes; header totals come from a separate per-day totals query with the same filters (range, categories, search). Fast for long ranges; edit/delete flow unchanged. Cost: two queries must filter identically, so tests cover that they agree.
- B. Drop paging, load the whole range, group in the ViewModel. Simpler, totals can't drift, but a year-long custom range loads everything into memory and undoes the paged setup. Rejected.

## Data additions

- **Day totals for the list:** a new DAO query + repository/use case: `day, SUM(amount)` grouped by local day (same `strftime('%Y-%m-%d', date / 1000, 'unixepoch', 'localtime')` as the existing daily-totals queries), with `date BETWEEN :start AND :end`, `category IN (:categories)` and the same search clause as the paged query. Exposed as a `Map<LocalDate, Long>` in `UiState.Success`; the header looks its total up by date.
- **Count for the summary:** a new count query with the same filters (or return count alongside the total from one query). Builder's call.
- **Unfiltered category totals for chips:** see above.
- **Summary and day totals follow the list's filters, including search.** Today's `totalAmount` ignores the search query; it will now include it, so every number on screen agrees with the rows shown. (Our call.)
- Paging item type: a sealed UI model (`ExpenseListItem.DayHeader(date)` / `ExpenseListItem.Row(expense)`), mapped in the ViewModel. Sticky headers via `LazyColumn` `stickyHeader` aren't possible for paged items, so the builder either renders headers as normal items with a pinned overlay computed from `firstVisibleItemIndex`, or uses `stickyHeader` per day by a non-paged approach. Builder's call; normal (non-sticky) headers are an acceptable fallback if pinning is fragile, and must be stated in the PR.

## Shared pieces (used again by F17)

- Promote `Category.tileColor()` (internal in `expensepreset/components/LastLoggedStrip.kt`) to a shared place, e.g. `presentation/model/CategoryUi.kt` as `Category.color()`; update ExpensePreset callers (behaviour unchanged).
- New `CategoryIconCircle(category, size)` in `presentation/screen/components/`: category colour @35% circle, icon (from `CategoryOptions.icon` / `getIconForCategory`) in full colour. Used only on Expenses (and F17's Analysis); don't swap it into other screens.
- The day header and row composables live where F17 can reuse them read-only (row with optional swipe).

## Removed from Expenses

`ExpenseChart` donut + legend (delete the file if nothing else uses it; F17 adapts its drawing code from git history or a moved copy, builder's call), legend-tap → dialog, `Event.ResetCategoryFilters` (if unused afterwards), `ChartDataState` (replaced by the chip data), `ExpandableSearchFab`.

## Brief vs code (code wins)

- Category colours: use existing `CategoryOptions.chartColor`. House/Personal/Leisure keep their distinct colours (not the brief's grey); Commute keeps orange (= primary), decided 2026-11-29.
- `Expense.date` is already `LocalDateTime`; no `createdAt` column, no Room migration.
- Work on a fresh branch from `master` (`feat/expenses-redesign`), the usual superpowers flow (task-runner implements, controller commits); not the brief's branch or commit rules.
- The brief says don't touch other screens; ExpensePreset changes only by the `tileColor` move (no visual change). Budget's `CategoryFilter` usage (`BudgetDialog`) must look unchanged: the restyle is scoped to `CategoryFilterDialog`, or the shared `CategoryFilter` gets a parameter that keeps Budget's current look.

## Non-goals

- Analysis screen changes (F17), including passing the range to Analysis.
- Any top bar work on other screens (F05/P16 stays open for them).
- Write-failure feedback (F11).
- Light-theme tuning (F04); use colour roles so it follows later.

## Anti-goals

- A chip tap that silently differs from what the dialog shows.
- Header or summary totals that don't match the rows on screen.
- Changing Budget's or ExpensePreset's look.

## Constraints

- Compose + Material 3, Gruvbox theme via `MaterialTheme.colorScheme`; don't change `Theme.kt`.
- Money in cents (`Long`); convert only at the UI (`toPeso` 2 decimals for rows/totals; whole pesos for chip amounts).
- New strings go in `strings.xml` (escape apostrophes).
- VM tests use the fakes (`FakeExpenseRepository`, profile fakes); extend them for new repository methods. `ProfileUseCases` is built by hand in ExpenseList and ExpensePreset VM tests.
- Register new use cases in `di/appModule.kt`.

## Tests

- VM: chip toggle semantics (All → tap → Custom {Food}; toggle add/remove; last removed → All; saved profile → toggle → Custom), chip list uses unfiltered totals, day totals and count follow categories + search, paging separators insert one header per day in date-descending order.
- DAO-level agreement between the paged list filter and the day-totals/count filters is covered by sharing the same SQL clauses; a fake-level test asserts totals match the rows for a mixed fixture.

## Left to the builder

Sticky-header technique for paged items; whether count comes from its own query; where `ExpenseChart`'s drawing code is kept for F17; exact chip/row dimensions from the mockup's inline styles; previews with the brief's sample data (never seed real data).
