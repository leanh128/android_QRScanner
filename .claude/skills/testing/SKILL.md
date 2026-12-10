---
name: testing
description: Test QR Scanner - run and write JUnit/Robolectric unit tests with Gradle, check camera/UI behaviour on a phone or emulator. Use before saying any change works, when adding logic, or when a test fails.
---

# Testing

Feature docs (what each feature must do): `docs/features/`. A change is not done until its tests exist and pass.

## Unit tests (JVM, no device)
```
gradlew testDebugUnitTest                                       # everything: before every commit
gradlew :app:testDebugUnitTest --tests "*StringExtensionsTest"  # one class (or --tests "*Class.method")
```
Reports: `app/build/reports/tests/testDebugUnitTest/index.html`. Quote the Gradle summary (`BUILD SUCCESSFUL` / failed test names) when reporting.
Needs JDK 21 in `JAVA_HOME`. Last run: 2 tests, 0 failures.

**Coverage today is minimal**: only `StringExtensionsTest` (`isLink`) in `app/src/test/java/com/vn/qrscanner/extensions/`. `:barcodescanner` has no tests. Nothing covers `ScanViewModel`, `BarcodeDecoder`, `ScannerBitmapUtils`, `TempPreviewFileUtils`, the activities.
When you change one of these, extract the decision into a plain Kotlin class and test that.

## Writing tests
- Mirror the main package under `app/src/test/java/com/vn/qrscanner/...`; one test class per class; names describe behaviour (`linkWithoutSchemeIsALink`).
- Pure Kotlin classes: plain JUnit 4, no Robolectric. Android types (`Patterns`, `Uri`, `Bitmap`, `Intent`): `@RunWith(RobolectricTestRunner::class)` + `@Config(sdk = [33])` as `StringExtensionsTest` does. `Patterns.WEB_URL` needs Robolectric.
- ViewModels: use `kotlinx-coroutines-test` (not a dependency yet: ask before adding) or inject the decoder behind an interface so the test needs no ML Kit.
- Pass time and thresholds in; never sleep in tests.
- A bug fix starts with a failing test that shows the bug.

## On a device (what unit tests cannot see)
Needed for: camera, focus, ML Kit/ZXing decoding, gallery picker, permission dialog, layouts, night mode, rotation, edge-to-edge insets, ad banners.
```
gradlew :app:installDebug
adb logcat *:E          # crashes and errors
```
Checklist for a scanner change: QR with a link, QR with plain text, a 1D barcode, a code outside the viewfinder (ignored), low light + flash, front camera, pinch zoom, tap focus, gallery picture with a code and one without (error message, scanning resumes), cancel the picker, deny the camera permission, leave and return.
Checklist for a result/generator change: open link, search text, back, rotate, banner visible and untouched, generate, share, empty input.
Emulators have no real camera (use the virtual scene or the gallery path) and say so in your report.
Installing on a **physical** device needs the user's OK; emulators do not. If you could not run something on a device, say exactly what was not checked.

## Failing build/test hints
- `invalid source release: 21` / `Unsupported class file major version`: Gradle is on the wrong JDK. Set `JAVA_HOME` to a JDK 21.
- `SDK location not found`: create `local.properties` with `sdk.dir=...` (git-ignored).
- Robolectric downloads android-all jars on first run: needs network once.
