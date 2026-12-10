---
name: architecture
description: Decide where new code belongs in QR Scanner (Activity, ViewModel, pure Kotlin rule, util, barcodescanner module), add a new screen or feature, and keep files small. Use before adding or moving any Kotlin, when a file grows too large, or when an Activity starts collecting business rules.
---

# Architecture: where does this code go?

Feature docs (read first, update after: skill `feature-docs`): `docs/features/README.md` maps code to features.
Flow and module map: `docs/architecture/overview.md`; class catalog: `docs/architecture/modules.md`.

The app is small and mostly Activity-based. New code should be better structured than the old, without rewriting the old as a side effect.

| New code is... | Put it in |
|---|---|
| A rule with no Android types: validating, cleaning, detecting a content type, thresholds | A plain Kotlin class/`object` in its feature package + a JUnit test |
| Screen state, async work, decisions | A `ViewModel` in the feature package (`StateFlow` for state; for one-shot actions a `Channel` of a `sealed interface`) — `ScanViewModel` is the pattern |
| Something needing `Context`/system services a ViewModel must call | A thin interface the ViewModel uses + a default implementation, so tests can fake it |
| Drawing, view binding, launching intents/permission requests/pickers | The `Activity` (no business rules) |
| Helpers at the platform edge (bitmaps, cache files) | `utils/` |
| A tiny helper on a type (`String.isLink()`, `dpToPx`) | `extensions/` |
| Camera view, frame access, decoding, viewfinder | `:barcodescanner` (never imports `com.vn.qrscanner`) |

## Rules
1. Dependencies point one way: `features/*` -> `utils`, `extensions`, `:barcodescanner`. `utils` and `extensions` never import `features`. Features talk through Intents and Parcelable data.
2. A ViewModel never holds an `Activity`, `View` or `Context`, and does not read `R.string`: it emits state/events and the view maps them to text.
3. State out of a ViewModel is immutable and observed with `repeatOnLifecycle(STARTED)`.
4. One class per concern; if a file passes ~250 lines or a class mixes two jobs, extract.
5. No singletons holding screen state. `BarcodeDecoder` is a stateless object at the platform edge (it holds the ML Kit client).
6. Do not move or restructure existing code without being asked: add tests and extract when you touch a piece for a feature.

## Add a screen
Activity + `activity_<name>.xml` + `<Name>ViewModel` in `features/<feature>/`; register it in `AndroidManifest.xml` (`exported="false"` unless it is the launcher); handle window insets;
banner ad only on result-like screens (skill `ads`); strings in five languages (skill `localization`); a new folder in `docs/features/`.

## Add a result type (e.g. contact, geo, Wi-Fi)
Today the result screen only knows "link" and "text" (`String.isLink()` in `ScanResultActivity`). For a third type: add a small plain-Kotlin detector with a test (returning a sealed type), let `ScanResultActivity` (or a new ViewModel) switch on it, add strings, update `docs/features/results/`.
If it needs permissions or system dialogs, ask the user first (rule 10 in CLAUDE.md).

## Red flags
- A threshold, interval or size written inline in an Activity -> named constant.
- `lifecycleScope.launch { flow.collect }` without `repeatOnLifecycle` -> collects while stopped.
- A ViewModel with `Toast`, `startActivity`, `getString` -> it should emit an event.
- Passing a `Bitmap` through an Intent -> save to cache, pass the path.
- Work per camera frame on the main thread.
