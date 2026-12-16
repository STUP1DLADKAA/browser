# Orbit implementation status

This document describes the code currently on `main`. Orbit is a Kotlin / Jetpack Compose browser using Android System WebView. CI compilation verifies packaging, not runtime behavior on physical devices.

## Browser UI

- Minimal new-tab screen with a large central search trigger, pinned-site tiles, and only the tab counter and overflow menu in browser chrome.
- Pinned sites support add, edit, remove, and move up/down through long-press actions. Tile columns and shapes are customizable. Tiles currently display site initials, not live favicons.
- Full-screen search/URL entry supports Android speech recognition and routes searches through Brave Search by default. DuckDuckGo, Startpage, and custom URL templates are configurable.
- Brave Search AI answers are displayed by Brave's website when available; Orbit does not create or guarantee them.
- Top or bottom browser chrome is translated by its full measured height when the page scrolls down, and returns when scrolling upward. A 2 dp loading indicator remains at the top edge.
- The overflow menu is anchored to its three-dot trigger and contains Back, Forward, Reload/Stop, Share, New Tab, New Private Tab, Pin Current Site, Desktop Site, Shields toggle with a per-tab blocked-request count, and Settings.
- The search surface and tab overview are full-screen dialogs. They do not yet implement exact-coordinate shared-bounds morphs from their originating controls.
- Tab cards scale on press and can be dismissed with horizontal swipe. Swipe dismissal is threshold-based, not a 1:1 velocity-tracked finger-follow animation.
- Material 3 surfaces are opaque. Appearance options include System, Light, Dark, Dynamic Color, Pure AMOLED Black, and Blue/Violet/Green/Orange accent presets.
- Ergonomic settings include top/bottom toolbar placement, search button size, pinned-site columns and shape, page text scale, gesture sensitivity, and privacy controls.

## Native ad-blocking

- Uses `io.github.mlm-games:adblock:0.1.3`, a community Kotlin/JNI wrapper around Brave's open-source `adblock-rust` engine.
- Network decisions are made from WebView `shouldInterceptRequest`; main-frame requests are classified as documents.
- The app bundles EasyList rules, uBlock Origin core filters, StevenBlack hosts, and Brave adblock resource/scriptlet JSON under `app/src/main/assets/adblock/`.
- On first launch, bundled lists are copied into app-private storage. EasyList, EasyPrivacy, uBlock filters, and the hosts list are then refreshed from upstream URLs when connectivity is available, with a 24-hour refresh interval.
- The native engine supplies page-specific CSS selectors and scriptlet JavaScript. Current injection occurs after navigation/page completion, so it is not equivalent to a true document-start content-script system.
- A parsed hosts-domain fallback remains available if the native library fails to initialize.
- The UI counts requests blocked by the current tab. The count resets when the tab is recreated; it is not a global lifetime statistic.

### Filtering limitations

- YouTube and other first-party video advertising can change independently of filter lists. No promise is made that every in-stream or server-side ad will be removed.
- Cosmetic and scriptlet injection is best-effort and may run after page scripts.
- This is not full Brave Shields or full uBlock Origin browser-extension parity.

## Preserved browser functionality

- WebView navigation, multi-tab state, back/forward, reload/stop, desktop user-agent mode, downloads, find-in-page, share, and fullscreen.
- Persistent bookmarks, history, reading list, tab metadata, tab pinning, and recently closed tab restoration.
- Searchable tab overview with grid/list views and thumbnails.
- Popup-window controls, Safe Browsing where supported, text zoom, and configurable gestures.
- Clear browsing data removes cookies, WebStorage, cached files, form data, and history while retaining bookmarks and open tabs.

## Privacy and platform limitations

- Android System WebView is not a full Chrome distribution and does not support Chrome desktop extensions.
- The private-labelled tab is not an isolated WebView profile; cookies and WebStorage are shared with normal tabs.
- The safe-labelled tab is not a hardened profile or safety guarantee.
- Voice search depends on the device's installed Android speech-recognition provider.
- Dynamic Color requires Android 12+; older Android versions use fallback Material 3 colors.
- Actual frame rate depends on the device, WebView provider, site complexity, and display refresh rate.

## CI and release

- Release workflow: `.github/workflows/release-apk.yml` runs on every push to `main`, assembles a signed APK, verifies its signature, uploads an Actions artifact, and publishes a versioned GitHub Release.
- Debug workflow: `.github/workflows/build-apk.yml` runs on every push to `main` and uploads the debug APK as a 30-day artifact.
- Toolchain: JDK 17, AGP 9.1.1, Gradle 9.3.1, Android API 37 preview, Kotlin 2.2.10.
- Release version codes are set to `1000 + GITHUB_RUN_NUMBER` so they remain above the earlier prototype's version code.
- If signing secrets are not configured, CI generates a keystore and stores it in GitHub Actions cache. GitHub caches are best-effort and may expire after inactivity. Configure a permanent keystore through repository secrets before broad distribution.
- A successful build does not replace device testing for WebView compatibility, login/cookie behavior, media, downloads, ad filtering, tab lifecycle, accessibility, or memory usage.
