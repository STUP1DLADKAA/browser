package com.stupidlabs.safariflow

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Bundle
import android.os.Build
import android.view.ViewGroup
import android.app.DownloadManager
import android.net.Uri
import android.os.Environment
import org.json.JSONArray
import org.json.JSONObject
import android.webkit.*
import androidx.activity.ComponentActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.speech.RecognizerIntent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.zIndex
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewFeature
import com.stupidlabs.safariflow.ui.browserColorScheme
import com.stupidlabs.safariflow.ui.browserMaterialSurface
import com.stupidlabs.safariflow.ui.browserSoftSpring
import com.stupidlabs.safariflow.ui.browserSpring

private const val GENERIC_COSMETIC_FILTER = """(function(){if(window.__orbitCosmetics)return;window.__orbitCosmetics=true;var css='[class*="ad-container"],[class*="ad-slot"],[id*="google_ads"],.adsbygoogle,.ad-banner,.sponsored-content{display:none!important}';var st=document.createElement('style');st.textContent=css;(document.head||document.documentElement).appendChild(st);})();"""
private const val YOUTUBE_COSMETIC_FILTER = """(function(){if(window.__orbitYoutubeCosmetics)return;window.__orbitYoutubeCosmetics=true;var css='ytd-display-ad-renderer,ytd-promoted-sparkles-web-renderer,ytd-promoted-video-renderer,#player-ads,#masthead-ad,.video-ads,.ytp-ad-module,.ytp-ad-overlay-container,ytd-in-feed-ad-layout-renderer{display:none!important}';var st=document.createElement('style');st.textContent=css;(document.head||document.documentElement).appendChild(st);var clean=function(){document.querySelectorAll('ytd-display-ad-renderer,ytd-promoted-sparkles-web-renderer,ytd-promoted-video-renderer,ytd-in-feed-ad-layout-renderer').forEach(function(e){e.remove()})};new MutationObserver(clean).observe(document.documentElement,{childList:true,subtree:true});clean();})();"""

private val Blue = Color(0xFF315FA8)
private val Ink = Color(0xFF17202C)
private val Muted = Color(0xFF7D8794)

private fun isBraveSearchHost(host: String): Boolean {
    val normalized = host.lowercase().trimEnd('.')
    return normalized == "brave.com" || normalized == "search.brave.com" || normalized.endsWith(".brave.com")
}

private fun displayAddress(url: String): String {
    if (url.isBlank() || url == "about:blank") return ""
    return runCatching { java.net.URI(url).host?.removePrefix("www.") }.getOrNull()
        ?: url.removePrefix("https://").removePrefix("http://")
}

