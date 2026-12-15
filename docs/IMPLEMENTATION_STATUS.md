# Kite implementation status

This file tracks what is implemented in the repository rather than what is merely planned.

## Implemented in the current prototype

- Minimal address/search field and homepage.
- User-created, persistent website shortcuts; shortcut row scrolls horizontally.
- Persistent bookmarks.
- Persistent reading list with remove/open actions.
- Persistent recent navigation list (last 100 unique URLs).
- Light and dark appearance toggle.
- Card-style tab list (existing tab sheet).
- Horizontal swipe on the bottom navigation bar switches between open tabs.
- Long-pressing the tab control opens a new tab.
- Existing WebView Safe Browsing toggle when supported.
- Existing back/forward/reload/share navigation and spring page transitions.

## Not yet implemented

The rest of `docs/PRODUCT_SPEC.md` remains planned. In particular, do not interpret this prototype as already supporting:
- Real private/safe profile isolation, app lock, or locked single-tab mode.
- Persistent session restore, closed-tab undo, tab groups, tab stacks, domain grouping, or multi-window.
- Configurable gesture mappings/zones/sensitivity or close-and-create swipe.
- Configurable toolbars, full Control Center, side panel, notes, scrapbook, or automatic page snip updates.
- Download manager/file manager, media playlists/background playback.
- Request-filter ad/tracker blocking, cosmetic filtering, or per-site privacy controls.
- User scripts or Chrome/Firefox/Edge extension compatibility.
- Fullscreen/landscape customization, gaming tools, or UI sound settings.

## Engine constraints

Kite currently embeds Android System WebView. It is a web-content component, not a complete browser distribution. WebView popup/window management, downloads, renderer lifecycle, storage, and privacy behavior must be implemented by the app and vary by WebView provider. Extension parity and robust independent browser profiles are not supplied by WebView as a simple switch. See the official [Android WebView guide](https://developer.android.com/develop/ui/views/layout/webapps/webview) and [WebView management guide](https://developer.android.com/develop/ui/views/layout/webapps/managing-webview).

## Verification

A feature is considered complete only after its UI and behavior are implemented, tested, and included in a successful release build. The current additions have been pushed to `main`; check GitHub Actions before distributing an APK.
