# QR Scanner

Android app (Kotlin, View Binding, CameraX, ML Kit + ZXing) that scans one QR code or barcode with the camera or from a picture,
shows it on a result screen (open the link, or search the text), and generates QR codes. Package `com.vn.qrscanner`, minSdk 28, targetSdk 37.
Distributed on Google Play (released v3.1, versionCode 11) with AdMob banners on the result and generator screens. **Android only**: no iOS, no web, no server.
Two Gradle modules: `:app` (screens, logic) and `:barcodescanner` (camera view + decoder, a vendored library: package `me.dm7.barcodescanner`).
This folder is the git repository root and the Gradle project root. The code is small (~2000 lines) and has little test coverage: keep changes small and verified.

Docs by feature: `docs/features/` (read before, update after every job: rule 8). Docs describe only the current state: no change history.
Where code goes and how it flows: `docs/architecture/overview.md`. Class catalog: `docs/architecture/modules.md`.
Store and platform rules (permissions, ads, target API): `docs/requirements/platforms.md`. Known debt and ideas: `docs/plans/backlog.md`.

## Commands (run from this folder; PowerShell: `.\gradlew.bat`, bash: `./gradlew`)
```
gradlew testDebugUnitTest                        # all unit tests. Before every commit
gradlew :app:testDebugUnitTest --tests "*StringExtensionsTest"   # one test class
gradlew :app:assembleDebug                       # debug APK -> app/build/outputs/apk/debug (uses Google test ad units)
gradlew :app:installDebug                        # install on the connected device/emulator
gradlew :app:bundleRelease                       # Play bundle (release ad units): only for a release, see skill build-release
python store/source/generate_store_assets.py     # store icon, feature graphic, screenshots -> store/ (needs pillow, qrcode)
```
Gradle must run on **JDK 21** (the code targets Java 21: JDK 17 fails with `invalid source release: 21`). Set `JAVA_HOME` first, e.g. PowerShell `$env:JAVA_HOME = "C:\Users\<you>\.jdks\jbr-21.0.11"`.
It also needs `local.properties` with `sdk.dir` (git-ignored, per machine).
The camera does not exist in unit tests or most emulators: scanning is checked on a real phone (or the gallery path), see skill `testing`.

## Layout
`app/src/main/java/com/vn/qrscanner/`: `features/scanner/` (`ScanActivity`, `ScanViewModel`, `ScanResultActivity` + `ScanResultItem`) · `features/generator/` (`QRGeneratorActivity`) ·
`utils/` (bitmap crops, preview cache files) · `extensions/` (small Kotlin extensions) · `App.kt` (AdMob init).
`app/src/main/res/`: `layout/` (one XML per screen, View Binding), `values*/strings.xml` (en default + de, es, fr, ja), `values-night/`.
`app/src/test/`: mirrors the main packages (only `StringExtensionsTest` today). `barcodescanner/`: `core/` (CameraX view, viewfinder) and `zxing/BarcodeDecoder.kt`.
`store/` (Play listing images + the Python generator), `docs/`, `.claude/skills/`. `app/release/` (built bundles) and `local.properties` are git-ignored.

## Rules
1. **Layers.** Activities only draw and forward events. Decisions and async work live in a `ViewModel` (state as `StateFlow`). Rules with no Android types go in plain Kotlin classes
   that can be unit-tested. `:barcodescanner` never depends on `:app`. A new screen with real logic gets a ViewModel from the start.
2. **One job per class.** Name it after the job (no `Manager`/`Helper`). New code: <= 250 lines per file, functions <= 40 lines, nesting <= 3.
   `ScanActivity` (300), `CameraView` (305) and `ViewFinderView` (316) are already near that: do not grow them, extract instead.
3. **Tunable numbers are named constants with units** (`decodeInterval` 50 ms, crop padding, JPEG quality, `MAX_DIMENSION`) in a `companion object`/`const val`, with a comment saying why. Never inline new ones.
4. **Threading.** Camera frames are delivered on the main executor (`CameraView.setupCamera`). Never do heavy work per frame on the main thread: decoding runs in `viewModelScope` on `Dispatchers.Default`.
   A result may only be published for the attempt that is still current (cancel the previous job; respect the pause flag). `onPreviewFrame` hands over a fresh NV21 byte array per frame, so it is safe to keep a reference.
   Today `CameraView` converts and rotates each frame on the main thread (see backlog); do not add more work there.
