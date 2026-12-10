---
name: scanning
description: Work on QR Scanner's camera-to-result pipeline - ScanActivity, ScanViewModel, the :barcodescanner CameraView/ViewFinderView, BarcodeDecoder (ML Kit then ZXing), preview crops, gallery decoding. Use for anything about scanning behaviour, "scanner does nothing / is slow / reads wrong codes", or changing how codes are read.
---

# Scanning pipeline

Feature docs (read first, update after: skill `feature-docs`): `docs/features/scanning/`.

## Flow
`CameraView.setupCamera` (CameraX `Preview` + `ImageAnalysis`, `STRATEGY_KEEP_ONLY_LATEST`, 4:3) -> `processImageProxy` (YUV_420_888 -> NV21, rotated upright) ->
`ScanActivity.onPreviewFrame(data, w, h)` (remembers the frame, asks `CameraView.getFramingRectInPreview` for the scan area) ->
`ScanViewModel.decodeFrame` (skipped while paused or < 50 ms since the last decode; cancels the previous job; `Dispatchers.Default`) ->
`BarcodeDecoder.decode` (ML Kit, else ZXing) -> `StateFlow<ScanResultState?>` -> `ScanActivity.handleScanResult` (crop preview, save to cache, unbind camera) -> `ScanResultActivity.showResultActivity(item)`.

Gallery: button -> `pauseScanning` + `GetContent("image/*")` -> `decodeFromUri` (`Uri.decodeBitmap`, scaled to 1280) -> `ScanViewModel.decodeBitmap` -> `BarcodeDecoder.decodeBitmap` -> `Success(result, bitmap)` or `GalleryError` (toast, resume).

## Where things are
| What | File |
|---|---|
| Decode throttle (`decodeInterval` 50 ms), pause/resume, result state | `ScanViewModel` |
| Camera permission, CameraX binding, flash, switch camera, zoom pinch, tap-to-focus, gallery, insets, keep screen on | `ScanActivity` |
| ML Kit then ZXing, formats list, scaling, rotations for pictures | `BarcodeDecoder` (`:barcodescanner`) |
| Frame conversion/rotation, framing rect mapping | `CameraView` |
| Viewfinder mask, corners, laser, frame size | `ViewFinderView` |
| Preview crop (points padding 1.5x, 16:9; centre fallback) | `ScannerBitmapUtils` |
| One-file preview cache | `TempPreviewFileUtils` |

## Rules when changing it
1. Keep heavy work off the main thread. `CameraView` already converts frames on the main executor (backlog B2): do not add to it; prefer moving the analyzer to a background executor when you touch it.
2. A decode result must only be published for a live attempt: respect `isScanningPaused`, cancel the previous job, and reset the result after consuming it (`resetResult`).
3. ML Kit gives text only. If you need the format or corner points, that means the ZXing path or ML Kit's `Barcode` object: change `BarcodeDecoder`'s return type deliberately and update `ScannerBitmapUtils`.
4. Anything about *what counts as a valid code* (length, check digits, dedupe) belongs in a plain Kotlin class with a unit test, not in the ViewModel or Activity.
5. Do not log scanned text. Do not keep frames or bitmaps beyond the one preview crop.
6. Camera lifecycle: `onResume` rebinds, `handleScanResult` unbinds; flash state must be reset when the new camera has no flash (`updateCameraFeaturesUI`).
7. Tuning is empirical: change one value, test on a real phone (several lighting conditions, small codes, damaged codes, 1D barcodes).

## Debugging "nothing happens"
No logging exists today. Add temporary debug logs (remove them after) around `onPreviewFrame`, `decodeFrame` and `BarcodeDecoder`, or check: camera permission granted? code inside the viewfinder frame? `isScanningPaused` stuck true (gallery picker cancelled?) ? ML Kit model available (first run needs Play Services)? Use `adb logcat *:E`.

## Verify
```
gradlew :app:testDebugUnitTest          # pure logic only
gradlew :app:installDebug               # then on a phone: QR, a barcode, link and plain-text codes, a code at the frame edge (counts) and outside it (ignored), flash, switch camera, zoom, tap focus, gallery picture with and without a code, cancel the picker, deny the camera permission
```
