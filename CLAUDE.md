# QR Scanner

Android app (Kotlin, View Binding, CameraX, ML Kit + ZXing) that scans QR codes and barcodes with the camera or from a picture, reads several codes at once,
shows one result page per code (Wi-Fi, link, text), and generates QR codes. Package `com.vn.qrscanner`, minSdk 28, targetSdk 37.
Distributed on Google Play (last release v3.1, versionCode 11) with AdMob banners on the result and generator screens. **Android only**: no iOS, no web, no server.
Two Gradle modules: `:app` (screens, logic) and `:barcodescanner` (camera view + decoder, a vendored library: package `me.dm7.barcodescanner`).
This folder is the git repository root and the Gradle project root.

**Current state: the multiple-scan feature (multi-code scan, stability + blur gates, Wi-Fi connect, result pager) is merged but UNFINISHED and unreleased.**
What is left, in order: `docs/plans/roadmap.md`. Review findings and debt: `docs/plans/backlog.md`.
Docs by feature: `docs/features/` (read before, update after every job: rule 9). Docs describe only the current state: no change history.
Where code goes and how it flows: `docs/architecture/overview.md`, decisions in `docs/architecture/decisions/`, class catalog `docs/architecture/modules.md`.
Store and platform rules (permissions, ads, target API): `docs/requirements/platforms.md`.

## Commands (run from this folder; PowerShell: `.\gradlew.bat`, bash: `./gradlew`)
```
gradlew testDebugUnitTest                        # all unit tests (app + barcodescanner + testimages), 119 today. Before every commit
gradlew :app:testDebugUnitTest --tests "*ScanCleanerTest"   # one test class
gradlew connectedDebugAndroidTest --continue     # 25 instrumented tests (real ML Kit, screens) on a running emulator, e.g. Pixel_10 started with -camera-back none -camera-front none
gradlew :app:assembleDebug                       # debug APK -> app/build/outputs/apk/debug (uses Google test ad units)
gradlew :app:installDebug                        # install on the connected device/emulator
gradlew :app:lintDebug                           # Android lint (0 errors, ~48 warnings, see backlog B13)
gradlew :app:bundleRelease                       # Play bundle (release ad units): only for a release, see skill build-release
adb logcat -s QrScan                             # scanner phases / decodes (debug builds); QrScanFrame:V adds one line per frame
python store/source/generate_store_assets.py     # store icon, feature graphic, screenshots -> store/ (needs pillow, qrcode)
```
Gradle must run on **JDK 21** (the code targets Java 21: JDK 17 fails with `invalid source release: 21`). Set `JAVA_HOME` first, e.g. PowerShell `$env:JAVA_HOME = "C:\Users\<you>\.jdks\jbr-21.0.11"`.
It also needs `local.properties` with `sdk.dir` (git-ignored, per machine). First run downloads Gradle (~1 min) and Robolectric jars.
Scanner tests use generated pictures, not a camera: `:testimages` draws codes and turns them into `CameraFrame`s (`YuvFrames.cameraFrame`) and bitmaps, fed through `ScanViewModel` (JVM, ZXing fake decoder) and `ScanActivity.onPreviewFrame` (emulator, ML Kit). Optics, real motion and tuning still need a real phone. See skill `testing`.

## Layout
`app/src/main/java/com/vn/qrscanner/`: `features/scanner/` (camera screen, scan pipeline, `ScanResultActivity`, `result/` pages) · `features/generator/` (QR generator screen) ·
`utils/` (Wi-Fi, QR type detection, bitmap crops, toasts, preview cache files) · `extensions/` (small Kotlin extensions) · `App.kt` (AdMob init).
`app/src/main/res/`: `layout/` (one XML per screen/fragment, View Binding), `values*/strings.xml` (en default + de, es, fr, ja), `values-night/`.
`app/src/test/` and `app/src/androidTest/` mirror the main packages. `testimages/`: test-only module (generated code pictures and camera frames), never shipped. `barcodescanner/`: `core/` (CameraX view, `CameraFrame`, viewfinder, NV21 rotation) and `zxing/BarcodeDecoder.kt`.
`store/` (Play listing images + the Python generator), `docs/`, `.claude/skills/`. `app/release/` (built bundles) and `local.properties` are git-ignored.

## Rules
1. **Layers.** Activities/Fragments only draw and forward events. Decisions live in a `ViewModel` (state as `StateFlow`, one-shot actions as a `Channel` of events).
   Rules with no Android types (`ScanCleaner`, `BarcodeValidator`, `MotionStabilityDetector`, `QrCodeUtils.detect`) stay plain Kotlin and are unit-tested.
   Platform calls a ViewModel needs go behind a small interface (`WifiGateway`) so tests can fake them. `:barcodescanner` never depends on `:app`.
2. **One job per class.** Name it after the job (no `Manager`/`Helper`). New code: <= 250 lines per file, functions <= 40 lines, nesting <= 3.
   `ScanViewModel` (~270), `BarcodeDecoder` (363), `WifiUtil` (343), `ScanActivity` (321), `ViewFinderView` (316), `CameraView` (~230) are over or near that: do not grow them, extract instead.
3. **Tuning numbers are named constants with units** in the class's `companion object` (`DECODE_INTERVAL_MS`, `MIN_SHARPNESS`, `STILL_THRESHOLD`) and have a KDoc saying why.
   Never inline them. Change the constant and its test together. Values not yet tuned on devices say so in their KDoc.
