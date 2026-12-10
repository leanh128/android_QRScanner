---
name: scanning
description: Work on QR Scanner's camera-to-result pipeline - ScanActivity, ScanViewModel phases, motion stability, blur check, multi-code collection, ScanCleaner/BarcodeValidator, BarcodeDecoder (ML Kit/ZXing), the :barcodescanner camera view, gallery decoding. Use for anything about scanning behaviour, "scanner does nothing / is slow / reads wrong codes", or tuning thresholds.
---

# Scanning pipeline

Feature docs (read first, update after: skill `feature-docs`): `docs/features/scanning/`. Why it is built this way: `docs/architecture/decisions/0001-scan-pipeline.md`.
Open work (tuning, tests, known bugs): `docs/plans/roadmap.md`, `docs/plans/backlog.md`.

## Flow
`CameraView` (CameraX `ImageAnalysis` 1280x960, single-thread executor, KEEP_ONLY_LATEST) -> `ScanActivity.onPreviewFrame(CameraFrame)` -> `ScanViewModel.onCameraFrame(frame, framingRect)` ->
phases -> `ScanResultState.Success(items)` -> `ScanActivity.handleScanResult` saves previews to cache -> `ScanResultActivity.showResultActivity(items)`.
Gallery: `ScanActivity.galleryLauncher` -> `decodeFromUri` -> `ScanViewModel.decodeBitmap` -> same `ScanResultState` (`GalleryError` when nothing valid).

Phases (`ScanPhase`, decided by the pure `ScanPhaseMachine`, driven by `ScanViewModel`): `WAITING_FOR_STABLE` (phone must be still: `MotionStabilityDetector`, accelerometer from `ScanActivity`) -> `SCANNING` (decode a frame every >= `DECODE_INTERVAL_MS`)
-> `COLLECTING` (a frame held a valid code: store the next frames for `COLLECT_WINDOW_MS`) -> `PROCESSING` (decode stored frames in parallel, `ScanCollector` + `ScanCleaner` drop invalid and duplicate codes) -> result.
Moving the phone in SCANNING/COLLECTING calls `startOver`, which bumps `session`, cancels jobs and clears frames. Blurry frames (`sharpness < MIN_SHARPNESS`) are skipped before the costly NV21 copy.

## Where the numbers and rules live
| What | File |
|---|---|
| Decode rate, collect window, store interval, max frames | `ScanPhaseMachine` companion |
| `MIN_SHARPNESS` | `ScanViewModel` companion |
| Camera frame input (planes, strides, rotation) | `FrameImage` (`ImageProxy.toFrameImage()`) |
| Still/move thresholds, stable duration, smoothing | `MotionStabilityDetector` companion (constructor defaults) |
| Max codes per scan (`ScanCollector.MAX_ITEMS`), invalid/duplicate rules | `ScanCleaner.kt` |
| 1D barcode length/charset/check digit rules | `BarcodeValidator` |
| Which formats ML Kit/ZXing read, ML Kit vs ZXing choice, scan-area rule, image scaling | `BarcodeDecoder` (`:barcodescanner`) |
| Analysis resolution (`ANALYSIS_WIDTH/HEIGHT`) | `CameraView` companion |
| Sharpness measure (`SHARPNESS_SAMPLES`), NV21 copy and rotation | `CameraFrame`, `Nv21Rotation` |
| Scan area (framing rect) and viewfinder drawing | `ViewFinderView`, `CameraView.getFramingRectInPreview` |
| Preview crops (area, crop, bounds) | `ScannerBitmapUtils` |
| Debug logging | `ScanLog` |

## Rules when changing it
1. Frames arrive on the analysis thread. Everything the phases touch is under `lock`; a `CameraFrame` is only valid inside `onCameraFrame` (copy with `toNv21()`, never keep the frame).
2. Never decode or copy while holding `lock`. After any suspend call or job completion re-check `session` (and phase) before publishing.
3. Live frames: ML Kit only. Do not add ZXing to the live path (phantom barcodes, slow). Pictures: ML Kit, then ZXing multi, then ZXing single.
4. A code is accepted only if `ScanCleaner.isValid` says so: add new format rules to `BarcodeValidator` with a test, not in the ViewModel.
5. `startOver` is the only way back to `WAITING_FOR_STABLE`; it must clear every job, stored frame, collector content and the stability detector.
6. No accelerometer -> `hasMotionSensor = false` -> frames count as stable. Keep that path working. A sensor that exists but delivers nothing for `SILENT_TIMEOUT_MS` also counts as stable (`MotionStabilityDetector.isSilent`).
7. Do not swallow `CancellationException` in new suspend code (`BarcodeDecoder` and `ScanViewModel` rethrow it).
8. Tuning is empirical: change one constant, check on a real phone with `adb logcat -s QrScan` (and `QrScanFrame:V` for per-frame motion/sharpness), write the observed values in the constant's KDoc. Procedure: skill `testing` > Tuning.
9. Never log scanned text in release (`ScanLog` is debug only and truncates).

## Debugging "nothing happens"
`adb logcat -s QrScan`: no "Phone stable" line -> motion gate (thresholds too strict, phone on a stand reading noise, or no sensor samples); "Blurry frame ignored" -> sharpness gate / focus;
"Found N code(s)" but no result -> `ScanCleaner` removed it (validator) or `startOver` (phone moved while collecting); no lines at all -> camera permission or `CameraView` binding.

## Verify
New behaviour gets a test with a generated picture first (skill `testing` > Generated pictures): `ScanPhaseMachineTest` for a rule, `ScanViewModelTest` for the flow, `CameraFrameTest` for frame maths, emulator tests for ML Kit and the screens.
```
gradlew :app:testDebugUnitTest --tests "*ScanPhaseMachineTest" --tests "*ScanViewModelTest" --tests "*ScanCleanerTest"
gradlew :barcodescanner:testDebugUnitTest
gradlew connectedDebugAndroidTest --continue   # emulator started with -camera-back none -camera-front none
gradlew :app:installDebug      # then on a phone: single QR, several QRs in the frame, a barcode, a blurry/moving view, a gallery picture, a picture with no code
```
