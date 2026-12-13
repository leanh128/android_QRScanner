# Build and release: solution

Skill: `.claude/skills/build-release/SKILL.md`.

## Build setup
- Root `build.gradle.kts`: AGP 9.2.1 (application + library), Kotlin 2.2.10, parcelize plugin. `settings.gradle.kts` includes `:app` and `:barcodescanner`; repositories Google + Maven Central only (`FAIL_ON_PROJECT_REPOS`).
- Versions of libraries: `gradle/libs.versions.toml` (CameraX, ML Kit barcode scanning, ZXing core, Play Services Ads, Material, lifecycle, coroutines, Robolectric, JUnit).
- `app/build.gradle.kts`: View Binding, `buildConfig`, `resValues`; Java 21 source/target (so **Gradle must run on JDK 21**: JDK 17 fails with `invalid source release: 21`); versionCode 11 / versionName "3.1" (the last released build; the multiple-scan work is not versioned yet); `unitTests.isIncludeAndroidResources = true` for Robolectric.
- Release: `isMinifyEnabled = false` (no R8). Signing is done outside Gradle files (Android Studio signed-bundle wizard); built outputs land in `app/release/` (git-ignored).
- `app/google-services.json` is committed.

## Commands
See CLAUDE.md. Verified with `JAVA_HOME` set to a JDK 21: `gradlew testDebugUnitTest :app:assembleDebug` succeed (58 tests, 0 failures); `gradlew :app:lintDebug` passes with 0 errors and 48 warnings (backlog B13).

## Store assets
`store/source/generate_store_assets.py` (Pillow + numpy + qrcode; Segoe UI on Windows, Helvetica Neue on macOS) draws the icon (via `generate_app_icon.py`), feature graphic and five mock phone screenshots (scan, multi-scan with code boxes, open link with the page indicator, Wi-Fi, generate with Share) on the icon's pink-to-blue gradient, using the app's current theme (blue toolbars, black camera bars). The mock screens are hand-drawn copies of the layouts: update them when a screen changes into `store/icon`, `store/feature_graphic`, `store/screenshots/phone`.

## Why it is built this way
- Version catalog + two small modules keep dependency upgrades one-file changes.
- No signing config in the repo so a clone can never leak or accidentally use the production key.