4. **Threading.** Camera frames arrive on `CameraView`'s analysis executor, accelerometer samples on the sensor thread, pause/resume on the main thread, decodes on `Dispatchers.Default`.
   `ScanViewModel` guards all scan state with its `lock`: hold it while reading or changing `phase`, `session`, jobs and stored frames; never decode or copy a frame inside it.
   Work from an abandoned attempt is dropped by comparing `session`. Suspend code must not swallow `CancellationException`.
5. **Every visible string is in `strings.xml`** with all five languages (default English + de, es, fr, ja). No literal text in Kotlin or layouts
   (skill `localization`). Add the key to every `values-*/strings.xml` in the same change.
6. **Scanned content is private.** Never send it anywhere (no analytics, no network), never log it in release builds (`ScanLog` is debug-only and truncates; Wi-Fi passwords are never logged),
   and keep only the preview crops in the cache dir (`TempPreviewFileUtils`), cleared when the result screen opens. The camera screen shows no ads.
7. **Ads** (skill `ads`): debug builds use Google's test ad units; never click real ads. Production unit IDs exist only in `app/build.gradle.kts` (release) and the manifest app ID.
8. **Tests ship with logic.** Every new or changed rule, ViewModel or pure helper gets a JUnit test in the mirrored package (Robolectric only when an Android type is unavoidable).
   Run `gradlew testDebugUnitTest` before saying it works and quote the summary line. UI and camera changes are looked at on a device: say what you checked and what you could not.
9. **Feature docs first and last** (skill `feature-docs`): docs live in `docs/features/<feature>/` (`requirements.md`, `solution.md`). BEFORE any job read the folders
   of every feature it touches and flag conflicts with existing requirements. AFTER any job that changes files rewrite them to describe how things are NOW
   (new feature = new folder). Also tick off / add entries in `docs/plans/roadmap.md` and `backlog.md`. No dated rows, no change log: git keeps the history.
10. **Permissions stay minimal.** Camera is the only permission needed to scan. Wi-Fi permissions are asked only when the user taps connect, and only where the OS needs them
    (API 28-29: location; API 30+ uses the system save dialog, no permission). A new permission needs a line in `docs/requirements/platforms.md` and the user's OK.

## Code style (full: skill `clean-code`)
- Kotlin official style, `val` over `var`, no `!!` outside View Binding's `_binding` pattern, `sealed` types for states/results, no `GlobalScope`.
- View Binding everywhere (no `findViewById`); fragments clear `_binding` in `onDestroyView`; collect flows with `repeatOnLifecycle(STARTED)`.
- KDoc on every class and public function whose behaviour is not obvious; `//` explains why. No commented-out code, no `Log.d("leon", ...)`, no `printStackTrace`, TODO only with a backlog entry.
- New dependency: through `gradle/libs.versions.toml`, and only after asking (APK size, privacy, licence).
- Refactor in small steps with tests green; never mix behaviour and structure changes in one commit. Commit messages: `feat:`, `fix:`, `chore:`, `build:`, `test:`, `docs:`.

## Never
- Commit or print `local.properties`, keystores or passwords. Replace or hand-edit `app/google-services.json`.
- Put production AdMob IDs in debug builds, or add ad formats beyond the result/generator banners (interstitials, camera-screen ads) without asking.
- Add network calls, analytics, crash reporters or tracking of what is scanned.
- Push, tag, publish to Google Play, or install on a physical device without the user's explicit OK (an emulator is fine).
- Bump `versionCode`/`versionName` or `targetSdk` unless asked: releases are the user's call.
- Describe the multiple-scan behaviour as "tested on devices": the tuning numbers and the device matrix are still open (roadmap).

## Gotchas
- Scanning is gated: nothing is decoded until the accelerometer says the phone is still (`MotionStabilityDetector`), and blurry frames (`CameraFrame.sharpness < MIN_SHARPNESS`) are skipped. "Scanner does nothing" usually means one of these gates, not the decoder: read `adb logcat -s QrScan`.
- Live frames are decoded with ML Kit only (ZXing invents phantom barcodes from texture); pictures from the gallery fall back to ZXing. A live code counts if the centre of its box is inside the viewfinder frame.
- Result screens get their data through intent extras + `SavedStateHandle` so they survive rotation and process death: pass `ScanResultItem` (Parcelable), never a Bitmap. Previews travel as cache file paths.
- Wi-Fi connect differs per API level (28 legacy `WifiManager`, 29 `WifiNetworkSpecifier` = app-scoped link only, 30+ save-network dialog): see `WifiUtil` KDoc and ADR 0002 before touching it.
- `ScanActivity.onPause` pauses scanning and `onResume` restarts it (and rebinds the camera): any new flow that leaves the screen (picker, dialog) must keep that in mind: `ScanViewModel.onPictureSelected`/`onPictureFailed` keep the camera paused while a gallery picture is handled.
- The `Theme.Material3.DayNight.NoActionBar` theme is set per activity in the manifest; night colors live in `values-night/colors.xml`.
- Edge-to-edge is on for `ScanActivity` (`enableEdgeToEdge` + insets listeners): handle insets on new screens.

## Skills (`.claude/skills/`)
`feature-docs` (read feature docs before a job, update after, current state only) · `architecture` (where code goes, new screen, new result type) · `clean-code` (Kotlin style, review checklist, refactoring)
· `scanning` (the camera -> result pipeline and how to tune it) · `result-screens` (result pager, fragments, Wi-Fi flow, toasts, generator) · `testing` (unit tests, device checks, tuning runs)
· `ads` · `localization` (strings in five languages) · `build-release` (versions, signing, store assets, pre-release checklist).
