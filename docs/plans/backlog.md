# Backlog

Known debt and ideas, found while reading the released code. Delete an entry when it is done. Code TODOs must point here (`TODO(B<n>)`).

| Id | Item | Where | Notes |
|---|---|---|---|
| B1 | Hard-coded English text | `ScanActivity` ("Camera permission is required", "No QR code found in the image", "Failed to load image"), `QRGeneratorActivity` ("IO Error", "Sharing QR code"), `activity_scan.xml` ("Gallery", "Create QR") | Move to `strings.xml` in 5 languages (rule 5). Unused keys `button_search`, `back`, `title_scan` can then be reused or removed. |
| B2 | Frame work on the main thread | `CameraView.setupCamera` (analyzer uses the main executor; YUV->NV21 and rotation per frame) | Use a background analyzer executor; check that `onPreviewFrame` callers are thread-safe (`ScanActivity.lastPreviewFrame`, `ScanViewModel` plain vars). |
| B3 | Unused or duplicated helpers, debug leftovers | `utils/BitmapUtils.kt`, `utils/PermissionUtil.kt` (no callers); `Log.d("leon")`, `printStackTrace`, unclosed stream in `QRGeneratorActivity`; `TempPreviewFileUtils` stream without `use {}` | Delete / clean after confirming no callers. |
| B4 | Almost no tests | only `StringExtensionsTest` (`isLink`, `toWebUri`) | Extract decisions out of `ScanActivity`/`ScanViewModel`/`ScanResultActivity` and test them; add `kotlinx-coroutines-test` (ask first). |
| B5 | Preview may not match the decoded frame | `ScanActivity.onPreviewFrame` keeps the latest frame; the result is decoded from an earlier one | Pass the decoded frame (or its crop) with the result. |
| B6 | Generator has no ViewModel | `QRGeneratorActivity` | Generated bitmap is lost on rotation; move state to a ViewModel, extract input rules + a test. |
| B7 | No EU/UK consent flow for ads | `App`, ads | Google UMP SDK; decision and wording are the user's. |
| B8 | `AdView` lifecycle not forwarded | `ScanResultActivity`, `QRGeneratorActivity` | Call `pause`/`resume`/`destroy`. |
| B9 | No lint/CI, no string-parity check | repo | Add `lintDebug` to the release checklist or CI. |
| B10 | Release not minified | `app/build.gradle.kts` (`isMinifyEnabled = false`) | Decide on R8 and record keep rules. |
| B11 | Camera-less devices | manifest says camera not required | Decide what the scan screen shows when there is no camera. |
| B12 | Search label uses a system string | `ScanResultActivity` (`android.R.string.search_go`) | Replace by an app string when B1 is done, if the look should be controlled. |
| B13 | Larger scanner features live only on `origin/feature/multiple-scan` (local tree reset to the release) | git history | Multi-code scan, stability gate, Wi-Fi connect, result pager. Check the history before reimplementing and re-add docs/tests with them. |
