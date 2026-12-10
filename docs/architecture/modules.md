# Module catalog

One line per class. Update this file when a class is added, moved, renamed or removed. Paths under `app/src/main/java/com/vn/qrscanner/` unless noted. Sizes are line counts at the time of writing.

## `features/scanner/`
| Class | Job |
|---|---|
| `ScanActivity` (321) | Launcher/camera screen: permission, CameraX binding, flash/switch/gallery/create buttons, zoom + tap-to-focus, accelerometer registration, edge-to-edge insets, saves previews, hands results to `ScanResultActivity`. |
| `ScanViewModel` (~270) | Threads, blur gate, NV21 copies, decode/collect jobs, gallery decode, publishing `ScanResultState` (`Success(items)` / `GalleryError`). Takes a `CodeDecoder`, a clock and a dispatcher (defaults: ML Kit, `elapsedRealtime`, `Dispatchers.Default`). |
| `ScanPhaseMachine` | Pure: scan phases (`ScanPhase`), `FrameAction` per frame (decode/store/skip), sessions, decode/store intervals, stored frames, pause/resume/picture flags, stability (owns the `MotionStabilityDetector`). |
| `CodeDecoder`, `MlKitCodeDecoder` | Decoding seam of `ScanViewModel` (camera frame / picture); the app uses ML Kit via `BarcodeDecoder`, unit tests a ZXing fake. |
| `MotionStabilityDetector` | Pure: decides from accelerometer samples whether the phone is still (hysteresis, smoothing). |
| `ScanCleaner` | Pure: drops invalid codes, removes duplicates. Same file: `ScannedItem` (raw code + preview + format + location) and `ScanCollector` (thread-safe gathering, best preview per text, max 20). |
| `BarcodeValidator` | Pure: length/charset/check-digit rules for 1D barcode formats. |
| `ScanResultActivity` | Pager host for results + banner ad. |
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
| `QRGeneratorActivity` | Draws the generator state, keyboard, scroll, share intent, banner ad. |
| `QrGeneratorViewModel` | Generate decisions (empty, same text, too long), `GeneratorUiState` (latest image), `GeneratorEvent`. |
| `QrImageRenderer` | Text -> QR bitmap (ZXing), UTF-8 for non-Latin-1 text. |
| `QrShareFile` | The shared JPEG in the app's files and its `FileProvider` URI. |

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
| `core/CameraFrame` | One analysis frame: `sharpness(rect)`, `toNv21()`, upright width/height. Built from a `FrameImage`. |
| `core/FrameImage`, `FramePlane` | YUV_420_888 planes + rotation that `CameraFrame` reads; `ImageProxy.toFrameImage()` for the camera, tests build them from generated pictures. |
| `core/Nv21Rotation` | Tiled NV21 rotation. |
| `core/ViewFinderView` | Viewfinder mask, border, laser, framing rect. |
| `core/DisplayUtils` | Screen orientation helper. |
| `zxing/BarcodeDecoder` | ML Kit (live + pictures) and ZXing (pictures) decoding to ZXing `Result`s; scan-area filter. |

## `:testimages` (`testimages/src/main/java/com/vn/qrscanner/testimages/`, test-only, never shipped)
Used as `testImplementation` and `androidTestImplementation` by `:app` and `:barcodescanner`.
| Class | Job |
|---|---|
| `TestCode` | Content + format -> ZXing `BitMatrix` (QR, EAN-13, Code 128, Data Matrix...). |
| `TestScene` | Upright grey picture: place codes (`Box` per code), noise, blur, invert. `FRAME_WIDTH/HEIGHT` = 960x1280. |
| `YuvFrames` | Scene -> camera-like `FrameImage`/`CameraFrame` (sensor rotation, row padding, interleaved chroma) or plain NV21. |
| `ZxingReader` | Every code in an NV21 frame with ZXing on the JVM (stands in for ML Kit in unit tests). |
| `SceneBitmaps` (`toBitmap`) | Scene -> ARGB bitmap (gallery pictures). |
