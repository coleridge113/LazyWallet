# Budget Details Bar Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Replace the Budget details summary block with a hero line, a stacked category bar, an icon row and a pace tick.

**Architecture:** Pure functions turn (limit, spent, per-category spend, pace) into hero text values and bar geometry; the ViewModel adds per-category spend and the pace fraction to its state using an injected `Clock`; one composable draws the result.

**Tech Stack:** Kotlin, Jetpack Compose Material 3, JUnit4 + Truth + coroutines-test, existing fakes and `MutableClock`.

**Spec:** `docs/superpowers/specs/2026-12-05-budget-details-bar-design.md`, which defers layout and behaviour to `docs/screens/redesign/budget-details/LAZY_WALLET_BUDGET_DETAILS_HANDOVER.md` (untracked; read both).

## Global Constraints

- Never commit anything under `docs/screens/`. No F0x/Pxx in commit messages. Never create worktrees. Never run `git stash`. Branch `feat/budget-details-bar` (exists).
- Money is cents (`Long`). The summary shows whole pesos: "left" rounds down, "over" rounds up, the limit rounds down. Format `₱` + grouped integer (`₱1,234`).
- Colours: `MaterialTheme.colorScheme` roles; categories via `Category.color()` / `Category.icon()` (`presentation/model/CategoryUi.kt`).
- No screen-reader sentence (handover §4 is dropped); the block is not interactive.
- Copy: "left of ₱<limit>", "₱<over> over", "limit ₱<limit>", "now", "limit". `strings.xml` apostrophes escaped.
- Read `android/CLAUDE.md` and `docs/compose-gotchas.md` before UI work.

## Review Focus

- **A budget with limit 0 and nothing spent.** Expect no crash (no divide by zero): the bar is all track, the hero reads "₱0 left of ₱0". Pinned in Task 1 (`barGeometry` scale is at least 1).
- **A refund or negative expense in a category.** Expect that category's segment skipped (spend ≤ 0) and no negative widths. Pinned in Task 1 (`categorySpend`).
- **Many small categories.** Expect icons under segments narrower than 20dp hidden, and overlapping icons resolved in favour of the larger segment, with no two visible icons overlapping. Pinned in Task 1 (`visibleIcons`).
- **Picking today in the Daily picker.** Expect the tick still shown (the picked range contains now). Pinned in Task 2.
- **Overspent current period.** Expect the limit marker and no pace tick. Pinned in Task 1 (`barGeometry`).

---

### Task 1: Pure summary rules

**Files:**
- Create: `app/src/main/java/com/luna/budgetapp/presentation/screen/budgetdetails/model/BudgetSummary.kt`
- Test: `app/src/test/java/com/luna/budgetapp/presentation/screen/budgetdetails/BudgetSummaryTest.kt`