5. **Every visible string is in `strings.xml`** with all five languages (default English + de, es, fr, ja). No literal text in Kotlin or layouts
   (skill `localization`). Add the key to every `values-*/strings.xml` in the same change.
6. **Scanned content is private.** Never send it anywhere (no analytics, no network), never log it, and keep only the one preview crop in the cache dir (`TempPreviewFileUtils`), deleted when the result screen opens. The camera screen shows no ads.
7. **Ads** (skill `ads`): debug builds use Google's test ad units; never click real ads. Production unit IDs exist only in `app/build.gradle.kts` (release) and the manifest app ID.
8. **Feature docs first and last** (skill `feature-docs`): docs live in `docs/features/<feature>/` (`requirements.md`, `solution.md`). BEFORE any job read the folders
   of every feature it touches and flag conflicts with existing requirements. AFTER any job that changes files rewrite them to describe how things are NOW
   (new feature = new folder). No dated rows, no change log: git keeps the history.
9. **Tests ship with logic.** Every new rule, ViewModel or pure helper gets a JUnit test in the mirrored package (Robolectric only when an Android type is unavoidable, as `StringExtensionsTest` does).
   Run `gradlew testDebugUnitTest` before saying it works and quote the summary line. Camera and UI changes are looked at on a device: say what you checked and what you could not.
10. **Permissions stay minimal.** Camera is the only permission today. A new permission needs a line in `docs/requirements/platforms.md` and the user's OK.

## Code style (full: skill `clean-code`)
- Kotlin official style, `val` over `var`, no `!!`, `sealed` types for states/results, no `GlobalScope`.
- View Binding everywhere (no `findViewById`); collect flows with `repeatOnLifecycle(STARTED)`.
- Comments explain why (KDoc for contracts). No commented-out code, no `printStackTrace`, no debug tags like `Log.d("leon", ...)`, TODO only with a backlog entry.
- New dependency: through `gradle/libs.versions.toml`, and only after asking (APK size, privacy, licence).
- Refactor in small steps with tests green; never mix behaviour and structure changes in one commit. Commit messages: `feat:`, `fix:`, `chore:`, `build:`, `test:`, `docs:`.

## Never
- Commit or print `local.properties`, keystores or passwords. Replace or hand-edit `app/google-services.json`.
- Put production AdMob IDs in debug builds, or add ad formats beyond the result/generator banners (interstitials, camera-screen ads) without asking.
- Add network calls, analytics, crash reporters or tracking of what is scanned.
- Push, tag, publish to Google Play, or install on a physical device without the user's explicit OK (an emulator is fine).
- Bump `versionCode`/`versionName` or `targetSdk` unless asked: releases are the user's call.

## Gotchas
- Live frames and gallery pictures are decoded by ML Kit first, then ZXing as a fallback. ML Kit results carry only the text (no format, no corner points): the preview crop then falls back to a centre crop (`ScannerBitmapUtils`).
- Only a code whose bounding box intersects the viewfinder frame (`getFramingRectInPreview`) counts on the camera; gallery pictures have no frame.
- `ScanActivity` keeps the last frame itself (`lastPreviewFrame`) to crop the preview; the decoded frame and the stored frame can differ by a few frames.
- After a result the activity unbinds the camera and opens `ScanResultActivity`; `onResume` rebinds the camera when the user comes back.
- The result screen gets its data as a Parcelable `ScanResultItem` (text + preview file path), never a Bitmap. The result decides link vs text with `String.isLink()` (`Patterns.WEB_URL`).
- The `Theme.Material3.DayNight.NoActionBar` theme is set per activity in the manifest; night colors live in `values-night/colors.xml`.
- Edge-to-edge is on for `ScanActivity` (`enableEdgeToEdge` + insets listeners): handle insets on new screens.
- A larger multi-code / Wi-Fi / motion-stability scanner exists only on `origin/feature/multiple-scan`; this local tree was reset to the released v3.1 (b11) commit. Do not assume those classes exist.

## Skills (`.claude/skills/`)
`feature-docs` (read feature docs before a job, update after, current state only) · `architecture` (where code goes, new screen) · `clean-code` (Kotlin style, review checklist, refactoring)
· `scanning` (the camera -> result pipeline and how to change it) · `result-screens` (result screen and generator) · `testing` (unit tests, device checks)
· `ads` · `localization` (strings in five languages) · `build-release` (versions, signing, store assets, pre-release checklist).
