# Learnings

Gotchas not yet in the project instructions; delete them here once folded in (into `CLAUDE.md` or `docs/compose-gotchas.md`).

- Root `Scaffold` `innerPadding` (default `contentWindowInsets`) covers system bars only, not the keyboard; anything floating over content needs its own `WindowInsets.isImeVisible` check (needs `@OptIn(ExperimentalLayoutApi::class)`). (F20)
- `AnimatedVisibility` keeps accepting touches while it fades out; guard click handlers on the state that drives visibility. (F20)
- After a `task-runner` run, check `git stash list`: on 2026-12-05 a P48 run popped the old `stash@{0}` (conflicts) and it was gone after P49; recovered with `git fsck --no-reflogs --unreachable` + `git stash store -m "<msg>" <sha>` (it was `03ccac2`).
- Android 14+ scales sp non-linearly: `(14.sp * 2).toDp()` is smaller than `14.sp.toDp() * 2`. Convert one line height and multiply, never multiply the sp first. (P43)