private enum class TabKind { NORMAL, PRIVATE, SAFE }
private data class ClosedTab(val url:String,val title:String,val group:String,val kind:String)
private class BrowserTab(val id: Int, var url: String = "about:blank", var group:String="Unsorted", var kind:TabKind=TabKind.NORMAL) {
    var pinned by mutableStateOf(false)
    var blockedRequests by mutableIntStateOf(0)
    var title by mutableStateOf("Start Page")
    var progress by mutableIntStateOf(0)
    var web: WebView? = null
    var webState: Bundle? = null
    var preview by mutableStateOf<Bitmap?>(null)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        val savedDark = getSharedPreferences("browser", 0).getBoolean("dark_mode", false)
        setTheme(if (savedDark) R.style.OrbitThemeDark else R.style.OrbitThemeLight)
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false
        WindowInsetsControllerCompat(window, window.decorView).apply {
            isAppearanceLightStatusBars = !savedDark
            isAppearanceLightNavigationBars = !savedDark
        }
        if (Build.VERSION.SDK_INT >= 30) display?.supportedModes?.maxByOrNull { it.refreshRate }?.let { mode -> window.attributes = window.attributes.apply { preferredDisplayModeId = mode.modeId } }
        setContent { BrowserApp(intent?.dataString) }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
private fun BrowserApp(initialUrl: String? = null) {
    val context = LocalContext.current
    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    val navControlSize = if (screenWidthDp < 360) 36.dp else 42.dp
    val keyboard = LocalSoftwareKeyboardController.current
    val addressFocusRequester = remember { FocusRequester() }
    val addressInteractionSource = remember { MutableInteractionSource() }
    val addressPressed by addressInteractionSource.collectIsPressedAsState()
    val addressPressScale by animateFloatAsState(if (addressPressed) 0.98f else 1f, browserSpring(), label = "omnibox-press")
    val prefs = remember { context.getSharedPreferences("browser", 0) }
    val tabs = remember { mutableStateListOf<BrowserTab>() }
    val bookmarks = remember {
        mutableStateListOf<String>().apply { addAll(prefs.getStringSet("bookmarks", emptySet()) ?: emptySet()) }
    }
    var nextId by remember { mutableIntStateOf(1) }
    var activeId by remember { mutableIntStateOf(0) }
    var address by remember { mutableStateOf("") }
    val voiceLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (!spoken.isNullOrBlank()) address = spoken
    }
    fun launchVoiceSearch() {
        val voiceIntent = android.content.Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Speak to search")
        }
        runCatching { voiceLauncher.launch(voiceIntent) }.onFailure {
            android.widget.Toast.makeText(context, "Voice input is unavailable", android.widget.Toast.LENGTH_SHORT).show()
        }
    }
    var editing by remember { mutableStateOf(false) }
    var showTabs by remember { mutableStateOf(false) }
    var tabSearch by remember { mutableStateOf("") }
    var tabGridView by remember { mutableStateOf(true) }
    var showMenu by remember { mutableStateOf(false) }
    var showBookmarks by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var settingsTab by remember { mutableIntStateOf(0) }
    var showClearDataConfirm by remember { mutableStateOf(false) }
    var showLibrary by remember { mutableStateOf("") }
    var showFind by remember { mutableStateOf(false) }
    var findQuery by remember { mutableStateOf("") }
    var showUndo by remember { mutableStateOf(false) }
    var lastClosed by remember { mutableStateOf<ClosedTab?>(null) }
    var gestureEnabled by remember { mutableStateOf(prefs.getBoolean("gestures",true)) }
    var gestureSensitivity by remember { mutableFloatStateOf(prefs.getFloat("gesture_sensitivity",65f)) }
    var adBlock by remember { mutableStateOf(prefs.getBoolean("ad_block",true)) }
    val adBlocker = remember { AdBlocker(context.applicationContext) }
    var protectionStatus by remember { mutableStateOf("Loading protection lists…") }
    var updateStatus by remember { mutableStateOf("Check for updates") }
    var updateDownloadId by remember { mutableLongStateOf(prefs.getLong("update_download_id", -1L)) }
    var popupBlock by remember { mutableStateOf(prefs.getBoolean("popup_block",true)) }
    var desktop by remember { mutableStateOf(false) }
    var fullscreen by remember { mutableStateOf(false) }
    var textScale by remember { mutableFloatStateOf(prefs.getFloat("text_scale",100f)) }
    var toolbarRows by remember { mutableIntStateOf(prefs.getInt("toolbar_rows",1)) }
        var lockedSingle by remember { mutableStateOf(prefs.getBoolean("locked_single",false)) }
    val groups = remember { mutableStateListOf<String>().apply { addAll(prefs.getStringSet("groups",setOf("Unsorted","Work","Personal")) ?: setOf("Unsorted","Work","Personal")) } }
    val closedTabs = remember { mutableStateListOf<ClosedTab>() }
    val snippets = remember { mutableStateListOf<String>().apply { addAll(prefs.getStringSet("snippets",emptySet()) ?: emptySet()) } }
    var showReadingList by remember { mutableStateOf(false) }
    var showAddShortcut by remember { mutableStateOf(false) }
    var shortcutInput by remember { mutableStateOf("") }
    var showPinActions by remember { mutableStateOf(false) }
    var youtubeCosmetics by remember { mutableStateOf(prefs.getBoolean("youtube_cosmetics", true)) }
    var javascriptEnabled by remember { mutableStateOf(prefs.getBoolean("javascript_enabled", true)) }
    var cookiesEnabled by remember { mutableStateOf(prefs.getBoolean("cookies_enabled", true)) }
    var searchEngine by remember { mutableStateOf(prefs.getString("search_engine", "brave") ?: "brave") }
    var customSearchUrl by remember { mutableStateOf(prefs.getString("custom_search_url", "https://search.brave.com/search?q={query}") ?: "https://search.brave.com/search?q={query}") }
    var shortcutColumns by remember { mutableIntStateOf(prefs.getInt("shortcut_columns", 4)) }
    var homeSearchSize by remember { mutableIntStateOf(prefs.getInt("home_search_size", 88)) }
    var pinShape by remember { mutableStateOf(prefs.getString("pin_shape", "squircle") ?: "squircle") }
    var toolbarPosition by remember { mutableStateOf(prefs.getString("toolbar_position", "top") ?: "top") }
    var accentPreset by remember { mutableStateOf(prefs.getString("accent_preset", "blue") ?: "blue") }
    var editingShortcutOriginal by remember { mutableStateOf<String?>(null) }
    var themeMode by remember { mutableStateOf(prefs.getString("theme_mode", if (prefs.getBoolean("dark_mode", false)) "dark" else "system") ?: "system") }
    val systemDark = androidx.compose.foundation.isSystemInDarkTheme()
    val darkMode = when (themeMode) {
        "light" -> false
        "dark", "amoled" -> true
        else -> systemDark
    }
    val shortcuts = remember {
        mutableStateListOf<String>().apply {
            val ordered = prefs.getString("shortcuts_ordered", null)
            if (!ordered.isNullOrBlank()) {
                runCatching { JSONArray(ordered) }.getOrNull()?.let { array ->
                    for (i in 0 until array.length()) array.optString(i).takeIf { it.isNotBlank() }?.let { add(it) }
                }
            } else addAll(prefs.getStringSet("shortcuts", emptySet()) ?: emptySet())
        }
    }
    val readingList = remember { mutableStateListOf<String>().apply { addAll(prefs.getStringSet("reading_list", emptySet()) ?: emptySet()) } }
    fun persistShortcuts() {
        val ordered = JSONArray().apply { shortcuts.forEach { put(it) } }
        val editor = prefs.edit()
        editor.putString("shortcuts_ordered", ordered.toString())
        editor.putStringSet("shortcuts", shortcuts.toSet())
        editor.apply()
    }
    val history = remember { mutableStateListOf<String>().apply { addAll(prefs.getStringSet("history", emptySet()) ?: emptySet()) } }
    var progress by remember { mutableIntStateOf(0) }
    var webViewGeneration by remember { mutableIntStateOf(0) }
    var canBack by remember { mutableStateOf(false) }
    var canForward by remember { mutableStateOf(false) }
    var chromeHidden by remember { mutableStateOf(false) }
    var chromeHeightPx by remember { mutableIntStateOf(0) }
    val chromeTranslation by animateFloatAsState(if (chromeHidden) (if (toolbarPosition == "bottom") chromeHeightPx.toFloat() else -chromeHeightPx.toFloat()) else 0f, browserSoftSpring(), label = "chrome-scroll-away")
    val animatedProgress by animateFloatAsState((progress / 100f).coerceIn(0f, 1f), browserSpring(), label = "page-progress")

    LaunchedEffect(editing) {
        if (editing) {
            addressFocusRequester.requestFocus()
            keyboard?.show()
        }
    }

    fun active() = tabs.firstOrNull { it.id == activeId }
    fun persistTabs() { val a=JSONArray(); tabs.filter { it.kind != TabKind.PRIVATE }.forEach { a.put(JSONObject().put("url",it.url).put("title",it.title).put("group",it.group).put("kind",it.kind.name).put("pinned",it.pinned)) }; prefs.edit().putString("session",a.toString()).apply() }
    fun newTab(kind:TabKind=TabKind.NORMAL,url:String="about:blank",group:String="Unsorted") {
        if(lockedSingle && tabs.isNotEmpty()) return
        val t = BrowserTab(nextId++,url,group,kind)
        t.title = if(kind==TabKind.PRIVATE) "Private tab" else if(kind==TabKind.SAFE) "Safe workspace" else "New tab"
        tabs.add(t); activeId = t.id; address = url.takeUnless { it=="about:blank" } ?: ""; progress = 0; persistTabs()
    }
    fun navigate(input: String) {
        val q = input.trim()
        if (q.isEmpty()) return
        val encoded = java.net.URLEncoder.encode(q, "UTF-8")
        val target = when {
            q.startsWith("https://") || q.startsWith("http://") -> q
            q.contains(".") && !q.contains(" ") -> "https://$q"
            searchEngine == "duckduckgo" -> "https://duckduckgo.com/?q=$encoded"
            searchEngine == "startpage" -> "https://www.startpage.com/sp/search?query=$encoded"
            searchEngine == "custom" -> customSearchUrl.replace("{query}", encoded)
            else -> "https://search.brave.com/search?q=$encoded"
        }
        val t = active() ?: return
        t.url = target; address = target; editing = false; keyboard?.hide()
        if (t.kind != TabKind.PRIVATE && target !in history) { history.add(0,target); while(history.size>150) history.removeAt(history.lastIndex); prefs.edit().putStringSet("history",history.toSet()).apply() }
        t.web?.loadUrl(target); persistTabs()
    }
    fun closeTab(item: BrowserTab) {
        if (item.kind != TabKind.PRIVATE) {
            val closed = ClosedTab(item.url, item.title, item.group, item.kind.name)
            closedTabs.add(0, closed)
            lastClosed = closed
            showUndo = true
        }
        // The active WebView is released by AndroidView.onRelease after it leaves
        // the composition. Destroy detached instances immediately.
        item.web?.let { web ->
            if (web.parent == null) runCatching {
                web.stopLoading()
                web.removeAllViews()
                web.destroy()
            }
        }
        item.web = null
        item.webState = null
        item.preview?.recycle()
        item.preview = null
        tabs.remove(item)
        if (tabs.isEmpty()) newTab() else if (activeId == item.id) activeId = tabs.last().id
        persistTabs()
    }
    LaunchedEffect(Unit) { adBlocker.load(); protectionStatus = "Starting Brave native protection and updating filter lists" }
    DisposableEffect(adBlocker) { onDispose { adBlocker.close() } }
    LaunchedEffect(Unit) { if(!initialUrl.isNullOrBlank()) newTab(TabKind.NORMAL,initialUrl) else { val a=runCatching{JSONArray(prefs.getString("session","[]"))}.getOrNull(); if(a!=null) for(i in 0 until minOf(a.length(),12)){val o=a.optJSONObject(i)?:continue;val k=runCatching{TabKind.valueOf(o.optString("kind","NORMAL"))}.getOrDefault(TabKind.NORMAL);val t=BrowserTab(nextId++,o.optString("url","about:blank"),o.optString("group","Unsorted"),k);t.title=o.optString("title","Restored tab");t.pinned=o.optBoolean("pinned",false);tabs.add(t)};if(tabs.isNotEmpty())activeId=tabs.first().id else newTab() } }
    LaunchedEffect(activeId) {
        val t = active()
        address = t?.url?.takeUnless { it == "about:blank" } ?: ""
        progress = t?.progress ?: 0
        canBack = t?.web?.canGoBack() == true
        canForward = t?.web?.canGoForward() == true
    }
    BackHandler(enabled = editing || fullscreen || canBack) {
        if (editing) { editing = false; keyboard?.hide() }
        else if (fullscreen) fullscreen = false
        else active()?.web?.goBack()
    }

    val pageColor = if (themeMode == "amoled") Color.Black else if (darkMode) Color(0xFF111216) else Color(0xFFF5F5F7)
    val surfaceColor = if (darkMode) Color(0xFF202126) else Color.White
    val inkColor = if (darkMode) Color(0xFFF5F5F7) else Color(0xFF1C1C1E)
    SideEffect {
        val window = (context as? Activity)?.window
        window?.let { hostWindow ->
            hostWindow.statusBarColor = android.graphics.Color.TRANSPARENT
            hostWindow.navigationBarColor = android.graphics.Color.TRANSPARENT
            WindowInsetsControllerCompat(hostWindow, hostWindow.decorView).apply {
                isAppearanceLightStatusBars = !darkMode
                isAppearanceLightNavigationBars = !darkMode
            }
        }
    }
    val isHome = active()?.url == "about:blank" || active() == null
    MaterialTheme(colorScheme = browserColorScheme(context, darkMode, themeMode == "dynamic", themeMode == "amoled", accentPreset)) {
        Box(Modifier.fillMaxSize().background(pageColor).imePadding()) {
            Box(Modifier.fillMaxSize()) {
                val tab = active()
                AnimatedContent(
                    modifier = Modifier.fillMaxSize().padding(
                        top = if (!fullscreen && toolbarPosition != "bottom" && !chromeHidden) (chromeHeightPx / context.resources.displayMetrics.density).dp else 0.dp,
                        bottom = if (!fullscreen && toolbarPosition == "bottom" && !chromeHidden) (chromeHeightPx / context.resources.displayMetrics.density).dp else 0.dp
                    ),
                    targetState = tab?.id ?: -1,
                    transitionSpec = {
                        (fadeIn(animationSpec = browserSoftSpring()) +
                            slideInVertically(animationSpec = browserSoftSpring()) { it / 24 }) togetherWith
                            (fadeOut(animationSpec = browserSoftSpring()) +
                                slideOutVertically(animationSpec = browserSoftSpring()) { -it / 32 })
                    },
                    label = "browser-page-transition"
                ) { targetTabId ->
                    val displayedTab = tabs.firstOrNull { it.id == targetTabId }
                    if (displayedTab == null || displayedTab.url == "about:blank") {
                        StartPage(shortcuts = shortcuts, darkMode = darkMode, columns = shortcutColumns, searchSize = homeSearchSize, pinShape = pinShape,
                            onSearch = { editing = true; address = it }, onOpen = { navigate(it) }, onAdd = { editingShortcutOriginal = null; shortcutInput = ""; showAddShortcut = true },
                            onEditPin = { shortcutInput = it; editingShortcutOriginal = it; showPinActions = true })
                    } else {
                        key(displayedTab.id, webViewGeneration) {
                            AndroidView(
                                modifier = Modifier.fillMaxSize(),
                                factory = { ctx ->
                                    WebView(ctx).apply {
                                        layoutParams = ViewGroup.LayoutParams(-1, -1)
                                        settings.javaScriptEnabled = javascriptEnabled
                                        CookieManager.getInstance().setAcceptCookie(cookiesEnabled)
                                        CookieManager.getInstance().setAcceptThirdPartyCookies(this, cookiesEnabled)
                                        settings.javaScriptCanOpenWindowsAutomatically = !popupBlock
                                        settings.setSupportMultipleWindows(!popupBlock)
                                        settings.domStorageEnabled = true
                                        settings.loadsImagesAutomatically = true
                                        settings.cacheMode = WebSettings.LOAD_DEFAULT
                                        settings.useWideViewPort = true
                                        settings.loadWithOverviewMode = true
                                        settings.builtInZoomControls = false
                                        settings.textZoom = textScale.toInt()
                                        settings.userAgentString = if(desktop) WebSettings.getDefaultUserAgent(ctx).replace("Mobile","X11; Linux x86_64") else WebSettings.getDefaultUserAgent(ctx)
                                        settings.displayZoomControls = false
                                        settings.allowFileAccess = false
                                        settings.allowContentAccess = false
                                        settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                                        if (WebViewFeature.isFeatureSupported(WebViewFeature.SAFE_BROWSING_ENABLE))
                                            WebSettingsCompat.setSafeBrowsingEnabled(settings, true)
                                        if (WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING))
                                            WebSettingsCompat.setAlgorithmicDarkeningAllowed(settings, darkMode)
                                        webViewClient = object : WebViewClient() {
                                            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                                chromeHidden = false
                                                displayedTab.url = url ?: displayedTab.url; address = displayedTab.url; progress = 5
                                            }
                                            override fun onRenderProcessGone(view: WebView?, detail: RenderProcessGoneDetail?): Boolean {
                                                // Android requires the crashed renderer's WebView to be removed
                                                // and destroyed; retaining it can poison later tab recreations.
                                                displayedTab.web = null
                                                displayedTab.webState = null
                                                view?.let { crashed ->
                                                    (crashed.parent as? ViewGroup)?.removeView(crashed)
                                                    runCatching {
                                                        crashed.stopLoading()
                                                        crashed.removeAllViews()
                                                        crashed.destroy()
                                                    }
                                                }
                                                if (activeId == displayedTab.id) webViewGeneration++
                                                return true
                                            }
                                            override fun onPageFinished(view: WebView?, url: String?) {
                                                val pageView = view ?: return
                                                displayedTab.url = url ?: displayedTab.url; displayedTab.title = pageView.title ?: displayedTab.url; address = displayedTab.url
                                                canBack = pageView.canGoBack(); canForward = pageView.canGoForward()
                                                progress = 100; persistTabs()
                                                val nativeCosmetics = adBlocker.cosmeticInjection(url ?: pageView.url.orEmpty())
                                                val fallbackCosmetics = if (youtubeCosmetics && url?.contains("youtube.com", true) == true) YOUTUBE_COSMETIC_FILTER else GENERIC_COSMETIC_FILTER
                                                pageView.evaluateJavascript(nativeCosmetics ?: fallbackCosmetics, null)
                                            }
                                            override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): WebResourceResponse? {
                                                val requestUrl = request?.url?.toString() ?: return null
                                                val host = request.url.host.orEmpty()
                                                if (adBlock && !isBraveSearchHost(host) && adBlocker.shouldBlockRequest(requestUrl, view?.url.orEmpty(), request.requestHeaders["Accept"], request.isForMainFrame)) {
                                                    displayedTab.blockedRequests++
                                                    return WebResourceResponse("text/plain", "utf-8", 204, "Blocked", emptyMap(), java.io.ByteArrayInputStream(ByteArray(0)))
                                                }
                                                return null
                                            }
                                        }
                                        webChromeClient = object : WebChromeClient() {
                                            override fun onProgressChanged(view: WebView?, value: Int) {
                                                displayedTab.progress = value; progress = value
                                            }
                                            override fun onReceivedTitle(view: WebView?, title: String?) { displayedTab.title = title ?: "Website" }
                                        }
                                        setDownloadListener { url, ua, disposition, mime, _ ->
                                            val filename = URLUtil.guessFileName(url, disposition, mime)
                                            val req = DownloadManager.Request(Uri.parse(url)).apply {
                                                setMimeType(mime)
                                                addRequestHeader("User-Agent", ua)
                                                android.webkit.CookieManager.getInstance().getCookie(url)?.let { addRequestHeader("Cookie", it) }
                                                setTitle(filename)
                                                setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                                                setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, filename)
                                            }
                                            runCatching {
                                                val id = (ctx.getSystemService(android.content.Context.DOWNLOAD_SERVICE) as DownloadManager).enqueue(req)
                                                if (filename.endsWith(".apk", true)) {
                                                    updateDownloadId = id
                                                    prefs.edit().putLong("update_download_id", id).apply()
                                                    updateStatus = "APK download started. Wait for it to finish, then install it here."
                                                }
                                            }
                                        }
                                        setOnScrollChangeListener { _, _, scrollY, _, oldScrollY ->
                                            if (scrollY > oldScrollY) chromeHidden = true
                                            else if (scrollY < oldScrollY) chromeHidden = false
                                        }
                                        displayedTab.web = this
                                        val restoredState = displayedTab.webState?.let { saved -> restoreState(saved) }
                                        if (restoredState == null) {
                                            displayedTab.webState = null
                                            loadUrl(displayedTab.url)
                                        } else {
                                            displayedTab.webState = null
                                        }
                                    }
                                },
                                onRelease = { released ->
                                    // Keep only the currently composed tab's WebView alive.
                                    // This prevents background tabs from accumulating renderer
                                    // processes, DOM heaps and GPU resources.
                                    if (displayedTab.web === released) displayedTab.web = null
                                    runCatching {
                                        displayedTab.webState = Bundle().also { released.saveState(it) }
                                        released.stopLoading()
                                        released.webChromeClient = null
                                        released.webViewClient = WebViewClient()
                                        released.removeAllViews()
                                        released.destroy()
                                    }
                                }
                            )
                        }
                    }
                }
            };
            if (progress in 1..99 && !fullscreen) LinearProgressIndicator(
                progress = { animatedProgress },
                modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth().height(2.dp).zIndex(4f),
                color = MaterialTheme.colorScheme.primary, trackColor = Color.Transparent
            )
            if (!fullscreen) Column(
                Modifier.align(if (toolbarPosition == "bottom") Alignment.BottomCenter else Alignment.TopCenter).fillMaxWidth()
                    .then(if (toolbarPosition == "bottom") Modifier.navigationBarsPadding() else Modifier.statusBarsPadding())
                    .onSizeChanged { chromeHeightPx = it.height }
                    .graphicsLayer { translationY = chromeTranslation }
                    .zIndex(3f).background(MaterialTheme.colorScheme.surface)
            ) {
                Row(Modifier.fillMaxWidth()
                    .padding(horizontal = if (screenWidthDp < 360) 6.dp else 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    if (!isHome) IconButton(onClick = { active()?.web?.goBack() }, enabled = canBack) {
                        Icon(Icons.Default.ArrowBack, "Back", tint = if (canBack) MaterialTheme.colorScheme.onSurface else Muted)
                    }
                    if (!isHome) Row(Modifier.weight(1f).height(48.dp).clip(RoundedCornerShape(24.dp))
                        .browserMaterialSurface(24.dp)
                        .clickable { editing = true; address = active()?.url?.takeUnless { it == "about:blank" } ?: "" }
                        .padding(start = 14.dp, end = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(if (address.startsWith("https://")) Icons.Default.Lock else Icons.Default.Search, null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(9.dp))
                        Text(displayAddress(address).ifBlank { "Search or website" }, Modifier.weight(1f),
                            color = MaterialTheme.colorScheme.onSurface, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        IconButton(onClick = { if (progress in 1..99) active()?.web?.stopLoading() else active()?.web?.reload() },
                            modifier = Modifier.size(36.dp)) {
                            Icon(if (progress in 1..99) Icons.Default.Close else Icons.Default.Refresh,
                                if (progress in 1..99) "Stop" else "Reload", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    } else Spacer(Modifier.weight(1f))
                    IconButton(onClick = { showTabs = true }, modifier = Modifier.size(42.dp)) {
                        Box(Modifier.size(23.dp).border(1.5.dp, MaterialTheme.colorScheme.onSurface, RoundedCornerShape(6.dp)),
                            contentAlignment = Alignment.Center) {
                            Text(tabs.size.toString(), color = MaterialTheme.colorScheme.onSurface, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                    Box {
                        IconButton(onClick = { showMenu = true }, modifier = Modifier.size(42.dp)) {
                            Icon(Icons.Default.MoreVert, "Browser menu", tint = MaterialTheme.colorScheme.onSurface)
                        }
                                if (showMenu) DropdownMenu(expanded = true, onDismissRequest = { showMenu = false }) {
                                    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceEvenly,
                                        verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(enabled = canBack, onClick = { showMenu = false; active()?.web?.goBack() }) {
                                            Icon(Icons.Default.ArrowBack, "Back")
                                        }
                                        IconButton(enabled = canForward, onClick = { showMenu = false; active()?.web?.goForward() }) {
                                            Icon(Icons.Default.ArrowForward, "Forward")
                                        }
                                        IconButton(onClick = {
                                            showMenu = false
                                            if (progress in 1..99) active()?.web?.stopLoading() else active()?.web?.reload()
                                        }) {
                                            Icon(if (progress in 1..99) Icons.Default.Close else Icons.Default.Refresh,
                                                if (progress in 1..99) "Stop loading" else "Reload")
                                        }
                                        IconButton(enabled = address.isNotBlank(), onClick = {
                                            showMenu = false
                                            val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                                                type = "text/plain"; putExtra(android.content.Intent.EXTRA_TEXT, address)
                                            }
                                            context.startActivity(android.content.Intent.createChooser(intent, "Share page"))
                                        }) { Icon(Icons.Default.Share, "Share") }
                                    }
                                    HorizontalDivider()
                                    DropdownMenuItem(text = { Text("New tab") }, leadingIcon = { Icon(Icons.Default.Add, null) },
                                        onClick = { showMenu = false; newTab() })
                                    DropdownMenuItem(text = { Text("New private tab") }, leadingIcon = { Icon(Icons.Default.VisibilityOff, null) },
                                        onClick = { showMenu = false; newTab(TabKind.PRIVATE) })
                                    DropdownMenuItem(text = { Text("Pin current site to Home") }, leadingIcon = { Icon(Icons.Default.PushPin, null) },
                                        enabled = address.startsWith("http"), onClick = {
                                            if (address !in shortcuts) { shortcuts.add(address); persistShortcuts() }
                                            showMenu = false
                                        })
                                    DropdownMenuItem(text = { Text(if (desktop) "Use mobile site" else "Desktop site") },
                                        leadingIcon = { Icon(Icons.Default.Computer, null) }, onClick = {
                                            desktop = !desktop
                                            active()?.web?.settings?.userAgentString = if (desktop)
                                                WebSettings.getDefaultUserAgent(context).replace("Mobile", "X11; Linux x86_64")
                                            else WebSettings.getDefaultUserAgent(context)
                                            active()?.web?.reload()
                                            showMenu = false
                                        })
                                    DropdownMenuItem(text = { Text("Brave Shields · ${active()?.blockedRequests ?: 0} blocked") },
                                        leadingIcon = { Icon(Icons.Default.Shield, null) }, onClick = {
                                            adBlock = !adBlock
                                            prefs.edit().putBoolean("ad_block", adBlock).apply()
                                            active()?.web?.reload()
                                            showMenu = false
                                        })
                                    DropdownMenuItem(text = { Text("Customize & Settings") }, leadingIcon = { Icon(Icons.Default.Tune, null) },
                                        onClick = { showMenu = false; showSettings = true })
                                }
                    }
                }
            }
            if (chromeHidden && !fullscreen) {
                Box(Modifier.align(if (toolbarPosition == "bottom") Alignment.BottomCenter else Alignment.TopCenter).fillMaxWidth().height(22.dp)
                    .then(if (toolbarPosition == "bottom") Modifier.navigationBarsPadding() else Modifier)
                    .pointerInput(Unit) { detectTapGestures { chromeHidden = false } }
                    .pointerInput(Unit) { detectHorizontalDragGestures(onHorizontalDrag = { _, _ -> chromeHidden = false }) })
            }
        }
        if (showTabs) Dialog(onDismissRequest = { showTabs = false }, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
            val filteredTabs = tabs.filter { tabSearch.isBlank() || it.title.contains(tabSearch, true) || it.url.contains(tabSearch, true) }
                .sortedWith(compareByDescending<BrowserTab> { it.pinned }.thenBy { tabs.indexOf(it) })
            Column(Modifier.fillMaxSize().background(pageColor).windowInsetsPadding(WindowInsets.safeDrawing)) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { newTab(); showTabs = false }, modifier = Modifier.size(48.dp).clip(RoundedCornerShape(16.dp)).background(Blue)) {
                        Icon(Icons.Default.Add, "New tab", tint = Color.White)
                    }
                    Spacer(Modifier.weight(1f))
                    Row(Modifier.clip(RoundedCornerShape(20.dp)).background(if (darkMode) Color(0xFF292B32) else Color(0xFFE9ECF5)).padding(4.dp)) {
                        IconButton(onClick = { tabGridView = false }, modifier = Modifier.size(42.dp).clip(RoundedCornerShape(15.dp)).background(if (!tabGridView) surfaceColor else Color.Transparent)) {
                            Icon(Icons.Default.ViewAgenda, "List view", tint = inkColor)
                        }
                        IconButton(onClick = { tabGridView = true }, modifier = Modifier.size(42.dp).clip(RoundedCornerShape(15.dp)).background(if (tabGridView) surfaceColor else Color.Transparent)) {
                            Icon(Icons.Default.GridView, "Grid view", tint = inkColor)
                        }
                    }
                    Spacer(Modifier.width(14.dp))
                    IconButton(onClick = { showTabs = false }) { Icon(Icons.Default.MoreVert, "More", tint = inkColor) }
                }
                Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 10.dp).height(50.dp).clip(RoundedCornerShape(26.dp))
                    .background(if (darkMode) Color(0xFF292B32) else Color(0xFFE5E8F2)).padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Search, null, tint = Muted); Spacer(Modifier.width(10.dp))
                    BasicTextField(tabSearch, { tabSearch = it }, Modifier.weight(1f), singleLine = true,
                        textStyle = TextStyle(color = inkColor, fontSize = 15.sp),
                        decorationBox = { inner -> Box { if (tabSearch.isEmpty()) Text("Search your tabs", color = Muted, fontSize = 15.sp); inner() } })
                    if (tabSearch.isNotEmpty()) IconButton(onClick = { tabSearch = "" }) { Icon(Icons.Default.Close, "Clear", tint = Muted) }
                }
                Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Tabs", color = inkColor, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(8.dp)); Text("(${filteredTabs.size})", color = Muted, fontSize = 14.sp)
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = {
                        tabs.filter { it.kind != TabKind.PRIVATE && !it.pinned }.toList().forEach { item ->
                            item.web?.let { web ->
                                if (web.parent == null) runCatching { web.stopLoading(); web.removeAllViews(); web.destroy() }
                            }
                            item.web = null
                            item.webState = null
                            item.preview?.recycle()
                            item.preview = null
                            tabs.remove(item)
                        }
                        if (tabs.isEmpty()) newTab(); persistTabs()
                    }) { Text("Close unpinned") }
                }
                Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (tabGridView) {
                        filteredTabs.chunked(2).forEach { pair ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                pair.forEach { item ->
                                    val cardInteraction = remember(item.id) { MutableInteractionSource() }
                                    val cardPressed by cardInteraction.collectIsPressedAsState()
                                    val cardScale by animateFloatAsState(if (cardPressed) 0.97f else 1f, browserSpring(), label = "tab-card-press")
                                    Column(
                                        Modifier.weight(1f).clip(RoundedCornerShape(22.dp)).browserMaterialSurface(22.dp)
                                            .graphicsLayer { scaleX = cardScale; scaleY = cardScale }
                                            .clickable(interactionSource = cardInteraction, indication = null) { activeId = item.id; showTabs = false }
                                            .pointerInput(item.id) {
                                                var dragX = 0f
                                                detectHorizontalDragGestures(
                                                    onHorizontalDrag = { change, amount -> dragX += amount; change.consume() },
                                                    onDragEnd = {
                                                        if (kotlin.math.abs(dragX) > 88f * context.resources.displayMetrics.density) closeTab(item)
                                                        dragX = 0f
                                                    },
                                                    onDragCancel = { dragX = 0f }
                                                )
                                            }
                                            .animateContentSize(browserSpring())
                                    ) {
                                        Box(Modifier.fillMaxWidth().height(184.dp).clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                                            .background(if (darkMode) Color(0xFF17181D) else Color(0xFFF0F2F8))) {
                                            val preview = item.preview
                                            if (preview != null) Image(preview.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                                            else Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("orbit", color = Blue, fontSize = 25.sp, fontWeight = FontWeight.Bold) }
                                            if (item.pinned) Text("PINNED", color = Blue, fontSize = 9.sp, fontWeight = FontWeight.Bold,
                                                modifier = Modifier.align(Alignment.TopStart).padding(8.dp).background(surfaceColor, RoundedCornerShape(8.dp)).padding(horizontal = 7.dp, vertical = 4.dp))
                                        }
                                        Row(Modifier.fillMaxWidth().padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Text(item.title, color = inkColor, fontWeight = FontWeight.Medium, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                            IconButton(onClick = { closeTab(item) }, modifier = Modifier.size(30.dp)) { Icon(Icons.Default.Close, "Close", tint = Muted, modifier = Modifier.size(18.dp)) }
                                        }
                                        Row(Modifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, bottom = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Text(runCatching { java.net.URI(item.url).host ?: item.url }.getOrDefault(item.url), color = Muted, fontSize = 10.sp,
                                                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                            IconButton(onClick = { item.pinned = !item.pinned; persistTabs() }, modifier = Modifier.size(26.dp)) {
                                                Icon(Icons.Default.PushPin, "Pin", tint = if (item.pinned) Blue else Muted, modifier = Modifier.size(14.dp))
                                            }
                                        }
                                    }
                                }
                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    } else filteredTabs.forEach { item ->
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(surfaceColor).clickable { activeId = item.id; showTabs = false }.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(76.dp, 58.dp).clip(RoundedCornerShape(10.dp)).background(if (darkMode) Color(0xFF17181D) else Color(0xFFF0F2F8)), contentAlignment = Alignment.Center) {
                                item.preview?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) } ?: Text("O", color = Blue)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) { Text(item.title, color = inkColor, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis); Text(item.url, color = Muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                            IconButton(onClick = { item.pinned = !item.pinned; persistTabs() }) { Icon(Icons.Default.PushPin, null, tint = if (item.pinned) Blue else Muted) }
                            IconButton(onClick = { closeTab(item) }) { Icon(Icons.Default.Close, null, tint = Muted) }
                        }
                    }
                    Spacer(Modifier.height(20.dp))
                }
            }
        }
        if(showUndo) AlertDialog(onDismissRequest={showUndo=false},title={Text("Tab closed")},confirmButton={TextButton(onClick={lastClosed?.let{newTab(runCatching{TabKind.valueOf(it.kind)}.getOrDefault(TabKind.NORMAL),it.url,it.group)};showUndo=false}){Text("Undo")}})
        if(showFind) AlertDialog(onDismissRequest={showFind=false},title={Text("Find in page")},text={OutlinedTextField(findQuery,{findQuery=it},singleLine=true)},confirmButton={TextButton(onClick={active()?.web?.findAllAsync(findQuery);showFind=false}){Text("Find")}})
        if (editing) Dialog(
            onDismissRequest = { editing = false; keyboard?.hide() },
            properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
        ) {
            AnimatedVisibility(
                visible = true,
                enter = fadeIn(tween(180)) + slideInVertically(tween(220)) { it / 14 }
            ) {
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
                Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 20.dp, vertical = 12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { editing = false; keyboard?.hide() }) { Icon(Icons.Default.ArrowBack, "Close search") }
                        Text("Search", style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.weight(1f))
                        Text(searchEngine.replaceFirstChar { it.uppercase() }, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                    }
                    Spacer(Modifier.height(16.dp))
                    Row(
                        Modifier.fillMaxWidth().height(60.dp).clip(RoundedCornerShape(28.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(start = 18.dp, end = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Search, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(12.dp))
                        BasicTextField(
                            value = address, onValueChange = { address = it },
                            modifier = Modifier.weight(1f).focusRequester(addressFocusRequester),
                            singleLine = true,
                            textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { navigate(address) }),
                            decorationBox = { inner -> Box {
                                if (address.isEmpty()) Text("Search or enter address", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                inner()
                            } }
                        )
                        if (address.isNotEmpty()) {
                            IconButton(onClick = { address = "" }) { Icon(Icons.Default.Close, "Clear") }
                        } else {
                            IconButton(onClick = { launchVoiceSearch() }) { Icon(Icons.Default.Mic, "Voice search") }
                        }
                        IconButton(onClick = { navigate(address) }) { Icon(Icons.Default.ArrowForward, "Search with Brave", tint = MaterialTheme.colorScheme.primary) }
                    }
                    Spacer(Modifier.height(18.dp))
                    Spacer(Modifier.height(18.dp))
                    Text("Quick access", style = MaterialTheme.typography.titleSmall)
                    shortcuts.take(6).forEach { shortcut ->
                        val host = runCatching { java.net.URI(shortcut).host?.removePrefix("www.") }.getOrNull() ?: shortcut
                        TextButton(onClick = { editing = false; keyboard?.hide(); navigate(shortcut) }, modifier = Modifier.fillMaxWidth()) {
                            Icon(Icons.Default.Language, null); Spacer(Modifier.width(12.dp))
                            Text(host, modifier = Modifier.weight(1f), maxLines = 1)
                            Icon(Icons.Default.ArrowOutward, null)
                        }
                    }
                    val recentMatches = history.filter { address.isBlank() || it.contains(address, true) }.take(5)
                    if (recentMatches.isNotEmpty()) {
                        Spacer(Modifier.height(12.dp))
                        Text("Recent pages", style = MaterialTheme.typography.titleSmall)
                        recentMatches.forEach { recent ->
                            val host = displayAddress(recent).ifBlank { recent }
                            TextButton(onClick = { editing = false; keyboard?.hide(); navigate(recent) }, modifier = Modifier.fillMaxWidth()) {
                                Icon(Icons.Default.History, null)
                                Spacer(Modifier.width(12.dp))
                                Text(host, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Icon(Icons.Default.NorthWest, null)
                            }
                        }
                    }
                }
            }
            }
        }

        if (showSettings) ModalBottomSheet(
            onDismissRequest = { showSettings = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            Column(Modifier.fillMaxWidth().heightIn(max = 620.dp).verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp).navigationBarsPadding().imePadding()) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Settings", style = MaterialTheme.typography.headlineSmall)
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = { showSettings = false }) { Icon(Icons.Default.Close, "Close settings") }
                }
                Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("General", "Privacy", "Appearance").forEachIndexed { index, label ->
                        FilterChip(selected = settingsTab == index, onClick = { settingsTab = index }, label = { Text(label) })
                    }
                }
                when (settingsTab) {
                    0 -> Column(Modifier.fillMaxWidth()) {
                        Text("Search engine", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("brave" to "Brave", "duckduckgo" to "DuckDuckGo", "startpage" to "Startpage", "custom" to "Custom").forEach { (value, label) ->
                                FilterChip(selected = searchEngine == value, onClick = {
                                    searchEngine = value
                                    prefs.edit().putString("search_engine", value).apply()
                                }, label = { Text(label) })
                            }
                        }
                        if (searchEngine == "custom") {
                            OutlinedTextField(value = customSearchUrl, onValueChange = {
                                customSearchUrl = it
                                prefs.edit().putString("custom_search_url", it).apply()
                            }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("Search URL · use {query}") })
                        }
                        Text("Brave Search can display its own AI answers when available.", style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        SettingRow("Block popups", popupBlock) { popupBlock = it; prefs.edit().putBoolean("popup_block", it).apply() }
                        SettingRow("Gestures", gestureEnabled) { gestureEnabled = it; prefs.edit().putBoolean("gestures", it).apply() }
                        SettingRow("Lock single tab", lockedSingle) { lockedSingle = it; prefs.edit().putBoolean("locked_single", it).apply() }
                        Text(updateStatus, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp))
                        TextButton(onClick = {
                            updateStatus = "Opening browser releases…"
                            newTab()
                            navigate("https://github.com/STUP1DLADKAA/browser/releases")
                        }) { Icon(Icons.Default.SystemUpdate, null); Spacer(Modifier.width(8.dp)); Text("Check for updates") }
                        if (updateDownloadId >= 0L) TextButton(onClick = {
                            updateStatus = OrbitUpdates.installDownloaded(context, updateDownloadId)
                        }) { Icon(Icons.Default.InstallMobile, null); Spacer(Modifier.width(8.dp)); Text("Install downloaded update") }
                    }
                    1 -> Column(Modifier.fillMaxWidth()) {
                        SettingRow("Brave ad and tracker blocker", adBlock) { enabled ->
                            adBlock = enabled
                            prefs.edit().putBoolean("ad_block", enabled).apply()
                            active()?.web?.reload()
                        }
                        SettingRow("YouTube cosmetic filtering", youtubeCosmetics) { enabled ->
                            youtubeCosmetics = enabled
                            prefs.edit().putBoolean("youtube_cosmetics", enabled).apply()
                            active()?.web?.reload()
                        }
                        SettingRow("JavaScript", javascriptEnabled) { enabled ->
                            javascriptEnabled = enabled
                            prefs.edit().putBoolean("javascript_enabled", enabled).apply()
                            active()?.web?.settings?.javaScriptEnabled = enabled
                            active()?.web?.reload()
                        }
                        SettingRow("Accept cookies", cookiesEnabled) { enabled ->
                            cookiesEnabled = enabled
                            prefs.edit().putBoolean("cookies_enabled", enabled).apply()
                            CookieManager.getInstance().setAcceptCookie(enabled)
                            tabs.forEach { it.web?.let { web -> CookieManager.getInstance().setAcceptThirdPartyCookies(web, enabled) } }
                            active()?.web?.reload()
                        }
                        Text(if (adBlocker.nativeReady) "Brave native engine active" else "Native engine initializing; hosts fallback available",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp))
                        Text(protectionStatus, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp))
                        Text("Network rules, cosmetic selectors and scriptlets are provided by Brave adblock-rust. YouTube ad delivery can still change independently of browser filters.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp))
                        TextButton(onClick = {
                            protectionStatus = "Updating filter lists…"
                            adBlocker.refresh { ok -> (context as? Activity)?.runOnUiThread {
                                protectionStatus = if (ok) "Filter lists updated" else "Update failed; cached rules retained"
                            } }
                        }) { Icon(Icons.Default.Refresh, null); Spacer(Modifier.width(8.dp)); Text("Update filter lists") }
                        OutlinedButton(onClick = { showClearDataConfirm = true }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                            Icon(Icons.Default.DeleteSweep, null); Spacer(Modifier.width(8.dp)); Text("Clear browsing data")
                        }
                    }
                    else -> Column(Modifier.fillMaxWidth()) {
                        Text("Theme & surfaces", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("system" to "System", "light" to "Light", "dark" to "Dark", "amoled" to "AMOLED", "dynamic" to "Dynamic").forEach { (value, label) ->
                                FilterChip(selected = themeMode == value, onClick = {
                                    themeMode = value; prefs.edit().putString("theme_mode", value).apply()
                                }, label = { Text(label) })
                            }
                        }
                        Text("Accent preset", style = MaterialTheme.typography.labelLarge)
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("blue" to "Blue", "violet" to "Violet", "green" to "Green", "orange" to "Orange").forEach { (value, label) ->
                                FilterChip(selected = accentPreset == value, onClick = {
                                    accentPreset = value; prefs.edit().putString("accent_preset", value).apply()
                                }, label = { Text(label) })
                            }
                        }
                        Text("Address bar position", style = MaterialTheme.typography.labelLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 8.dp)) {
                            listOf("top" to "Top", "bottom" to "Bottom").forEach { (value, label) ->
                                FilterChip(selected = toolbarPosition == value, onClick = {
                                    toolbarPosition = value; prefs.edit().putString("toolbar_position", value).apply()
                                    chromeHidden = false
                                }, label = { Text(label) })
                            }
                        }
                        Text("Home search icon size", style = MaterialTheme.typography.labelLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 8.dp)) {
                            listOf(72 to "Compact", 88 to "Large", 108 to "XL").forEach { (value, label) ->
                                FilterChip(selected = homeSearchSize == value, onClick = {
                                    homeSearchSize = value; prefs.edit().putInt("home_search_size", value).apply()
                                }, label = { Text(label) })
                            }
                        }
                        Text("Pinned site columns", style = MaterialTheme.typography.labelLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 8.dp)) {
                            listOf(3, 4, 5).forEach { value ->
                                FilterChip(selected = shortcutColumns == value, onClick = {
                                    shortcutColumns = value; prefs.edit().putInt("shortcut_columns", value).apply()
                                }, label = { Text(value.toString()) })
                            }
                        }
                        Text("Pinned tile shape", style = MaterialTheme.typography.labelLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(vertical = 8.dp)) {
                            listOf("squircle" to "Squircle", "circle" to "Circle", "pill" to "Pill").forEach { (value, label) ->
                                FilterChip(selected = pinShape == value, onClick = {
                                    pinShape = value; prefs.edit().putString("pin_shape", value).apply()
                                }, label = { Text(label) })
                            }
                        }
                        Text("Page font scale: ${textScale.toInt()}%", style = MaterialTheme.typography.labelLarge)
                        Slider(textScale, { textScale = it; prefs.edit().putFloat("text_scale", it).apply(); active()?.web?.settings?.textZoom = it.toInt() }, valueRange = 75f..175f)
                        Text("Gesture sensitivity: ${gestureSensitivity.toInt()}", style = MaterialTheme.typography.labelLarge)
                        Slider(gestureSensitivity, { gestureSensitivity = it; prefs.edit().putFloat("gesture_sensitivity", it).apply() }, valueRange = 35f..120f)
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
        if (showClearDataConfirm) AlertDialog(
            onDismissRequest = { showClearDataConfirm = false },
            title = { Text("Clear browsing data?") },
            text = { Text("This clears cookies, cached files, form data and browsing history. Bookmarks and open tabs are kept.") },
            confirmButton = { TextButton(onClick = {
                CookieManager.getInstance().removeAllCookies(null)
                CookieManager.getInstance().flush()
                WebStorage.getInstance().deleteAllData()
                tabs.forEach { it.web?.apply { clearCache(true); clearHistory(); clearFormData() } }
                history.clear()
                prefs.edit().remove("history").apply()
                showClearDataConfirm = false
            }) { Text("Clear data") } },
            dismissButton = { TextButton(onClick = { showClearDataConfirm = false }) { Text("Cancel") } }
        )
        if(showLibrary.isNotBlank()) ModalBottomSheet(onDismissRequest={showLibrary=""}){
            Column(Modifier.fillMaxWidth().heightIn(max = 560.dp).verticalScroll(rememberScrollState())) {
            Text(showLibrary,fontSize=23.sp,fontWeight=FontWeight.Bold,modifier=Modifier.padding(20.dp))
            val entries=when(showLibrary){"Bookmarks"->bookmarks;"Reading list"->readingList;"History"->history;else->snippets}
            entries.toList().forEach{v->Text(v,modifier=Modifier.fillMaxWidth().clickable{if(showLibrary!="Scrapbook"){showLibrary="";navigate(v)}}.padding(14.dp),maxLines=2)}
            if(showLibrary=="Downloads")Text("Downloads are stored in the Android Downloads folder.",modifier=Modifier.padding(18.dp))
            if(showLibrary=="Scrapbook")Text("Save snippets by copying selected page text; automatic live page snipping is not supported yet.",modifier=Modifier.padding(18.dp))
            Spacer(Modifier.height(20.dp))
            }
        }
        if (showReadingList) ModalBottomSheet(onDismissRequest = { showReadingList = false }) {
            Column(Modifier.fillMaxWidth().heightIn(max = 560.dp).verticalScroll(rememberScrollState())) {
            Text("Reading list", fontSize = 23.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(22.dp))
            if (readingList.isEmpty()) Text("Pages saved for later appear here.", color = Muted, modifier = Modifier.padding(22.dp))
            readingList.toList().forEach { link -> Row(Modifier.fillMaxWidth().clickable { showReadingList = false; navigate(link) }.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) { Text(link, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis); IconButton(onClick = { readingList.remove(link); prefs.edit().putStringSet("reading_list", readingList.toSet()).apply() }) { Icon(Icons.Default.Delete, "Remove") } } }
            }
        }
        if (showPinActions) AlertDialog(
            onDismissRequest = { showPinActions = false },
            title = { Text("Pinned website") },
            text = { Text(shortcutInput) },
            confirmButton = { TextButton(onClick = { showPinActions = false; showAddShortcut = true }) { Text("Edit") } },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    val pinIndex = shortcuts.indexOf(shortcutInput)
                    TextButton(enabled = pinIndex > 0, onClick = {
                        if (pinIndex > 0) {
                            val item = shortcuts.removeAt(pinIndex)
                            shortcuts.add(pinIndex - 1, item)
                            persistShortcuts()
                        }
                    }) { Icon(Icons.Default.ArrowUpward, "Move up") }
                    TextButton(enabled = pinIndex >= 0 && pinIndex < shortcuts.lastIndex, onClick = {
                        if (pinIndex >= 0 && pinIndex < shortcuts.lastIndex) {
                            val item = shortcuts.removeAt(pinIndex)
                            shortcuts.add(pinIndex + 1, item)
                            persistShortcuts()
                        }
                    }) { Icon(Icons.Default.ArrowDownward, "Move down") }
                    TextButton(onClick = {
                        shortcuts.remove(shortcutInput)
                        persistShortcuts()
                        showPinActions = false
                    }) { Text("Remove") }
                    TextButton(onClick = { showPinActions = false }) { Text("Cancel") }
                }
            }
        )
        if (showAddShortcut) AlertDialog(
            onDismissRequest = { showAddShortcut = false; editingShortcutOriginal = null },
            title = { Text(if (editingShortcutOriginal == null) "Add Pin" else "Edit Pin") },
            text = { OutlinedTextField(value = shortcutInput, onValueChange = { shortcutInput = it }, singleLine = true, label = { Text("Website or domain") }) },
            confirmButton = {
                TextButton(onClick = {
                    val raw = shortcutInput.trim()
                    val url = if (raw.startsWith("http://") || raw.startsWith("https://")) raw else "https://$raw"
                    editingShortcutOriginal?.let { shortcuts.remove(it) }
                    if (raw.isNotBlank()) {
                        shortcuts.remove(url)
                        shortcuts.add(url)
                        prefs.edit().putStringSet("shortcuts", shortcuts.toSet()).apply()
                    }
                    editingShortcutOriginal = null
                    showAddShortcut = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAddShortcut = false; editingShortcutOriginal = null }) { Text("Cancel") } }
        )
        if (showBookmarks) ModalBottomSheet(onDismissRequest = { showBookmarks = false }) {
            Column(Modifier.fillMaxWidth().heightIn(max = 560.dp).verticalScroll(rememberScrollState())) {
            Text("Bookmarks", fontSize = 23.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(22.dp))
            if (bookmarks.isEmpty()) Text("Saved pages appear here.", color = Muted, modifier = Modifier.padding(22.dp))
            bookmarks.toList().forEach { link ->
                Text(link, modifier = Modifier.fillMaxWidth().clickable { showBookmarks = false; navigate(link) }.padding(16.dp),
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            }
        }
    }
}

