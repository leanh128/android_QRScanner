# Features

The docs of the app, one folder per feature. They describe the current state only (git has the history). Each folder has two files:

| File | Holds |
|---|---|
| `requirements.md` | What the feature must do **now** |
| `solution.md` | How it works **now**: classes and files, data flow, where the numbers live, how it is tested, and why it is built this way |

Read the folders a job touches **before** starting it; update them to the new current state when it is done (CLAUDE.md rule 9, skill `feature-docs`).

| Feature | Covers | Main code |
|---|---|---|
| [scanning](scanning/requirements.md) | Camera scan with stability and blur gates, several codes at once, gallery scan, validation, duplicates, decoding | `ScanActivity`, `ScanViewModel`, `MotionStabilityDetector`, `ScanCleaner`, `BarcodeDecoder`, `CameraFrame` |
| [results](results/requirements.md) | Result pager, link / Wi-Fi / text pages, Wi-Fi connect per API level, toasts | `ScanResultActivity`, `features/scanner/result/`, `WifiUtil`, `QrCodeUtils` |
| [generator](generator/requirements.md) | Create and share a QR code from text | `QRGeneratorActivity` |
| [ads](ads/requirements.md) | Result and generator banners, test vs production units | `App`, banner layouts, `app/build.gradle.kts` |
| [languages](languages/requirements.md) | English, German, Spanish, French, Japanese | `res/values*/strings.xml` |
| [build-release](build-release/requirements.md) | Gradle setup, versions, signing, store assets | `build.gradle.kts`, `app/build.gradle.kts`, `store/` |

Cross-feature docs stay where they are: [architecture](../architecture/overview.md) (modules, flow, catalog), [platforms](../requirements/platforms.md) (permissions, store rules), [roadmap](../plans/roadmap.md) (what is left of the multiple-scan feature), [backlog](../plans/backlog.md).
