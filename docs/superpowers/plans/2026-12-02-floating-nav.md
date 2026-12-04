# Floating Pill Navigation Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Replace the full-width bottom `NavigationBar` with the floating pill ("Nav B") capsule, and give the three screens that show it the bottom clearance they need.

**Architecture:** A new stateless `FloatingNavBar` composable renders the capsule. `NavGraphSetup` drops `Scaffold(bottomBar)` and overlays the capsule in a `Box` above the `NavHost`, so lists scroll under it; a single constant `FloatingNavDefaults.ContentPadding` is the bottom clearance used by ExpensePreset, Expenses and Budget. Route-to-tab mapping moves into a small pure function so it can be unit tested.

**Tech Stack:** Kotlin, Jetpack Compose Material 3, Navigation Compose (type-safe routes), JUnit4 + Truth.

**Spec:** `docs/superpowers/specs/2026-12-02-floating-nav-design.md` (visual values and behaviour: `docs/screens/redesign/navbar/LAZY_WALLET_NAVBAR_HANDOVER.md`, mockup `docs/screens/redesign/navbar/NavFloating.dc.html`)

## Global Constraints

- Scope: the bottom bar, the root `Scaffold`/`NavHost` hosting it, and the bottom padding / FAB / snackbar offsets of ExpensePreset, Expenses and Budget. Nothing else on those screens.
- Keep tab order Home, Budget, Expenses; keep `navigateToTab` (`launchSingleTop`, `restoreState`, `popUpTo<Routes.ExpensePresetRoute> { saveState = true }`) and `getTabIndex` and the slide transitions unchanged.
- The bar shows only on Home, Budget and Expenses. Hidden on Auth, Analysis and Budget details (today's behaviour).
- Capsule: height 64dp, radius 32dp, 24dp from left and right, 20dp above the system navigation inset, 1dp border `onSurface` at 8% alpha, shadow about `Modifier.shadow(12.dp, CircleShape)`, opaque container `primary.copy(alpha = 0.12f).compositeOver(background)`. Items spread with `Arrangement.SpaceAround`/`SpaceEvenly`.
- Selected item: 44dp-tall pill, radius 22dp, 16dp horizontal padding, `primary` fill, Filled icon 24dp + 8dp gap + label (`labelLarge`, 14sp, medium weight) in `onPrimary`. Unselected: Outlined icon 24dp in `onSurfaceVariant`, no label, 48dp circular touch target.
- Motion: about 250ms `FastOutSlowInEasing`; label via `AnimatedVisibility(expandHorizontally + fadeIn)`, `animateContentSize()` on the item, `animateColorAsState` for the pill.
- Accessibility: `Modifier.selectableGroup()` on the row; each item `selectable(selected, role = Role.Tab)` with contentDescription equal to its label; touch targets at least 48dp.
- Colours only from `MaterialTheme.colorScheme`; don't change `Theme.kt`. User-visible text in `strings.xml` (escape apostrophes).
- `ContentPadding = 100.dp` (64 + 20 + 16). The system navigation inset is not added: the root `Scaffold` already supplies it as `innerPadding`.
- task-runner implements and never commits; the controller commits. Commit messages carry no feature or ticket numbers. Never create worktrees; work on branch `feat/floating-nav` from a fresh `master`.

## Review Focus

1. Keyboard up (Expenses search): the capsule is gone and does not float over the field. Verified on device in Task 5.
2. Going from a tab to Budget details or Auth (bar hidden): the capsule fades out without a crash from a null selected item while it animates out. Task 3 keeps the last selected tab for the exit animation.
3. The last Budget card, last Expenses row and last preset tile can be scrolled fully above the capsule; the Budget FAB's bottom is 16dp above the capsule top. Task 4, checked on device.
4. Route strings that merely contain a tab name (`BudgetDetailsRoute`, `AnalysisRoute?...`) must not select a tab. Test in Task 1.
5. TalkBack on an unselected tab (icon only) reads its name; on the selected tab reads the name once, not twice. Task 2 follows the `clearAndSetSemantics` gotcha in `docs/compose-gotchas.md`; checked on device in Task 5.

---

### Task 1: Tab model and route mapping

**Files:**
- Modify: `app/src/main/java/com/luna/budgetapp/presentation/model/NavUi.kt`
- Create: `app/src/main/java/com/luna/budgetapp/presentation/nav/NavRouting.kt`
- Modify: `app/src/main/res/values/strings.xml`
- Test: `app/src/test/java/com/luna/budgetapp/presentation/nav/NavRoutingTest.kt`

**Interfaces:**
- Produces:
  - `enum class NavOptions(val selectedIcon: ImageVector, val unselectedIcon: ImageVector, @StringRes val labelRes: Int)` with entries HOME (`Filled/Outlined.Home`, `R.string.nav_home` "Home"), BUDGET (`Filled/Outlined.Wallet`, `R.string.nav_budget` "Budget"), LIST (`AutoMirrored.Filled/Outlined.FormatListBulleted`, `R.string.nav_expenses` "Expenses"), ANALYSIS (`Filled/Outlined.BarChart`, `R.string.nav_analysis` "Analysis"). The old `icon` property is removed (its only user is `BottomNavBar`, deleted in Task 3).
  - `fun navOptionForRoute(route: String?): NavOptions?` in `NavRouting.kt`: the existing `when` from `NavGraphSetup`, moved verbatim (`contains("ExpensePresetRoute")` HOME, `contains("ExpensesRoute")` LIST, `contains("BudgetRoute")` BUDGET, else null).

- [ ] **Step 1: Write the failing test** `NavRoutingTest` with these cases (route strings as type-safe nav produces them, prefix `com.luna.budgetapp.presentation.nav.Routes.`):
  - `homeRouteSelectsHome`: `...ExpensePresetRoute` → `NavOptions.HOME`
  - `expensesRouteSelectsList`: `...ExpensesRoute` → `NavOptions.LIST`
  - `budgetRouteSelectsBudget`: `...BudgetRoute` → `NavOptions.BUDGET`
  - `budgetDetailsSelectsNothing`: `...BudgetDetailsRoute/{id}` → null
  - `analysisSelectsNothing`: `...AnalysisRoute?fromGranularity={fromGranularity}&fromEndDate={fromEndDate}` → null
  - `authAndNullSelectNothing`: `...AuthRoute` → null and `null` → null
- [ ] **Step 2: Run** `./gradlew testDebugUnitTest --tests "com.luna.budgetapp.presentation.nav.NavRoutingTest"`. Expected: FAIL (unresolved reference `navOptionForRoute`).
- [ ] **Step 3: Implement** `navOptionForRoute` in `nav/NavRouting.kt`; change `NavOptions` to the signature above; add the four `nav_*` strings. `NavGraph.kt` and `BottomNavBar.kt` will not compile until Tasks 2-3, so do those edits in this task only as far as keeping the build green: in `NavGraph.kt` replace the inline `selectedOption` `when` with `navOptionForRoute(currentRoute)`, and in `BottomNavBar.kt` use `item.selectedIcon` instead of `item.icon`.
- [ ] **Step 4: Run** the same test, then `./gradlew assembleDebug`. Expected: PASS, BUILD SUCCESSFUL.
- [ ] **Step 5: Commit** `NavUi.kt`, `NavRouting.kt`, `NavGraph.kt`, `BottomNavBar.kt`, `strings.xml`, the test: `refactor: map routes to nav tabs in one tested function`.

### Task 2: FloatingNavBar composable

**Files:**
- Create: `app/src/main/java/com/luna/budgetapp/presentation/screen/components/FloatingNavBar.kt`
- Test: `app/src/test/java/com/luna/budgetapp/presentation/screen/components/FloatingNavBarTest.kt`

**Interfaces:**
- Consumes: `NavOptions` (Task 1).
- Produces, all in `FloatingNavBar.kt`:
  - `object FloatingNavDefaults { val ContentPadding: Dp = 100.dp; val BarHeight: Dp = 64.dp; val BottomGap: Dp = 20.dp; val SideMargin: Dp = 24.dp }`
  - `fun floatingNavContainerColor(primary: Color, background: Color): Color` = `primary.copy(alpha = 0.12f).compositeOver(background)`.
  - `@Composable fun FloatingNavBar(selectedItem: NavOptions, onSelect: (NavOptions) -> Unit, modifier: Modifier = Modifier)`: the capsule only (height, shape, container, border, shadow, items); it does not position itself and does not include the 24dp side / 20dp bottom margins (the caller applies `SideMargin` and `BottomGap`). Items are `NavOptions.entries` without `ANALYSIS`.

- [ ] **Step 1: Write the failing test** `FloatingNavBarTest`:
  - `containerColorIsOpaque`: `floatingNavContainerColor(Color(0xFFE78A4E), Color(0xFF282828)).alpha` equals 1f.
  - `containerColorBlendsTwelvePercent`: red/green/blue of the result are within 0.002 of `bg + (primary - bg) * 0.12f` per channel (0xE7/255, 0x8A/255, 0x4E/255 over 0x28/255).
  - `contentPaddingCoversBarGapAndBreathingRoom`: `FloatingNavDefaults.ContentPadding` equals `BarHeight + BottomGap + 16.dp`.
- [ ] **Step 2: Run** `./gradlew testDebugUnitTest --tests "*FloatingNavBarTest"`. Expected: FAIL (unresolved references).
- [ ] **Step 3: Implement** the three declarations. Private `FloatingNavItem(option, selected, onClick)`: a `Row` with `animateContentSize`, `animateColorAsState` for the background, label in `AnimatedVisibility`. Semantics: `selectable(selected, role = Role.Tab, onClick = onClick)` first, then `clearAndSetSemantics { contentDescription = label }` (see `docs/compose-gotchas.md`: declare no `onClick` in the clear block). Tapping the selected item calls `onSelect` too; the caller ignores it. Add a `@Preview` for each selected state in the dark scheme.
- [ ] **Step 4: Run** the test class and `./gradlew assembleDebug`. Expected: PASS, BUILD SUCCESSFUL.
- [ ] **Step 5: Commit** `FloatingNavBar.kt` and the test: `feat: add floating pill navigation bar`.

### Task 3: Host the capsule in the root layout

**Files:**
- Modify: `app/src/main/java/com/luna/budgetapp/presentation/nav/NavGraph.kt`
- Delete: `app/src/main/java/com/luna/budgetapp/presentation/screen/components/BottomNavBar.kt`

**Interfaces:**
- Consumes: `navOptionForRoute`, `FloatingNavBar`, `FloatingNavDefaults` (Tasks 1-2).

- [ ] **Step 1: Edit `NavGraphSetup`:** remove the `bottomBar` argument of the root `Scaffold`; inside its content lambda wrap the existing `NavHost` in `Box(Modifier.padding(innerPadding).consumeWindowInsets(innerPadding))` (move those two modifiers off the `NavHost`, which gets `Modifier.fillMaxSize()`), and add after the `NavHost`, inside the Box, `AnimatedVisibility(visible = selectedOption != null && !imeVisible, enter = fadeIn() + slideInVertically { it }, exit = fadeOut() + slideOutVertically { it }, modifier = Modifier.align(Alignment.BottomCenter).padding(horizontal = FloatingNavDefaults.SideMargin).padding(bottom = FloatingNavDefaults.BottomGap))` containing `FloatingNavBar(selectedItem = shownOption, onSelect = ...)`.
  - `imeVisible` = `WindowInsets.isImeVisible` (needs `@OptIn(ExperimentalLayoutApi::class)`).
  - `shownOption`: `var lastOption by remember { mutableStateOf(NavOptions.HOME) }` updated with `selectedOption?.let { lastOption = it }` in a `SideEffect`; render `selectedOption ?: lastOption` so the exit animation never sees null.
  - `onSelect` keeps today's behaviour: ignore when `option == selectedOption`, else navigate with the existing `when (option)` and `navigateToTab`.
- [ ] **Step 2: Delete `BottomNavBar.kt`** and remove its import.
- [ ] **Step 3: Run** `./gradlew assembleDebug testDebugUnitTest`. Expected: BUILD SUCCESSFUL, all tests pass. (Layout correctness is checked on device in Task 5.)
- [ ] **Step 4: Commit** `NavGraph.kt` and the deleted file: `feat: float the bottom navigation over the screens`.

### Task 4: Bottom clearance on the three tab screens

**Files:**
- Modify: `presentation/screen/expensepreset/ExpensePresetRoute.kt`, `presentation/screen/expensepreset/components/PresetTileGrid.kt`, `presentation/screen/expenselist/ExpenseListRoute.kt`, `presentation/screen/budget/BudgetRoute.kt` (all under `app/src/main/java/com/luna/budgetapp/`)

**Interfaces:**
- Consumes: `FloatingNavDefaults.ContentPadding` (Task 2).
- Produces: `PresetTileGrid(..., contentPadding: PaddingValues = PaddingValues(), modifier)` passes `contentPadding` to its `LazyVerticalGrid`.

- [ ] **Step 1: ExpensePreset:** pass `contentPadding = PaddingValues(bottom = FloatingNavDefaults.ContentPadding)` to `PresetTileGrid`; give the screen-level `SnackbarHost` (the one shown when no sheet is open) `.padding(bottom = FloatingNavDefaults.ContentPadding)` after the `align`, so it sits above the capsule. The sheet's own snackbar host is inside the modal sheet and is not changed.
- [ ] **Step 2: Expenses:** replace `PaddingValues(bottom = 80.dp)` with `PaddingValues(bottom = FloatingNavDefaults.ContentPadding)`.
- [ ] **Step 3: Budget:** `LazyColumn(modifier = modifier, contentPadding = PaddingValues(bottom = FloatingNavDefaults.ContentPadding))`; the FAB `Box`'s `.padding(bottom = 72.dp)` becomes `.padding(bottom = FloatingNavDefaults.ContentPadding)` (the Box's parent already has 16dp horizontal padding, which gives the FAB its 16dp right margin).
- [ ] **Step 4: Run** `./gradlew assembleDebug testDebugUnitTest`. Expected: BUILD SUCCESSFUL, all tests pass.
- [ ] **Step 5: Commit** the four files: `feat: clear the floating navigation on Home, Expenses and Budget`.

### Task 5: Device check and tracker

**Files:**
- Modify: `tracker/Features.md`, `tracker/Progress.md` (the controller does this at handover, not the implementer)

- [ ] **Step 1: Install on the emulator** (`./gradlew installDebug` with `ANDROID_SERIAL` set to the emulator; the phone's signature mismatch is a known problem) and check, in dark theme with the signed-in account only for reading:
  - Capsule 24dp from the sides, 20dp above the gesture bar, opaque, soft shadow; Home selected shows the primary pill with label; tapping Budget then Expenses animates the pill and keeps the slide transition.
  - Last Budget card, last Expenses row and last preset tile scroll fully above the capsule; the Budget FAB sits 16dp above the capsule; an Undo/error snackbar on Home sits above the capsule.
  - Expenses search: keyboard up hides the capsule; closing the keyboard brings it back.
  - Open a budget (details) and Analysis (from Expenses): no capsule; back returns with the capsule.
  - TalkBack: unselected tab announces "<name>, tab, not selected"; the selected one announces its name once.
- [ ] **Step 2: Report** anything off to the user; do not commit the `docs/screens/` mockups (leave them untracked).
