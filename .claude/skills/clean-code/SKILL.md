---
name: clean-code
description: Keep QR Scanner's Kotlin clean, modular and easy to maintain - style, naming, class and function size, coroutines/flows, View Binding, comments, plus a review checklist and a refactoring playbook. Use whenever writing or reviewing Kotlin, before committing, or when asked to refactor, clean up or review code.
---

# Clean code

Layers and placement: skill `architecture`. Target shape to imitate: `MotionStabilityDetector` (pure, injectable thresholds, KDoc says why),
`ScanCleaner`/`BarcodeValidator` (small pure rules), `WifiResultViewModel` + `WifiGateway` (state + events + faked platform).

## While writing
1. **Decide the layer first**, then name the class after its job, never `Manager`/`Utils`/`Helper` for new code (existing `*Utils` objects are platform-edge helpers: do not add unrelated things to them).
2. **Keep it small.** <= 250 lines per file, <= 40 per function, nesting <= 3, <= 5 parameters (use a data class otherwise). Split before you hit the limit.
3. **Constants in a `companion object`** with units in the name (`COLLECT_WINDOW_MS`, `STILL_THRESHOLD`) and KDoc saying why that value. Defaults of tunable classes are constructor parameters so tests can override them (`MotionStabilityDetector`).
4. **Immutable first.** `val`, `data class`, `List` not `MutableList` in public API, `sealed` for closed sets. No `!!` (except the `_binding!!` fragment idiom), no unchecked casts, no `lateinit` where a constructor parameter works.
5. **Coroutines.** Scope = `viewModelScope`/`lifecycleScope`; pass dispatchers where tests need to control them; heavy work on `Dispatchers.Default`/`IO`, UI on Main. No `GlobalScope`, no `runBlocking` in app code.
   Make cancellation safe: a cancelled attempt must not publish a result (`ScanViewModel` compares `session`), and `catch (e: Exception)` around suspend calls must rethrow `CancellationException`.
6. **Flows in views**: `viewLifecycleOwner.lifecycleScope.launch { repeatOnLifecycle(STARTED) { ... } }`. State -> `StateFlow`, one-shot -> `Channel(BUFFERED).receiveAsFlow()`.
7. **View Binding only.** Fragments null `_binding` in `onDestroyView`. No logic in XML. Colors/dimens/strings from resources (night colors in `values-night`). Images need a `contentDescription` (or `importantForAccessibility="no"`).
8. **Errors.** Catch the specific failure at the platform edge and turn it into a result type (`WifiConnectResult`) or an event; never swallow silently, never `printStackTrace()`. Use `Log.w/e(TAG, msg, e)` for real faults and `ScanLog` for tuning output.
9. **Comments.** KDoc says what and the contract (thread, units, null meaning); `//` says why. Delete commented-out code, `Log.d("leon", ...)` and stale TODOs; a TODO needs a backlog entry in `docs/plans/backlog.md`.
10. **Write the test with the code** (skill `testing`). Name tests by behaviour: `smallShakeKeepsAStablePhoneStable`.
11. **Clean up what you create**: unregister sensor listeners and receivers, delete temp files (`TempPreviewFileUtils`), close streams with `use {}`, cancel jobs in `startOver`, unbind the camera.
12. **Privacy**: no scanned text in release logs, no content in toasts/analytics beyond what the user is shown (rule 6 in CLAUDE.md).
13. **Lint**: new code adds no lint errors (`gradlew :app:lintDebug`); permission-guarded calls check the permission or handle `SecurityException`.

## Review checklist (run before saying code is done)
- [ ] Right layer; ViewModel has no `Context`/`View`; Activity/Fragment has no business rules.
- [ ] No file > 250 lines newly created, no big file grown; no function > 40 lines.
- [ ] No magic numbers; tunables are named constants with units and KDoc.
- [ ] Threading: shared scan state only under `lock`; no decode/copy inside it; stale sessions dropped; cancellation not swallowed.
- [ ] Every user-visible string is a resource in all supported languages (layouts too).
- [ ] Every new/changed rule, ViewModel or pure helper has a test; `gradlew testDebugUnitTest` is green (quote its summary); lint has no new errors.
- [ ] No duplicate logic (same code in two places becomes one function); no abstraction for a single use.
- [ ] No leftover logs, commented-out code, unused imports/params, `!!`, or untracked TODO.
- [ ] Lifecycle: listeners unregistered, jobs cancelled, binding cleared, camera unbound.
- [ ] Feature docs, roadmap/backlog and `docs/architecture/modules.md` updated (skill `feature-docs`).

## Refactoring playbook
1. Make sure tests cover the behaviour; add characterization tests first if they do not (a pure rule extracted from `ScanViewModel` needs its test before and after).
2. One change per step: extract function, extract class, rename, move. Run `gradlew testDebugUnitTest` after each.
3. Never change behaviour and structure in the same step or commit.
4. Typical splits: rules -> plain class, platform calls -> gateway, repeated view setup -> extension, large `when` on type -> per-type fragment/ViewModel, per-API branches -> one small class per API level.
