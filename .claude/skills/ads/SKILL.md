---
name: ads
description: Add or change QR Scanner's AdMob banners (result screen, generator screen), ad unit IDs, debug vs release units, placement and testing. Use for anything about ads, ad IDs, banner space, or AdMob initialisation.
---

# Ads

Feature docs (read first, update after: skill `feature-docs`): `docs/features/ads/`.

Banner ads only, on two screens: `ScanResultActivity` (`LARGE_BANNER`, bottom of `activity_scan_result.xml`) and `QRGeneratorActivity` (`FULL_BANNER`, `activity_qr_generator.xml`).
**No ads on the camera screen, no interstitials, no rewarded ads, no ads inside the pager fragments** (the banner sits under the `ViewPager2` in the activity).

## Where things are
- `App.onCreate`: `MobileAds.initialize(this)`.
- Ad unit: string resource `RESULT_BANNER_ADS_UNIT`, defined per build type in `app/build.gradle.kts` via `resValue` (`debug` = Google's public test banner unit, `release` = the production unit). Layouts reference `@string/RESULT_BANNER_ADS_UNIT`.
- AdMob **app** ID: `com.google.android.gms.ads.APPLICATION_ID` meta-data in `AndroidManifest.xml`.
- Loading: `binding.adView.loadAd(AdRequest.Builder().build())` in each activity's `onCreate`.
- SDK: `play-services-ads` (version in `gradle/libs.versions.toml`).

## Rules
1. Debug builds always show Google's test units; never click a real ad while testing. Do not copy production IDs into debug config, docs, commits messages, or logs.
2. Production IDs live only in `app/build.gradle.kts` (release block) and the manifest app ID. Changing them is the user's call.
3. Keep >= 12 dp between the banner and any tappable control; never overlap or imitate a button/ad; no "ad here" placeholder.
4. Do not request ads before `MobileAds.initialize`; do not reload on every rotation if it can be avoided (view model/lifecycle owned).
5. Pause/resume/destroy: the `AdView`s do not forward lifecycle callbacks today; if you keep one alive across lifecycle or move it into a fragment, forward `pause()/resume()/destroy()`.
6. **User consent (EU/UK UMP) is not implemented in the app today.** Do not claim it is. Adding it is backlog work (`docs/plans/backlog.md`) and needs the user's decision on the wording and the Play data-safety form.
7. Privacy rule 6 in CLAUDE.md still applies: scanned or generated content is never passed to the ads SDK (no keywords, no content URL).
8. Store listing/screenshots must not show real ads (`store/source/generate_store_assets.py` draws its own mock screens).

## Verify
```
gradlew :app:installDebug        # result screen and generator show the "Test Ad" banner; camera screen shows none
gradlew :app:testDebugUnitTest   # nothing ad-specific is unit tested
```
Before a release: confirm the release build type still has the production unit and the debug one still has the test unit (read `app/build.gradle.kts`, do not print the IDs in chat unless asked).
