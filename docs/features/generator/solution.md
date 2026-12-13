# Generator: solution

Code: `features/generator/QRGeneratorActivity.kt`, `res/layout/activity_qr_generator.xml`, `res/xml/provider_path.xml`.

## Flow
Generate click -> trimmed text -> `QRCodeWriter().encode(text, QR_CODE, 400, 400, MARGIN=1)` (ZXing core) -> RGB_565 bitmap -> scaled to 300 dp -> shown in `imgQRCode` and written as JPEG to `getExternalFilesDir(null)/share/qr_code.jpg` (replaced each time).
Share click (`btn_share`, a `MaterialButton` with the `ic_share` icon and the `button_share` label; the old bare white 32 dp icon was invisible on the light surface card) -> `FileProvider.getUriForFile` (authority `${applicationId}.file_provider`) -> `ACTION_SEND` `image/jpeg` with read-URI grant -> chooser.

## Notes
- The screen holds all its logic in the activity (no ViewModel): the generated bitmap is not restored after rotation. See `docs/plans/backlog.md` (B12).
- `FLAG_KEEP_SCREEN_ON` is set when a code is generated and cleared in `onStop`.
- Constants: `BITMATRIX_SIZE`, `GENERATED_FILE_NAME`, `SHARE_DIR` in the companion.

## Tests
None for this screen. A new rule (input limits, formats) goes into a plain class with a JUnit test, not into the activity.

## Why it is built this way
- ZXing core is already a dependency for decoding, so no extra library is needed to encode.
- The image goes through `FileProvider` so other apps get a content URI without storage permissions.
