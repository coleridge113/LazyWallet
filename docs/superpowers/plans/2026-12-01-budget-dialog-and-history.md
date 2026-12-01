# Budget dialog restyle + budget history Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Restyle the Budget add/edit dialog to match the Expenses filter dialog, and keep a per-budget history of amount + categories so Budget details judges a past period against the setup that was in force then.

**Architecture:** Task 1 is UI only (shared category grid, restyled `BudgetDialog`). Tasks 2–4 add history: a domain `BudgetVersion` with pure lookup/merge functions; two new Room tables (migration 6 → 7) written in the same transaction as the budget row; the history mirrored as an array on the budget's Firestore doc; Budget details maps the budget through the version for the viewed period.

**Tech Stack:** Kotlin, Compose Material 3, Room (KSP), Firestore, Koin, JUnit4 + Truth + Turbine + coroutines-test, hand-written fakes.

**Spec:** `docs/superpowers/specs/2026-12-01-budget-dialog-and-history-design.md`

## Global Constraints

- Colour roles from `MaterialTheme.colorScheme`, category colours via `Category.color()` / icons via `Category.icon()` (`presentation/model/CategoryUi.kt`); don't change `Theme.kt`. New strings in `app/src/main/res/values/strings.xml` (escape apostrophes).
- Money is `Long` cents; convert at the UI only.
- Room is the source of truth; Firestore writes are best-effort, never awaited, failures logged and swallowed.
- New DAO queries are `suspend` or `Flow`, never blocking.
- VM/use-case tests use the hand-written fakes (`FakeBudgetRepository`, `FakeExpenseRepository`); `BudgetUseCases` is built by hand in `BudgetViewModelTest` and `BudgetDetailsViewModelTest`. Register new use cases in `di/appModule.kt`.
- Frequency menu options, in order: Daily, Weekly, Every 2 weeks, Monthly (`DateFilter.Daily, Weekly, BiWeekly, Monthly`). Don't remove the other `DateFilter` values.
- History versions amount (`limit`) and categories (`interactors`) only; name and frequency are never versioned.
- Seed / "beginning of time" start date: `LocalDate.ofEpochDay(0)`.
- Leave the "update resets start date" behaviour of `SaveBudgetFormUseCase.build` alone (Polish P44).
- Branch `feat/budget-dialog-history`; task-runner implements and never commits; the controller commits. Commit messages carry no feature or ticket numbers. Never commit anything under `docs/screens/`.
- Test command: `./gradlew testDebugUnitTest`; build: `./gradlew assembleDebug`.

## Review Focus

1. Editing an existing Quarterly/Yearly budget without touching Frequency must save it unchanged (not silently become Daily). → Task 1 `initialFrequency` test.
2. Changing a budget from Daily to Monthly mid-month must not leave day entries that override the new month setup. → Task 2 `withSaved` test.
3. Upgrading a phone with existing budgets must open without a Room schema crash, and budgets must look the same. → Task 2 migration SQL copied from generated code + device step in Task 5.
4. Restoring from the cloud a budget written by the old app (no history field) must still give it one entry. → Task 3 `historyOrSeed` test.
5. Viewing a month before the budget's first entry must use the earliest entry, not crash or show nothing. → Task 2 `versionFor` test and Task 4 VM test.

---

### Task 1: Shared category grid + Budget dialog restyle

**Files:**
- Modify: `app/src/main/java/com/luna/budgetapp/presentation/screen/components/CategoryFilter.kt` (make `CategoryFilterGrid` public as `CategoryCheckboxGrid`; delete the old `CategoryFilter` composable and its preview `CategoryFilterPreview` if it only previews that)
- Modify: `app/src/main/java/com/luna/budgetapp/ui/theme/Color.kt` (delete `MaterialBlue`; its only user is the deleted `CategoryFilter`)
- Create: `app/src/main/java/com/luna/budgetapp/presentation/screen/budget/components/BudgetDialogRules.kt`
- Modify: `app/src/main/java/com/luna/budgetapp/presentation/screen/budget/components/BudgetDialog.kt`
- Modify: `app/src/main/res/values/strings.xml`
- Test: `app/src/test/java/com/luna/budgetapp/presentation/screen/budget/BudgetDialogRulesTest.kt`

