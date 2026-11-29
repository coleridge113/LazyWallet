# Handover — 2026-11-26 (Opus 5.5)

## Where things stand
- **F14 is done and merged:** PR #14, merge `b828ea5`, which includes the user's lint fix `f512c2f`.
  - It is the Budget outlook heat grid, expanding day details and outlook sheet.
  - It's in Features-done. The local branch `feat/budget-heat-grid` is deleted (it still exists on origin).
- **F13 and F15 were merged earlier** (PR #13).
- **`master` is 1 commit ahead of origin:** `fb348d1` "docs: F14 done", plus the uncommitted tracker edits from this handover. Neither is pushed.
- **New Polish tickets P33–P36** hold the deferred F14 minors. P31 is closed as Won't fix (moot).
- Every open feature is an Idea, Later or Blocked. Nothing is in progress.

## Next step
Your call. Pick the next feature from Features.md:
- F04: light theme
- F05: screen chrome
- F06: tests
- F09: guest → account upgrade (direction agreed 2026-11-25; seed notes ready)
- F11: write-failure feedback

Or pick a Polish ticket. F09 is the most "ready" to brainstorm.
Recommended model: Opus for brainstorm and planning; Sonnet `task-runner` for code and for Polish (`@task-runner do P35`). Chores (push, PR, tracker moves) are better done in a fresh Sonnet chat; see memory "opus-for-chores".

## Waiting on the user
- Push `master` (the tracker commits).
- Choose the next feature or ticket.
- Still open from before:
  - F11: snackbar vs dialog.
  - F04, F05, F07 decisions.
  - P01, P06/P22, P32.

## Context the next chat would otherwise rediscover
- **F14's "Projected"** is the pace forecast (spent ÷ days elapsed × days in month), not the budget total. The budget total is the chart's labelled dashed line. The user first expected Projected = budget total, then accepted the current meaning after an explanation. Don't rename it unless asked.
- **The first day popover (M3 TooltipBox/RichTooltip) was buggy on device.** The user supplied a new mockup and it became an inline expanding card. See Learnings.
- **Design mockups** live in `docs/screens/redesign/` (git-ignored). The budget zips there are now `budget-screen-redesign.zip`, `budget-screen-redesign-dialog.zip` and `budget-screen-popover-redesign.zip`; the old Dialog 3 popover zip was removed.
- **The user cares about Opus cost.** Keep Opus turns lean and use subagents for code.

## Don't
- Don't commit anything under `docs/screens/`.
- Don't name anything "Home".
- Don't use anchored M3 tooltips for grid details; prefer inline expansion.

## Files touched this session
- `app/src/main/.../presentation/screen/budget/`:
  - `model/MonthOutlook.kt` (new)
  - `components/BudgetHeatGridCard.kt` (new)
  - `components/OutlookSheet.kt` and `components/OutlookChart.kt` (new)
  - `BudgetRoute.kt`, `BudgetViewModel.kt`, `BudgetStateEvents.kt`
  - `components/BudgetOutlookCard.kt` (deleted)
- Data layer: `ExpenseDao`, `ExpenseRepository(Impl)`, `ObserveAllDailyTotalsUseCase` (new), `ExpenseUseCases`, `di/appModule.kt`.
- Other main code: `presentation/screen/utils/Utils.kt` (`toWholePeso`), `res/values/strings.xml`.
- Tests: `MonthOutlookTest`, `ObserveAllDailyTotalsUseCaseTest`, `BudgetViewModelTest`, `FakeExpenseRepository`, and 4 other VM tests (new use-case argument).
- Docs: `docs/superpowers/specs/2026-11-26-budget-heat-grid-design.md` and `docs/superpowers/plans/2026-11-26-budget-heat-grid.md`.
- Tracker: Features, Features-done, Polish (P33–P36), Polish-done (P31), Progress, Learnings (+5), Spec (Accepted gap).
- Memory: `opus-for-chores.md`.

## Start the next chat with
`resume`  (or `plan F09`)