@Composable
private fun Modifier.browserSurface(dark: Boolean, radius: androidx.compose.ui.unit.Dp): Modifier {
    val shape = RoundedCornerShape(radius)
    return this.background(MaterialTheme.colorScheme.surfaceContainerLow, shape)
        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
}

@Composable
private fun SettingRow(label:String,checked:Boolean,onChange:(Boolean)->Unit){Row(Modifier.fillMaxWidth().padding(horizontal=20.dp,vertical=4.dp),verticalAlignment=Alignment.CenterVertically){Text(label,Modifier.weight(1f));Switch(checked,onChange)}}

@Composable
private fun BrowserAction(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    val scale by animateFloatAsState(if(enabled) 1f else 0.94f, animationSpec = browserSpring(), label = "action-scale")
    IconButton(onClick = onClick, enabled = enabled, modifier = Modifier.size(46.dp).graphicsLayer { scaleX = scale; scaleY = scale }) {
        Icon(icon, label, tint = if (enabled) Blue else Color(0xFFBBC2CB))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun StartPage(
    shortcuts: List<String>,
    darkMode: Boolean,
    columns: Int,
    searchSize: Int,
    pinShape: String,
    onSearch: (String) -> Unit,
    onOpen: (String) -> Unit,
    onAdd: () -> Unit,
    onEditPin: (String) -> Unit
) {
    var homeQuery by remember { mutableStateOf("") }
    val shape = when (pinShape) {
        "circle" -> RoundedCornerShape(50)
        "pill" -> RoundedCornerShape(28.dp)
        else -> RoundedCornerShape(20.dp)
    }
    val count = columns.coerceIn(3, 5)
    val ink = MaterialTheme.colorScheme.onSurface
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainerLowest)) {
        Box(Modifier.fillMaxWidth().weight(0.72f), contentAlignment = Alignment.Center) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 22.dp).height(58.dp)
                    .shadow(3.dp, RoundedCornerShape(30.dp)).clip(RoundedCornerShape(30.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .padding(start = 18.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Search, "Search", tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(12.dp))
                BasicTextField(
                    value = homeQuery, onValueChange = { homeQuery = it },
                    modifier = Modifier.weight(1f), singleLine = true,
                    textStyle = TextStyle(color = MaterialTheme.colorScheme.onSurface, fontSize = 15.sp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSearch(homeQuery) }),
                    decorationBox = { inner -> Box {
                        if (homeQuery.isEmpty()) Text("Search or enter address", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
                        inner()
                    } }
                )
                IconButton(onClick = { onSearch(homeQuery) }) {
                    Icon(Icons.Default.ArrowForward, "Search", tint = MaterialTheme.colorScheme.primary)
                }
            }
        }
        Column(Modifier.fillMaxWidth().weight(0.55f).padding(horizontal = 18.dp),
            verticalArrangement = Arrangement.Top) {
            shortcuts.chunked(count).forEach { rowPins ->
                Row(Modifier.fillMaxWidth().padding(bottom = 14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    rowPins.forEach { link ->
                        val host = runCatching { java.net.URI(link).host?.removePrefix("www.") }.getOrNull() ?: link
                        Column(
                            Modifier.weight(1f).clip(shape)
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                .combinedClickable(onClick = { onOpen(link) }, onLongClick = { onEditPin(link) })
                                .padding(vertical = 12.dp, horizontal = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(Modifier.size(38.dp).clip(RoundedCornerShape(13.dp))
                                .background(MaterialTheme.colorScheme.secondaryContainer),
                                contentAlignment = Alignment.Center) {
                                Text(host.firstOrNull()?.uppercase() ?: "•",
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    fontWeight = FontWeight.Bold, fontSize = 17.sp)
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(host, color = ink, fontSize = 11.sp, maxLines = 1,
                                overflow = TextOverflow.Ellipsis)
                        }
                    }
                    repeat(count - rowPins.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                TextButton(onClick = onAdd) {
                    Icon(Icons.Default.Add, null)
                    Spacer(Modifier.width(6.dp))
                    Text("Add Pin")
                }
            }
        }
        Spacer(Modifier.weight(0.08f))
    }
}

@Composable
private fun Favourite(letter: String, name: String, modifier: Modifier, darkMode: Boolean, onClick: () -> Unit) {
    val ink = if(darkMode) Color(0xFFF5F5F7) else Color(0xFF1C1C1E)
    Row(
        modifier.height(58.dp).clip(RoundedCornerShape(29.dp))
            .background(if(darkMode)Color(0xFF202126)else Color.White)
            .border(1.dp,if(darkMode)Color(0xFF34353B)else Color(0xFFE7E7EB),RoundedCornerShape(29.dp))
            .clickable{onClick()}.padding(horizontal=12.dp),
        verticalAlignment=Alignment.CenterVertically
    ) {
        Box(Modifier.size(34.dp).clip(RoundedCornerShape(17.dp)).background(if(darkMode)Color(0xFF30323A)else Color(0xFFF0F0F4)),contentAlignment=Alignment.Center) {
            Text(letter,color=Blue,fontWeight=FontWeight.Bold,fontSize=15.sp)
        }
        Spacer(Modifier.width(9.dp))
        Text(name,color=ink,fontSize=12.sp,fontWeight=FontWeight.Medium,maxLines=1,overflow=TextOverflow.Ellipsis)
    }
}
