# Platform and store requirements

Facts about the app as it is, and what to re-check before a release. Store policies change: confirm dates and wording in Play Console / Android developer docs, do not trust this file for deadlines.

## Targets
| Item | Value |
|---|---|
| Package | `com.vn.qrscanner` (live Play listing, do not change) |
| Version | versionCode 11, versionName 3.1 (the released build) |
| minSdk / targetSdk / compileSdk | 28 / 37 / 37 |
| Java / Kotlin / AGP | 21 / 2.2.10 / 9.2.1 |
| Orientation | `ScanActivity` portrait; other screens follow the device |
| Edge-to-edge | on for the scan screen; new screens must handle insets |

## Permissions (manifest) and why
| Permission | Used for |
|---|---|
| `CAMERA` (runtime) | Scanning. Camera hardware is `required="false"` (gallery scan and generator still work). |
The internet permission and network state come in through the ads SDK / ML Kit manifests. A new permission needs the user's OK and an update of this table and the Data safety form.

## Ads and data
- AdMob banners on result and generator screens (`docs/features/ads/`). The SDK collects device/advertising data: the Play **Data safety** form and privacy policy must say so.
- The app itself collects nothing from scanned or generated content and sends it nowhere.
- EU/UK consent (UMP) is not implemented (backlog B7).
- `app/google-services.json` is present (Google services config).
- ML Kit barcode scanning (bundled/unbundled model through Play Services) runs on device.

## Before every release re-check
Play target-API deadline, Data safety vs. SDKs and permissions, 16 KB page-size compatibility of native libraries (ML Kit, CameraX), photo/media permission policy (gallery uses the system picker `GetContent`, no storage permission), app signing, content rating, listing assets in `store/`.
