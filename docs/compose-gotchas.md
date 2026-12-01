# Compose and Material 3 gotchas

Read before UI work.

## Accessibility

- Compose semantics: `clickable` merges child text, so adding `semantics { contentDescription }` makes TalkBack read twice; use `clearAndSetSemantics { ... }` when you supply the full description.
- Compose applies a node's semantics modifiers inner-to-outer, and `clearAndSetSemantics` only wipes those after it in the chain (plus descendants): a `clickable`/`toggleable` placed before it keeps its action and role, so don't redeclare `onClick` inside.
- A `role` set on a non-clickable child doesn't merge into a clickable parent; put `role = Role.Button` on the `clickable` itself.

## Text

- Don't rewrite Material3 `Typography` roles as plain `TextStyle(...)` to "match defaults": M3's defaults carry extra settings (line-height style, platform style) a plain TextStyle lacks, so text shifts. Override only what you actually change, e.g. `Typography().bodyLarge.copy(...)`.
- Material3 `Text(autoSize = TextAutoSize.StepBased(maxFontSize = ...))` (import `androidx.compose.foundation.text.TextAutoSize`) is available with BOM 2026.04.01; use it for single-line amounts in fixed-size boxes.

## Snackbars, sheets and tabs

- `ModalBottomSheet` is its own window: a screen-level `SnackbarHost` shows *under* an open sheet. Render the host inside the sheet while it is shown (one `SnackbarHostState`, one visible host).
- M3 `SnackbarHost` runs the auto-dismiss timer inside the host (`LaunchedEffect(currentSnackbarData)`), so composing a new host (e.g. moving it into a bottom sheet) restarts the timer. If a snackbar moves between hosts, show it with `SnackbarDuration.Indefinite` and own the timeout in the caller.
- Bottom-tab navigation keeps a screen's back-stack entry (and ViewModel) alive (`saveState`/`restoreState`), so one-off UI state in the VM (a pending snackbar/undo) re-fires on return. Clear it from the Route with `DisposableEffect(Unit) { onDispose { ... } }`; don't clear it in a `finally` of the `LaunchedEffect(message)`, or a newer message restarting the effect gets wiped.

## Tooltips

- M3 1.4 `TooltipBox` can make its popup focusable (touch-modal): a tap outside only dismisses it and never reaches what's underneath (switching between tooltip anchors takes two taps). Pass `focusable = false` for pass-through taps; M3 still forces focus when TalkBack is on.
- M3 `RichTooltip`'s text slot already adds 16dp horizontal padding (plus a small vertical one); don't add the mockup's full padding again inside it.
- F14: per-cell M3 tooltips over a dense grid were buggy on device (tap pass-through, close/reopen races); expanding the card inline was the fix. Prefer inline expansion to anchored popups for grid details.

## Gestures and state

- `sh.calvin.reorderable` `longPressDraggableHandle` on a parent doesn't stop child `clickable`s: on a still long-press the finger-up reaches the children first and fires their onClick. Its `onDragStarted` runs synchronously at long-press detection, so a guard flag set there (and cleared shortly after `onDragStopped`) can swallow those taps; every clickable under the handle needs it. Don't add `combinedClickable(onLongClick)` on the child: it consumes the gesture and starves the drag.
- A `LaunchedEffect` that clears stale UI state (e.g. a selected day at month rollover) runs after the composition that already sees the new data; look the selection up with `firstOrNull` so that frame can't throw.
