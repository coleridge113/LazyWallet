# Edit and Delete Category Profiles Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Let the user update a saved category profile's ticks and delete saved profiles from the Expenses filter dialog, with "All" and "Custom" protected and no silent overwrites.

**Architecture:** Pure rules (protected names, name validation, edited check) in one helper file with unit tests. `ExpenseListViewModel` gets an update event, a delete confirmation dialog state and a delete that falls back to "All" when the active profile goes. `CategoryFilterDialog` keeps a saved profile's name while editing and shows Update / Save as new / trash.

**Tech Stack:** Kotlin, Jetpack Compose Material 3, Room via existing `CategoryRepository`, JUnit4 + Truth + coroutines-test with the hand-written fakes.

**Spec:** `docs/superpowers/specs/2026-12-01-delete-category-profiles-design.md`

## Global Constraints

- "All" and "Custom" (`common/Constants.kt` `ALL`, `CUSTOM`) are protected: never deleted, never updated.
- Deleting the active profile sets the active profile to "All" (shared setting, Expenses and Analysis).
- Save as new refuses an empty name and any name already in the list, plus "All" and "Custom", compared trimmed and case-insensitively; the name is saved trimmed.
- Update and Apply are disabled while no category is ticked.
- Budget's `CategoryFilter` composable (used in `BudgetDialog`) and Analysis must look and behave unchanged.
- No schema change; writes go through the existing `saveCategoryProfile` / `deleteCategoryProfile` use cases.
- Strings in `strings.xml` (escape apostrophes); colours from `MaterialTheme.colorScheme`; don't change `Theme.kt`.
- VM tests use the fakes (`FakeCategoryRepository`, `FakeSettingsRepository`, `ProfileUseCases` built by hand in `ExpenseListViewModelTest`).
- task-runner implements and never commits; the controller commits. Commit messages carry no feature or ticket numbers.

## Review Focus

1. Previewing profile X in the dialog while Y is active, then deleting X: the preview must clear and the dialog show Y (not a ghost X). Test in Task 2.
2. A name differing only by case or spaces from an existing profile ("work ", "WORK"): refused, not saved as a near-duplicate. Test in Task 1.
3. Updating the active profile: the list and chips follow the new ticks right away (Room flow), with no "Custom" switch. Test in Task 2.
4. Untick everything on a saved profile: Update and Apply disabled, so no profile that hides everything can be stored. Test in Task 1 (`anyCategoryTicked`).
5. A stray Update/Delete event for "All" or "Custom" (e.g. from a stale dialog): ignored by the VM. Test in Task 2.

---

### Task 1: Profile rules helpers

**Files:**
- Create: `app/src/main/java/com/luna/budgetapp/presentation/screen/components/CategoryProfileRules.kt`
- Test: `app/src/test/java/com/luna/budgetapp/presentation/screen/components/CategoryProfileRulesTest.kt`

