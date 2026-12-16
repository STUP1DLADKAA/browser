# Orbit implementation status

This document describes the implementation currently on `main`. Orbit is a native Kotlin / Jetpack Compose browser using Android System WebView. A successful CI build verifies compilation and APK packaging, but it does not replace real-device, accessibility, privacy or site-compatibility testing.

## Current browser experience

- Chrome-style top browser chrome with an opaque Material 3 omnibox, security/domain indicator, loading progress, back/reload controls, live square tab counter and overflow menu.
- Scroll-linked toolbar compaction and expansion; page progress is displayed directly above the omnibox.
- Full-screen search surface with focus, clear and Android speech-recognition input.
- Brave Search is the default provider for plain-text omnibox and new-tab searches: `https://search.brave.com/search?q=...`.
- Brave Search is allowed through the request blocker, including subdomains, so its own search and AI-answer resources are not filtered by the browser's domain lists. Brave controls whether an AI answer is available for a particular query; Orbit does not synthesize or guarantee AI answers.
- New Tab Page with Brave search, a three-column quick-access shortcut grid and shortcut creation.
- Material You theme support: System, Light, Dark and Dynamic. Dynamic wallpaper colors are used on Android 12+; older versions use a blue-toned Material 3 fallback.
- Opaque tonal Material 3 surfaces and crisp outlines. No translucent/frosted-glass blur treatment is used.
- Shared spring motion for chrome sizing, page transitions, search overlay and tab cards; tab cards scale on press and can be swiped horizontally to close.
- Compact Settings sheet split into General, Privacy and Appearance categories. Ad/tracker blocking, Brave Search information, theme, gesture, popup, text-size, toolbar and clear-data controls are grouped by category.
- Clear browsing data removes cookies, WebStorage, cached files, form data and history while retaining bookmarks and open tabs.
- Voice search uses Android's available speech-recognition activity. Availability and language support depend on the device's installed recognition provider.

## Preserved browser functionality

- WebView navigation, Google Drive / Translate service shortcuts, downloads, find-in-page, sharing and desktop user-agent request.
- Persistent bookmarks, reading list, history, tab metadata, tab pinning and recently closed tab restoration.
- Searchable tab overview with grid/list views, thumbnails, pin controls and close actions.
- Normal, private-labelled and safe-labelled tab types; private tab URLs are excluded from persisted history.
- EasyList, EasyPrivacy and StevenBlack hosts-list downloads, daily refresh and cached network-domain filtering.
- Generic and YouTube-specific cosmetic selectors are injected as best-effort page CSS.
- Popup window creation control, Safe Browsing where supported, text zoom, fullscreen state, gesture navigation and configurable toolbar rows.
- In-app update flow to GitHub Releases and Android package installer handoff.

## Known limitations and testing notes

- Android System WebView is not the full Chrome browser engine distribution. Chrome extensions and full desktop browser extension APIs are not supported.
- Brave Search AI answers are supplied by Brave's website and can vary by query, region, account and rollout. Orbit only preserves the site runtime (JavaScript, DOM storage, cookies and its own-domain allowlist).
- Network filtering is domain-based and does not provide full Brave Shields / uBlock Origin parity. It cannot reliably remove every first-party ad, YouTube in-stream ad, cosmetic overlay, scriptlet or sponsored result.
- The private-labelled tab is not a separately isolated WebView profile. Cookies and WebStorage are shared with normal tabs; do not treat it as a hardened private-browsing environment.
- The safe-labelled tab is not a separate hardened profile or content-safety guarantee.
- Tab restore persists URL/title/group metadata, not renderer state, form state or scroll position.
- Voice recognition requires an installed Android speech-recognition provider. It may be unavailable offline or on some devices.
- Dynamic colors require Android 12+; older Android versions use the bundled fallback palette.
- Motion is spring-driven and avoids live WebView blur, but actual 60–120 fps performance depends on the device, WebView provider, page complexity and display refresh rate.
- Clear browsing data is asynchronous for cookie removal; the UI confirms the action locally, while Android/WebView completes deletion.
- Verify navigation, search suggestions, AI answer rendering, login/session persistence, cookie behavior, ad-blocker allowlisting, downloads, back handling, tab swipes and settings on physical devices including low-memory hardware.

## Build and release

- `.github/workflows/build-apk.yml` builds `app-debug.apk` on every push to `main` and uploads it as a 30-day GitHub Actions artifact.
- `.github/workflows/android.yml` builds and verifies a signed release APK, then publishes it as a GitHub Release asset.
- The release workflow caches the generated signing identity between builds. If the signing cache is lost, the release key can change and Android will reject an in-place update over an APK signed with the previous key. Keep the cache intact or configure a permanent signing key through repository secrets before distributing upgrades broadly.
