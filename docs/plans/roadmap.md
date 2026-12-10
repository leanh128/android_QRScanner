# Roadmap: finishing the multiple-scan feature

Goal: release the scanner that reads several codes at once, waits for a steady and sharp view, and can join a scanned Wi-Fi network, on top of v3.1 (versionCode 11).
Status: **code merged and building, unit tests green (119), instrumented tests green on the `Pixel_10` emulator (25, generated frames, real ML Kit), lint 0 errors, R1 code fixes done except B2 (needs the user's OK); not verified on a real phone camera, not tuned, not releasable yet.**
Findings behind the steps are in `docs/plans/backlog.md` (B-ids). Update this file after every step (rule 9): tick the box, add what you learned, never leave stale status.

## What is in place
- [x] Scan pipeline with stability gate, blur gate, collect window, cleaning, de-duplication, up to 20 codes (`docs/features/scanning/`, ADR 0001).
- [x] Result pager with link / Wi-Fi / text pages, Wi-Fi connect for API 28, 29, 30+ (`docs/features/results/`, ADR 0002).
- [x] Gallery scan returns all codes of a picture (ML Kit, ZXing multi fallback).
- [x] In-app toasts, per-type fragments and ViewModels, `WifiGateway` seam.
- [x] Tests for the pure rules and ViewModels. Debug logging for tuning (`ScanLog`).
- [x] Automated scan tests with generated pictures (`:testimages`): `CameraFrame` built from a `FrameImage`, so generated frames run through the real pipeline on the JVM (ZXing) and on the emulator (ML Kit, `ScanActivity` -> result screen, gallery, generator). See `docs/features/scanning/solution.md` > Tests.
- [x] Translations of all new strings in de, es, fr, ja (key parity and placeholders checked at merge time).

## Steps to finish (in this order)
Each step ends with: tests green, docs updated, a small commit (`fix:`/`feat:`/`test:`/`docs:`).

### R1. Make it safe to ship (code, no device needed)
- [x] B1 lint error in `WifiUtil.connectLegacy`: saved networks are listed only with location permission (`findConfiguredNetworkId`); `lintDebug` has 0 errors.
- [x] B5 `CancellationException` rethrown in `BarcodeDecoder` and `ScanViewModel`.
- [x] B6 silent accelerometer counts as stable after 1 s (`MotionStabilityDetector.isSilent`, 3 unit tests).
- [x] B3 hard-coded text moved to `strings.xml` in 5 languages (using the in-app toasts everywhere stays in the backlog, low).
- [x] B4 camera stays paused while a gallery picture is handled (`onPictureSelected`/`onPictureFailed`; covered by `ScanViewModelTest` and `ScanPhaseMachineTest`).
- [ ] B2 trim permissions with the user's OK (`maxSdkVersion="29"` on location, drop unused), update `docs/requirements/platforms.md`.

### R2. Verify and tune on devices (needs a phone; the user decides what is installed where)
- [ ] Test matrix (record device, Android version, result in `docs/features/scanning/solution.md`): at least one API 28-29, one API 30-32, one API 33+; a low-end and a recent phone; back and front camera.
- [ ] Scanner checklist from skill `testing` (single QR, several QRs, barcode, shaky/steady, blur, gallery with/without code, leave and return, deny permission, picker cancel).
- [ ] Wi-Fi checklist: WPA2, open, hidden, WEP (unsupported message on 29+), wrong password, Wi-Fi off, permission denied (API 28-29), cancel the save dialog (API 30+).
- [ ] Tune `MIN_SHARPNESS`, motion thresholds and intervals (procedure: skill `testing` > Tuning). Write measured values in the constants' KDoc (B7).
- [ ] Decide the API 29 wording/behaviour (B10) and a UX for many codes (B11).
- [ ] 20 codes at once: memory, time to result, pager swipe.

### R3. Make it maintainable (tests and structure)
- [x] B8 `ScanViewModel` seams (`CodeDecoder`, clock, dispatcher) and phase logic extracted to `ScanPhaseMachine`; phases, sessions, pause/resume and gallery path unit-tested.
- [ ] B8 extract per-API Wi-Fi code from `WifiUtil` (28 / 29 / 30+) and keep `WifiUtilTest` green.
- [ ] B9 delete dead code (single-result decoder paths, `BitmapUtils`, `PermissionUtil`, unused `disconnect` if unused).
- [x] B12 generator: `QrGeneratorViewModel` + `QrImageRenderer` + `QrShareFile`, tests (JVM + emulator); non-Latin-1 text now encoded as UTF-8 (was `?`).
- [ ] B13 accessibility (`contentDescription`) and unused resources.
- [ ] B19/B20 gallery decoding gaps found by the instrumented tests (backlog).

### R4. Release (only when the user asks; skill `build-release`)
- [ ] Definition of done below is true.
- [ ] Update store listing text/screenshots for multi-scan and Wi-Fi (`store/source/generate_store_assets.py` draws mock screens; look at the PNGs).
- [ ] Review Data safety form and privacy text for the new permissions and the sensor (B2, `docs/requirements/platforms.md`); decide on B14 (consent).
- [ ] Bump `versionCode` (12) and `versionName`, release commit `build: release vX.Y b12`, signed bundle by the user. No push/upload without the user's OK.

## Definition of done (all must be true)
1. `gradlew testDebugUnitTest` green; `gradlew connectedDebugAndroidTest` green on an emulator; `gradlew :app:lintDebug` has 0 errors; no new warnings from the change.
2. R1 complete; R2 matrix filled with real results; thresholds' KDoc updated with measured values.
3. No hard-coded user text; five languages complete.
4. Permissions in the manifest match `docs/requirements/platforms.md` and the Data safety form.
5. Feature docs, ADRs, `modules.md`, this roadmap and the backlog describe the shipped state.

## Ideas (not planned)
Torch auto-on in dark scenes, vibration/sound on scan, scan history, copy/share result, vCard/geo/email result types (skill `architecture` > Add a result type), CI with lint + tests (B18).
