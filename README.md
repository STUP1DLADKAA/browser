# SafariFlow

Safari-inspired Android browser built with Kotlin, Jetpack Compose and Android System WebView (Chromium-based).

## Prototype features
- Real web navigation and Google search fallback
- Address bar, reload, back and forward
- Multiple in-memory tabs
- Local bookmarks
- Share current page
- Start page shortcuts
- Safe Browsing enabled when supported by the installed WebView provider
- GitHub Actions debug APK build

## Build
Requirements: JDK 17, Android SDK Platform 35 and Gradle 8.11.1.

```bash
gradle :app:assembleDebug
```

APK output: `app/build/outputs/apk/debug/app-debug.apk`.

## Limitations
This prototype uses Android System WebView, a Chromium-based provider updated independently by Android. It is not a separately packaged Chromium distribution or a full Safari feature replacement. Tab state is in-memory. Persistent history, robust downloads, permission UI, private browsing, content blocking, password management, sync and production security review remain future work.

The interface is Safari-inspired but uses original app branding and implementation.
