---
name: result-screens
description: Work on QR Scanner's result screen (ScanResultActivity - show text, open link or search) and the QR generator screen (QRGeneratorActivity - encode, show, share). Use for anything the user sees after a scan, opening links, searching text, or generating/sharing a QR code.
---

# Result and generator screens

Feature docs (read first, update after: skill `feature-docs`): `docs/features/results/`, `docs/features/generator/`.

## Result screen
- `ScanResultActivity.showResultActivity(context, ScanResultItem)`; the item is a Parcelable (`result` text, `previewPath` cache file) in the intent extra `scan.result` (`IntentCompat.getParcelableExtra`). `ScanResultItem` is declared in the same file.
- `onCreate`: loads the banner ad, reads the item, deletes every cache preview except its own (`TempPreviewFileUtils.clearCache`), fills the views, wires the toolbar back arrow.
- Link vs text: `String.isLink()` (`Patterns.WEB_URL`). Link -> button "Open link", `ACTION_VIEW` with `toWebUri()` (adds `https://` when there is no scheme). Text -> button `android.R.string.search_go`, `ACTION_WEB_SEARCH` with `SearchManager.QUERY`. Tapping the result text does the same as the button.
- All logic is in the activity (no ViewModel): the preview is decoded on the main thread and the item survives rotation only because it is an intent extra.

## Generator screen
`QRGeneratorActivity`: text -> ZXing `QRCodeWriter` (400 px, margin 1) -> RGB_565 bitmap scaled to 300 dp -> shown and written as JPEG to `getExternalFilesDir(null)/share/qr_code.jpg` -> share icon sends it with a `FileProvider` URI (authority `${applicationId}.file_provider`, `xml/provider_path.xml`). Banner ad at the bottom.

## Rules
1. New behaviour with real decisions (more result types, input validation, state that must survive rotation) goes into a ViewModel + plain Kotlin class with tests; do not grow the activities.
2. Never open a scanned link automatically: only on the user's tap. Do not execute or pre-fetch scanned content.
3. Every text is a string resource in five languages (the search button uses a system string, which Android localises).
4. Previews are file paths in the cache dir; do not put Bitmaps in intents.
5. Keep the banner `AdView` at the bottom, uncovered, with >= 12 dp to tappable content (skill `ads`).
6. Do not log or persist the generator's input; only the latest generated image stays in the app's files.

## Verify
```
gradlew :app:testDebugUnitTest
gradlew :app:installDebug   # scan a URL code and a text code; open link / search work; back returns to the scanner; rotate the result screen; generate, share, empty input message
```
