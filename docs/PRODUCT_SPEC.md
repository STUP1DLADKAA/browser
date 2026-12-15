# Kite — Product specification

## Product direction

Kite is a mobile-first, gesture-driven browser. Its defining quality is not a long checklist of settings: it is a fast, calm browsing surface where the most-used actions sit near the thumb, tabs are effortless to manage, and advanced controls stay out of the way until requested.

### Design principles
- Minimal by default; customization is progressively disclosed.
- Thumb-first controls, with bottom navigation and reachable shortcuts.
- Motion communicates state and spatial relationships; it must remain responsive on mid-range devices.
- Liquid-glass and classic/solid themes share the same layout and interaction model.
- Privacy controls must be explicit and honest about what is and is not isolated.
- No decorative toggles for features that do not actually work.

## Feature groups

### 1. Core navigation and homepage
- Minimal address/search field and customizable homepage.
- Bottom-aligned speed-dial shortcuts, created from a domain or current page.
- Scrollable shortcut collections, with search and suggestion controls.
- Bookmark library, reading list and recently closed pages.
- Customizable address-bar items, homepage radius, toolbar density and one-/two-row layouts.

### 2. Gesture system
- Swipe between tabs, open a tab, close a tab, and swipe up to close-and-create.
- Long-press tab navigation to create a tab.
- Configurable gesture actions, gesture zones and sensitivity.
- Undo-close after destructive tab actions.
- Haptic and visual feedback with interruptible spring animations.
- Gesture settings must include conflict handling so page scrolling and browser gestures do not fight each other.

### 3. Tabs and workspaces
- Speed-dial and card/grid tab switchers.
- Normal, private, safe and closed tab collections.
- Tab groups with colors, website-based grouping, stacks and two-level tab navigation.
- Group actions: close group, close all matching-domain tabs, restore recently closed tabs.
- Sidebar and compact one-handed tab switchers.
- Landscape tab strip and configurable fullscreen/landscape modes.
- Multi-window support where Android's activity/window model allows it.

### 4. Toolbar, menus and quick controls
- One-row and two-row toolbars with configurable actions and ordering.
- Unified tab/action menu and priority-based settings.
- Quick Control Center for theme, private mode, fullscreen, screenshot and bookmark.
- One-tap page controls for desktop mode, pinning, text scaling and page scaling.
- Optional desktop-style side panel for downloads, bookmarks and notes.

### 5. Saving and reading
- Scrapbook for selected text, images and page snippets with source URL and timestamp.
- Page snipping with refresh/update support where a stable source can be tracked.
- Reading list and bookmark libraries.
- Notes attached to a page or saved snippet.

### 6. Privacy and content controls
- Popup blocking and configurable tracker/ad/overlay filtering.
- Per-site controls and hiding distracting page elements.
- App lock, private mode, locked single-tab mode and single-tab wipe-on-exit.
- Clear browsing data and exit/shred actions with a reviewable deletion summary.
- User controls for AI UI elements where they are part of Kite's own interface; Kite must not claim it can remove arbitrary AI elements injected by a website.

### 7. Media
- Dedicated media viewing surface, download queue and in-app file manager.
- Watch-later playlist and background playback where the media/site permits it.
- Playback controls and fullscreen handling.
- Download controls must respect site permissions, copyright and platform restrictions.

### 8. Advanced extensibility
- User scripts first, with explicit per-site permissions and a disable switch.
- Extension compatibility is a separate research track, not a promise of Chrome/Firefox/Edge extension parity.
- Optional gaming-related page tools and subtle UI sounds, disabled by default.

## Delivery phases

### Phase 1 — Make the browser feel right
1. Rebuild the home screen and address bar around a minimal thumb-first layout.
2. Replace the basic tab sheet with a card/grid switcher and clear tab actions.
3. Add domain shortcuts and a scrollable speed dial.
4. Add tab gestures, long-press new-tab action, close-and-new gesture and undo-close.
5. Create a centralized gesture/action settings model.
6. Add the liquid-glass/classic theme switch and motion settings.
7. Test gesture conflicts, animation interruption, rotation and low-memory behavior.

### Phase 2 — Useful browser foundations
1. Persistent tab/session restoration, history and recently closed tabs.
2. Tab groups, color labels, domain grouping and tab stacks.
3. Download manager, reading list, notes and scrapbook.
4. Find-in-page, desktop mode, page/text scaling and fullscreen.
5. Private-session cleanup, app lock and clear-data controls.

### Phase 3 — Privacy and customization
1. Filter-list based request blocking and site-specific controls.
2. Popup/overlay controls and cosmetic element hiding.
3. Full toolbar/menu customization and quick control center.
4. Safer user-script support with per-site permission controls.
5. Accessibility, haptics, sound and landscape layout options.

### Phase 4 — Advanced engine work
1. Evaluate an engine/runtime strategy for extension support.
2. Investigate stronger profile isolation and safe browsing workspaces.
3. Advanced media workflows and multi-window behavior.
4. Performance profiling and security review before broad distribution.

## Technical reality checks

- **WebView is not a complete browser:** Android's WebView documentation describes it as a web-content component; the app must implement browser UI and manage windows, downloads and lifecycle itself. Some modern browser features are not exposed as full Chrome APIs.
- **Extensions:** Chrome desktop extensions cannot simply be installed into Android WebView. Real compatibility would require a different engine/runtime or a substantial extension execution layer.
- **Private/safe tabs:** WebView does not provide a simple per-tab private-browsing switch. Cookie, cache, storage and profile boundaries need deliberate architecture and testing. Never label a tab “safe” unless its isolation and protections are actually implemented.
- **Ad blocking:** Request filtering and cosmetic hiding are different systems. Network filtering can be implemented with WebView interception APIs but has compatibility and coverage limits; page-element hiding is site-dependent and fragile.
- **Background media:** Playback depends on the media site, WebView behavior, Android foreground-service rules and audio focus. It cannot be guaranteed for every website.
- **Page snipping:** Saved snippets should retain their source and capture date. Automatic refresh is best-effort because page structure and content can change.
- **Performance:** WebViews are memory-heavy. Keep inactive tabs under a memory budget, save session state, and destroy discarded WebViews correctly. Do not keep every tab's renderer alive just to make tab switching look instant.

## Definition of done for interaction work
- Every visible control performs its stated action.
- Gestures are configurable, discoverable and can be disabled.
- Animations remain interruptible and do not delay taps or scrolling.
- Closing a tab offers a short-lived undo path.
- Tab state survives ordinary activity recreation.
- No privacy feature is represented as stronger than its actual implementation.
- Release APK builds and installs successfully on the supported Android API range.
