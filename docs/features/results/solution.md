# Results: solution

How it works now. Skill: `.claude/skills/result-screens/SKILL.md`.

## Classes
| Class | Job |
|---|---|
| `ScanResultActivity` | The whole screen: view binding, ad load, reads the item, shows text and preview, chooses and performs the action. `showResultActivity(context, item)` is the entry point. |
| `ScanResultItem` (same file) | Parcelable: `result` text and `previewPath` (cache file or null). Passed in the intent extra `scan.result`. |
| `String.isLink()`, `String.toWebUri()` (`extensions/StringExtensions.kt`) | Link detection (`Patterns.WEB_URL`) and `https://` completion. |
| `TempPreviewFileUtils` | Single preview file in `cache/scan_previews`: `saveBitmapToCache` (clears the folder first), `clearCache(context, exceptPath)` (called by the result screen to delete everything but its own file). |

## Flow
`ScanActivity.handleScanResult` -> `ScanResultItem(text, previewPath)` -> `ScanResultActivity.onCreate`: `adView.loadAd`, read extra (`IntentCompat.getParcelableExtra`), `clearCache(keep own preview)`, `tvResult.text`, `ivPreview` (decoded with `BitmapFactory.decodeFile` on the main thread), button text (`button_open_link` or `android.R.string.search_go`), click -> `handleResultAction`:
link -> `ACTION_VIEW` with `toWebUri()`; text -> `ACTION_WEB_SEARCH` with `SearchManager.QUERY`.

## Tests
`StringExtensionsTest` covers `isLink` and `toWebUri`. The activity is checked on a device.

## Why it is built this way
- The item is a small Parcelable with a file path, not a Bitmap, so the intent stays small and the screen restores after rotation.
- The system search label is used so the button text follows the device language without a new string.
