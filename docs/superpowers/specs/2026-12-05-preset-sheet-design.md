# F21: Preset / custom expense bottom sheet (design)

Date: 2026-12-05. Status: approved 2026-12-05. Size: a small change (one composable rewritten, a small ViewModel fix, tests).

## Intent

Replace the centred `ExpensePresetDialog` on Home with one modal bottom sheet that serves its three modes (New preset, Log custom expense, Edit preset), matching the redesign mockups. The sheet is quicker to use one-handed, puts the amount first, and swaps the category dropdown for chips.

Source of truth for layout and behaviour: `docs/screens/redesign/expense-preset-modal/LAZY_WALLET_PRESET_SHEET_HANDOVER.md` (sections 1 to 7), with the mockups in the two zips beside it. That folder stays untracked (never commit `docs/screens/`). This doc records only where the build departs from or adds to that handover.

## Goals

- All three modes open as the same `ModalBottomSheet`, with the wording, locks, layout, accessibility and removals in the handover.
- Saving, logging and editing behave as today, except for the date changes below.

## Non-goals

- `ExpenseForm.kt` (Edit Expense on Expenses and Budget details) is untouched.
- No new error feedback for failed saves (that is F11).
- No change to how presets are ordered or shown.

## Anti-goals

- A control on screen that does nothing (the reason for the date decision below).
- The keyboard covering the button.

## Approaches (date row)

A preset's `createdAt` is stored (Room, Firestore) but nothing reads it, so a date picker for ADD or EDIT has no visible effect.

1. **Date row only in CUSTOM (picked).** ADD saves `createdAt = now`, EDIT keeps the preset's original `createdAt`. The sheet is shorter and honest. It departs from the ADD mockup, which shows the row.
2. "Save preset and log it now", where the date applies to a first logged expense. Rejected: ADD would do two things and change behaviour.
3. Keep the row as mocked and ignore its value. Rejected: a control that does nothing.

## Decisions

### Date (decided by the user, 2026-12-05)

- The Date row (Today, Yesterday, Pick date) appears **only in CUSTOM mode**. ADD and EDIT have no Date row.
- ADD: the preset's `createdAt = LocalDateTime.now(clock)` (as today when no date is passed).
- EDIT: the preset keeps its existing `createdAt`. Today an edit overwrites it with the dialog's date (defaulting to now); that is a bug and is fixed here in `ExpensePresetViewModel.saveExpensePreset` (use `dialog.selectedPreset?.createdAt` when `id != null`).
- The sheet passes `null` as the date for ADD and EDIT.

### Time of day in CUSTOM (my call, user did not object)

- Today: now. Yesterday: now minus one day. Pick date: the picked date at the current time of day.
- Today's picker stamps 08:00 (UTC-midnight millis converted with the system zone). Read the picker's millis as a UTC `LocalDate`, then `atTime(now.toLocalTime())`; set the picker's initial selection the same way (date at UTC midnight).
- If the chosen date is today or yesterday, select that chip instead of showing a date on "Pick date". Future dates stay allowed, as today.

### Builder calls (mine, from reading the code)

- Category colours: use the existing `Category.color()` in `presentation/model`; do not create `ui/theme/CategoryColors.kt` (handover rule 4 predates it).
- Chip order follows the handover (Food, Date, Beverage, House, Commute, Bills, Grocery, Fitness, Personal, Leisure, Others), as an explicit list in the sheet; `Category.entries` has a different order.
- Validation: there are no rules today beyond the amount input filter. The button is disabled when the amount resolves to nothing usable: in ADD a blank amount; in all modes text that `parseAmountExpression` cannot read (no digits). In CUSTOM and EDIT a blank field still falls back to the preset's value, as today. Keep the input filter regex. Also disabled while `isSaving`.
- CUSTOM button label shows the evaluated amount: "Add ₱150.00" for `100+50`; when blank it uses the preset's amount.
- Keep today's clear-on-focus of Name and Amount in CUSTOM and EDIT (prefilled modes), and the "picking a category clears Name" behaviour in ADD.
- Name label "Name" (field is still `type`); blank Name falls back as today (preset name, or the category name in the ViewModel).
- New strings go in `strings.xml` (apostrophes escaped); old unused ones (dropdown arrow, Cancel/Confirm use in this dialog) can stay if used elsewhere.
- File: rename `ExpensePresetDialog.kt` to `ExpensePresetSheet.kt` (composable `ExpensePresetSheet`), keep `ExpenseFormAction` in it; update the call site in `ExpensePresetRoute.kt`.

## Testing

- ViewModel unit tests: ADD ignores any date and uses the clock; EDIT keeps the original `createdAt`; CUSTOM logs at the given date (existing behaviour).
- Pure helpers (date-chip selection for a `LocalDateTime`, picker millis to date at the current time, button enablement / label amount) as plain functions with unit tests.
- `./gradlew testDebugUnitTest assembleDebug`. A device check is the user's (sheet, keyboard, chips, TalkBack).

## Left to the builder

Exact Compose structure, preview functions (samples in handover §6), and how the chip row scrolls the selected chip into view.
