# Architecture overview

## Modules
```
:app             screens and logic (package com.vn.qrscanner)
:barcodescanner  camera view, frame access, decoder (package me.dm7.barcodescanner; a vendored, heavily changed library). Does not know :app.
```
`:app` depends on `:barcodescanner`; never the other way round.

## Packages in `:app`
```
features/scanner/            ScanActivity (camera screen) · ScanViewModel (phases) · MotionStabilityDetector · ScanCleaner (+ ScannedItem, ScanCollector)
                             BarcodeValidator · ScanResultActivity · ScanResultItem · ScanLog
features/scanner/result/     ScanResultsViewModel (pager) · per-type fragments + ViewModels · WifiGateway
features/generator/          QRGeneratorActivity
utils/                       QrCodeUtils (type detection, open/search) · WifiUtil · ScannerBitmapUtils / BitmapUtils (unused) · TempPreviewFileUtils · ToastHost/ToastView/ToastUtil · PermissionUtil (unused)
extensions/                  String/Bitmap/Number/Permission/ScrollView extensions
App.kt                       MobileAds.initialize
```
Direction of use: `features/*` -> `utils`, `extensions`, `:barcodescanner`. `utils` and `extensions` do not use `features`.

## Runtime flow
```
launch -> ScanActivity (camera permission, CameraView, accelerometer)
  frames -> ScanViewModel (stable? sharp? decode -> collect -> process -> clean) -> ScanResultState
  -> previews to cache -> ScanResultActivity (ViewPager2)
       page = fragment by QrCodeType -> ViewModel -> events -> browser / search / Wi-Fi connect
  "create QR" -> QRGeneratorActivity -> ZXing encode -> share via FileProvider
gallery picture -> decodeBitmap -> the same ScanResultState
```

## Patterns used
- MVVM with `StateFlow` state and `Channel` events; views collect with `repeatOnLifecycle(STARTED)`.
- Gateway interface for platform access in testable ViewModels (`WifiGateway`).
- Sealed types for closed sets: `ScanResultState`, `QrCodeType`, `WifiEvent`, `ScanResultEvent`, `WifiConnectResult`.
- Session counter to ignore stale async work (`ScanViewModel.session`).
- Intent extras + `SavedStateHandle` for passing results; preview images as cache files.
- The generator screen is still Activity-only (no ViewModel).

## Cross-cutting
- Threading: analysis executor (frames), sensor thread (accelerometer samples), main thread (UI, lifecycle), `Dispatchers.Default` (decoding). `ScanViewModel.lock` guards scan state.
- Privacy: nothing scanned leaves the device; `ScanLog` is debug only.
- Theming: Material 3 DayNight per activity; colors in `values/colors.xml` and `values-night/colors.xml`.
- Edge-to-edge on `ScanActivity` via `enableEdgeToEdge` + insets listeners.

Decisions: [0001 scan pipeline](decisions/0001-scan-pipeline.md), [0002 Wi-Fi connect by API level](decisions/0002-wifi-connect-by-api-level.md).
Per-feature detail: `docs/features/`. Class catalog: [modules.md](modules.md).
