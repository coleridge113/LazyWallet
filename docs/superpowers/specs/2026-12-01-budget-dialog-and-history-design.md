# F19: Budget dialog restyle + budget history

Date: 2026-12-01 · Feature: F19 · Status: Approved

## Intent

Two parts, built in this order on one branch:

1. **Dialog restyle.** The Budget add/edit dialog gets the look of the restyled Expenses filter dialog (F16/F18) and the title says "Edit Budget" when editing. Saving behaves as today.
2. **Budget history.** Editing a budget today overwrites it, so looking back at last month measures last month's spending against this month's amount and categories. The user wants a past period to show the budget that was set up for it: "last month I budgeted 15k for bills, this month 10k; viewing last month should still show 15k."

References (git-ignored, owner only; don't commit):
- Handover: `docs/screens/redesign/LAZY_WALLET_BUDGET_DIALOG_HANDOVER.md`. Layout and behaviour win; the code and the decisions below win where they differ.
- Mockup: `docs/screens/redesign/budget/budget-screen-dialog-edit-redesign/BudgetEditDialogFrequency.dc.html` (unzipped from the `.zip` next to it). Exact sizes, colours, radii and spacing are in its inline styles; serve the folder with `python3 -m http.server` to view.

## Part 1: Dialog restyle (`presentation/screen/budget/components/BudgetDialog.kt`)

### Goals

1. **Container:** the same as `CategoryFilterDialog` (`BasicAlertDialog` + `Surface(shape = MaterialTheme.shapes.large)`, padding 16), width about 340dp. If the content is taller than the screen, the middle scrolls while the title and the action row stay fixed. (The code's filter dialog wins over the handover's "primary at 11%" container.)
2. **Title** (headlineSmall): "Edit Budget" in edit mode (new string), "Create Budget" in create mode.
3. **Name:** full-width `OutlinedTextField`, floating label "Name", placeholder "My Daily Budget" (existing strings).
4. **Amount and Frequency** on one row, 8dp gap, equal widths:
   - Amount: `OutlinedTextField`, label "Amount", muted "₱" prefix, decimal keyboard, placeholder "500.00". Keeps the existing input filter (sums such as `100+50`).
   - Frequency: `ExposedDropdownMenuBox` with an outlined read-only field labelled "Frequency" and an `arrow_drop_down` icon.
5. **Scope header row:** "Scope" (titleSmall) left; right: a muted "<n> of 11" count, then a text button "All" (fewer than 11 checked: checks all; contentDescription "Select all categories") or "None" (all 11 checked: unchecks all; "Clear all categories").
6. **Category grid:** the Expenses filter dialog's grid, shared (see "Shared grid"). Create mode starts with nothing checked ("0 of 11").
7. **Divider** (1dp `outlineVariant`), then actions right-aligned: "Cancel" (text button, `onSurface`) and a filled primary button, "Update" in edit mode, "Save" in create mode.
8. **Frequency menu** (open): surface `primary` at 16% over `surface`, radius 12, small shadow, width matching the field (at least 150dp), may overlap the grid. 48dp options. Selected: `primary` at 20% row background, leading `check` icon in primary, text in primary. Others: `onSurface` text with a 24dp blank leading space so labels line up. Tapping an option sets it and closes the menu.
9. **Accessibility:** touch targets ≥ 48dp; each grid row is one toggleable element reading the category name and its state.

### Decided with the user (2026-12-01)

- **Frequency options are Daily, Weekly, Every 2 weeks, Monthly,** in that order. Quarterly, Every 6 months and Yearly are hidden, not removed from `DateFilter`. An existing budget with a hidden frequency shows it in the field when edited and keeps it unless the user picks another one (no silent conversion; my call).
- **Shared grid:** `CategoryFilterDialog`'s private `CategoryFilterGrid` becomes a public shared composable (e.g. `CategoryCheckboxGrid(selected, onToggle)`) used by both dialogs; the Expenses filter dialog must look unchanged. The old `CategoryFilter` (Material blue checkboxes, only used here) and its preview are deleted, and `MaterialBlue` too if nothing else uses it. This replaces the F16 rule "Budget's `CategoryFilter` must look unchanged".
- **No validation is added.** As today: a blank name saves as "Budget", a blank amount as 0, no categories is allowed. No error states.
- **Erase-on-focus goes.** Today focusing Name or Amount clears it (`onFocusChanged { clearText() }`), which wipes the prefilled value in edit mode. Removed (my proposal; the user didn't object).

### Preview sample (`@Preview` only)

Edit mode: Name "Daily Budget", Amount 500.00, Frequency Daily, Scope Food, Beverage, Commute, Personal ("4 of 11"). Add a create-mode preview; a menu-open preview only if `@Preview` allows it.

## Part 2: Budget history

### Decided with the user (2026-12-01)

- **What history remembers: the amount and the categories.** Name and frequency are not versioned; they always show their current value.
- **When an edit takes effect:** from the start of the period it's made in, using the budget's frequency at save time (the new frequency if it changed). Editing a monthly budget on 15 Dec changes December onwards; November keeps its old setup. Several edits in one period: the last one wins.
- **Looking back:** a viewed period uses the setup in force when that period started: the latest history entry whose start is on or before the period's start.
- **Existing budgets** get one history entry with their current amount and categories, starting at the beginning of time, so nothing changes for them until they're next edited.
- **Before a budget existed:** if no entry starts on or before the viewed period, use the earliest entry (what happens today).
- **Where it shows:** Budget details, the only screen that looks back (its day picker for Daily budgets and month picker for Monthly budgets). The limit shown and the categories whose spending is counted come from the entry in force. Budget cards and the month outlook only show the current period: unchanged.
- **Delete** a budget → its history goes with it.
- **Sync:** history is mirrored to Firestore with the budget and restored on sign-in.

### Approaches (storage)

- **A. A separate history table next to the budget (chosen).** The budget row keeps the current setup (so the cards, the outlook and everything else stay as they are); a new table holds (budget, start date, amount, categories) entries. Budget details looks up the entry for the viewed period.
- B. A new budget record per change (old one gets `end_date`). Rejected: changes the budget's id, which Budget details opens by, and the cards would have to group records. The unused `BudgetRepository.updateBudgetWithHistory` is an abandoned start of this approach; delete it.
- C. History packed into one column of the budget row. Rejected: still needs a database upgrade and is harder to query.

### Rules (my calls)

- **Entry start date** = start of the current period for the saved frequency: `frequency.resolve(today)` start's date (Daily → today, Weekly/Every 2 weeks → the start `resolve` gives, Monthly → the 1st), resolved with the same locale/clock arguments Budget details uses, so a week's entry and the week Budget details shows agree. A name-only edit still upserts an entry (same amount and categories, harmless). A budget with a hidden frequency gets its entry at its own period start.
- **Saving a budget** (create or update) writes the budget row as today **and** upserts an entry at that start date. Any entries that start after it are deleted (they can only exist after a frequency change, e.g. daily → monthly mid-month; the new setup covers the whole period). Budget row and history change in one Room transaction.
- **Creating a budget** writes its first entry at the start of the current period.
- **Room:** version 6 → 7, hand-written `Migration6to7` (registered in `databaseModule`). New table(s) with a foreign key to `budget` (`ON DELETE CASCADE`); how categories are stored (a child table like `budget_interactor_categories`, or a converted column) is the builder's call. The migration seeds one entry per existing budget from its current `limit` and interactors, start date epoch day 0 (1970-01-01, i.e. "beginning of time").
- **Firestore:** the history is an array field on the budget's document (`users/{uid}/budgets/{remoteId}`), each item {start date, amount, categories}, written with the same unawaited `set` as the budget, so the budget and its history can't drift apart in the cloud. Restore (`DataMigrationRepository.syncFromCloud`) reads it back; a cloud budget with no history field gets the same single seed entry as the migration.
- **CLAUDE.md** says `AppDatabase` is at version 5; it's at 6. Fix the line when bumping to 7.

## Non-goals

- Looking back for Weekly or Every 2 weeks budgets (no picker today), or on the Budget cards and outlook.
- Versioning name or frequency; editing or deleting past entries; showing the history as a list.
- Fixing "updating a budget resets its start date to today" (`SaveBudgetFormUseCase.build`): separate Polish ticket.
- Uploading guest budgets on sign-in (F09).
- Write-failure feedback (F11).

## Anti-goals

- A past period judged against today's amount or categories after this ships.
- Existing budgets looking different right after the upgrade.
- The Expenses filter dialog's grid changing look or behaviour.
- Save/Update storing something different from today (other than the new history entry).

## Constraints

- Compose + Material 3, colour roles from `MaterialTheme.colorScheme`, category colours via `Category.color()`; don't change `Theme.kt`. New strings in `strings.xml` (escape apostrophes).
- Money in cents (`Long`); convert at the UI.
- Room is the source of truth; Firestore writes are best-effort and never awaited (Learnings).
- New DAO queries are `suspend` or `Flow` (a blocking one crashed F18 on the main thread).
- VM tests use the fakes (`FakeBudgetRepository`, `FakeExpenseRepository`); extend them for new repository methods. Register new use cases in `di/appModule.kt`.
- Work on `feat/budget-dialog-history` from `master`; task-runner implements, controller commits; commit messages carry no feature or ticket numbers.

## Tests

- Pure: entry lookup (entry on or before the period start; latest wins; none before → earliest).
- Pure/use case: entry start date per frequency; save on 15 Dec (Monthly) → entry 1 Dec; second save same month replaces it; frequency change daily → monthly deletes later entries; create writes one entry.
- Budget details VM: a past month shows the old limit and counts the old categories' spending; the current period shows the current setup.
- Migration 6 → 7: each budget gets one entry with its limit and categories at epoch day 0 (an instrumented or Robolectric test if practical; otherwise state in the PR that it was checked on a device).
- Dialog: the "n of 11" / All / None logic and frequency options as pure helpers if extracted; Budget VM save still sends the same values.

## Left to the builder

Names of the history table, entity, DAO methods and use cases; how categories are stored per entry; whether Budget details gets a new use case or a mapped `Budget`; the Firestore field and item names; exact dimensions from the mockup's inline styles; how the scrolling middle is built.
