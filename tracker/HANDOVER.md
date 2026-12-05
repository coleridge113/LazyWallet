# Handover — 2026-12-05 09:40 (Opus 5.5)

## Where things stand
- Merged this session: F21 preset/custom expense bottom sheet (PR #21 `b6ae427`), P48+P49 sheet polish (PR #22 `82afe6d`), P40 + P42–P46 polish batch (PR #23 `e15e7a4`), P35 month-bounded daily totals (PR #24 `0db0f1f`), F22 Budget details stacked bar + day-grouped expense list (PR #25 `412e7b6`).
- `master` is clean apart from this tracker commit; nothing in progress, no open branches or PRs.
- Everything was checked on the emulator `Preset_Test` (created this session, 12G data partition), not on the user's phone.
- Open Polish: P01, P06 and others in `tracker/Polish.md`, plus P47 (floating nav feel) and P50 (F22 review minors). Open features: F01 blocked; F04, F05, F06, F07, F09, F11 ideas (see `tracker/Features.md`).

## Next step
Nothing in progress. Candidates: `@task-runner do P50` (F22 minors, one sitting) or `@task-runner do P47`; or pick a feature (F05/F11 need a "your call" first).
Recommended model: Opus for planning and orchestration; Sonnet via task-runner for implementation.

## Waiting on the user
- Device checks on the phone (not done anywhere but the emulator): F21 sheet (all three modes, keyboard), F22 summary bar with several categories, P44 (editing a budget keeps its start date), P46 (tap Budget within ~0.3s of leaving Budget details does nothing).
- Optional copy change: the F22 tick label "now" could read "pace"/"expected" (user asked whether it means expected spend: yes, at even spending).
- Older: F20 device check, F18/F19 device checks, F05 (P17/P18) and F11 decisions, stale local `feat/*` branches.

## Context the next chat would otherwise rediscover
- User preference (memory `skip-talkback`): no TalkBack/screen-reader work, review items or device checks.
- Emulators: `Medium_Phone_API_36.1` is out of storage (Lazy Wallet uninstalled there with `pm uninstall -k`, data kept). Use `Preset_Test` (`ANDROID_SERIAL=emulator-5554`; the user's phone `00018156O000736` can also be attached and has a signature mismatch). The app restarts on the sign-in screen after a reinstall; "Sign in as Guest" is at about (572, 1702).
- Test data on `Preset_Test`: preset "Iced latte" (₱1,500), budgets "Daily2000" (₱0 limit, made by accident) and "Coffee" (₱2,000 daily, Food + Beverage).
- The old `stash@{0}` (Budget VM WIP, `03ccac2`) was popped/dropped during task-runner runs and restored with `git stash store`; check `git stash list` after every task-runner run (Learnings).
- Task-runner briefs that worked: "don't commit; never run `git stash`; check the ticket is still valid at HEAD; sum result XMLs for the test count". Their builds can pass while UI is still wrong (P43 needed an emulator check and a second fix).

## Don't
- Don't commit anything under `docs/screens/`; no F0x/Pxx numbers in commit messages; leave `stash@{0}` alone; never create worktrees; don't push or merge without the user's say.
- Don't use APIs newer than Android 13 (minSdk 33), e.g. `Math.ceilDiv`; the JDK 21 unit tests won't catch it.

## Files touched this session
- Code: see PRs #21–#25 (`expensepreset/`, `budgetdetails/`, `analysis/`, `nav/`, budget use case, DAO).
- Docs: specs and plans `docs/superpowers/{specs,plans}/2026-12-05-preset-sheet*` and `2026-12-05-budget-details-bar*`.
- Tracker: Features, Features-done, Polish, Polish-done, Progress, Progress-archive, Learnings, this file.

## Start the next chat with
`resume`
