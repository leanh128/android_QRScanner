# Backlog

Review findings and debt of the merged multiple-scan work (reviewed at merge commit 7038bfd; B1, B4, B5, B6 and the hard-coded text of B3 were fixed afterwards and removed: `testDebugUnitTest` 58/58 green, `lintDebug` 0 errors + 48 warnings). Nothing was run on a device.
Delete an entry when it is done. Code TODOs must point here (`TODO(B<n>)`). "Roadmap" = `docs/plans/roadmap.md` (the items needed to finish the feature are scheduled there).

Severity: **H** blocks a release, **M** should be fixed before it, **L** can wait.

| Id | Sev | Finding | Where | Fix / note |
|---|---|---|---|---|
| B2 | H | Permissions over-declared: `ACCESS_FINE_LOCATION`/`ACCESS_COARSE_LOCATION`/`NEARBY_WIFI_DEVICES` apply to all API levels, though only API 28-29 ever ask for location and `NEARBY_WIFI_DEVICES` is never requested | `AndroidManifest.xml` | Add `android:maxSdkVersion="29"` to the location permissions, drop coarse and NEARBY if unused, update `docs/requirements/platforms.md` and the Play Data safety form. Needs the user's OK (rule 10). |
| B3 | L | Scan and generator screens use `Toast.makeText` while the Wi-Fi flow uses the in-app toasts; the text-result search button uses the system string `@android:string/search_go` | `ScanActivity`, `QRGeneratorActivity`, `TextResultFragment` | Switch to `showErrorToast`/`showInfoToast` for one look; decide whether to own the search label (rule 5 is met: no hard-coded text). |
| B7 | M | Thresholds not tuned on devices: `MIN_SHARPNESS` (50, KDoc says so), `STILL/MOVE_THRESHOLD`, `STABLE_DURATION_MS`, `DECODE_INTERVAL_MS`, `COLLECT_WINDOW_MS` | `ScanViewModel`, `MotionStabilityDetector` | Roadmap R2 (procedure in skill `testing`). |
| B8 | M | `ScanViewModel` untested and large (373 lines); other big files: `BarcodeDecoder` 363, `WifiUtil` 343, `ScanActivity` 321, `ViewFinderView` 316 | | Roadmap R3: add a seam (decoder interface, clock), extract the phase logic, then test it. Per-API classes for `WifiUtil`. |
| B9 | L | Dead code: `BarcodeDecoder.decode`/`decodeBitmap` (single result) and the live ZXing path (`decodeWithZxing`, `buildLuminanceSource`, `translateResultPoints`), `utils/BitmapUtils.kt`, `utils/PermissionUtil.kt`, `WifiUtil.disconnect` | | Delete after confirming no callers (`disconnect`: decide whether API 29 should release the app-scoped link, see B10). |
| B10 | M | API 29 "connected" is an app-scoped link (`WifiNetworkSpecifier`), not a system-wide join; the success toast and the lack of `disconnect` may mislead | `WifiUtil.connectModern`, `toast_wifi_connected` | Decide the UX (wording, or use the save dialog / suggestion API where possible); see ADR 0002. |
| B11 | L | Up to 20 pages in the pager for 20 codes: no cap or list alternative | `ScanCollector.MAX_ITEMS`, `ScanResultActivity` | Decide a UX for many codes (lower cap, list view); test with a sheet of codes. |
| B12 | L | Generator debt: no ViewModel (bitmap lost on rotation), hard-coded text (B3) | `QRGeneratorActivity` | Move state to a ViewModel, extract rules, add tests. |
| B13 | L | Lint warnings: 10 images without `contentDescription`, unused resources (`toast_*`/`colorPrimary*`/`on_background` colors, `app_icon` mipmaps), obsolete `mipmap-anydpi-v26` (minSdk 28), `LockedOrientationActivity`, Robolectric 4.18.1 available, 9 `GradleDependency` | | Clean up in small commits; accessibility first. |
| B14 | M | No EU/UK consent flow for ads | `App`, ads | Google UMP SDK; decision and wording are the user's. |
| B15 | L | `AdView` lifecycle not forwarded | `ScanResultActivity`, `QRGeneratorActivity` | Call `pause`/`resume`/`destroy`. |
| B16 | L | Release not minified | `app/build.gradle.kts` (`isMinifyEnabled = false`) | Decide on R8 and record keep rules (ML Kit, CameraX, ZXing). |
| B17 | L | Camera-less devices: manifest says camera not required | | Decide what the scan screen shows without a camera. |
| B18 | L | No CI, no string-parity check, `ScanLog` truncates but still logs 40 chars of scanned text in debug builds | repo | Add lint/tests to CI; parity script; keep logs debug-only. |
| B19 | M | pt, in, ru, ar, tr, ko translations are not reviewed by native speakers; Arabic (RTL) screens not checked on a device | `values-pt/in/ru/ar/tr/ko` | Native review of the 24 strings; look at all screens with the phone set to Arabic (RTL) and to long languages (ru, de). |
