# Scanning: solution

How it works now. Skill: `.claude/skills/scanning/SKILL.md`.

## Data flow
```
CameraView (CameraX Preview + ImageAnalysis KEEP_ONLY_LATEST, 4:3; :barcodescanner)
  processImageProxy: YUV_420_888 -> NV21 -> rotated upright (on the main executor)
  -> ScanActivity.onPreviewFrame(data, w, h)     keeps the frame (lastPreviewFrame), asks CameraView for the framing rect
  -> ScanViewModel.decodeFrame(data, w, h, rect)  skip if paused or < 50 ms since the last decode; cancel the previous job; Dispatchers.Default
  -> BarcodeDecoder.decode: ML Kit, else ZXing
  -> StateFlow<ScanResultState?>  Success(result, bitmap?) | GalleryError
  -> ScanActivity.handleScanResult: crop preview -> TempPreviewFileUtils -> unbind camera -> resetResult -> ScanResultActivity.showResultActivity(ScanResultItem)
```
Gallery: `galleryLauncher` (`GetContent("image/*")`) -> `decodeFromUri` (IO, `Uri.decodeBitmap` scaled to 1280, EXIF rotation) -> `ScanViewModel.decodeBitmap` (pauses scanning, `BarcodeDecoder.decodeBitmap`) -> `Success(result, bitmap)` or `GalleryError`.

## `ScanViewModel`
- `decodeFrame`: `isScanningPaused` and `decodeInterval` (50 ms, `System.currentTimeMillis`) gate calls; `decodeJob` is cancelled before a new one starts. A non-null result is published on `scanResult`.
- `pauseScanning`/`resumeScanning` flip the pause flag (called from the activity: `onResume`, gallery, permission result). `resetResult` clears the state after it was consumed.
- Fields are plain `var`s; frames and lifecycle callbacks arrive on the main thread, decode jobs run on `Default`.

## `BarcodeDecoder` (`:barcodescanner`)
- Live frame: ML Kit (`BarcodeScanning.getClient()`, NV21 `InputImage`) returns the first barcode whose bounding box intersects the framing rect; its `rawValue` becomes a ZXing `Result` without format or points. If ML Kit finds nothing, ZXing `MultiFormatReader` (all formats in `ALL_FORMATS`, `TRY_HARDER`) decodes the cropped luminance and maps result points back to the frame.
- Picture: scaled to <= 1280 px; ML Kit first (first barcode); else ZXing on the bitmap, then rotated 90/180/270.

## Preview crop (`ScannerBitmapUtils`)
From result points: bounding box x 1.5, 16:9. Without points (ML Kit): centre square of half the short side. Camera frames are cropped through `YuvImage.compressToJpeg` (quality 90); pictures through `Bitmap.createBitmap`. `TempPreviewFileUtils.saveBitmapToCache` keeps exactly one JPEG (quality 80) in `cache/scan_previews`.

## Camera and viewfinder
`ScanActivity` binds via `ProcessCameraProvider` in `startCamera` (also on every `onResume`); `setupCameraGestures` handles pinch zoom (`setZoomRatio`) and tap focus (`FocusMeteringAction`, 3 s). `ViewFinderView` draws mask, corners and laser; `CameraView.getFramingRectInPreview` converts the frame to image coordinates.

## Tests
None for this feature. Checked on a device (see skill `testing`).

## Why it is built this way
- ML Kit first because it is more tolerant of angle, blur and damage than ZXing; ZXing remains as a fallback and for formats ML Kit misses.
- A fixed 50 ms throttle and cancelling the previous job keep the CPU load low without a state machine.
- `:barcodescanner` is a separate module so camera/decoder code stays free of app screens.
