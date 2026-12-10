# Scanning: solution

How it works now. Skill: `.claude/skills/scanning/SKILL.md`. Decision record: `docs/architecture/decisions/0001-scan-pipeline.md`.

## Data flow
```
CameraView (CameraX ImageAnalysis 1280x960 target, KEEP_ONLY_LATEST, own single-thread executor; :barcodescanner)
  -> ScanActivity.onPreviewFrame(CameraFrame)        framingRect from CameraView.getFramingRectInPreview
  -> ScanViewModel.onCameraFrame(frame, rect)         phases below
  -> StateFlow<ScanResultState?>  (Success(items) | GalleryError)
  -> ScanActivity.handleScanResult: clear cache, save one preview per item (TempPreviewFileUtils), unbind camera, resetResult -> ScanResultActivity.showResultActivity(items)
SensorManager accelerometer (SENSOR_DELAY_GAME) -> ScanActivity -> ScanViewModel.onAccelerometerSample -> MotionStabilityDetector
```
Gallery: `galleryLauncher` (`GetContent("image/*")`) -> `decodeFromUri` (IO, `Uri.decodeBitmap` scaled to 1280) -> `ScanViewModel.decodeBitmap` (`onPictureSelected`: pauses scanning, `BarcodeDecoder.decodeBitmapAll`, `ScanCleaner.clean`) -> `Success(items)` or `GalleryError`.

## Phases (`ScanPhaseMachine`, driven by `ScanViewModel`)
`ScanPhaseMachine` (pure Kotlin, called under `ScanViewModel.lock`) holds the phase, session, intervals, stored frames, pause/picture flags and the `MotionStabilityDetector`, and answers `nextAction(now, isDecodeRunning)` with `FrameAction.Decode/Store/Skip`; it calls back `ScanViewModel.dropAttempt` (cancel jobs, clear collector) whenever it starts over.
`ScanViewModel` adds the blur gate, NV21 copies, decode/collect coroutines and publishing. Its seams: `CodeDecoder` (default `MlKitCodeDecoder` -> `BarcodeDecoder`), `clock` (default `SystemClock.elapsedRealtime`), `dispatcher` (default `Dispatchers.Default`).
`WAITING_FOR_STABLE` -> `SCANNING` -> `COLLECTING` -> `PROCESSING` -> result (then paused until the activity resumes).
- Waiting: `MotionStabilityDetector.isStable(now)` (or no sensor).
- Scanning: one decode at a time, at most every `DECODE_INTERVAL_MS` (50 ms). A decode with no valid code does nothing; a valid one starts collecting.
- Collecting: frames are stored every `STORE_INTERVAL_MS` (30 ms), at most `MAX_STORED_FRAMES` (4), for `COLLECT_WINDOW_MS` (100 ms); a delayed job then moves to processing.
- Processing: stored frames are decoded in parallel (`async`), results go into `ScanCollector` (keeps the best preview per text, max `ScanCollector.MAX_ITEMS` = 20), `drain()` runs `ScanCleaner.clean`. Empty -> `startOver`; otherwise publish `Success`.
- `startOver(reason)` bumps `session`, cancels `decodeJob`/`collectJob`, clears frames and collector, resets the stability detector. Late results compare `session` and are dropped.
- Frame gate before any copy: `CameraFrame.sharpness(framingRect) >= MIN_SHARPNESS` (50). `toNv21()` (full copy + rotation) only happens for frames that will be decoded or stored.
- All mutable state is guarded by `lock` (analysis thread, sensor thread, main thread and coroutines meet there); decoding and copying happen outside it.
- Pause/resume: `ScanActivity.onPause` -> `pauseScanning` (= `startOver`), `onResume` and camera switch -> `resumeScanning`.
- Gallery: `galleryLauncher` calls `onPictureSelected` (sets `isPictureInProgress`, which makes `resumeScanning` a no-op) before `onResume` can run; `decodeBitmap` clears it before publishing the result, `onPictureFailed` clears it and resumes (load error, or the screen was destroyed while loading).
- Silent sensor: `setMotionSensorAvailable(available, now)` records when the listener was registered; `nextAction` treats the phone as stable when `MotionStabilityDetector.isSilent(now, since)` (no sample for `SILENT_TIMEOUT_MS` = 1000 ms).
- Cancellation: `decodeRaw`, `decodeBitmap` and the `BarcodeDecoder` ML Kit helpers rethrow `CancellationException`.

## Stability (`MotionStabilityDetector`)
Difference between consecutive accelerometer samples, smoothed (`SMOOTHING` 0.3). Stable after being below `STILL_THRESHOLD` (0.3 m/s²) for `STABLE_DURATION_MS` (80 ms); unstable above `MOVE_THRESHOLD` (0.8): hysteresis. A constant-speed pan is not seen (accelerometers sense acceleration). Values are not tuned on devices.