**Interfaces:**
- Produces:
  - `fun isSavedProfile(name: String): Boolean` — false for `ALL` and `CUSTOM` (exact), true otherwise.
  - `enum class ProfileNameError { EMPTY, TAKEN }`
  - `fun profileNameError(input: String, existing: List<String>): ProfileNameError?` — `EMPTY` when blank after trim; `TAKEN` when `input.trim()` equals (ignoring case) any of `existing + ALL + CUSTOM`; else null.
  - `fun isEdited(original: Map<Category, Boolean>, current: Map<Category, Boolean>): Boolean` — compares per `Category.entries` with missing keys treated as `true`.
  - `fun anyCategoryTicked(map: Map<Category, Boolean>): Boolean` — any `Category.entries` with `map[it] ?: true`.

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test fun `All and Custom are not saved profiles`() {
    assertThat(isSavedProfile("All")).isFalse()
    assertThat(isSavedProfile("Custom")).isFalse()
    assertThat(isSavedProfile("Work")).isTrue()
}
@Test fun `blank name is EMPTY`() {
    assertThat(profileNameError("", listOf("Work"))).isEqualTo(ProfileNameError.EMPTY)
    assertThat(profileNameError("   ", listOf("Work"))).isEqualTo(ProfileNameError.EMPTY)
}
@Test fun `existing name in any case or spacing is TAKEN`() {
    listOf("Work", "work", " WORK ", "work ").forEach {
        assertThat(profileNameError(it, listOf("All", "Work"))).isEqualTo(ProfileNameError.TAKEN)
    }
}
@Test fun `All and Custom are TAKEN even when not in the list`() {
    assertThat(profileNameError("all", emptyList())).isEqualTo(ProfileNameError.TAKEN)
    assertThat(profileNameError("Custom", emptyList())).isEqualTo(ProfileNameError.TAKEN)
}
@Test fun `new name is allowed`() {
    assertThat(profileNameError("Weekends", listOf("All", "Work"))).isNull()
}
@Test fun `isEdited treats missing keys as ticked`() {
    val full = Category.entries.associateWith { true }
    assertThat(isEdited(full, emptyMap())).isFalse()
    assertThat(isEdited(full, full + (Category.FOOD to false))).isTrue()
}
@Test fun `anyCategoryTicked`() {
    assertThat(anyCategoryTicked(Category.entries.associateWith { false })).isFalse()
    assertThat(anyCategoryTicked(Category.entries.associateWith { false } + (Category.FOOD to true))).isTrue()
    assertThat(anyCategoryTicked(emptyMap())).isTrue()
}
```

- [ ] **Step 2: Run to see it fail**

Run: `./gradlew testDebugUnitTest --tests "*CategoryProfileRulesTest"`
Expected: compilation failure (functions not defined).

- [ ] **Step 3: Implement the five declarations in `CategoryProfileRules.kt`** (use `ALL` / `CUSTOM` from `common/Constants.kt`).

- [ ] **Step 4: Run to see it pass**

Run: `./gradlew testDebugUnitTest --tests "*CategoryProfileRulesTest"`
Expected: PASS.

- [ ] **Step 5: Commit** — `feat: add category profile name and edit rules`

---

### Task 2: ViewModel update and delete

**Files:**
- Modify: `app/src/main/java/com/luna/budgetapp/presentation/screen/expenselist/ExpenseListStateEvents.kt`
- Modify: `app/src/main/java/com/luna/budgetapp/presentation/screen/expenselist/ExpenseListViewModel.kt`
- Test: `app/src/test/java/com/luna/budgetapp/expenselist/ExpenseListViewModelTest.kt`

**Interfaces:**
- Consumes: `isSavedProfile`, `profileNameError` (Task 1).
- Produces (Task 3 wires these):
  - `Event.UpdateCategoryProfile(val profileName: String, val selectedCategoryMap: Map<Category, Boolean>)` — ignored unless `isSavedProfile(profileName)`; saves the map under that name via `saveCategoryProfileInternal`; clears `_categoryPreview`; does not change the active profile.
  - `Event.ShowDeleteProfileDialog(val profileName: String)` — ignored unless `isSavedProfile`; sets `DialogState.ConfirmDeleteProfile(profileName)`.
  - `DialogState.ConfirmDeleteProfile(val profileName: String)`.
  - `Event.DeleteCategoryProfile(profileName)` (exists) — ignored unless `isSavedProfile`; reads the active profile name with `readProfileOrNull { profileUseCases.getActiveCategoryProfile().first() }` (skip on null); if it equals `profileName`, `setActiveCategoryProfile(ALL)` **before** `deleteCategoryProfile(profileName)`; clears `_categoryPreview`; dismisses the dialog state.
  - `Event.SaveCategoryProfile` (exists) — now saves under `profileName.trim()` and is ignored when `profileNameError(profileName, current profileList) != null` (profile list from `_categoryProfileFlow.first()` via `readProfileOrNull`).

- [ ] **Step 1: Write the failing tests** (reuse `saveWorkProfile()`; collect `uiState` as the neighbouring tests do)

```kotlin
@Test fun `deleting a non-active profile removes it and keeps the active one`()
    // saveWorkProfile(); DeleteCategoryProfile("Work")
    // profileList doesNotContain "Work"; activeProfile == "All"
@Test fun `deleting the active profile switches to All`()
    // saveWorkProfile(); ApplyCategoryFilters("Work", workMap); DeleteCategoryProfile("Work")
    // activeProfile == "All"; profileList doesNotContain "Work"; selectedCategoryMap all true
@Test fun `deleting the previewed profile clears the preview`()
    // saveWorkProfile(); PreviewCategoryProfile("Work"); DeleteCategoryProfile("Work")
    // categoryPreview == null; activeProfile == "All"
@Test fun `delete and update of All or Custom are ignored`()
    // DeleteCategoryProfile("All"); DeleteCategoryProfile("Custom") -> profileList still contains "All"
    // UpdateCategoryProfile("All", Category.entries.associateWith { false }) -> All map unchanged (all true)
    // ShowDeleteProfileDialog("All") -> dialogState == null
@Test fun `show delete profile dialog sets the confirmation state`()
    // saveWorkProfile(); ShowDeleteProfileDialog("Work") -> dialogState == DialogState.ConfirmDeleteProfile("Work")
@Test fun `updating the active profile changes the filter and keeps its name`()
    // saveWorkProfile(); ApplyCategoryFilters("Work", workMap)
    // UpdateCategoryProfile("Work", workMap + (Category.BEVERAGE to true))
    // activeProfile == "Work"; selectedCategoryMap[BEVERAGE] == true
