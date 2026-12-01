# Lazy Wallet: working notes

Gotchas that cost time once. Architecture and commands are in `../CLAUDE.md`; process rules in `tracker/lazy-wallet-instructions.md`.
Before UI work (Compose, Material 3, accessibility), read `docs/compose-gotchas.md`.

## Data and sync

- Never `await()` a Firestore write: the task completes only on server acknowledgement, so it hangs offline. Call `set`/`delete`/`commit()` without awaiting (the SDK queues writes in call order) and log with `addOnFailureListener`; a surrounding `try/catch` only sees synchronous errors.
- A Room DAO query that isn't `suspend` (or a Flow) crashes when called from a ViewModel ("Cannot access database on the main thread"). Fakes and mocks don't catch it, so check the DAO when a new feature is the first caller of an existing query.
- Room: a column added with `ADD COLUMN ... DEFAULT 0` needs `@ColumnInfo(defaultValue = "0")` on the entity, or schema validation fails on open.
- Form-dialog amount strings (`Event.ConfirmExpenseFormDialog`, `AddExpense` custom amount) are pesos and `parseAmountExpression` converts to cents ("10" -> 1000L).

## ViewModels and flows

- An exception in an upstream flow of a VM-scoped `stateIn` (no `.catch` before it) crashes `viewModelScope`, not just the flow; put `.catch` before inner `stateIn`s too (ExpenseList/Analysis).
- Retry pattern: put `.catch` inside `_retryTrigger.flatMapLatest { ... }`, not after it; a catch outside lets the outer flow complete and Retry then does nothing. A `stateIn` over a `.catch` completes on error and a quick resubscribe doesn't restart it (`WhileSubscribed` timeout), so collect the cold flow inside the retry `flatMapLatest`. Replacing a `stateIn` with a cold flow also drops its equality dedupe: add `distinctUntilChanged()`, or Room re-emissions restart paging.
- `viewModelOf` (Koin) supplies `SavedStateHandle` automatically for any VM that declares it as a constructor parameter, so no appModule change is needed. VM tests pass `SavedStateHandle(mapOf(key to value))`. The DataStore date filter (`getActiveDateFilter`) is not read by any VM; screen date filters live only in VM state (now SavedStateHandle).

## Tests

- ViewModel `uiState` uses `WhileSubscribed`: under `runTest`, `launch { viewModel.uiState.collect {} }`, then `runCurrent()`, before reading `.value` or sending events, or it is still `UiState.Loading`.
- A `todayFlow`-style ticker (infinite `delay` loop) makes `advanceUntilIdle()` hang while a collector is active; use `runCurrent()` / `advanceTimeBy(...)` in those tests and `job.cancel()` after.
- `FakeExpenseRepository.shouldThrow = true` makes date-range, category and total-amount read flows throw; set it before collecting `uiState`.
- `ProfileUseCases` is built by hand in the ExpenseList, Analysis and ExpensePreset VM tests; adding a field there means updating all of them (named args).
- `FakeBudgetRepository` (test root) implements `BudgetRepository`; extend it when adding repository methods. `MutableClock` (test root) is the controllable `java.time.Clock`.
- Fakes' category filters take `Category.name` strings.

## Workflow and resources

- Start new work from a fresh `master`. Commits made on a branch after its PR merged never reach `master` (cherry-pick strays), and old branches can be far behind: port the idea instead of building on them.
- Files outside git (such as the parent `CLAUDE.md`) get reviewed as `diff -u snapshot live` files.
- Before committing a `task-runner` result, check `git diff --stat tracker/` for unexpected deletions: a run once emptied `tracker/Polish.md` and `check_tracker.py` still printed OK.
- `strings.xml` apostrophes must be escaped (`Couldn\'t`), else aapt fails with "Invalid unicode escape sequence".
