# Orbit implementation status

This is a prototype implementation of the product specification. It is not yet a release-verified, production browser. The status below describes the code currently present on main.

## Working implementation in this prototype

- Android WebView navigation, address/search bar, reload, back/forward and sharing.
- Fixed search provider for web queries; users cannot switch providers in the app.
- Custom homepage speed-dial shortcuts with persistent storage and horizontal scrolling.
- Opening HTTP/HTTPS links shared from other apps.
- Persistent bookmarks, reading list and recent URL history.
- Persistent tab URL/title/group metadata and restore-on-launch.
- Rounded tab switcher cards with pin/unpin, pinned-first ordering, persistence, close actions and recently closed tab restoration.
- Basic tab categories: normal, private-labelled and safe-labelled; private URLs are excluded from saved history.
- Tab group labels and basic domain-based close-all action.
- Long-press tab control to open a tab; swipe on the bottom bar switches tabs and swipe-up closes the active tab then opens a new one.
- Configurable gesture enablement and sensitivity.
- Light/dark theme with synchronized Android system bars.
- Refined adaptive Orbit launcher icon with an original faceted kite mark and deep navy app-icon background (Android 8.0+).
- Orbit's compact bottom navigation: an opaque rounded pill containing back, address/search, reload, tabs and overflow controls; forward navigation remains available in the overflow menu.
- Responsive homepage with a restrained Orbit identity header, pill-shaped search field, horizontally scrolling pill favourites and compact continuation card.
- Spring-based tab-card layout transitions and subtle animated toolbar action feedback.
- Pinned tabs: pin/unpin in the tab switcher, pinned-first ordering, persistence across relaunch, and preservation during bulk close of unpinned tabs.
- Basic request blocking against a small built-in host list; popup window setting.
- Selected-text capture into a persistent scrapbook list.
- DownloadManager handoff to Android Downloads.
- Find-in-page, text zoom, desktop user-agent request and toolbar row preference.
- Settings / quick-control sheet, fullscreen state toggle, shortcut creation and reading list UI.
- WebView Safe Browsing enabled when supported by the installed provider.

## Partial or prototype-only behavior

- “Private” is a UI/session label, not a separately isolated WebView profile. WebView uses a shared cookie/storage profile in this app. Do not use it for sensitive browsing. Private tab URLs are not added to Orbit's history, but site cookies/storage are not independently isolated.
- “Safe” currently uses the WebView Safe Browsing setting where supported; it is not a separate hardened profile or content safety guarantee.
- Ad blocking is a small hard-coded host denylist, not maintained filter lists, cosmetic filtering, GDPR handling or overlay removal.
- Popup blocking controls JavaScript window creation for newly created WebViews; it is not a comprehensive popup/redirect blocker.
- Tab groups are labels on tabs, not nested stacks or two-level tab bars. Pinned tabs are a separate ordering/preservation feature.
- Tab restore persists URL/title metadata, not renderer state, form data or scroll position.
- Downloads are handed to Android DownloadManager; the app does not yet include a dedicated file manager.
- Scrapbook supports saving selected page text; automatic page snipping and live snippet refresh are not implemented.
- Fullscreen hides Orbit's in-app address and toolbar controls; immersive system-bar behavior and landscape-specific layouts still need work.
- Toolbar row setting is persisted, but the full drag-and-drop 17-action toolbar editor is not implemented.
- The interface uses opaque light/dark surfaces, subtle borders and restrained elevation. Liquid Glass/transparency effects were intentionally removed.
- The app is branded Orbit, uses the user-supplied red-and-white Orbit mark, and applies safe-drawing insets plus compact navigation sizing for narrow phone screens.

## Not implemented / requires a different architecture or additional work

- Secure app lock, PIN/biometric gate, single-tab wipe-on-exit and cryptographically isolated private/safe profiles.
- True tab stacks, color-coded group management, website auto-grouping, sidebar/grid/landscape tab layouts and Android multi-window workflows.
- Fully customizable gesture action maps, gesture zones and conflict arbitration with web-page scrolling.
- Customizable menu ordering, priority-based settings, full toolbar editor and arbitrary address-bar item placement.
- Notes editor attached to a page/snippet, robust scrapbook capture, page snipping with automatic refresh.
- Filter-list ad/tracker blocking, GDPR controls, cosmetic/overlay filtering and arbitrary page element hiding.
- Dedicated in-app file manager, background media service, watch-later playlists and universal media controls.
- User-script permission/runtime system and Chrome/Firefox/Edge extension compatibility.
- Gaming mods and UI sound system.

## Engine and privacy constraints

Orbit uses Android System WebView. It is a web-content component rather than a complete browser distribution. WebView exposes request interception, downloads and page find APIs, but the app must implement their lifecycle and UI. Chrome desktop extensions cannot simply be installed into WebView. Strong profile isolation and extension parity need an engine/runtime decision and security testing.

References:
- https://developer.android.com/develop/ui/views/layout/webapps/webview
- https://developer.android.com/reference/android/webkit/WebViewClient
- https://developer.android.com/reference/android/webkit/WebView

## Release verification

Only treat a build as usable after the latest GitHub Actions release workflow succeeds and the generated APK is verified. A successful source commit alone is not a successful build.
