# Kite

A gesture-first Android browser built with Kotlin, Jetpack Compose and Android System WebView.

Kite's design direction is a clean, minimal browser with thumb-first navigation, fast micro-interactions, flexible tab organization and a choice between liquid-glass and classic surfaces.

## Current prototype
- Web navigation with search fallback
- Minimal address bar, reload, back and forward
- Multiple in-memory tabs
- Local bookmarks and share action
- Start-page shortcuts
- Safe Browsing enabled when supported
- Spring-based page transitions and animated address-bar sizing
- Signed release APK built automatically on every push to `main`

## Implemented prototype features
- Persistent custom homepage shortcuts and horizontal shortcut scrolling
- Horizontal tab switching gesture and long-press new-tab action
- Persistent reading list and recent URL history
- Light/dark appearance toggle

See [docs/IMPLEMENTATION_STATUS.md](docs/IMPLEMENTATION_STATUS.md) for the exact implementation boundary. The full product scope is not complete yet.

## Product roadmap
See [docs/PRODUCT_SPEC.md](docs/PRODUCT_SPEC.md) for the feature brief, phased implementation plan and engine constraints.

## Get the APK
Open the repository's **Releases** page and download `app-release.apk` from the latest successful build.

## Signing note
CI currently creates a temporary signing key for each run. Every APK is signed and installable, but Android treats each build as a different signing identity. For long-term distribution and in-place updates, configure a persistent keystore securely through GitHub Actions secrets.

## Build locally
Requirements: JDK 17, Android SDK Platform 35 and Gradle 8.11.1.

```bash
gradle :app:assembleDebug
```

## Engine and scope
Kite currently uses Android System WebView, a Chromium-based engine supplied and updated by the Android device. WebView is not a complete browser engine or a full Chrome build. Advanced extension compatibility, isolated browser profiles, deep content filtering and some media capabilities require architectural work beyond the current prototype.