**Interfaces (produces):**
- `data class CategorySpend(val category: Category, val amount: Long)`
- `fun categorySpend(interactors: List<Category>, expenses: List<Expense>): List<CategorySpend>` — in `interactors` order, sums `amount` per category, keeps only amount > 0.
- `fun paceFraction(range: DateRange, now: LocalDateTime): Float?` — null when `now` is outside `[range.start, range.end]`; else elapsed / length in 0..1 (use `Duration` nanos as Double).
- `data class Hero(val amountPesos: Long, val limitPesos: Long, val over: Boolean)` and `fun hero(limit: Long, spent: Long): Hero` — not over: `floor((limit - spent) / 100)`; over (spent > limit): `ceil((spent - limit) / 100)`; `limitPesos = limit / 100`.
- `fun Long.toWholePeso(): String` — `"₱%,d".format(this)` (pesos, not cents).
- `data class BarGeometry(val segments: List<Float>, val tick: Float?, val limitMarker: Float?)` (all fractions of bar width) and `fun barGeometry(limit: Long, spent: Long, spend: List<CategorySpend>, pace: Float?): BarGeometry` — `scale = max(limit, spent, 1)`; segment i = `spend[i].amount / scale`; `tick = pace * limit / scale` when `pace != null && spent <= limit`, else null; `limitMarker = limit / spent` when `spent > limit`, else null.
- `fun visibleIcons(centers: List<Float>, widths: List<Float>, minWidth: Float, iconSize: Float): Set<Int>` — indices whose width ≥ `minWidth`, taken in descending width (ties: lower index first), skipping any whose `|center − accepted center| < iconSize`.

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test fun `category spend keeps budget order and skips zero and negative`() {
    val e = listOf(exp(FOOD, 25000), exp(BEVERAGE, 14000), exp(COMMUTE, 4200), exp(FOOD, 0), exp(PERSONAL, -500))
    assertThat(categorySpend(listOf(BEVERAGE, FOOD, PERSONAL, COMMUTE), e)).containsExactly(
        CategorySpend(BEVERAGE, 14000), CategorySpend(FOOD, 25000), CategorySpend(COMMUTE, 4200)).inOrder()
}
@Test fun `pace inside and outside the period`() {
    val day = DateRange(LocalDate.of(2026,12,5).atStartOfDay(), LocalDate.of(2026,12,5).atTime(LocalTime.MAX))
    assertThat(paceFraction(day, LocalDateTime.of(2026,12,5,18,0))!!).isWithin(0.001f).of(0.75f)
    assertThat(paceFraction(day, LocalDateTime.of(2026,12,6,0,1))).isNull()
}
@Test fun `hero rounds left down and over up`() {
    assertThat(hero(50000, 43250)).isEqualTo(Hero(67, 500, false))
    assertThat(hero(50000, 50040)).isEqualTo(Hero(1, 500, true))
    assertThat(hero(50000, 50000)).isEqualTo(Hero(0, 500, false))
    assertThat(hero(0, 0)).isEqualTo(Hero(0, 0, false))
}
@Test fun `whole peso groups thousands`() { assertThat(1234L.toWholePeso()).isEqualTo("₱1,234") }
@Test fun `geometry normal case`() {
    val g = barGeometry(50000, 43200, listOf(CategorySpend(FOOD,25000), CategorySpend(BEVERAGE,14000), CategorySpend(COMMUTE,4200)), 0.75f)
    assertThat(g.segments[0]).isWithin(1e-4f).of(0.5f); assertThat(g.tick!!).isWithin(1e-4f).of(0.75f); assertThat(g.limitMarker).isNull()
}
@Test fun `geometry overspent scales to spent, marker and no tick`() {
    val g = barGeometry(50000, 62000, listOf(CategorySpend(FOOD,38000), CategorySpend(BEVERAGE,14000), CategorySpend(COMMUTE,10000)), 0.5f)
    assertThat(g.segments.sum()).isWithin(1e-4f).of(1f); assertThat(g.tick).isNull(); assertThat(g.limitMarker!!).isWithin(1e-4f).of(50000f/62000f)
}
@Test fun `geometry zero limit does not divide by zero`() {
    val g = barGeometry(0, 0, emptyList(), null); assertThat(g.segments).isEmpty(); assertThat(g.tick).isNull()
}
@Test fun `icons hide narrow segments and resolve overlap by width`() {
    // widths 100, 15 (too narrow), 30, 28 — centers of the last two 10 apart, icon 18 wide
    val shown = visibleIcons(centers = listOf(50f, 108f, 140f, 150f), widths = listOf(100f, 15f, 30f, 28f), minWidth = 20f, iconSize = 18f)
    assertThat(shown).containsExactly(0, 2)
}
```

(`exp(c, a)` is a local helper building an `Expense(amount = a, category = c, type = "x", date = LocalDateTime.of(2026,12,5,12,0))`.)

- [ ] **Step 2: Run, confirm compile failure**

Run: `./gradlew testDebugUnitTest --tests "*BudgetSummaryTest*"` — Expected: FAIL (unresolved references).

- [ ] **Step 3: Implement the functions above.**
- [ ] **Step 4: Run** the same command — Expected: PASS.
- [ ] **Step 5: Commit** `feat: add budget summary rules` (the two files).

---

### Task 2: ViewModel exposes category spend and pace

**Files:**
- Modify: `app/src/main/java/com/luna/budgetapp/presentation/screen/budgetdetails/BudgetDetailsViewModel.kt`, `BudgetDetailsStateEvents.kt`
- Test: `app/src/test/java/com/luna/budgetapp/presentation/screen/budgetdetails/BudgetDetailsViewModelTest.kt`

**Interfaces:**
- Consumes: Task 1 `categorySpend`, `paceFraction`, `CategorySpend`.
- Produces: `UiState.Success(budget, expenses, dialog, categorySpend: List<CategorySpend> = emptyList(), paceFraction: Float? = null)`; constructor `BudgetDetailsViewModel(savedStateHandle, budgetUseCases, expenseUseCases, clock: Clock)` (Koin `viewModelOf` resolves the existing `Clock` single; no appModule change).

- [ ] **Step 1: Failing tests.** Add `clock: Clock = Clock.systemDefaultZone()` to the test's `viewModel(...)` helper and pass it through. New tests:
  - `current period carries pace and category spend` — `MutableClock(Instant.parse("2026-12-05T10:00:00Z"))`, Daily budget with interactors `[BEVERAGE, FOOD]`, expenses Food 25000 and Beverage 14000 on 2026-12-05 → `categorySpend == [BEVERAGE 14000, FOOD 25000]`, `paceFraction` ≈ 10/24.
  - `a picked past day has no pace` — same budget, saved range for 2026-12-01 → `paceFraction == null`.
  - `picking today keeps the pace` — `Event.ConfirmDate(LocalDate.of(2026,12,5))` → `paceFraction` not null.
- [ ] **Step 2: Run** `./gradlew testDebugUnitTest --tests "*BudgetDetailsViewModelTest*"` — Expected: FAIL.
- [ ] **Step 3: Implement.** Keep the range alongside budget and expenses in `_budgetWithExpenses`; `budget.frequency.resolve(LocalDate.now(clock))` replaces `resolve()`; build the two new fields with Task 1 helpers and `LocalDateTime.now(clock)`.
- [ ] **Step 4: Run** the same command — Expected: PASS (all existing tests too).
- [ ] **Step 5: Commit** `feat: give budget details its category spend and pace`.

---

### Task 3: The summary composable

**Files:**
- Create: `app/src/main/java/com/luna/budgetapp/presentation/screen/budgetdetails/components/BudgetSummaryBar.kt`
- Delete: `app/src/main/java/com/luna/budgetapp/presentation/screen/budgetdetails/components/BudgetDetailsCard.kt`
- Modify: `BudgetDetailsRoute.kt` (replace the `BudgetDetailsCard(...)` call), `app/src/main/res/values/strings.xml` (remove `budget_status_remaining`, `budget_status_exceeded`, `budget_stat_spent`, `budget_stat_limit` after grepping they're unused; add the new copy).

**Interfaces:**
- Consumes: Task 1 `hero`, `toWholePeso`, `barGeometry`, `visibleIcons`; Task 2 state fields.
- Produces: `@Composable fun BudgetSummaryBar(limit: Long, spent: Long, categorySpend: List<CategorySpend>, paceFraction: Float?, modifier: Modifier = Modifier)`.

- [ ] **Step 1: Build it to handover §1–§3 and §5:** ~240dp block, 16dp horizontal padding, content centred; hero on one baseline (36sp bold amount + 8dp + bodyMedium muted suffix; over state in `error`); bar 28dp, radius 14dp, clipped, track `onSurface` at 15%, segments in category colour with 2dp gaps (subtract gaps from the width before applying fractions); tick / limit marker 2dp × 36dp centred on the bar with "now" / "limit" labelSmall above (limit in `error`); icon row 6dp below, 18dp icons centred under segments, filtered by `visibleIcons(minWidth = 20dp, iconSize = 18dp)` in px. Animate segment fractions with `animateFloatAsState` (300ms) and the hero with `AnimatedContent`. Previews per handover §6 (daily today, overspent, past day).
- [ ] **Step 2: Wire the Route and delete the old card and strings.**
- [ ] **Step 3: Verify.** Run `./gradlew testDebugUnitTest assembleDebug` — Expected: BUILD SUCCESSFUL. `grep -rn "BudgetDetailsCard" app/src` prints nothing.
- [ ] **Step 4: Emulator check** of the current period (tick shown), a picked past day (no tick) and an overspent budget (marker, red hero).
- [ ] **Step 5: Commit** `feat: show the budget details summary as a stacked category bar`.