## Frames (`CameraFrame`, `FrameImage`)
`CameraView`'s analyzer wraps each `ImageProxy` with `toFrameImage()` (planes, strides, rotation; no copy) into a `CameraFrame`. Tests build `FrameImage`s from generated pictures (`:testimages`), so everything after the camera runs without one.

## Sharpness (`CameraFrame.sharpness`)
Variance of the Laplacian of the luminance inside the scan area, sampled on a grid of about `SHARPNESS_SAMPLES` (160) points along the short side, so cost and score do not depend on the resolution. Area is mapped from upright to sensor coordinates (`toSensorRect`). `MIN_SHARPNESS` = 50 is not tuned on devices.

## Decoding (`BarcodeDecoder`, `:barcodescanner`)
- Live: `decodeAll` = ML Kit only. Codes whose box centre is outside `framingRect` are dropped. Corner points and the ZXing-style format are carried in the ZXing `Result` for previews and validation.
- Picture: scaled to <= 1280 px; ML Kit (all codes), else ZXing multi-reader (also inverted), else single ZXing with 90/180/270 rotations (points dropped when rotated).
- `decode` / `decodeBitmap` (single result) remain in the object but are not called by the app (backlog B9).

## Cleaning
`ScanCleaner.isValid`: non-empty, no control/replacement characters, `BarcodeValidator` (EAN/UPC/RSS-14/ITF check digits and lengths, Code 39/Codabar charsets), not scheme-only, `WIFI:` must parse via `QrCodeUtils.detect`. `removeDuplicates` keeps first position, best `quality` (preview pixel area).

## Previews (`ScannerBitmapUtils`)
Crop around the code's points (x 1.5, 16:9), centre fallback without points. `previewArea` gives the pixel area without building the bitmap (used to decide whether a new sighting beats the held one). `TempPreviewFileUtils` stores one JPEG (quality 80) per item as `preview_<uuid>.jpg` in `cache/scan_previews`.

## Where the numbers live
`ScanPhaseMachine` companion (`DECODE_INTERVAL_MS`, `COLLECT_WINDOW_MS`, `STORE_INTERVAL_MS`, `MAX_STORED_FRAMES`), `ScanViewModel.MIN_SHARPNESS`, `MotionStabilityDetector` companion, `ScanCollector.MAX_ITEMS`, `CameraFrame.SHARPNESS_SAMPLES`, `CameraView` (`ANALYSIS_WIDTH/HEIGHT`), `BarcodeDecoder.MAX_DIMENSION`/`ALL_FORMATS`.

## Logging (`ScanLog`)
Debug builds only (`BuildConfig.DEBUG`). Tag `QrScan`: phase changes, decode timings, found codes (text truncated to 40 chars). Tag `QrScanFrame` (verbose): one line per frame.

## Tests
Test pictures are generated in code (`:testimages`: `TestScene` + `TestCode` -> `YuvFrames.cameraFrame`, rotated 90 degrees with padded rows and interleaved chroma like a phone's frames).
- JVM (`gradlew testDebugUnitTest`): `ScanCleanerTest`, `MotionStabilityDetectorTest`, `ScanPhaseMachineTest` (every phase rule, sessions, pause/picture), `ScanViewModelTest` (generated frames through the whole ViewModel with a ZXing `CodeDecoder`, fake clock, virtual time: single and several codes, blur, outside viewfinder, invalid content, moving phone, late decode, pause/resume, gallery success/error, camera paused during a picture), `ScannerBitmapUtilsTest`; library: `CameraFrameTest` (NV21 for 0/90/180/270, padding, pixel stride 1/2, V/U order; sharpness sharp vs blurred vs flat, area mapping under rotation), `Nv21RotationTest`; `TestSceneTest` checks the generated pictures decode.
- Emulator (`gradlew connectedDebugAndroidTest`, real ML Kit): `BarcodeDecoderTest` (library: camera frames, several codes, 9-code sheet, EAN-13/Code 128, scan-area filter, point coordinates, large and inverted pictures), `ScanPipelineTest` (ViewModel + ML Kit), `ScanActivityFlowTest` (frames into `ScanActivity.onPreviewFrame` -> result screen with 3 pages and previews; blur and outside-viewfinder give nothing; gallery pick via stubbed `GET_CONTENT`, no-code picture, cancelled picker).
- Still only on a real phone: optics (focus, real motion blur, light), the accelerometer feel, CameraX binding, threshold tuning (roadmap R2).
- ML Kit can miss a single small code (about 5 px per module) at some spots of a synthetic frame while reading a 3x3 sheet of 4 px codes; tests use sizes it reads reliably.

## Why it is built this way
Short version (details in ADR 0001): stability gate + blur gate + a short collect window replace "decode every frame, take the first hit"; sessions instead of in-place cancelling; previews only for new or clearer sightings; ML Kit-only live path; separate `:barcodescanner` module.
