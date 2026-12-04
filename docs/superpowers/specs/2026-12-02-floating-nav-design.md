# F20: Floating pill bottom navigation

Date: 2026-12-02 · Feature: F20 · Status: Approved (design from the user's mockup; decisions below are mine, flagged for redirect)

## Intent

Replace the full-width Material `NavigationBar` with the "Nav B · Floating pill" design: an opaque rounded capsule that floats above content, with the selected tab shown as a filled primary pill with icon and label and the other tabs as outlined icons.

## Source of truth

- Layout, colours, motion and accessibility: `docs/screens/redesign/navbar/LAZY_WALLET_NAVBAR_HANDOVER.md` (sections 1-3, 5). Mockup: `docs/screens/redesign/navbar/NavFloating.dc.html`. Values are not repeated here; the plan copies the ones each task needs.
- Where the handover and the code disagree, the handover wins for layout and behaviour and the code wins for navigation architecture (its own rule). The decisions below record where they disagree.

## Decisions (differ from, or add to, the handover)

1. **Budget details keeps today's behaviour: no bar.** The handover says the bar shows on Budget details and highlights Budget, but today `selectedOption` is null there (the route string `...BudgetDetailsRoute` does not contain `BudgetRoute`), so the bar is hidden. The mockup shows no details screen. Kept as is; changing it is a one-line change in `navOptionForRoute` if wanted.
2. **The capsule overlays content from a `Box` in the root, not `Scaffold(bottomBar)`.** A `bottomBar` pushes the `NavHost` up, so lists could not scroll under the capsule. The root `Scaffold` stays (it still supplies the system-bar and IME insets through `innerPadding`), so the capsule sits 20dp above the already-inset content edge, which is 20dp above the system navigation area. The handover's "plus the system navigation inset" is therefore not added a second time.
3. **One constant for bottom clearance.** `FloatingNavDefaults.ContentPadding = 100.dp` (64 capsule + 20 gap + 16 breathing room). Only the three screens that show the bar read it (ExpensePreset, Expenses, Budget), so there is no CompositionLocal and no padding jump while a screen animates out to a bar-less one.
4. **Icons:** Filled for selected, Outlined for unselected, from the existing `material-icons-extended` (`Home`, `Wallet`, `FormatListBulleted` auto-mirrored). Labels (Home, Budget, Expenses) go in `strings.xml`.
5. **Hide while the keyboard is up** (`WindowInsets.isImeVisible`), faded/slid out. No hide-on-scroll.
6. **Reduced motion:** not wired (the app has no existing check; handover says not to add plumbing).
7. P17's "bottom bar has no labels" is resolved by this feature for the selected tab only; whether Analysis becomes a tab stays open in F05. P16's hard-coded 72/80dp bottom paddings are replaced for the three screens above.

## Non-goals

- Changing routes, tab order, transitions (`getTabIndex`, slide animations) or `Theme.kt`.
- A tab for Analysis, top bars, undo (F05).
- Compose UI tests (the project has none); the capsule is checked on a device.

## Done when

As handover section 6, with decision 1 applied: the capsule is 24dp from the sides and 20dp above the system navigation area, opaque with a soft shadow; only the selected tab shows its label in a primary pill and switching animates; it shows on Home, Budget and Expenses only; it never covers the last list item, the Budget FAB, the Preset snackbar or the keyboard; TalkBack reads each tab's name and selected state; `./gradlew assembleDebug testDebugUnitTest` pass.
