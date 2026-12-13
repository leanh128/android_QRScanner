# Results: solution

How it works now. Skill: `.claude/skills/result-screens/SKILL.md`. Decision record: `docs/architecture/decisions/0002-wifi-connect-by-api-level.md`.

## Classes
| Class | Job |
|---|---|
| `ScanResultActivity` | Toolbar, `AdView`, `ViewPager2` (`ResultPagerAdapter`: one fragment per `QrCodeType`), `PageIndicatorView` (custom view: pill label + one bar segment per page, driven by `ScanResultsViewModel.currentIndex`). `showResultActivity(context, items)` is the entry point (Parcelable list in the intent). |
| `ScanResultsViewModel` | Pages (`ResultPage(item, type)`) from `SavedStateHandle` extras; current index; list of preview paths. |
| `ScanResultItem` | Parcelable (`result` text, `previewPath` cache file). |
| `UrlResultFragment`, `TextResultFragment`, `WifiResultFragment` | One layout/binding each; collect state and events with `repeatOnLifecycle(STARTED)`. |
| `ScanResultViewModel` | Per page for URL/text (and the shared header of Wi-Fi): `ScanResultUiState(result, type, preview)` (preview bitmap decoded from the cache path on IO), events `OpenUrl`, `Search`. |
| `WifiResultViewModel` + `WifiGateway` | Wi-Fi decisions and events (`RequestPermission`, `OpenWifiSettings`, `LaunchSaveDialog`, `ShowResult`, `PermissionDenied`); `DefaultWifiGateway` wraps `WifiUtil`. |
| `WifiUtil` | `WifiManager`/`ConnectivityManager` work: enabled check, settings panel, validation, API 30+ save intent + result parsing, API 29 `WifiNetworkSpecifier` request, API 28 legacy add/enable and wait. Results are `WifiConnectResult` (`Success`, `Failed`, `InvalidConfig`, `UnsupportedSecurity`, `Saved`, `Cancelled`). |
| `QrCodeUtils` | `detect(text)` -> `QrCodeType` (`Wifi`, `Url`, `Text`); Wi-Fi parser (escaped separators, quoted values, security type, hidden flag); `openUrl`, `searchWeb`. `String.isLink()` in `extensions`. |
| `ToastHost`, `ToastView`, `showSuccessToast`... | Queued toast bubbles on the activity's content root (one host per root, queue capped at 3, 2 s each). |
| `TempPreviewFileUtils` | Preview crops in `cache/scan_previews`: saved by `ScanActivity`, all other files cleared by the result screen. |

## Flow
`ScanActivity` -> `ScanResultActivity.showResultActivity(items)` -> `ScanResultsViewModel.pages` -> fragment per type. Fragment click -> its ViewModel (`onActionClick`) -> event -> fragment performs it (open browser, ask permission, launch save dialog, show toast).

## Wi-Fi decision (`WifiResultViewModel.onActionClick`)
Ignore while connecting; refresh Wi-Fi state; Wi-Fi off -> `OpenWifiSettings`; API >= 30 -> `connect()`; permission held -> `connect()`; else `RequestPermission` (`gateway.requiredPermission`: fine location below API 33, `NEARBY_WIFI_DEVICES` from 33; in practice only reached on API 28-29 because 30+ returns earlier).
`connect()`: validate (`InvalidConfig`/`UnsupportedSecurity` event) -> API 30+: `LaunchSaveDialog`; else in-app connect with `connecting = true`. The fragment registers a `WIFI_STATE_CHANGED` receiver only between `onStart` and `onStop`.

## Tests
`ScanResultsViewModelTest`, `ScanResultViewModelTest`, `WifiResultViewModelTest` (fake gateway, API branches), `WifiUtilTest` (validation, result parsing), `QrCodeUtilsTest`, `StringExtensionsTest`, `ToastHostTest`. Connect paths in `WifiUtil` and the fragments are checked on devices.

## Why it is built this way
- Fragments per type with their own ViewModels: adding a type does not touch the others; the Wi-Fi flow stays testable behind `WifiGateway`.
- Data via intent extras + `SavedStateHandle` and previews as file paths: the screen restores after process death without large bundles.
- One-shot events through a `Channel` (not state) so a rotation does not re-open a link or re-ask a permission.
- API 30+ uses the system save dialog: no location permission and no background connection handling in the app.
