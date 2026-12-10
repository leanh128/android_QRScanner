---
name: clean-code
description: Keep QR Scanner's Kotlin clean, modular and easy to maintain - style, naming, class and function size, coroutines/flows, View Binding, comments, plus a review checklist and a refactoring playbook. Use whenever writing or reviewing Kotlin, before committing, or when asked to refactor, clean up or review code.
---

# Clean code

Layers and placement: skill `architecture`. Target shape for new code: `ScanViewModel` (state in a `StateFlow`, work off the main thread, cancel the previous job) — and small pure classes with their own tests.

## While writing
1. **Decide the layer first**, then name the class after its job, never `Manager`/`Helper` (existing `*Utils` objects are platform-edge helpers: do not add unrelated things to them).
2. **Keep it small.** <= 250 lines per file, <= 40 per function, nesting <= 3, <= 5 parameters (use a data class otherwise). Split before you hit the limit.
3. **Constants** (`const val` / `companion object`) with units in the name (`DECODE_INTERVAL_MS`) and a comment saying why that value. Existing inline numbers (`decodeInterval`, crop padding 1.5, JPEG 80/90) should become constants when you touch them.
4. **Immutable first.** `val`, `data class`, read-only `List` in public API, `sealed` for closed sets. No `!!`, no unchecked casts, no `lateinit` where a constructor parameter works.
5. **Coroutines.** Scope = `viewModelScope`/`lifecycleScope`; heavy work on `Dispatchers.Default`/`IO`, UI on Main. No `GlobalScope`, no `runBlocking`. A cancelled or paused attempt must not publish a result.
6. **Flows in views**: `lifecycleScope.launch { repeatOnLifecycle(STARTED) { ... } }`. State -> `StateFlow`.
7. **View Binding only.** No logic in XML. Colors/dimens/strings from resources (night colors in `values-night`).
8. **Errors.** Catch the specific failure at the platform edge and turn it into a result type or a user message; never swallow silently, never `printStackTrace()`. Use `Log.w/e(TAG, msg, e)` for real faults; never log scanned content.
9. **Comments.** KDoc says what and the contract (thread, units, null meaning); `//` says why. Delete commented-out code, `Log.d("leon", ...)` and stale TODOs; a TODO needs a backlog entry in `docs/plans/backlog.md`.
10. **Write the test with the code** (skill `testing`). Name tests by behaviour.
11. **Clean up what you create**: close streams with `use {}`, unbind the camera, delete temp files (`TempPreviewFileUtils`), cancel jobs.
12. **Privacy**: no scanned text in logs, no content sent anywhere (rule 6 in CLAUDE.md).

## Review checklist (run before saying code is done)
- [ ] Right layer; ViewModel has no `Context`/`View`; Activity has no business rules.
- [ ] No file > 250 lines newly created, no big file grown; no function > 40 lines.
- [ ] No magic numbers; tunables are named constants.
- [ ] Threading: no heavy work on the main thread; stale decode results are not published.
- [ ] Every user-visible string is a resource in all five languages (layouts too).
- [ ] Every new/changed rule or ViewModel has a test; `gradlew testDebugUnitTest` is green (quote its summary).
- [ ] No duplicate logic; no abstraction for a single use.
- [ ] No leftover logs, commented-out code, unused imports/params, `!!`, or untracked TODO.
- [ ] Lifecycle: camera unbound, jobs cancelled, streams closed.
- [ ] Feature docs and `docs/architecture/modules.md` updated (skill `feature-docs`).

## Refactoring playbook
1. Make sure tests cover the behaviour; add characterization tests first if they do not (extract a pure function, then test it).
2. One change per step: extract function, extract class, rename, move. Run `gradlew testDebugUnitTest` after each.
3. Never change behaviour and structure in the same step or commit.
4. Typical splits here: decode/crop decisions out of `ScanActivity`, frame conversion out of `CameraView`, result actions out of `ScanResultActivity` into a ViewModel.
