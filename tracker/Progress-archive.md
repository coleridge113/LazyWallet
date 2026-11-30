# Progress archive

| Date | Task | What happened |
|---|---|---|
| 2026-11-25 | P08+P09 | Updated `FakeExpenseRepository` / `FakeExpensePresetRepository` / `FakeSettingsRepository` to current interfaces (Category enum, 4-arg `editExpenseById`, `updateExpensePreset`, `isMigratedFlow`, real in-memory impls instead of TODO, date-range filtering). Rewrote `ExpensePresetViewModelTest` for Long cents, `Category`, `PresetUseCases.updateExpensePreset`, `AuthUseCases` mock and `uiState` Success shape; fixed `ExpenseListViewModelTest` "empty by default" (must collect uiState first). testDebugUnitTest: 15 run / 15 passed / 0 failed / 0 ignored; assembleDebug passes. Not committed. |
| 2026-11-25 | P07 | Added `.cachedIn(viewModelScope)` to `expensesPagingFlow` and `key = expenses.itemKey { it.id ?: "local-${it.hashCode()}" }` to `ExpenseTable`. assembleDebug passes; testDebugUnitTest fails to compile before and after (stale fakes/tests, unrelated). Not committed. Left: loadState handling, paging 3.4.2 -> 3.5.3 bump. |
| 2026-11-25 | Figma upload | Connected the Figma MCP plugin (OAuth, account Jose Luna, Starter plan). Created Figma file "Lazy Wallet" and built all 16 app screens as editable layers (see Spec §5.1). Screenshot-checked 9 of them; hit the Starter MCP call limit before checking the rest. Not live: nothing changed in app code. Left: T02-T05. |
| 2026-11-25 | Setup | Tracker started; state as of this date, from a read-only survey of `android/`. No tasks planned yet. |
