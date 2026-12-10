# Architecture overview

## Modules
```
:app             screens and logic (package com.vn.qrscanner)
:barcodescanner  camera view, frame conversion, decoder (package me.dm7.barcodescanner; a vendored, changed library). Does not know :app.
```
`:app` depends on `:barcodescanner`; never the other way round.

## Packages in `:app`
```
features/scanner/     ScanActivity (camera screen, launcher) · ScanViewModel (decode throttle, result state) · ScanResultActivity (+ ScanResultItem)
features/generator/   QRGeneratorActivity
utils/                ScannerBitmapUtils (preview crops) · TempPreviewFileUtils (cache file) · BitmapUtils, PermissionUtil (unused)
extensions/           String (isLink, toWebUri) · Bitmap (Uri.decodeBitmap, rotate) · Number (dpToPx) · Permission (hasPermission) · ScrollView
App.kt                MobileAds.initialize
```
Direction of use: `features/*` -> `utils`, `extensions`, `:barcodescanner`. `utils` and `extensions` do not use `features`.

## Runtime flow
```
launch -> ScanActivity (camera permission, CameraView)
  frame -> ScanViewModel.decodeFrame (throttle 50 ms, Default dispatcher) -> BarcodeDecoder (ML Kit, then ZXing) -> StateFlow result
  -> preview crop to cache -> ScanResultActivity: show text, "Open link" (ACTION_VIEW) or search (ACTION_WEB_SEARCH)
  "create QR" -> QRGeneratorActivity -> ZXing encode -> share via FileProvider
gallery picture -> decodeBitmap -> the same result state
```

## Patterns used
- A single ViewModel (`ScanViewModel`) with a `StateFlow`; the activity collects it with `repeatOnLifecycle(STARTED)`.
- Sealed `ScanResultState` (`Success` / `GalleryError`).
- Result data passed as a Parcelable `ScanResultItem` with a preview file path.
- Activities hold most other logic (result screen, generator): new logic should go to ViewModels and plain classes (skill `architecture`).

## Cross-cutting
- Threading: frames arrive on the main executor (CameraX analyzer), decoding runs on `Dispatchers.Default`.
- Privacy: nothing scanned leaves the device (apart from what the user opens/searches); no logging of content.
- Theming: Material 3 DayNight per activity; colors in `values/colors.xml` and `values-night/colors.xml`.
- Edge-to-edge on `ScanActivity` via `enableEdgeToEdge` + insets listeners.

Per-feature detail: `docs/features/`. Class catalog: [modules.md](modules.md).
