# Generator: solution

Code: `features/generator/` (`QRGeneratorActivity`, `QrGeneratorViewModel`, `QrImageRenderer`, `QrShareFile`), `res/layout/activity_qr_generator.xml`, `res/xml/provider_path.xml`.

## Flow
Generate click -> `QrGeneratorViewModel.onGenerateClick(text)`: trimmed text; empty -> `EmptyContent` event (toast); same as the last code -> `HideKeyboard`; otherwise `QrImageRenderer.render` -> `uiState.qrImage` + `CodeGenerated` event (or `GenerationFailed` -> toast when the text does not fit a QR code).
`QrImageRenderer`: `QRCodeWriter().encode(text, QR_CODE, 400, 400, MARGIN=1)` (ZXing core) -> 400 px ARGB bitmap. Text that ISO-8859-1 cannot hold (Vietnamese, Japanese...) is encoded as UTF-8 (`CHARACTER_SET` hint, ECI marker); Latin-1 text keeps ZXing's default.
Activity: draws `uiState.qrImage` scaled to 300 dp in `imgQRCode` (restored after rotation from the ViewModel); on `CodeGenerated` sets `FLAG_KEEP_SCREEN_ON`, hides the keyboard, writes the 300 dp image as JPEG through `QrShareFile` (`getExternalFilesDir(null)/share/qr_code.jpg`, replaced each time) and scrolls down.
Share click -> `QrShareFile.uri` (`FileProvider`, authority `${applicationId}.file_provider`) -> `ACTION_SEND` `image/jpeg` with read-URI grant -> chooser.

## Notes
- `FLAG_KEEP_SCREEN_ON` is set when a code is generated and cleared in `onStop`.
- Constants: `QrImageRenderer.SIZE_PX` (400), `QRGeneratorActivity.DISPLAY_SIZE_DP` (300), `SCROLL_DELAY_MS` (200).

## Tests
- JVM: `QrImageRendererTest` (every generated image scans back with ZXing to the same text: plain, link, Wi-Fi, multi-line, Latin-1, Vietnamese, Japanese, long; too long gives null), `QrGeneratorViewModelTest` (empty, same text, new text, too long).
- Emulator: `QrGeneratorFlowTest` (types, generates, decodes the image on screen and the shared file with the app's ML Kit decoder; Vietnamese + Japanese; empty input; survives `recreate()`).

## Why it is built this way
- ZXing core is already a dependency for decoding, so no extra library is needed to encode.
- The image goes through `FileProvider` so other apps get a content URI without storage permissions.
- UTF-8 only when needed: Latin-1 codes stay as before (smaller, readable by old scanners), other text is no longer turned into `?`.
