# F22: Budget details summary, stacked category bar (design)

Date: 2026-12-05. Status: approved 2026-12-05. Size: a small change (one new component, two ViewModel fields, pure helpers with tests).

## Intent

Replace the text-heavy summary at the top of Budget details ("Remaining", Spent / Limit, category chip grid) with a visual one: a hero line, a single stacked category bar, an icon row and a "now" pace tick ("Alt B").

Source of truth for layout and behaviour: `docs/screens/redesign/budget-details/LAZY_WALLET_BUDGET_DETAILS_HANDOVER.md` (sections 1, 2, 3, 5, 6, 7), mockup in the zip beside it. That folder stays untracked (never commit `docs/screens/`). This doc records only decisions and departures.

## Goals

- The summary block is the hero line, the stacked bar and the icon row, with the pace tick for the current period, and the overspent / exactly-spent / nothing-spent states of handover §3.
- Top bar, divider, expense list, swipe actions, dialogs, pickers and nav are unchanged.

## Non-goals

- No new database query (spend per category is summed from the expenses the screen already loads).
- No change to the Budget list screen or its cards.

## Anti-goals

- A tick shown on a past period, or two ticks at once (pace + limit).

## Approaches

One sensible way, approved by the user 2026-12-05: compute the summary inputs in the ViewModel, keep the geometry and text rules in pure functions, draw in one composable. Alternatives (computing everything in the composable; a Canvas-only bar with text measured by hand) were not worth it: the first can't be unit-tested, the second adds measuring code for no visual gain.

## Decisions

- **State:** `UiState.Success` gains `categorySpend: List<CategorySpend>` (budget's category order, spend > 0 only) and `paceFraction: Float?` (null when the viewed period isn't current).
- **Current period:** the viewed range contains `now` from the injected `java.time.Clock` (Koin already provides one). `BudgetDetailsViewModel` gains a `Clock` constructor parameter.
- **Pace:** `(now − range.start) / (range.end − range.start)`, clamped to 0..1, for every frequency. This covers Yearly and Every 6 months, which the handover's table omits, and equals its monthly formula. Computed when the state is built; no live ticking (it refreshes when the screen resubscribes).
- **Whole pesos:** "left" amounts round down, "over" amounts round up (a ₱0.40 overspend reads "₱1 over").
- **Category colours:** existing `Category.color()` / `Category.icon()` in `presentation/model`; no `CategoryColors.kt`.
- **Screen reader:** the handover's §4 sentence is left out (user preference: no TalkBack work). The block is not interactive.
- **Removed:** `BudgetDetailsCard.kt` and the now-unused strings `budget_status_remaining`, `budget_status_exceeded`, `budget_stat_spent`, `budget_stat_limit` (only that file uses them).

## Testing

- Pure helpers (scale, segment fractions, icon visibility with the 20dp and overlap rules, tick and limit-marker positions, hero text per state, pace fraction) get unit tests.
- ViewModel tests: `categorySpend` order and zero-skip; `paceFraction` non-null for the current period and null for a picked past day.
- `./gradlew testDebugUnitTest assembleDebug`; an emulator look at the current, past and overspent states.

## Left to the builder

Compose structure, exact animation specs (about 300ms per handover §5), previews per handover §6.
