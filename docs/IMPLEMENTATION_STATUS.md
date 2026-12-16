# Orbit implementation status

This is a prototype implementation of the product specification. It is not yet a release-verified, production browser. The status below describes the code currently present on main.

## Working implementation in this prototype

- Android WebView navigation, address/search bar, reload, back/forward and sharing.
- Fixed search provider for web queries; users cannot switch providers in the app.
- Minimalist Orbit start page with a prominent Google search field, horizontal favourite-site shortcuts and no advertising/news feed.
- Opening HTTP/HTTPS links shared from other apps.
- Persistent bookmarks, reading list and recent URL history.
- Persistent tab URL/title/group metadata and restore-on-launch.
- Full-screen Chrome-inspired tab overview with searchable two-column cards, captured page thumbnails, grid/list toggle, close and pin controls, pinned-first ordering, persistence and recently closed tab restoration.
- Basic tab categories: normal, private-labelled and safe-labelled; private URLs are excluded from saved history.
- Tab group labels and basic domain-based close-all action.
- Long-press tab control to open a tab; swipe on the bottom bar switches tabs and swipe-up closes the active tab then opens a new one.
- Configurable gesture enablement and sensitivity.
- Light/dark theme applied to the Android activity, Compose surfaces, system bars, dialogs and WebView color-scheme preference; algorithmic WebView darkening is enabled where supported.
- Refined adaptive Orbit launcher icon with an original faceted kite mark and deep navy app-icon background (Android 8.0+).
- Orbit's floating bottom navigation: separate raised address/search pill and independent back, tab and menu controls, without a continuous container behind them; forward navigation remains available in the overflow menu.
- Minimalist start page with centered Orbit identity, one search field and compact shortcut icons.
- Spring-based tab-card layout transitions and subtle animated toolbar action feedback.
- Spatial spring transitions between active tab IDs, alongside the existing searchable card/grid tab overview.
- Lightweight Safari-inspired glass treatment for the address/search capsule, start-page search surface and tab cards, with shared light/dark visual tokens and reusable spring specifications. The effect uses translucent gradients and edge highlights rather than real-time blur over WebView content.
- WebView scroll-linked browser chrome: downward page scrolling compacts the floating navigation controls; upward scrolling restores their expanded sizing. Address focus and page-load progress use interruptible spring animation.
- Transparent edge-to-edge status/navigation bars with safe-drawing and IME insets applied to browser content.
- Pinned tabs: pin/unpin in the tab switcher, pinned-first ordering, persistence across relaunch, and preservation during bulk close of unpinned tabs.
- EasyList, EasyPrivacy and StevenBlack hosts-list downloads with daily refresh and cached network-domain blocking in WebView. Generic and YouTube-specific cosmetic selectors are also hidden with injected page CSS. This does not reliably block YouTube in-stream/server-inserted ads and is not full ABP syntax, scriptlet or Brave Shields parity.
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
- The app is branded Orbit, uses the user-supplied red-and-white Orbit mark, and applies safe-drawing and keyboard insets plus compact navigation sizing for narrow phone screens.
- Requests the device's highest supported display mode for smoother UI; actual refresh rate remains controlled by Android and the display.
- In-app update path that opens the private GitHub Releases page, forwards the signed-in WebView session cookie to APK downloads, records the APK download and hands it to Android's package installer. Users must be signed in to GitHub in Orbit to download from this private repository.
- Google service entry points for Gemini, Gmail, Drive and Translate; these open their web apps in tabs and do not imply private Google API or Gemini model integration.

## Not implemented / requires a different architecture or additional work

- Secure app lock, PIN/biometric gate, single-tab wipe-on-exit and cryptographically isolated private/safe profiles.
- True tab stacks, color-coded group management, website auto-grouping, sidebar/grid/landscape tab layouts and Android multi-window workflows.
- Fully customizable gesture action maps, gesture zones and conflict arbitration with web-page scrolling.
- Customizable menu ordering, priority-based settings, full toolbar editor and arbitrary address-bar item placement.
- Notes editor attached to a page/snippet, robust scrapbook capture, page snipping with automatic refresh.
- Full Brave Shields parity, full Adblock Plus/uBlock filter syntax, cosmetic/overlay filtering, scriptlets, GDPR controls and arbitrary page element hiding.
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

Only treat a build as usable after the latest GitHub Actions release workflow succeeds and the generated APK is verified. A successful source commit alone is not a successful build. The workflow caches and refreshes its generated signing identity between builds; cache loss can reset that identity. The earlier 0.4.0 prototype was signed with a per-run key, so users upgrading from it must uninstall that prototype once before installing 0.5.0. Subsequent updates should install in place while the signing cache remains available.
