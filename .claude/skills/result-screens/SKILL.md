---
name: result-screens
description: Work on QR Scanner's result screens - ScanResultActivity pager, per-type fragments (Wi-Fi, URL, text), their ViewModels, the Wi-Fi connect flow per API level, toasts, and the QR generator screen. Use for anything the user sees after a scan, opening links, searching text, connecting to Wi-Fi, or generating/sharing a QR code.
---

# Result screens

Feature docs (read first, update after: skill `feature-docs`): `docs/features/results/`, `docs/features/generator/`. Wi-Fi decision record: `docs/architecture/decisions/0002-wifi-connect-by-api-level.md`.

## Shape
- `ScanResultActivity`: toolbar, banner ad, `ViewPager2` with one fragment per scanned code, `PageIndicatorView` ("n of total" pill + segmented bar) when > 1 code.
  Data in: `ScanResultsViewModel.ARG_RESULTS` (ArrayList of Parcelable `ScanResultItem(result, previewPath)`), read via `SavedStateHandle`.
  `ScanResultsViewModel` computes each page's `QrCodeType` with `QrCodeUtils.detect` and remembers the current index.
- One fragment per `QrCodeType`: `WifiResultFragment`, `UrlResultFragment`, `TextResultFragment`; each self-contained (own layout, binding, event collection).
- `ScanResultViewModel` (per fragment, key `scan.result`): UI state (text, type, preview bitmap loaded from the cache path) + events `OpenUrl` / `Search`.
- `WifiResultViewModel(wifi, WifiGateway)`: decides the action button (turn Wi-Fi on / ask permission / system save dialog / in-app connect), emits `WifiEvent`s, `WifiUiState(wifiEnabled, connecting)`.
  `WifiUtil` is the only code that touches `WifiManager`/`ConnectivityManager`; per-API behaviour is in its KDoc.
- Toasts: `Activity.showSuccessToast/showErrorToast/showWarningToast/showInfoToast(message)` -> `ToastHost` (queue, one per content root) -> `ToastView`. Not `Toast.makeText` for new code (the scan and generator screens still use it, with string resources: backlog B3).
- Generator: `QRGeneratorActivity` (ZXing `QRCodeWriter` -> bitmap -> `getExternalFilesDir/share/qr_code.jpg` -> `FileProvider` share intent, authority `${applicationId}.file_provider`, paths in `xml/provider_path.xml`).

## Rules
1. A fragment shows state and forwards clicks to its ViewModel; events (`OpenUrl`, `RequestPermission`, `LaunchSaveDialog`...) are executed by the fragment because they need a `Context`/launcher.
2. New Wi-Fi behaviour goes through `WifiGateway` so `WifiResultViewModelTest` can fake it; test each API branch (28, 29, 30+) it touches. Do not poll or watch Wi-Fi state after starting a connection.
3. URLs open through `QrCodeUtils.openUrl`, text goes to `QrCodeUtils.searchWeb`; never open a scanned link automatically: the user taps.
4. Previews are file paths in the cache dir; `ScanResultActivity` clears all other files in that dir (`TempPreviewFileUtils.clearCache(this, keep)`). Do not put Bitmaps in intents or `SavedStateHandle`.
5. Every text is a string resource (all supported languages). Toast text comes from `getString(...)` in the view.
6. Wi-Fi passwords are secrets: never log them, never put them in toasts or analytics.
7. Result and generator layouts keep the banner `AdView` at the bottom; do not cover it or put tappable content within 12 dp of it (skill `ads`).
8. A new `QrCodeType` is an exhaustive `when` in `ResultPagerAdapter.createFragment`: the compiler shows what to add (skill `architecture`).

## Verify
```
gradlew :app:testDebugUnitTest --tests "*ScanResultsViewModelTest" --tests "*ScanResultViewModelTest" --tests "*WifiResultViewModelTest" --tests "*WifiUtilTest" --tests "*QrCodeUtilsTest" --tests "*ToastHostTest"
gradlew :app:installDebug   # scan a Wi-Fi QR (API 28-29 and 30+ differ), a URL QR, a text QR; scan 3 codes at once and swipe; rotate the result screen; generate and share
```
