# Orbit Browser

A minimal, gesture-first Android browser built with Kotlin, Jetpack Compose, and Android System WebView.

Orbit focuses on a quiet new-tab screen, a compact browser menu, scroll-away browser chrome, Material 3 customization, and a native Brave `adblock-rust` filtering engine.

## Current features

- Minimal new-tab screen with one central search trigger and a customizable pinned-site grid.
- Brave Search by default, with DuckDuckGo, Startpage, and custom search URL options.
- Full-screen search and URL entry, including Android speech-recognition input.
- Top or bottom browser chrome that translates completely off-screen while scrolling down and returns while scrolling up.
- Compact overflow menu with navigation, sharing, new/private tab, pin current site, desktop mode, Shields toggle, and settings.
- Opaque Material 3 surfaces, Dynamic Color, Light, Dark, Pure AMOLED Black, and accent presets.
- Layout controls for search-button size, pinned-site columns and tile shape, and page text scale.
- Multi-tab overview, tab pinning, tab search, bookmarks, history, reading list, downloads, find-in-page, and sharing.
- Native ad and tracker filtering via the community Kotlin/JNI wrapper for Brave's `adblock-rust`.
- Bundled EasyList, uBlock Origin core filters, StevenBlack hosts, and Brave scriptlet/redirect resources. Lists refresh from their upstream sources when available.
- Signed APK release and debug APK artifact workflows on every push to `main`.

## Ad-blocking architecture

The browser calls the native engine from WebView's `shouldInterceptRequest` path and uses the engine's page-specific cosmetic resources after navigation. The engine is backed by prebuilt Android JNI libraries supplied by `io.github.mlm-games:adblock`.

Bundled filter data lives in `app/src/main/assets/adblock/`. The app copies the bundled lists into private storage on first launch, then refreshes EasyList, EasyPrivacy, uBlock filters, and the hosts list approximately once per day.

This is not a guarantee that every advertisement will be removed. YouTube and other first-party video advertising can change independently of filter lists; cosmetic and scriptlet injection is best-effort and may not defeat server-side or in-stream ad delivery.

## Build locally

Requirements:

- JDK 17
- Android SDK Platform 37 (Android 17 preview)
- Android Gradle Plugin 9.1.1
- Gradle 9.3.1

Then run:

```bash
gradle :app:assembleDebug
```

The native ad-blocker AAR already includes prebuilt JNI libraries for common Android ABIs; the app does not compile Rust during its normal Gradle build.

## GitHub Actions

- `.github/workflows/release-apk.yml` builds and verifies a signed release APK, uploads a workflow artifact, and publishes a versioned GitHub Release for each push to `main`.
- `.github/workflows/build-apk.yml` builds a debug APK and uploads it as a 30-day Actions artifact.

The release workflow can use these repository secrets for a permanent signing identity:

- `ANDROID_KEYSTORE_BASE64`
- `ANDROID_KEYSTORE_PASSWORD`
- `ANDROID_KEY_ALIAS`
- `ANDROID_KEY_PASSWORD`

If those secrets are absent, CI generates a keystore and stores it in the GitHub Actions cache. Caches are best-effort and can expire after inactivity; configure the secrets before relying on long-term in-place APK upgrades.

## Important limitations

- Orbit uses the Android System WebView installed on the device. It is not a separate Chromium fork and does not support Chrome desktop extensions.
- Brave Search AI answers are provided by Brave's own service and are not guaranteed for every query or region.
- YouTube ad blocking is best-effort; no WebView filter engine can promise removal of every in-stream or server-side ad.
- The private-labelled tab does not yet use a separate isolated cookie/WebStorage profile.
- Search overlay and tab switcher use standard full-screen Compose dialogs; exact-coordinate shared-bounds morphing and finger-velocity-matched tab-card dismissal are not yet implemented.
- Pinned tiles currently use site initials rather than live favicons; long-press actions support edit, move up/down, and remove.

See [docs/IMPLEMENTATION_STATUS.md](docs/IMPLEMENTATION_STATUS.md) for implementation details and verification status.
