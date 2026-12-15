# SafariFlow

A Safari-inspired Android browser prototype built with Kotlin, Jetpack Compose and Android System WebView (Chromium-based).

## Current features
- Web navigation and Google search fallback
- Address bar, reload, back and forward
- Multiple in-memory tabs
- Local bookmarks and share action
- Start page shortcuts
- Safe Browsing enabled when supported
- Spring-based page transitions and animated address-bar sizing
- Automatic signed release APK on every commit pushed to `main`

## Get the APK
Open the repository's **Releases** page and download `app-release.apk` from the latest build. Releases contain the APK directly; no source ZIP or Actions artifact is published.

## Important signing note
For this test setup, CI creates a temporary signing key for each run. Every APK is signed and installable, but Android treats each build as a different signing identity. To update over an existing installation, configure stable GitHub Actions secrets `RELEASE_STORE_PASSWORD` and `RELEASE_KEY_PASSWORD` and store a persistent keystore securely in CI before distributing builds long-term.

## Build locally
Requirements: JDK 17, Android SDK Platform 35 and Gradle 8.11.1.

```bash
gradle :app:assembleDebug
```

## Engine and scope
This prototype uses Android System WebView, a Chromium-based engine supplied and updated by the Android device. It is not a separately packaged Chromium build. History, private browsing, downloads manager, site permissions UI, content blocking, password management, sync and production security review remain future work.