**Interfaces:**
- Produces: `@Composable fun CategoryCheckboxGrid(selectedCategoryMap: Map<Category, Boolean>, onCheckedChange: (Category, Boolean) -> Unit)` (same look and behaviour as today's `CategoryFilterGrid`; `CategoryFilterDialog` calls it). `BudgetDialog`'s public signature is unchanged.
- In `BudgetDialogRules.kt`:
  - `val budgetFormFrequencies: List<DateFilter>` = Daily, Weekly, BiWeekly, Monthly
  - `fun initialFrequency(budget: Budget?): DateFilter` = the budget's frequency (even if hidden), else `Daily`
  - `fun checkedCount(map: Map<Category, Boolean>): Int`
  - `fun allChecked(map: Map<Category, Boolean>): Boolean` (true only when every `Category.entries` is true)
  - `fun setAllCategories(checked: Boolean): Map<Category, Boolean>`

- [ ] **Step 1: Write the failing tests** in `BudgetDialogRulesTest`:
  - `budgetFormFrequencies` == `listOf(DateFilter.Daily, DateFilter.Weekly, DateFilter.BiWeekly, DateFilter.Monthly)`
  - `initialFrequency(null)` == `DateFilter.Daily`; `initialFrequency(budget with Quarterly)` == `DateFilter.Quarterly`
  - `checkedCount` of a map with Food, Beverage, Commute, Personal true and the rest false == 4
  - `allChecked(setAllCategories(true))` is true; `allChecked` with one false is false; `checkedCount(setAllCategories(false))` == 0; `setAllCategories(true).keys` == `Category.entries.toSet()`
- [ ] **Step 2: Run** `./gradlew testDebugUnitTest --tests "*BudgetDialogRulesTest"` → FAIL (unresolved references).
- [ ] **Step 3: Implement** `BudgetDialogRules.kt`.
- [ ] **Step 4: Run** the same command → PASS.
- [ ] **Step 5: Share the grid.** Rename/make public `CategoryCheckboxGrid` in `CategoryFilter.kt`, update `CategoryFilterDialog`'s call, delete `CategoryFilter` (and its preview) and `MaterialBlue`.
- [ ] **Step 6: Restyle `BudgetDialog`** per spec Part 1, goals 1–9:
  - Container like `CategoryFilterDialog` (`BasicAlertDialog` + `Surface(shape = MaterialTheme.shapes.large)`, padding 16, width ≈ 340dp); title and action row fixed, middle `verticalScroll`.
  - Title: new string `edit_budget` = "Edit Budget" when `budget != null`, else `create_budget`.
  - Name field: label `form_name`, placeholder `form_name_placeholder`, full width. Amount + Frequency on one `Row` (8dp gap, `weight(1f)` each): Amount with `prefix = { Text("₱", color = onSurfaceVariant) }`, decimal keyboard, placeholder `form_amount_placeholder`, the existing `InputTransformation` kept verbatim. Frequency: outlined read-only field, new string `form_frequency` = "Frequency", `arrow_drop_down` icon, menu items from `budgetFormFrequencies`, initial value `initialFrequency(budget)`.
  - Remove both `onFocusChanged { clearText() }` modifiers.
  - Scope header: `form_scope` (titleSmall); right side: "<n> of 11" (new plural-free string `scope_count` = "%1$d of %2$d", args `checkedCount`, `Category.entries.size`, muted) and a `TextButton` "All"/"None" (new strings `btn_all` = "All", `btn_none` = "None"; contentDescriptions `cd_select_all_categories` = "Select all categories", `cd_clear_all_categories` = "Clear all categories") that sets `tempMap = setAllCategories(!allChecked(tempMap))`.
  - `CategoryCheckboxGrid(tempMap, …)`; create mode starts all false.
  - `HorizontalDivider(color = outlineVariant)`, then Cancel (`TextButton`, `onSurface` text) and filled `Button` ("Update" / "Save" as today). `onSave` arguments unchanged.
  - Frequency menu: container `primary.copy(alpha = 0.16f).compositeOver(surface)`, `RoundedCornerShape(12.dp)`, min width 150dp, 48dp items; selected item: `primary.copy(alpha = 0.20f)` background, leading `Icons.Default.Check` tinted primary, primary text; others: `onSurface` text with a 24dp leading spacer.
  - Exact sizes/colours: the mockup's inline styles (`docs/screens/redesign/budget/budget-screen-dialog-edit-redesign/BudgetEditDialogFrequency.dc.html`).
  - Previews: edit mode with Name "Daily Budget", limit 50000, Daily, Food/Beverage/Commute/Personal; plus a create-mode preview. Delete the now-unused `select_frequency` string only if nothing else uses it.
- [ ] **Step 7: Run** `./gradlew testDebugUnitTest` and `./gradlew assembleDebug` → both pass.
- [ ] **Step 8: Commit** (controller): `feat: restyle the budget dialog and share the category checkbox grid`

---

### Task 2: Budget history in the domain and Room

**Files:**
- Create: `app/src/main/java/com/luna/budgetapp/domain/model/BudgetVersion.kt`
- Modify: `app/src/main/java/com/luna/budgetapp/domain/repository/BudgetRepository.kt`
- Modify: `app/src/main/java/com/luna/budgetapp/domain/usecase/budget/SaveBudgetUseCase.kt`, `UpdateBudgetUseCase.kt`, `SaveBudgetFormUseCase.kt`
- Create: `app/src/main/java/com/luna/budgetapp/domain/usecase/budget/GetBudgetHistoryUseCase.kt`
- Modify: `app/src/main/java/com/luna/budgetapp/domain/usecase/BudgetUseCases.kt`, `app/src/main/java/com/luna/budgetapp/di/appModule.kt`
- Create: `app/src/main/java/com/luna/budgetapp/data/local/entity/BudgetVersionEntity.kt`, `app/src/main/java/com/luna/budgetapp/data/mapper/BudgetVersionMapper.kt`, `app/src/main/java/com/luna/budgetapp/data/local/migrations/Migration6to7.kt`
- Modify: `app/src/main/java/com/luna/budgetapp/data/local/dao/BudgetDao.kt`, `app/src/main/java/com/luna/budgetapp/data/local/AppDatabase.kt`, `app/src/main/java/com/luna/budgetapp/data/local/repository/BudgetRepositoryImpl.kt`
- Modify: `/Users/joseluna/dev/personal/budget/CLAUDE.md` (the line "`AppDatabase` is at version 5" → 7). This file is outside the git repo: edit it, don't stage it.
- Test: `app/src/test/java/com/luna/budgetapp/domain/model/BudgetVersionTest.kt`, update `app/src/test/java/com/luna/budgetapp/domain/usecase/SaveBudgetFormUseCaseTest.kt`, update `app/src/test/java/com/luna/budgetapp/domain/repository/FakeBudgetRepository.kt` and the hand-built `BudgetUseCases` in the two VM tests

**Interfaces:**
- Produces (in `BudgetVersion.kt`):
  - `data class BudgetVersion(val startDate: LocalDate, val limit: Long, val interactors: List<Category>)`
  - `val BUDGET_HISTORY_EPOCH: LocalDate = LocalDate.ofEpochDay(0)`
  - `fun List<BudgetVersion>.versionFor(periodStart: LocalDate): BudgetVersion?` — the entry with the latest `startDate <= periodStart`; if none, the earliest entry; `null` only for an empty list.
  - `fun List<BudgetVersion>.withSaved(version: BudgetVersion): List<BudgetVersion>` — drops entries with `startDate >= version.startDate`, adds `version`, sorted by `startDate` ascending.
  - `fun DateFilter.periodStart(today: LocalDate, locale: Locale = Locale.getDefault()): LocalDate` = `resolve(today, locale).start.toLocalDate()`
  - `fun Budget.withVersion(version: BudgetVersion?): Budget` — `copy(limit = version.limit, interactors = version.interactors)`, or `this` for `null`.
- Produces (repository, replacing `insertBudget(budget)`, `updateBudget(budget)`; delete `updateBudgetWithHistory`):
  - `suspend fun insertBudget(budget: Budget, versionStart: LocalDate)`
  - `suspend fun updateBudget(budget: Budget, versionStart: LocalDate)`
  - `fun getBudgetHistory(budgetId: Long): Flow<List<BudgetVersion>>` (ascending by start date)
  - Both writes save `BudgetVersion(versionStart, budget.limit, budget.interactors)` merged into the existing history with `withSaved`; create starts from an empty history.
- Produces (use cases): `SaveBudgetUseCase.invoke(budget: Budget, versionStart: LocalDate)`, `UpdateBudgetUseCase.invoke(budget: Budget, versionStart: LocalDate)`, `GetBudgetHistoryUseCase.invoke(budgetId: Long): Flow<List<BudgetVersion>>`, new field `BudgetUseCases.getBudgetHistory: GetBudgetHistoryUseCase`. `SaveBudgetFormUseCase.invoke` (signature unchanged) passes `frequency.periodStart(LocalDate.now(clock))`.
- Produces (Room):
  - `BudgetVersionEntity`, table `budget_version`: `id` (PK autoGenerate), `budget_id` (FK → `budget.id`, `ON DELETE CASCADE`, indexed), `start_date` (`LocalDate`, stored as epoch day by the existing converter), `limit` (`Long`).
  - `BudgetVersionCategoryEntity`, table `budget_version_categories`: `versionId` (FK → `budget_version.id`, cascade, indexed), `category`; PK (`versionId`, `category`). Same shape as `BudgetInteractorCategoryEntity`.
  - `BudgetVersionWithCategories` (`@Embedded` + `@Relation`), mapper `toModel(): BudgetVersion`.
  - DAO: `fun getVersions(budgetId: Long): Flow<List<BudgetVersionWithCategories>>`, `suspend fun getVersionsOnce(budgetId: Long): List<BudgetVersionWithCategories>`, and `@Transaction` methods that write the budget row, its interactors and its full version list together (`replaceVersions` = delete the budget's versions, insert the new list with categories). Delete `updateBudgetVersion` and `updateBudgetVersionWithInteractors`.
  - `AppDatabase` version 7 with the two entities; `MIGRATION_6_7` registered in `addMigrations(...)` in `appModule.kt`.

- [ ] **Step 1: Write the failing pure tests** in `BudgetVersionTest`:
  - `versionFor`: entries at 2026-11-01 (limit 1_500_000) and 2026-12-01 (1_000_000): `versionFor(2026-11-01).limit` == 1_500_000; `versionFor(2026-11-20)` → 1_500_000; `versionFor(2026-12-01)` → 1_000_000; `versionFor(2026-10-01)` → 1_500_000 (earliest); `emptyList<BudgetVersion>().versionFor(…)` == null.
  - `withSaved`: daily entries at 2026-12-03 and 2026-12-15, save a version at 2026-12-01 → result is exactly the one 2026-12-01 entry plus any entry before it (pass one at `BUDGET_HISTORY_EPOCH` and assert it stays). Saving at an existing start date replaces that entry (same size, new limit).
  - `periodStart`: `Monthly.periodStart(2026-12-15)` == 2026-12-01; `Daily.periodStart(2026-12-15)` == 2026-12-15; `Weekly.periodStart(2026-12-02 /*Wed*/, Locale.US)` == 2026-11-29 (Sunday) and with `Locale.UK` == 2026-11-30 (Monday).
  - `withVersion(null)` returns the same budget; with a version, limit and interactors come from it and name/frequency don't change.
- [ ] **Step 2: Extend `SaveBudgetFormUseCaseTest`** (it uses a `MutableClock`): with clock at 2026-12-15 and Monthly, after `invoke(0, …, amount "15000", …)` the fake's `getBudgetHistory(id).first()` == one entry starting 2026-12-01 with limit 1_500_000; a second `invoke` for the same id with amount "10000" in the same month leaves one entry with 1_000_000.
- [ ] **Step 3: Run** `./gradlew testDebugUnitTest --tests "*BudgetVersionTest" --tests "*SaveBudgetFormUseCaseTest"` → FAIL.
- [ ] **Step 4: Implement the domain** (`BudgetVersion.kt`, repository interface, use cases, `BudgetUseCases`, DI) and **`FakeBudgetRepository`** (keep a `MutableStateFlow<Map<Long, List<BudgetVersion>>>`; insert/update apply `withSaved`; delete removes the budget's history). Update test call sites of `insertBudget(budget)` to pass a `versionStart`.
- [ ] **Step 5: Implement Room.** Entities, relation, mapper, DAO, `AppDatabase` v7. Build once (`./gradlew assembleDebug`) so Room generates its schema; copy the two `CREATE TABLE` and the `CREATE INDEX` statements for the new tables verbatim from `createAllTables` in `app/build/generated/ksp/debug/kotlin/com/luna/budgetapp/data/local/AppDatabase_Impl.kt` into `Migration6to7.kt`, then seed:
  ```sql
  INSERT INTO `budget_version` (`budget_id`, `start_date`, `limit`) SELECT `id`, 0, `limit` FROM `budget`;
  INSERT INTO `budget_version_categories` (`versionId`, `category`)
    SELECT v.`id`, c.`category` FROM `budget_version` v
    JOIN `budget_interactor_categories` c ON c.`budgetId` = v.`budget_id`;
  ```
  `BudgetRepositoryImpl.insertBudget/updateBudget` write the budget row, interactors and `withSaved` history in one DAO transaction (read `getVersionsOnce` first); Firestore calls stay as they are in this task. Delete `updateBudgetWithHistory`.
- [ ] **Step 6: Run** `./gradlew testDebugUnitTest` and `./gradlew assembleDebug` → both pass.
- [ ] **Step 7: Commit** (controller): `feat: keep a history of budget amounts and categories`

---

### Task 3: Sync budget history with Firestore

**Files:**
- Modify: `app/src/main/java/com/luna/budgetapp/data/firebase/models/Budget.kt`, `app/src/main/java/com/luna/budgetapp/data/firebase/Mappers.kt`, `app/src/main/java/com/luna/budgetapp/data/local/repository/BudgetRepositoryImpl.kt`, `app/src/main/java/com/luna/budgetapp/data/firebase/migration/DataMigrationRepository.kt`, `app/src/main/java/com/luna/budgetapp/data/local/dao/BudgetDao.kt`
- Test: `app/src/test/java/com/luna/budgetapp/data/mapper/BudgetHistoryMapperTest.kt`

**Interfaces:**
- Consumes: `BudgetVersion`, `BUDGET_HISTORY_EPOCH`, DAO `getVersionsOnce` and the version-writing transaction from Task 2.
- Produces:
  - Firestore model: `Budget` gains `val history: List<BudgetVersionDoc> = emptyList()`; new `data class BudgetVersionDoc(val startEpochDay: Long = 0L, val limit: Long = 0L, val interactors: List<Category> = emptyList())` (no-arg defaults for `toObjects`).
  - `fun BudgetVersion.toFirestoreModel(): BudgetVersionDoc`, `fun BudgetVersionDoc.toModel(): BudgetVersion`
  - `fun BudgetEntity.toFirestoreModel(interactors: List<Category>, history: List<BudgetVersion>): Budget` (replaces the two-argument version; update callers)
  - `fun Budget.historyOrSeed(): List<BudgetVersion>` (firebase `Budget`): its `history` mapped and sorted; if empty, `listOf(BudgetVersion(BUDGET_HISTORY_EPOCH, limit, interactors))`.

- [ ] **Step 1: Write the failing tests** in `BudgetHistoryMapperTest`: a doc with empty `history`, limit 1_500_000, interactors [BILLS] → `historyOrSeed()` == `[BudgetVersion(LocalDate.ofEpochDay(0), 1_500_000, [BILLS])]`; a doc with two history items out of order → both returned, ascending; `BudgetVersion(2026-12-01, 1_000_000, [BILLS]).toFirestoreModel().toModel()` equals the original.
- [ ] **Step 2: Run** `./gradlew testDebugUnitTest --tests "*BudgetHistoryMapperTest"` → FAIL.
- [ ] **Step 3: Implement** the model and mappers; `BudgetRepositoryImpl` insert/update read the saved versions after the Room transaction and include them in the same unawaited `set`; `syncFromCloud` restores each budget with its interactors and `historyOrSeed()` versions (extend `insertBudgetsWithInteractors` to take the versions and write them in the same transaction).
- [ ] **Step 4: Run** `./gradlew testDebugUnitTest` and `./gradlew assembleDebug` → both pass.
- [ ] **Step 5: Commit** (controller): `feat: sync budget history with Firestore`

---

### Task 4: Budget details uses the setup in force for the viewed period

**Files:**
- Modify: `app/src/main/java/com/luna/budgetapp/presentation/screen/budgetdetails/BudgetDetailsViewModel.kt`
- Test: `app/src/test/java/com/luna/budgetapp/presentation/screen/budgetdetails/BudgetDetailsViewModelTest.kt`

**Interfaces:**
- Consumes: `budgetUseCases.getBudgetHistory(budgetId)`, `versionFor`, `withVersion` (Task 2).
- Produces: `UiState.Success.budget` is the budget mapped with `withVersion(history.versionFor(periodStart))`, where `periodStart` = the picked range's start date, or `budget.frequency.resolve().start` date when nothing is picked. The expense query uses that mapped budget's `interactors`. No state-shape change.

- [ ] **Step 1: Write the failing tests** (dates relative to `YearMonth.now()`, since this VM uses `resolve()`'s default `LocalDate.now()`): insert a Monthly budget "Bills" (limit 1_500_000, [BILLS], `versionStart` = 1st of last month), then update it (limit 1_000_000, [BILLS, HOUSE], `versionStart` = 1st of this month); expenses: a BILLS and a HOUSE expense last month, one of each this month.
  - default (no pick) → `budget.limit` == 1_000_000 and both this month's expenses are listed.
  - `Event.ConfirmYearMonth(lastMonth)` → `budget.limit` == 1_500_000 and only last month's BILLS expense is listed.
  - `Event.ConfirmYearMonth(three months ago)` → `budget.limit` == 1_500_000 (earliest entry).
- [ ] **Step 2: Run** `./gradlew testDebugUnitTest --tests "*BudgetDetailsViewModelTest"` → FAIL.
- [ ] **Step 3: Implement**: combine `_budget`, the history flow and `_dateFlow` into the mapped budget once, and feed it to both the expense query and `uiState`.
- [ ] **Step 4: Run** `./gradlew testDebugUnitTest` → PASS; `./gradlew assembleDebug` → passes.
- [ ] **Step 5: Commit** (controller): `feat: show past budget periods with the setup they had`

---

### Task 5: Device check (controller, after the final review)

- [ ] Install over the current app (`./gradlew installDebug`; if the signature differs, ask the user before uninstalling, which erases local data).
- [ ] The app opens (migration 6 → 7 ran); existing budgets show the same amounts.
- [ ] Budget dialog: create shows "Create Budget", "0 of 11", Save; ⋮ → Edit shows "Edit Budget", prefilled, Update; tapping a field doesn't erase it; All/None toggles; the menu lists Daily, Weekly, Every 2 weeks, Monthly. The Expenses filter dialog grid looks as before.
- [ ] Edit a Monthly budget's amount, open Budget details, pick last month → old amount; this month → new amount.
- [ ] Record the result in the PR description.
