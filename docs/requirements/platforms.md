# Platform and store requirements

Facts about the app as it is, and what to re-check before a release. Store policies change: confirm dates and wording in Play Console / Android developer docs, do not trust this file for deadlines.

## Targets
| Item | Value |
|---|---|
| Package | `com.vn.qrscanner` (live Play listing, do not change) |
| Version | versionCode 11, versionName 3.1 = last release; unreleased multiple-scan work on top |
| minSdk / targetSdk / compileSdk | 28 / 37 / 37 |
| Java / Kotlin / AGP | 21 / 2.2.10 / 9.2.1 |
| Orientation | `ScanActivity` portrait; other screens follow the device |
| Edge-to-edge | on for the scan screen; new screens must handle insets |

## Permissions (manifest) and why
| Permission | Used for |
|---|---|
| `CAMERA` (runtime) | Scanning. Camera hardware is `required="false"` (gallery scan and generator still work). |
| `ACCESS_WIFI_STATE`, `CHANGE_WIFI_STATE`, `ACCESS_NETWORK_STATE`, `CHANGE_NETWORK_STATE` | Reading/turning Wi-Fi state and connecting to a scanned network (API 28-29 in-app connect through `WifiManager` and `ConnectivityManager` callbacks). |
| `ACCESS_FINE_LOCATION` (runtime, asked only on API 28-29 when the user taps connect), `ACCESS_COARSE_LOCATION` | Required by the OS to connect to a Wi-Fi network in-app below API 30. Not used for location. Declared for all API levels today; coarse is never requested (backlog B2). |
| `NEARBY_WIFI_DEVICES` (`neverForLocation`) | Declared, but the in-app connect path that would need it runs only below API 30, so it is never requested at runtime today (backlog B2: remove or justify). |
The internet permission comes in through the ads SDK / ML Kit manifests. A new permission needs the user's OK and an update of this table and the Data safety form.
Compared with release v3.1 (camera only), the merged work **adds** the Wi-Fi and location permissions: the Play Data safety form and permission declarations must be reviewed before releasing it.

## Sensors
The accelerometer is read while the scan screen is open (no permission needed). Data stays on device.

## Ads and data
- AdMob banners on result and generator screens (`docs/features/ads/`). The SDK collects device/advertising data: the Play **Data safety** form and privacy policy must say so.
- The app itself collects nothing from scanned or generated content and sends it nowhere.
- EU/UK consent (UMP) is not implemented (backlog B14).
- `app/google-services.json` is present (Google services config).
- ML Kit barcode scanning runs on device.

## Before every release re-check
Play target-API deadline, Data safety vs. SDKs and permissions, 16 KB page-size compatibility of native libraries (ML Kit, CameraX), photo/media permission policy (gallery uses the system picker `GetContent`, no storage permission), app signing, content rating, listing assets and text in `store/`.
