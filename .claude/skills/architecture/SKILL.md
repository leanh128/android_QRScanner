---
name: architecture
description: Decide where new code belongs in QR Scanner (Activity/Fragment, ViewModel, pure Kotlin rule, gateway, util, barcodescanner module), add a new screen or a new result type, and keep files small. Use before adding or moving any Kotlin, when a file grows too large, or when a ViewModel starts needing a Context.
---

# Architecture: where does this code go?

Feature docs (read first, update after: skill `feature-docs`): `docs/features/README.md` maps code to features.
Flow and module map: `docs/architecture/overview.md`; decisions: `docs/architecture/decisions/`; class catalog: `docs/architecture/modules.md`.

| New code is... | Put it in |
|---|---|
| A rule with no Android types: validating, cleaning, detecting a type, thresholds, state machines | A plain Kotlin class/`object` next to its feature (`ScanCleaner`, `BarcodeValidator`, `MotionStabilityDetector`, `QrCodeUtils.detect`) + a JUnit test |
| Screen state and decisions (what a button does, loading, permission flow) | A `ViewModel` in the feature package: `StateFlow` for state, `Channel` of a `sealed interface` for one-shot events (`WifiEvent`, `ScanResultEvent`) |
| Something needing `Context`, system services, permissions, intents | A thin gateway interface used by the ViewModel (`WifiGateway`) + a default implementation; the object that talks to the OS (`WifiUtil`) stays out of ViewModels |
| Drawing, view binding, launching intents/permission requests/pickers | The `Activity` or `Fragment` (no business rules, no thresholds) |
| A reusable visual piece (toast) | `utils/` (`ToastHost`/`ToastView`) |
| A tiny helper on a type (`String.isLink()`, `dpToPx`) | `extensions/` |
| Camera view, frame access, decoding, viewfinder | `:barcodescanner` (never imports `com.vn.qrscanner`) |

## Rules
1. Dependencies point one way: `features/*` -> `utils`, `extensions`, `:barcodescanner`. `utils` and `extensions` never import `features` (exception to clean up: `ScanCleaner` lives in `features` and uses `QrCodeUtils`, which is fine; the reverse is not).
   Features do not reach into each other's views; they communicate through Intents (`ScanResultActivity.showResultActivity(...)`) and Parcelable data.
2. A ViewModel never holds an `Activity`, `View` or `Context` (a `Gateway` may hold an application `Context`). It does not read `R.string`: it emits an event/result and the view maps it to text.
3. State out of a ViewModel is immutable (`data class` in a `StateFlow`); one-shot actions are events, not state, so they are not replayed on rotation.
4. Screens that receive data via Intent extras read it through `SavedStateHandle` (see `ScanResultsViewModel`).
5. One class per concern; if a file passes ~250 lines or a ViewModel mixes two jobs, extract (`ScanCleaner`/`ScanCollector` were split out of `ScanViewModel` that way; next candidates: the phase logic of `ScanViewModel`, per-API code of `WifiUtil`).
6. No singletons holding screen state. `BarcodeDecoder` and `WifiUtil` are stateless-ish objects at the platform edge (`WifiUtil.activeCallback` is the one exception, see ADR 0002); per-screen state dies with its ViewModel.

## Add a result type (e.g. contact card, email, geo)
1. Add a case to `QrCodeType` and detect it in `QrCodeUtils.detect` (+ `QrCodeUtilsTest`). Make sure `ScanCleaner.isValid` does not reject good payloads of it.
2. Add `<Type>ResultFragment` + `fragment_<type>_result.xml` in `features/scanner/result/`, and a ViewModel if it has decisions beyond "open"/"search" (follow `WifiResultViewModel` + gateway).
3. Map it in `ResultPagerAdapter.createFragment` (the `when` over `QrCodeType` is exhaustive: the compiler tells you).
4. Strings in all supported languages (skill `localization`), manifest `<queries>`/permissions only if really needed (rule 10 in CLAUDE.md).
5. Update `docs/features/results/`, `docs/architecture/modules.md`.

## Add a screen
Activity + `activity_<name>.xml` + `<Name>ViewModel` in `features/<feature>/`; register it in `AndroidManifest.xml` (`exported="false"` unless it is the launcher); edge-to-edge insets;
banner ad only if it is a result-like screen (skill `ads`); a new folder in `docs/features/`.

## Red flags
- A threshold, interval or size written inline in an Activity -> named constant with unit in the logic class.
- `lifecycleScope.launch { flow.collect }` without `repeatOnLifecycle` -> collects while stopped.
- A ViewModel with `Toast`, `startActivity`, `getString` -> it should emit an event.
- Passing a `Bitmap` through an Intent -> save to cache, pass the path.
- Shared mutable scan state touched outside `ScanViewModel.lock`.
- `catch (e: Exception)` around a suspend call without rethrowing `CancellationException`.
