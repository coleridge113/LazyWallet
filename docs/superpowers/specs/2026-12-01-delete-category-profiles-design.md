# F18: Edit and delete category profiles

Date: 2026-12-01 · Feature: F18 · Status: Approved

## Intent

Let the user clean up saved category profiles: delete the ones they no longer use, and edit a profile's categories when it includes categories they don't want. Today a saved profile can't be deleted from the UI, and editing is only possible by saving the exact same name again, which silently overwrites it.

## Approaches

- **A. Inside the existing Expenses filter dialog (chosen by the user).** Update and Save as new buttons, plus a trash icon next to the profile name. Adds a few controls to a dialog the user already knows; clean-up means picking each profile in turn.
- B. A separate "Manage profiles" list (rows with edit and delete, rename). Shows every profile at once and keeps managing apart from filtering, but it's a new screen and slower for a quick fix. Rejected.

## Goals (all in `CategoryFilterDialog`, `presentation/screen/components/CategoryFilter.kt`, used by Expenses)

1. **Edit.** With a saved profile selected (not "All" or "Custom"), changing ticks keeps its name in the selector (today it switches to "Custom"). Actions: Cancel, Apply, **Update**, **Save as new**.
   - Update writes the ticks into that profile (same name; Room + best-effort Firestore via the existing `saveCategoryProfile`) and closes the dialog. If the edited profile is the active one, the screen follows the new ticks; if not, the active profile doesn't change (picking a profile in the dialog is a preview, as today).
   - Apply uses the ticks for this session without saving them into the profile: the active profile becomes "Custom" with those ticks (today's Apply on a changed selection).
   - Save as new: today's Save (name field, then save; the new profile isn't activated).
   - Update shows only once the ticks differ from the saved profile.
2. **Delete.** A trash `IconButton` (contentDescription "Delete profile", 48dp target) next to the selector, only for saved profiles. It opens the existing `ConfirmationDialog` (destructive): "Delete \"<name>\"? This can't be undone.", Cancel / Delete. Delete uses the existing `deleteCategoryProfile` use case.
3. After a delete, the filter dialog stays open and shows the active profile: "All" if the deleted one was active, otherwise the one in use.

## Rules (proposed by me, accepted by the user 2026-12-01)

1. "All" and "Custom" are protected: no trash icon, no Update. Changing ticks on them behaves as today (selector shows "Custom").
2. Deleting the active profile sets the active profile to "All" (shared setting, so Expenses and Analysis both switch). Without this the deleted name stays shown and the filter silently filters nothing.
3. Update and Apply are disabled while no category is ticked.
4. Save as new refuses a name already in the list, including "All" and "Custom", compared trimmed and case-insensitively (my call), and an empty name: the Save button is disabled and the field shows "Name already used" for a taken name. The name is saved trimmed (my call).
5. No rename (save under the new name, delete the old one).
6. Analysis is unchanged; its dropdown just lists fewer profiles.

## Non-goals

- Rename, undo, a profile management screen, profile management on Analysis.
- Write-failure feedback (F11): delete and update follow the existing log-and-swallow pattern.
- Budget's `CategoryFilter` (used in `BudgetDialog`) must look and behave unchanged.

## Anti-goals

- A deleted profile still shown as active, or a filter that silently stops filtering.
- Any silent overwrite of an existing profile.
- Deleting or editing "All" or "Custom".

## Constraints

- Room is the source of truth; `CategoryRepository.deleteProfile` / `saveProfile` already mirror to Firestore (not awaited, P39). No schema change.
- Strings in `strings.xml` (escape apostrophes); colour roles from `MaterialTheme`; don't change `Theme.kt`.
- VM tests use the fakes (`FakeExpenseRepository`, profile fakes, `ProfileUseCases` built by hand); extend them as needed.
- Work on `feat/delete-category-profiles` from `master`; task-runner implements, controller commits; commit messages carry no feature or ticket numbers.

## Tests

- VM: delete a non-active profile → removed from the list, active unchanged; delete the active profile → active is "All"; delete of "All"/"Custom" is ignored.
- VM: update a saved profile → its stored ticks change and the name is kept; updating the active profile changes the screen's filter; updating a non-active profile leaves the active one unchanged.
- Pure function: name validation (empty, taken, case and whitespace variants of an existing name, "All", "Custom" → refused; a new name → allowed).
- Pure function (if the dialog's selector-name logic is extracted): ticks changed on a saved profile keep its name; on "All"/"Custom" → "Custom".

## Left to the builder

Where the selector-name and validation logic live (pure helpers preferred, for tests); the order of "set active to All" vs the delete (set first avoids a frame showing the deleted name); how the dialog shows the confirmation (VM `DialogState` or local state); exact layout of the trash icon and the four buttons (may wrap to two rows on narrow screens); previews with sample data.
