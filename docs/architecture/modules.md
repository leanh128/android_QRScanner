# Module catalog

One line per class. Update this file when a class is added, moved, renamed or removed. Paths under `app/src/main/java/com/vn/qrscanner/` unless noted. Sizes are line counts at the time of writing.

## `features/scanner/`
| Class | Job |
|---|---|
| `ScanActivity` (321) | Launcher/camera screen: permission, CameraX binding, flash/switch/gallery/create buttons, zoom + tap-to-focus, accelerometer registration, edge-to-edge insets, saves previews, hands results to `ScanResultActivity`. |
| `ScanViewModel` (373) | Scan phases (wait for stable, scan, collect, process), frame gating, decode jobs, gallery decode; exposes `ScanResultState` (`Success(items)` / `GalleryError`). |
| `MotionStabilityDetector` | Pure: decides from accelerometer samples whether the phone is still (hysteresis, smoothing). |
| `ScanCleaner` | Pure: drops invalid codes, removes duplicates. Same file: `ScannedItem` (raw code + preview + format + location) and `ScanCollector` (thread-safe gathering, best preview per text, max 20). |
| `BarcodeValidator` | Pure: length/charset/check-digit rules for 1D barcode formats. |
| `ScanResultActivity` | Pager host for results + banner ad. |
| `CodeBoxesOverlayView` / `CodeBoxMapper` | Frozen snapshot + animated boxes over the camera after a scan; frame-to-screen box mapping (`PreviewTransform` in `:barcodescanner`). |
| `PageIndicatorView` | "n of total" pill + segmented bar above the result pager. Draws only. |
| `ScanResultItem` | Parcelable result (`result`, `previewPath`). |
| `ScanLog` | Debug-only logging (`QrScan`, `QrScanFrame`). |

## `features/scanner/result/`
| Class | Job |
|---|---|
| `ScanResultsViewModel` | Pages (`ResultPage`) and current index for the pager, from `SavedStateHandle`. |
| `ScanResultViewModel` | Per-page UI state (text, type, preview) and `OpenUrl`/`Search` events. |
| `UrlResultFragment`, `TextResultFragment` | Views for link and text codes. |
| `WifiResultFragment` | View for Wi-Fi codes: permission launcher, save-dialog launcher, Wi-Fi state receiver, in-app toasts. |
| `WifiResultViewModel` | Wi-Fi button decisions, `WifiUiState`, `WifiEvent`. |
| `WifiGateway`, `DefaultWifiGateway` | Platform access for the Wi-Fi ViewModel (SDK level, permission, `WifiUtil` calls). |

## `features/generator/`
| Class | Job |
|---|---|
| `QRGeneratorActivity` | Input, ZXing encoding, image file, share intent, banner ad. |

## `utils/`
| Class | Job |
|---|---|
| `QrCodeUtils`, `QrCodeType`, `WifiSecurityType` | Detect Wi-Fi/URL/text, parse `WIFI:` payloads, open URL, web search. |
| `WifiUtil` (343), `WifiConnectResult` | All `WifiManager`/`ConnectivityManager` work, per API level. Holds the one app-scoped `activeCallback`. |
| `ScannerBitmapUtils` | Preview crops, bounds and crop area from decode results (camera frames and pictures). |
| `BitmapUtils` | Older copy of crop/decode helpers; no callers (backlog B9). |
| `TempPreviewFileUtils` | Preview files in the cache dir (`preview_<uuid>.jpg`). |
| `ToastHost`, `ToastView`, `ToastUtil` (`showSuccessToast`...) | Queued in-app toasts. |
| `PermissionUtil` | Old permission helper; no callers (backlog B9). Use `Context.hasPermission` from `extensions`. |

## `extensions/`
`StringExtensions` (`isLink`, `toWebUri`), `BitmapExtensions` (`Uri.decodeBitmap`, `Bitmap.rotate`), `NumberExtensions` (`dpToPx`), `PermissionExtensions` (`hasPermission`), `android/ScrollViewEx` (`scrollToBottom`).

## `:barcodescanner` (`barcodescanner/src/main/java/me/dm7/barcodescanner/`)
| Class | Job |
|---|---|
| `core/CameraView` | CameraX preview + analysis use cases (own executor), flash, aspect ratio, framing rect mapping. |
| `core/CameraFrame` | One analysis frame: `sharpness(rect)`, `toNv21()`, upright width/height. |
| `core/Nv21Rotation` | Tiled NV21 rotation. |
| `core/ViewFinderView` | Viewfinder mask, border, laser, framing rect. |
| `core/DisplayUtils` | Screen orientation helper. |
| `zxing/BarcodeDecoder` | ML Kit (live + pictures) and ZXing (pictures) decoding to ZXing `Result`s; scan-area filter. |
