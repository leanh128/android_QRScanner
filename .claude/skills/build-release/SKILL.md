---
name: build-release
description: Build QR Scanner for Android (debug APK, release AAB/APK), version bumps, signing, Google Play store assets, target SDK changes and the pre-release checklist. Use for any build, release, version, signing, store listing, or SDK/AGP upgrade task.
---

# Build and release

Feature docs (read first, update after: skill `feature-docs`): `docs/features/build-release/`. Store/platform rules: `docs/requirements/platforms.md`.

## Facts
- Application id / namespace `com.vn.qrscanner` (do not change: it is the live Play listing). Version is in `app/build.gradle.kts`: `versionCode` (11), `versionName` ("3.1") = the last released build; the multiple-scan work on top of it is not versioned yet. minSdk 28, compileSdk/targetSdk 37, Java 21 source/target, Kotlin and AGP versions in the root `build.gradle.kts`, library versions in `gradle/libs.versions.toml`.
- Build types: `debug` (Google test ad unit) and `release` (production ad unit, `isMinifyEnabled = false`, no R8; proguard file exists but is mostly empty).
- There is **no signing config in the repo**. Release bundles are signed by the user (Android Studio *Build > Generate Signed App Bundle*, their upload keystore, kept outside the repo). Never create, guess, print or commit a keystore or password. `app/release/` (built `.aab/.apk`) and `local.properties` are git-ignored.
- `app/google-services.json` is committed and used by Play Services/ads: do not edit or regenerate it.
- Portrait only for the scanner (`screenOrientation="portrait"` on `ScanActivity`); the other activities follow the device.

## Commands
```
gradlew :app:assembleDebug          # app/build/outputs/apk/debug
gradlew :app:installDebug           # on the connected device/emulator
gradlew :app:bundleRelease          # unsigned/locally signed bundle: for the real upload use the signed-bundle wizard
gradlew :app:lintDebug              # Android lint (not part of the unit tests; run it before a release)
```
Gradle must run on JDK 21 (`JAVA_HOME`; JDK 17 fails with `invalid source release: 21`) and needs `local.properties` (`sdk.dir`).

## Release checklist (only when the user asks for a release)
0. The multiple-scan feature is not releasable until `docs/plans/roadmap.md` is done (definition of done at its end).
1. `gradlew testDebugUnitTest` green and `gradlew :app:lintDebug` without errors; run the checklists in skill `testing` on a phone (single/multiple QR, barcode, gallery, Wi-Fi, link, text, generator share, banners).
2. Bump `versionCode` (+1) and `versionName`; commit as `build: release vX.Y bN`.
3. Re-check `docs/requirements/platforms.md` (target API deadline, Data safety form vs. permissions and ads, 16 KB page size support of native libs from ML Kit/CameraX).
4. Build the signed bundle; inspect with `bundletool`/Android Studio APK Analyzer (package id, versionCode, permissions list matches `docs/requirements/platforms.md`).
5. App and store icon: `python store/source/generate_app_icon.py` redraws the launcher icon (adaptive foreground, legacy mipmaps) and `store/icon/store_icon_512.png` (Pillow + numpy); keep `drawable/app_icon_background.xml` in sync with its gradient. Store assets: `python store/source/generate_store_assets.py` regenerates `store/icon/store_icon_512.png`, `store/feature_graphic/feature_graphic_1024x500.png` and `store/screenshots/phone/*.png` (needs Pillow + numpy + qrcode; Segoe UI or Helvetica Neue fonts; the mock screens are hand-drawn copies of the layouts, so update them when a screen changes; no real ads, no real user data). Look at the PNGs before saying they are fine.
6. Uploading to Play, tagging, or pushing: ask the user first.

## Upgrading SDK/AGP/libraries
One change per commit; run `gradlew testDebugUnitTest :app:assembleDebug :app:lintDebug`; read the AGP/Kotlin/CameraX release notes for behaviour changes (edge-to-edge, permissions, foreground rules);
a `targetSdk` change also needs a device pass on the new API level and an update of `docs/requirements/platforms.md`.

## Problems
- `invalid source release: 21` / `Unsupported class file major version` -> Gradle on the wrong JDK: set `JAVA_HOME` to a JDK 21.
- Gradle wrapper downloading on first run is normal (needs network).
- Manifest merger errors after adding a library: read the merged manifest (`app/build/intermediates/merged_manifests`), fix with `tools:node`/`tools:replace` only if the library's value is wrong for us.
