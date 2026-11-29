# Features

Open features, one row each. Design lives in the linked spec, the build steps in the linked plan. Status: Idea · Designing · Planned · Building · Blocked · Later.

| ID | Feature | Status | Spec | Plan | Next step |
|---|---|---|---|---|---|
| F01 | Figma design file | Blocked | – | – | Figma MCP rate limit; resume T02 when it resets |
| F04 | Theme, contrast & light theme | Idea | – | – | Your call: does the app need a tuned light theme? |
| F05 | Screen chrome: top bars, nav labels, undo | Idea | – | – | Your call: P17 labels/Analysis tab, P18 snackbar undo; then brainstorm |
| F06 | Test coverage | Idea | – | – | Brainstorm when wanted |
| F07 | Adaptive layouts | Later | – | – | Only if tablets/landscape matter |
| F09 | Guest to account upgrade (Cloud Sync page) | Idea | – | – | Brainstorm spec (direction agreed 2026-11-25) |
| F11 | Write-failure feedback | Idea | – | – | Your call: snackbar vs dialog for failed saves/deletes (ties to P18/F05); then brainstorm |
| F16 | UI rebuild: Expenses screen (grouped timeline + filter chips + filter dialog restyle) | Building | [design](../docs/superpowers/specs/2026-11-29-expenses-redesign-design.md) | [plan](../docs/superpowers/plans/2026-11-29-expenses-redesign.md) | [PR #15](https://github.com/coleridge113/LazyWallet/pull/15) open (all reviews done; P37 parked). Next: device check, then merge |
| F17 | UI rebuild: Analysis screen (donut card + filtered day-grouped list + entry from Expenses) | Idea | – | – | Brainstorm after F16 (needs F16's shared category pieces) |

New features get the next F ID. Seed notes are folded into the spec by brainstorming, then deleted here. Done rows move to Features-done.md.

### F01 seed notes (from Plan.md T02-T05 and Spec §5.1)

(Moved verbatim on 2026-11-25: "Spec §5.1" is now Spec §4; Plan.md was retired, T02–T05 are the rows below.)

| ID | Source text |
|---|---|
| T02 | Verify the unchecked Figma screens (Auth sign in, Cloud sync, Expenses search/date menu, Budget create/delete dialogs) with screenshots; fix issues found **Status was:** Blocked. **Depends on:** –. **Scope:** Figma file only (see Spec §5.1); no app code. **Done when:** Each screen screenshotted and matches the Compose source. **Needs OK:** No |
| T03 | Fix known Figma gaps: Budget Details category icons (misshapen at 12px), BudgetCard missing category chips and bottom space **Status was:** Blocked. **Depends on:** T02. **Scope:** Figma file only. **Done when:** Screenshots show icons and chips correct. **Needs OK:** No |
| T04 | Add missing Figma screens: month/year picker, date-range picker, loading/error states, real `lazy_wallet_logo` **Status was:** Later. **Depends on:** T02. **Scope:** Figma file only. **Done when:** Screens exist, built from components. **Needs OK:** No |
| T05 | Your call: build a Light theme in Figma (Starter plan = 1 mode per collection; use the separate "Theme Light" collection) **Status was:** Your call. **Depends on:** T02. **Scope:** Figma file only. **Done when:** User decides whether it's wanted and how to swap collections. **Needs OK:** No |
| Spec §5.1 known issues | Known issues: Budget Details category icons misshapen; BudgetCard lacks category chips; dialog background color (surfaceVariant) and some layouts (category filter, budget create, auth, migration) are guesses; no Light screens; no month/year or date-range picker, loading/error states; logo is a placeholder; Analysis screens use the "List" nav tab because the app hides Analysis from the bar. |
| Spec §5.1 verified | Verified by screenshot: Home (presets, add dialog), Expenses list, Category filter, Analysis x2, Budget list, Budget details. NOT verified: Auth, Migration, Expenses search/date menu, Budget create/delete dialogs. |
| Spec §5.1 tracking | Tracking: T02-T05 in Plan.md. T02 and T03 are Blocked: the Figma Starter plan's MCP call limit was hit on 2026-11-25. Resume when it resets or the plan is upgraded. |


### F04 seed notes (from P14; see also T05 in F01)

| ID | Source text |
|---|---|
| P14 | Contrast and color roles: `primaryContainer` = `primary` (GruvboxOrange); `onSurfaceVariant` #928374 on `surfaceVariant` #3c3836 borderline for secondary text; text on `primary.copy(alpha=0.1f/0.6f)` containers (`BudgetCard`, `ExpensePresetItem`); search placeholder `onSecondary` @0.6; light scheme `onSurfaceVariant` likely <4.5:1; unused template colors (`Purple80`, `Pink40`…); redundant SDK check for dynamic color (minSdk 33) **Area:** `ui/theme/Theme.kt`, `Color.kt`, alpha-container sites. **Status was:** Open. **Found:** 2026-11-25, UI audit. **Notes:** Needs Opus plan, tied to T05 (Light theme). Done when all text pairs ≥4.5:1 and containers use real roles |

### F05 seed notes (from P16, P17, P18)

| ID | Source text |
|---|---|
| P16 | Top bars and padding: each screen adds an empty `TopAppBar(title = {}, windowInsets = WindowInsets(0))`; hard-coded `padding(bottom = 72.dp)` / `80.dp` (ExpensePreset, ExpenseList, Budget) assume nav bar height; preset FAB menu trigger uses `Icons.Default.Menu` (reads as nav drawer) **Area:** all Routes, `nav/NavGraph.kt`. **Status was:** Open. **Found:** 2026-11-25, UI audit. **Notes:** Needs Opus plan + user sign-off on layout. Real top app bars (title + actions like Logout, date range) with `scrollBehavior`; use Scaffold padding |
| P17 | Bottom bar has no labels; descriptions use `item.name` ("HOME"); Analysis not in the bar (transition treats it as index -1) **Area:** `components/BottomNavBar.kt`, `nav/NavGraph.kt`. **Status was:** Your call. **Found:** 2026-11-25, UI audit. **Notes:** Decide: add labels (M3 default) and whether Analysis becomes a tab |
| P18 | Undo is a FAB; legend-tap-to-reset is undiscoverable **Area:** `ExpensePresetRoute.kt` + VM, `NavGraph.kt` (SnackbarHost). **Status was:** Your call. **Found:** 2026-11-25, UI audit. **Notes:** Proposal: snackbar "Expense deleted · Undo" after add/delete instead of the Undo FAB. Needs Opus plan if accepted |

### F06 seed notes (from P10)

| ID | Source text |
|---|---|
| P10 | Test coverage gaps: no tests for Analysis, Budget, BudgetDetails, Auth, Migration VMs, use cases, DAOs or Room migrations; leftover template `HelloWorldUnitTest` / `ExampleInstrumentedTest` **Area:** `app/src/test`, `app/src/androidTest`. **Status was:** Open. **Found:** 2026-11-25, survey. **Notes:** Do after P08/P09; split per screen when worked on |

### F07 seed notes (from P20)

| ID | Source text |
|---|---|
| P20 | Not adaptive: fixed `fillMaxWidth(0.6f)` + `offset(16.dp)` chart, `GridCells.Fixed(2)` presets, no rail/window size classes **Area:** ExpenseList/ExpensePreset, `NavGraph.kt`. **Status was:** Your call. **Found:** 2026-11-25, UI audit. **Notes:** Only if tablets/landscape matter. `GridCells.Adaptive`, `NavigationSuiteScaffold` |

### F09 seed notes (brainstorm 2026-11-25)

- Intent (user): a guest is offline-only, never touches Firebase. To get sync they sign in; that's when the Cloud Sync (migration) page is used: it moves their guest data into the account. Doesn't work this way yet.
- Today (code): guest sign-in doesn't touch Firebase (good). No "connect account" path; a guest must sign out (data kept) then sign in. **Bug:** after sign-in `DataMigrationRepository.syncFromCloud()` deletes every local table and replaces it with cloud data, so the guest's data is silently lost; `performMigration()` (upload) is never called. `MigrationRoute` isn't registered in `NavGraph`.
- Decided (user, option B): on sign-in after guest use, show the Cloud Sync page. Account empty → confirm "Move your data to your account". Account has data → choose **Merge** (default, recommended) or **Keep only my account's data** (warns this phone's data will be deleted).
- Open for the spec: what counts as a duplicate when merging (presets/category profiles by name?), show only to former guests, offline/failure handling, sign-in entry point for a guest (without signing out first?).


### F11 seed notes (MVVM research 2026-11-26)

- Failures in writes are swallowed: ExpensePreset `saveExpensePreset`/`deleteExpensePreset` only log; `addExpense`, `deleteExpense`, `editExpense`, `saveBudget` (ExpenseList/Budget/BudgetDetails) have no try/catch. Dialogs close in `finally` even on failure; `isSaving` in `DialogState.ExpenseForm` and the other dialog states is never set true.
- Auth already uses `DialogState.ErrorMessage`, so two error mechanisms exist. Google's guidance: transient errors as a `userMessage` in state that the UI shows (usually a snackbar) and acknowledges (https://developer.android.com/topic/architecture/ui-layer/events).
- Open for the spec: snackbar vs dialog, keep form open on failure with `isSaving`, shared shape across screens, strings via P23 pattern.
- Sign-out failure (F02 final review 2026-11-26): `signOutUser` now catches and logs, but the confirm dialog stays open with no feedback; `SignOutUseCase` calls `auth.signOut()` before `clearAllTables()`, so a failed clear leaves the user signed out of Firebase with local data still shown. Include in the same write-failure pattern.

### F16 seed notes (redesign brief 2026-11-29)

- Sources: `docs/screens/redesign/LAZY_WALLET_REDESIGN_EXPENSES_ANALYSIS.md` (§0–3, §6) and mockups `docs/screens/redesign/expenses/expenses-alt-a/` ("Alt A · Grouped timeline") and `expenses-alt-a-category-dialog/` (filter profiles dialog). Git-ignored; don't commit. The brief wins on layout/behaviour; the code wins on data model/architecture.
- Layout: top bar (title "Expenses"; search, `bar_chart` → Analysis, `DateRangeSelector` dropdown) → summary (range total + "<range> · <n> expenses") → chip row → day-grouped list. No FAB, no donut.
- Search: icon swaps the top bar for an inline field with close; keep `SearchQueryChanged` logic and empty-state texts; delete `ExpandableSearchFab`.
- Chip row (`LazyRow`): profile chip first (tune icon, profile name/"Custom", opens dialog), then one multi-select chip per category with spend (dot, name, amount). Toggling a chip → profile "Custom". Chips and dialog share the VM's `CategoryProfileState`.
- List: sticky day headers ("Thu, 26 Nov" + day total), 56dp rows with 48dp category icon circle, name, time, amount; keep `SwipeableTableItem` edit/delete + existing dialogs.
- Dialog restyle (`CategoryFilterDialog` in `components/CategoryFilter.kt`): profile selector on top + divider, 11 categories in 2 columns, checkbox `primary`/`onPrimary` instead of `MaterialBlue` (only here; check other callers first), Cancel / Apply / Save (Save filled, only while Custom).
- Remove from Expenses: `ExpenseChart` donut + legend, legend-tap → dialog, `ResetCategoryFilters` center tap (the donut moves to Analysis in F17).
- **Brief vs code (code wins):**
  - Category colours already exist: `CategoryOptions.chartColor` (`presentation/model/CategoryUi.kt`) + `Category.tileColor()` (internal in `expensepreset/components/LastLoggedStrip.kt`). The brief's 7 hexes match them; House/Personal/Leisure already have distinct colours (LightAqua/LightPurple/LightBlue), so keep them rather than the brief's grey. Promote `tileColor()` to a shared place and add a shared `CategoryIconCircle` (35% bg, full-colour icon) instead of a new `CategoryColors.kt`. Commute keeps its current colour (= primary), decided 2026-11-29.
  - `Expense.date` is already `LocalDateTime`, so row times need no `createdAt` column or Room migration.
  - The list is Paging 3 (`expensesPagingFlow`): day headers via `insertSeparators`; day totals can come from F14's `ObserveAllDailyTotalsUseCase` (or a range query); per-category range totals for chips probably exist via `ChartDataState`.
  - Branch from fresh `master` (`feat/expenses-redesign`), not `feat/outlook-arc`. Usual superpowers flow, not the brief's step/commit rules.
- Overlap: real top bar here is part of F05/P16 for this screen only; note in F05 when done.

### F17 seed notes (redesign brief 2026-11-29)

- Sources: same brief (§4–6) and mockup `docs/screens/redesign/analysis/analysis-with-donut/` ("Analysis · with donut").
- Order (one scrolling `LazyColumn`, no bottom nav): back → Day/Week/Month segmented (selected = primary @20%, set locally) → summary (unchanged) → bar history (single colour: unselected `onSurfaceVariant` @35%, selected primary; keep dashed average; week labels may wrap) → donut card → day-grouped read-only list.
- Donut card: primary @10%, radius 16; period label top-left, "Clear" top-right only while selected. Donut ~200dp, stroke 24dp, 2° gaps, from −90°, for the selected bar's period; selected slice 30dp stroke, others 45% alpha. Centre: "Total" + total, or icon + amount + "<Category> · <pct>%". Legend: 2-column grid, `CategoryIconCircle` 28dp, name, amount + %. Single-select via legend tap or slice tap (`pointerInput` + angle maths). Adapt drawing from `expenselist/components/ExpenseChart.kt`.
- List: selected period's expenses filtered by donut selection, grouped like F16's list (reuse its row/header composables), no swipe/dialogs.
- Entry from Expenses: `Routes.AnalysisRoute` is a `data object` today; give it optional args (granularity, end date), read via `SavedStateHandle`. No args → Day, today.
- **Category filter, decided 2026-11-29 (two layers):** the active category profile is saved globally and shared by Expenses and Analysis (`profileUseCases.observeCategoryProfileState` / `setActiveCategoryProfile`; Custom is saved as a profile named `CUSTOM`), so categories already carry over with no nav args. It stays the outer filter: the donut, legend and list show only its categories. The donut selection is single-select, local to Analysis (VM/SavedStateHandle, not persisted), narrows the list, and never changes the shared profile. The brief's "one carried category → pre-select / several → filter" collapses into this. Keep the existing `CategoryProfileSelectorDropdown` in the Analysis top bar.
- So nav args only carry the range: granularity + end date (Today→Day, Week→Week, Month→Month, Custom→Day; select the bar containing the end date).
- Depends on F16 (shared `CategoryIconCircle`, colour helper, grouped list pieces). Decided 2026-11-29: F16 removes the donut from Expenses; F17 builds the new one on Analysis (a gap between the two is accepted).
