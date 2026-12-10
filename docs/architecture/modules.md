# Module catalog

One line per class. Update this file when a class is added, moved, renamed or removed. Paths under `app/src/main/java/com/vn/qrscanner/` unless noted.

## `features/scanner/`
| Class | Job |
|---|---|
| `ScanActivity` | Launcher/camera screen: permission, CameraX binding, flash/switch/gallery/create buttons, zoom + tap-to-focus, insets, keeps the last frame, crops the preview, opens `ScanResultActivity`. |
| `ScanViewModel` | Throttled frame decoding (50 ms, cancel previous), gallery decode, pause/resume, `ScanResultState` (`Success(result, bitmap?)` / `GalleryError`). |
| `ScanResultActivity` | Result screen + banner ad; link or text action. Also declares `ScanResultItem` (Parcelable: text, preview path). |

## `features/generator/`
| Class | Job |
|---|---|
| `QRGeneratorActivity` | Input, ZXing encoding, image file, share intent, banner ad. |

## `utils/`
| Class | Job |
|---|---|
| `ScannerBitmapUtils` | Preview crops from a decode result: camera frame (`YuvImage`) and picture (`Bitmap`). |
| `TempPreviewFileUtils` | Single preview file in the cache dir; clear all but one. |
| `BitmapUtils` | Older copy of crop/decode helpers; no callers (backlog B3). |
| `PermissionUtil` | Old permission helper; no callers (backlog B3). `Context.hasPermission` in `extensions` is used instead. |

## `extensions/`
`StringExtensions` (`isLink`, `toWebUri`), `BitmapExtensions` (`Uri.decodeBitmap` with sampling + EXIF, `Bitmap.rotate`), `NumberExtensions` (`dpToPx`), `PermissionExtensions` (`hasPermission`), `android/ScrollViewEx` (`scrollToBottom`).

## `App.kt`
`App` initialises the Mobile Ads SDK.

## `:barcodescanner` (`barcodescanner/src/main/java/me/dm7/barcodescanner/`)
| Class | Job |
|---|---|
| `core/CameraView` | CameraX preview + analysis use cases, YUV->NV21 conversion and rotation, flash, aspect ratio, framing rect mapping, listener `CameraPreviewListener.onPreviewFrame(data, w, h)`. |
| `core/ViewFinderView` | Viewfinder mask, border corners, laser, framing rect. |
| `core/DisplayUtils` | Screen orientation helper. |
| `zxing/BarcodeDecoder` | ML Kit (first) and ZXing (fallback) decoding of frames and pictures into ZXing `Result`s. |
