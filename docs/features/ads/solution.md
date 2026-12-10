# Ads: solution

Skill: `.claude/skills/ads/SKILL.md`.

## Where it lives
- `App.onCreate` -> `MobileAds.initialize(this)`. Dependency `play-services-ads` (`gradle/libs.versions.toml`).
- Ad unit string `RESULT_BANNER_ADS_UNIT`: `resValue` per build type in `app/build.gradle.kts` (`debug` test unit, `release` production unit; `resValues = true` in `buildFeatures`). Both banner layouts use `@string/RESULT_BANNER_ADS_UNIT`.
- AdMob app ID: manifest meta-data `com.google.android.gms.ads.APPLICATION_ID`.
- `ScanResultActivity.onCreate` and `QRGeneratorActivity.onCreate`: `binding.adView.loadAd(AdRequest.Builder().build())`.
- Layouts: `activity_scan_result.xml` (`LARGE_BANNER`, bottom) and `activity_qr_generator.xml` (`FULL_BANNER`).

## Why it is built this way
- One unit string with per-build-type values keeps real IDs out of debug builds without code branches.
- The scan screen has no ad so the camera view and focus gestures are never disturbed and no ad request happens before the user has a result.
- The `AdView`s are not given lifecycle callbacks (`pause`/`resume`/`destroy`) today (backlog B15); add them if one lives longer than its activity.