@Test fun `updating a non-active profile leaves the active one`()
    // saveWorkProfile(); UpdateCategoryProfile("Work", map with BEVERAGE true)
    // activeProfile == "All"; fakeCategoryRepo.getProfile("Work").first() has BEVERAGE active
@Test fun `save as new trims the name and refuses a taken one`()
    // SaveCategoryProfile("  Weekends ", map) -> profileList contains "Weekends"
    // saveWorkProfile(); SaveCategoryProfile("work", map with FOOD false) -> "Work" map unchanged (FOOD true)
```

- [ ] **Step 2: Run to see them fail**

Run: `./gradlew testDebugUnitTest --tests "com.luna.budgetapp.expenselist.ExpenseListViewModelTest"`
Expected: compilation failure (new events/state not defined).

- [ ] **Step 3: Implement** the Interfaces above in the two main files.

- [ ] **Step 4: Run to see them pass**

Run: `./gradlew testDebugUnitTest --tests "com.luna.budgetapp.expenselist.ExpenseListViewModelTest"`
Expected: PASS, including the existing tests.

- [ ] **Step 5: Commit** — `feat: update and delete saved category profiles in the Expenses view model`

---

### Task 3: Filter dialog UI and wiring

**Files:**
- Modify: `app/src/main/java/com/luna/budgetapp/presentation/screen/components/CategoryFilter.kt` (`CategoryFilterDialog` only; `CategoryFilter` and `CategoryProfileSelectorDropdown` unchanged)
- Modify: `app/src/main/java/com/luna/budgetapp/presentation/screen/expenselist/ExpenseListRoute.kt`
- Modify: `app/src/main/res/values/strings.xml`

**Interfaces:**
- Consumes: Task 1 helpers; Task 2 events and `DialogState.ConfirmDeleteProfile`.
- `CategoryFilterDialog` gains `onUpdate: (String, Map<Category, Boolean>) -> Unit` and `onDelete: (String) -> Unit` (no defaults; update the preview).

**Behaviour:**
- `edited = isEdited(selectedCategoryMap, tempMap)`. Ticking no longer renames a saved profile: the selector shows `selectedProfile` when `isSavedProfile(selectedProfile)`, else today's behaviour ("Custom" once ticks change).
- Trash `IconButton` (`Icons.Outlined.Delete`, contentDescription `cd_delete_profile`, default 48dp) in a row with the selector, only when `isSavedProfile(selectedProfile)`; calls `onDelete(selectedProfile)`.
- Apply: enabled when `anyCategoryTicked(tempMap)`; sends `CUSTOM` when the selection is a saved profile and `edited`, else the shown name (today's behaviour otherwise).
- Update (`TextButton`, primary, existing `btn_update`): visible when `isSavedProfile(selectedProfile) && edited`, enabled when `anyCategoryTicked(tempMap)`; calls `onUpdate(selectedProfile, tempMap)`.
- Save as new (filled `Button`, `btn_save_as_new`): visible when the shown name is "Custom" or (`isSavedProfile` and `edited`). Opens today's name field. In the name step the Save button is enabled only when `profileNameError(input, profileList) == null`; for `TAKEN` the field shows `isError = true` and `supportingText` `error_profile_name_taken`. Saves `input.trim()`.
- The action row may wrap (`FlowRow`, end-aligned) so four buttons fit narrow screens.
- Route: `onUpdate` → `Event.UpdateCategoryProfile` then `onDismissCategoryFilter()`; `onDelete` → `Event.ShowDeleteProfileDialog`. Add a `DialogState.ConfirmDeleteProfile` branch: `ConfirmationDialog(message = stringResource(R.string.confirm_delete_profile, name), confirmText = btn_delete, isDestructive = true, onDismiss = DismissDialog, onConfirm = DeleteCategoryProfile(name))`. The filter dialog stays open.
- Strings: `btn_save_as_new` "Save as new"; `cd_delete_profile` "Delete profile"; `confirm_delete_profile` "Delete \"%1$s\"? This can\'t be undone."; `error_profile_name_taken` "Name already used".

- [ ] **Step 1: Implement** the behaviour above.
- [ ] **Step 2: Build and run all unit tests**

Run: `./gradlew assembleDebug testDebugUnitTest`
Expected: BUILD SUCCESSFUL, all tests pass.

- [ ] **Step 3: Commit** — `feat: edit and delete profiles from the category filter dialog`

---

### Device check (controller, after the final review)

`./gradlew installDebug`, then on the emulator: save a profile "Test" → pick it, untick a category → selector still "Test", Update → reopen shows the change; trash on "Test" while active → confirm → Expenses and Analysis show "All"; "All"/"Custom" show no trash; Save as new with "test" shows "Name already used"; Budget's category filter looks unchanged.
