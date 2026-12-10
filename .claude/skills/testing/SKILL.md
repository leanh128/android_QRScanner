---
name: testing
description: Test QR Scanner - run and write JUnit/Robolectric unit tests with Gradle, run lint, check camera/UI behaviour on a phone or emulator, tune the scan thresholds with logcat. Use before saying any change works, when adding logic, when a test fails, or when tuning scanning.
---

# Testing

Feature docs (what each feature must do): `docs/features/`. A change is not done until its tests exist and pass.

## Unit tests (JVM, no device)
```
gradlew testDebugUnitTest                                   # everything: before every commit
gradlew :app:testDebugUnitTest --tests "*ScanCleanerTest"   # one class (or --tests "*Class.method")
gradlew :barcodescanner:testDebugUnitTest                   # Nv21Rotation
gradlew :app:lintDebug                                      # lint (not part of the unit tests)
```
Reports: `app/build/reports/tests/testDebugUnitTest/index.html`, lint `app/build/reports/lint-results-debug.html`. Quote the Gradle summary (`BUILD SUCCESSFUL` / failed test names) when reporting.
Needs JDK 21 in `JAVA_HOME`. Last full run: **55 tests, 0 failures** (ScanCleaner 12, MotionStabilityDetector 8, WifiResultViewModel 8, QrCodeUtils 6, ToastHost 5, WifiUtil 5, ScanResultViewModel 4, ScanResultsViewModel 3, StringExtensions 2, Nv21Rotation 2).
Lint: 1 error (`MissingPermission` in `WifiUtil`, backlog B1) and ~50 warnings.

**Not covered** (add tests when you touch them): `ScanViewModel` phases and session handling, `BarcodeDecoder`, `CameraFrame.sharpness`, `ScannerBitmapUtils`, `TempPreviewFileUtils`, `ScanActivity`, `WifiUtil` connect paths (only validation and result parsing are tested), the generator.

## Writing tests
- Mirror the main package under `app/src/test/java/com/vn/qrscanner/...`; one test class per class; names describe behaviour (`movementRestartsTheWait`, `wifiOffOpensSettings`).
- Pure Kotlin classes: plain JUnit 4, no Robolectric. Android types (`Bitmap`, `Intent`, `Uri`, `Handler`, `Patterns`): `@RunWith(RobolectricTestRunner::class)` + `@Config(sdk = [33])` as the existing tests do (`unitTests.isIncludeAndroidResources = true` is on).
- ViewModels: fake the gateway (`WifiGateway`), drive events/state, assert `uiState` and the events channel. Pass time and thresholds in (`MotionStabilityDetector` takes `timeMs`), never sleep.
- `ScanViewModel` needs a seam first (inject the decoder and a clock, or move the phase logic to a plain class): do that refactor in its own step (roadmap R3).
- Cover each branch that depends on API level by faking `sdkInt` (28, 29, 30+).
- A bug fix starts with a failing test that shows the bug.

## On a device (what unit tests cannot see)
Needed for: camera, focus/blur, motion gate, gallery picker, permission dialogs, Wi-Fi connect, ad banners, layouts, night mode, rotation, edge-to-edge insets.
```
gradlew :app:installDebug
adb logcat -s QrScan            # phases, decode timings, results (debug builds only)
adb logcat -s QrScanFrame:V     # one line per frame: motion change, still time, sharpness
adb logcat *:E                  # crashes
```
Checklist for a scanner change: single QR; several codes in the frame (all appear, deduplicated, `n / total` shown); a 1D barcode; shaky then steady phone (waits, then scans); out-of-focus view (ignored);
gallery picture with a code and one without (error toast); flash and camera switch; leave the screen mid-scan and come back; deny camera permission; open the gallery picker and cancel it.
Checklist for a result change: URL (opens browser), text (search), Wi-Fi with Wi-Fi on and off, permission denied (API 28-29), rotate, back, banner visible and untouched, 20 codes at once (swipe through).
Test on at least one API 28-29 and one API 30+ device/emulator for Wi-Fi work. Emulators have no real camera: use the virtual scene or the gallery path, and say so.
Installing on a **physical** device needs the user's OK; emulators do not. If you could not run something on a device, say exactly what was not checked.

## Tuning the scan numbers (`MIN_SHARPNESS`, motion thresholds, intervals)
1. Debug build on a phone, `adb logcat -s QrScan QrScanFrame:V`. Note the device model.
2. `MIN_SHARPNESS`: log `sharpness=` for a code in focus, slightly soft, clearly blurry, close and far, bright and dim. Pick a value that passes soft-but-readable frames and rejects clear blur.
3. Motion: hold still, hold in a shaky hand, walk, on a table, on a stand. Check "Phone stable" appears within ~0.3 s when still and never while shaking; adjust `STILL_THRESHOLD`/`MOVE_THRESHOLD`/`STABLE_DURATION_MS`.
4. Timing: read the "decoded in" and "copied in" lines on a slow device; keep `DECODE_INTERVAL_MS` and `COLLECT_WINDOW_MS` realistic for it.
5. Write measured ranges and the device list into the constants' KDoc and into `docs/features/scanning/solution.md`; change one constant per commit.

## Failing build/test hints
- `invalid source release: 21` / `Unsupported class file major version`: Gradle is on the wrong JDK. Set `JAVA_HOME` to a JDK 21.
- `SDK location not found`: create `local.properties` with `sdk.dir=...` (git-ignored).
- Robolectric downloads android-all jars on first run: needs network once.
