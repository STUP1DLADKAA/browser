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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private val Blue = Color(0xFF0A84FF)
private val Ink = Color(0xFF1C1C1E)
private val Muted = Color(0xFF8E8E93)

private fun displayAddress(url: String): String {
    if (url.isBlank() || url == "about:blank") return ""
    return runCatching { java.net.URI(url).host?.removePrefix("www.") }.getOrNull()
        ?: url.removePrefix("https://").removePrefix("http://")
}

private enum class TabKind { NORMAL, PRIVATE, SAFE }
private data class ClosedTab(val url:String,val title:String,val group:String,val kind:String)
private class BrowserTab(val id: Int, var url: String = "about:blank", var group:String="Unsorted", var kind:TabKind=TabKind.NORMAL) {
    var pinned by mutableStateOf(false)
    var title by mutableStateOf("Start Page")
    var progress by mutableIntStateOf(0)
    var web: WebView? = null
    var webState: Bundle? = null
    var preview by mutableStateOf<Bitmap?>(null)
    var favicon by mutableStateOf<Bitmap?>(null)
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
    var liveSuggestions by remember { mutableStateOf<List<String>>(emptyList()) }
    val suggestionCache = remember { mutableMapOf<String, List<String>>() }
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
    var javascriptEnabled by remember { mutableStateOf(prefs.getBoolean("javascript_enabled", true)) }
    var cookiesEnabled by remember { mutableStateOf(prefs.getBoolean("cookies_enabled", true)) }
    var searchEngine by remember { mutableStateOf((prefs.getString("search_engine", "google") ?: "google").takeUnless { it == "brave" } ?: "google") }
    var customSearchUrl by remember { mutableStateOf(prefs.getString("custom_search_url", "https://www.google.com/search?q={query}") ?: "https://www.google.com/search?q={query}") }
    var shortcutColumns by remember { mutableIntStateOf(prefs.getInt("shortcut_columns", 4)) }
    var homeSearchSize by remember { mutableIntStateOf(prefs.getInt("home_search_size", 88)) }
    var pinShape by remember { mutableStateOf(prefs.getString("pin_shape", "squircle") ?: "squircle") }
    var toolbarPosition by remember { mutableStateOf("bottom") }
    var toolbarCompact by remember { mutableStateOf(false) }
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
            } else {
                val saved = prefs.getStringSet("shortcuts", emptySet()) ?: emptySet()
                if (saved.isNotEmpty()) addAll(saved)
                else addAll(listOf(
                    "https://www.youtube.com",
                    "https://www.google.com",
                    "https://www.instagram.com",
                    "https://www.wikipedia.org",
                    "https://www.reddit.com",
                    "https://www.amazon.in",
                    "https://www.github.com",
                    "https://www.x.com"
                ))
            }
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
    val chromeTranslation by animateFloatAsState(if (chromeHidden) chromeHeightPx.toFloat() else 0f, browserSoftSpring(), label = "chrome-scroll-away")
    val toolbarVerticalPadding by animateDpAsState(if (toolbarCompact) 2.dp else 7.dp, browserSoftSpring(), label = "safari-toolbar-padding")
    val toolbarGlassAlpha by animateFloatAsState(if (toolbarCompact) 0.94f else 0.88f, browserSoftSpring(), label = "toolbar-glass-opacity")
    val menuButtonScale by animateFloatAsState(if (showMenu) 0.9f else 1f, browserSpring(), label = "menu-button-pop")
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
            else -> "https://www.google.com/search?q=$encoded"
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

    val pageColor = if (themeMode == "amoled") Color.Black else if (darkMode) Color(0xFF1C1C1E) else Color(0xFFF2F2F7)
    val surfaceColor = if (darkMode) Color(0xFF2C2C2E) else Color.White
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
        Box(Modifier.fillMaxSize().background(pageColor).windowInsetsPadding(WindowInsets.systemBars.only(WindowInsetsSides.Top)).imePadding()) {
            Box(Modifier.fillMaxSize()) {
                val tab = active()
                AnimatedContent(
                    modifier = Modifier.fillMaxSize().padding(
                        top = if (!fullscreen && toolbarPosition != "bottom" && !chromeHidden) (chromeHeightPx / context.resources.displayMetrics.density).dp + 8.dp else 0.dp,
                        bottom = if (!fullscreen && toolbarPosition == "bottom" && !chromeHidden) (chromeHeightPx / context.resources.displayMetrics.density).dp + 8.dp else 0.dp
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
                            onActivateSearch = { address = ""; editing = true }, onSearch = { address = it; navigate(it) }, onOpen = { navigate(it) }, onAdd = { editingShortcutOriginal = null; shortcutInput = ""; showAddShortcut = true },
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
                                            }
                                        }
                                        webChromeClient = object : WebChromeClient() {
                                            override fun onProgressChanged(view: WebView?, value: Int) {
                                                displayedTab.progress = value; progress = value
                                            }
                                            override fun onReceivedTitle(view: WebView?, title: String?) { displayedTab.title = title ?: "Website" }
                                            override fun onReceivedIcon(view: WebView?, icon: Bitmap?) { if (icon != null) displayedTab.favicon = icon }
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
                                            val delta = scrollY - oldScrollY
                                            if (kotlin.math.abs(delta) > 7) {
                                                toolbarCompact = delta > 0
                                                chromeHidden = false
                                            }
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
                                        if (released.width > 0 && released.height > 0) {
                                            val thumbWidth = 360
                                            val thumbHeight = (released.height * thumbWidth.toFloat() / released.width).toInt().coerceIn(180, 640)
                                            val thumbnail = Bitmap.createBitmap(thumbWidth, thumbHeight, Bitmap.Config.RGB_565)
                                            Canvas(thumbnail).apply {
                                                scale(thumbWidth / released.width.toFloat(), thumbHeight / released.height.toFloat())
                                                released.draw(this)
                                            }
                                            displayedTab.preview?.recycle()
                                            displayedTab.preview = thumbnail
                                        }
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
                Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                    .onSizeChanged { chromeHeightPx = it.height }
                    .graphicsLayer { translationY = chromeTranslation }
                    .zIndex(3f)
                    .background(
                        Brush.verticalGradient(listOf(
                            (if (darkMode) Color(0xFF34343A) else Color(0xFFFDFDFF)).copy(alpha = toolbarGlassAlpha),
                            (if (darkMode) Color(0xFF1C1C1E) else Color(0xFFF2F2F7)).copy(alpha = toolbarGlassAlpha)
                        )),
                        RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
                    )
                    .border(1.dp, (if (darkMode) Color.White else Color.Black).copy(alpha = 0.09f),
                        RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                    .navigationBarsPadding()
            ) {
                AnimatedContent(
                    targetState = toolbarCompact,
                    transitionSpec = {
                        (fadeIn(tween(130)) + slideInVertically { if (targetState) -it / 5 else it / 5 }) togetherWith
                            (fadeOut(tween(90)) + slideOutVertically { if (targetState) it / 5 else -it / 5 })
                    },
                    label = "safari-toolbar-morph"
                ) { compact ->
                    if (compact) {
                        Row(
                            Modifier.fillMaxWidth().height(46.dp).padding(horizontal = 18.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background((if (darkMode) Color(0xFF2C2C2E) else Color.White).copy(alpha = 0.72f))
                                .border(1.dp, (if (darkMode) Color.White else Color.Black).copy(alpha = 0.08f), RoundedCornerShape(18.dp))
                                .clickable { editing = true; address = active()?.url?.takeUnless { it == "about:blank" } ?: "" }
                                .padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Lock, null, tint = Muted, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(9.dp))
                            Text(displayAddress(active()?.url.orEmpty()).ifBlank { "Search or enter address" },
                                Modifier.weight(1f), color = inkColor, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    } else {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = toolbarVerticalPadding)
                            .height(if (toolbarCompact) 48.dp else 56.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        if (!isHome) IconButton(onClick = { active()?.web?.goBack() }, enabled = canBack, modifier = Modifier.size(42.dp)) {
                            Icon(Icons.Default.ArrowBack, "Back", tint = if (canBack) MaterialTheme.colorScheme.onSurface else Muted)
                        } else IconButton(onClick = { editing = true; address = "" }, modifier = Modifier.size(42.dp)) {
                            Icon(Icons.Default.Search, "Search", tint = MaterialTheme.colorScheme.onSurface)
                        }
                        IconButton(onClick = {
                            if (!isHome) { active()?.url = "about:blank"; active()?.web?.loadUrl("about:blank"); address = ""; editing = false }
                            else { editing = true; address = "" }
                        }, modifier = Modifier.size(42.dp)) {
                            Icon(Icons.Default.Home, "Home", tint = MaterialTheme.colorScheme.onSurface)
                        }
                        if (!isHome) {
                            Row(Modifier.weight(1f).height(if (toolbarCompact) 40.dp else 46.dp).clip(RoundedCornerShape(28.dp))
                                .browserMaterialSurface(28.dp)
                                .clickable { editing = true; address = active()?.url?.takeUnless { it == "about:blank" } ?: "" }
                                .padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(if (address.startsWith("https://")) Icons.Default.Lock else Icons.Default.Search, null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(displayAddress(address).ifBlank { "Search or website" }, Modifier.weight(1f),
                                    color = MaterialTheme.colorScheme.onSurface, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                IconButton(onClick = { if (progress in 1..99) active()?.web?.stopLoading() else active()?.web?.reload() },
                                    modifier = Modifier.size(30.dp)) {
                                    Icon(if (progress in 1..99) Icons.Default.Close else Icons.Default.Refresh,
                                        if (progress in 1..99) "Stop" else "Reload", tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp))
                                }
                            }
                        } else IconButton(onClick = { newTab() }, modifier = Modifier.size(42.dp)) {
                            Icon(Icons.Default.Add, "New tab", tint = MaterialTheme.colorScheme.onSurface)
                        }
                        IconButton(onClick = { showTabs = true }, modifier = Modifier.size(42.dp)) {
                            Box(Modifier.size(30.dp).clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
                                AnimatedContent(targetState = tabs.size, transitionSpec = {
                                    fadeIn(tween(100)) togetherWith fadeOut(tween(80))
                                }, label = "tab-count") { count ->
                                    Text(count.toString(), color = MaterialTheme.colorScheme.onPrimaryContainer, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
    
                    }
                }
                    AnimatedVisibility(
                        visible = !toolbarCompact,
                        enter = fadeIn(tween(120)) + androidx.compose.animation.scaleIn(animationSpec = browserSpring(), initialScale = 0.86f),
                        exit = fadeOut(tween(90)) + androidx.compose.animation.scaleOut(animationSpec = browserSpring(), targetScale = 0.86f)
                    ) {
                    Box {
                        IconButton(onClick = { showMenu = true }, modifier = Modifier.size(42.dp).graphicsLayer { scaleX = menuButtonScale; scaleY = menuButtonScale }) {
                            Icon(Icons.Default.MoreVert, "Browser menu", tint = MaterialTheme.colorScheme.onSurface)
                        }
                                if (showMenu) DropdownMenu(
                                    expanded = true,
                                    onDismissRequest = { showMenu = false },
                                    modifier = Modifier.clip(RoundedCornerShape(28.dp))
                                        .background((if (darkMode) Color(0xFF2C2C2E) else Color(0xFFF2F2F7)).copy(alpha = 0.96f))
                                        .border(1.dp, (if (darkMode) Color.White else Color.Black).copy(alpha = 0.09f), RoundedCornerShape(28.dp))
                                ) {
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
                                    DropdownMenuItem(text = { Text("Customize & Settings") }, leadingIcon = { Icon(Icons.Default.Tune, null) },
                                        onClick = { showMenu = false; showSettings = true })
                                }
                    }
                    }
                }
            }
            if (chromeHidden && !fullscreen) {
                Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(22.dp).navigationBarsPadding()
                    .pointerInput(Unit) { detectTapGestures { chromeHidden = false; toolbarCompact = false } }
                    .pointerInput(Unit) { detectHorizontalDragGestures(onHorizontalDrag = { _, _ -> chromeHidden = false; toolbarCompact = false }) })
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
                                        Modifier.weight(1f).clip(RoundedCornerShape(28.dp)).browserMaterialSurface(28.dp)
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
                                        Box(Modifier.fillMaxWidth().aspectRatio(1.48f).clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp))
                                            .background(if (darkMode) Color(0xFF17181D) else Color(0xFFF0F2F8))) {
                                            val preview = item.preview
                                            if (preview != null) Image(preview.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                                            else Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("orbit", color = Blue, fontSize = 25.sp, fontWeight = FontWeight.Bold) }
                                            if (item.pinned) Text("PINNED", color = Blue, fontSize = 9.sp, fontWeight = FontWeight.Bold,
                                                modifier = Modifier.align(Alignment.TopStart).padding(8.dp).background(surfaceColor, RoundedCornerShape(8.dp)).padding(horizontal = 7.dp, vertical = 4.dp))
                                        }
                                        Row(Modifier.fillMaxWidth().padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                            item.favicon?.let { Image(it.asImageBitmap(), null, Modifier.size(20.dp).clip(RoundedCornerShape(6.dp)), contentScale = ContentScale.Fit) } ?: Icon(Icons.Default.Public, null, tint = Muted, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Column(Modifier.weight(1f)) {
                                                Text(item.title, color = inkColor, fontWeight = FontWeight.Medium, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                                Text(displayAddress(item.url), color = Muted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            }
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
                        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(surfaceColor).clickable { activeId = item.id; showTabs = false }.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(88.dp, 66.dp).clip(RoundedCornerShape(16.dp)).background(if (darkMode) Color(0xFF17181D) else Color(0xFFF0F2F8)), contentAlignment = Alignment.Center) {
                                item.preview?.let { Image(it.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop) } ?: Text("O", color = Blue)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    item.favicon?.let { Image(it.asImageBitmap(), null, Modifier.size(16.dp).clip(RoundedCornerShape(4.dp)), contentScale = ContentScale.Fit) } ?: Icon(Icons.Default.Public, null, tint = Muted, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(item.title, color = inkColor, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Text(displayAddress(item.url), color = Muted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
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
        LaunchedEffect(editing, address) {
            val query = address.trim()
            if (!editing || query.isBlank() || query.contains("://") || (query.contains(".") && !query.contains(" "))) {
                liveSuggestions = emptyList()
            } else {
                delay(75)
                val cached = suggestionCache[query.lowercase()]
                val results = cached ?: withContext(Dispatchers.IO) {
                    runCatching {
                        val url = java.net.URL("https://suggestqueries.google.com/complete/search?client=firefox&q=" +
                            java.net.URLEncoder.encode(query, "UTF-8"))
                        (url.openConnection() as java.net.HttpURLConnection).run {
                            connectTimeout = 1200
                            readTimeout = 1200
                            requestMethod = "GET"
                            setRequestProperty("Accept", "application/json")
                            setRequestProperty("User-Agent", "OrbitBrowser/1.0 Android")
                            try {
                                inputStream.bufferedReader().use { reader ->
                                    val response = JSONArray(reader.readText())
                                    val values = response.optJSONArray(1) ?: JSONArray()
                                    (0 until values.length()).map { values.optString(it) }.filter { it.isNotBlank() }.take(8)
                                }
                            } finally { disconnect() }
                        }
                    }.getOrDefault(emptyList())
                }
                if (results.isNotEmpty()) {
                    suggestionCache[query.lowercase()] = results
                    if (suggestionCache.size > 36) suggestionCache.remove(suggestionCache.keys.first())
                }
                if (editing && address.trim() == query) liveSuggestions = results
            }
        }
        AnimatedVisibility(
            visible = editing,
            enter = fadeIn(tween(150)) + slideInVertically(initialOffsetY = { it / 3 }, animationSpec = browserSoftSpring()),
            exit = fadeOut(tween(110)) + slideOutVertically(targetOffsetY = { it / 5 }, animationSpec = browserSoftSpring())
        ) {
            Box(
                Modifier.fillMaxSize().zIndex(20f).background(pageColor)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 18.dp, vertical = 10.dp)
            ) {
                Column(Modifier.fillMaxSize()) {
                    Row(
                        Modifier.fillMaxWidth().height(58.dp)
                            .clip(RoundedCornerShape(30.dp))
                            .background(if (darkMode) Color(0xFF2C2C2E) else Color.White)
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f), RoundedCornerShape(30.dp))
                            .padding(start = 4.dp, end = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { editing = false; keyboard?.hide() }) {
                            Icon(Icons.Default.ArrowBack, "Close search", tint = inkColor)
                        }
                        BasicTextField(
                            value = address,
                            onValueChange = { address = it },
                            modifier = Modifier.weight(1f).focusRequester(addressFocusRequester),
                            singleLine = true,
                            textStyle = TextStyle(color = inkColor, fontSize = 17.sp),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { navigate(address) }),
                            decorationBox = { inner -> Box {
                                if (address.isEmpty()) Text("Search Google or enter address", color = Muted)
                                inner()
                            } }
                        )
                        if (address.isNotEmpty()) IconButton(onClick = { address = "" }) {
                            Icon(Icons.Default.Close, "Clear", tint = Muted)
                        } else IconButton(onClick = { launchVoiceSearch() }) {
                            Icon(Icons.Default.Mic, "Voice search", tint = Muted)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    AnimatedContent(
                        targetState = liveSuggestions,
                        transitionSpec = { fadeIn(tween(120)) togetherWith fadeOut(tween(90)) },
                        label = "live-google-suggestions"
                    ) { suggestions ->
                        Column(Modifier.fillMaxWidth()) {
                            suggestions.forEachIndexed { index, suggestion ->
                                Row(
                                    Modifier.fillMaxWidth().heightIn(min = 54.dp)
                                        .clickable { address = suggestion; navigate(suggestion) }
                                        .padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.Search, null, tint = Muted, modifier = Modifier.size(20.dp))
                                    Spacer(Modifier.width(16.dp))
                                    Text(suggestion, color = inkColor, fontSize = 15.sp, modifier = Modifier.weight(1f), maxLines = 2)
                                    Icon(Icons.Default.NorthWest, null, tint = Muted, modifier = Modifier.size(17.dp))
                                }
                                if (index != suggestions.lastIndex) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                            }
                        }
                    }
                    if (address.isBlank()) {
                        Spacer(Modifier.height(18.dp))
                        Text("Quick access", color = Muted, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = 12.dp, bottom = 6.dp))
                        shortcuts.take(6).forEach { shortcut ->
                            val host = displayAddress(shortcut).ifBlank { shortcut }
                            TextButton(onClick = { editing = false; keyboard?.hide(); navigate(shortcut) }, modifier = Modifier.fillMaxWidth()) {
                                Icon(Icons.Default.Public, null)
                                Spacer(Modifier.width(12.dp))
                                Text(host, modifier = Modifier.weight(1f), maxLines = 1)
                                Icon(Icons.Default.ArrowOutward, null)
                            }
                        }
                    } else if (liveSuggestions.isEmpty()) {
                        val recentMatches = history.filter { it.contains(address, true) || displayAddress(it).contains(address, true) }.take(4)
                        recentMatches.forEach { recent ->
                            TextButton(onClick = { editing = false; keyboard?.hide(); navigate(recent) }, modifier = Modifier.fillMaxWidth()) {
                                Icon(Icons.Default.History, null)
                                Spacer(Modifier.width(12.dp))
                                Text(displayAddress(recent), modifier = Modifier.weight(1f), maxLines = 1)
                            }
                        }
                    }
                }
            }
        }

        if (showSettings) Dialog(onDismissRequest = { showSettings = false }, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
            Column(Modifier.fillMaxSize().background(pageColor).windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).imePadding()) {
                Text("ORBIT · BROWSER", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 6.dp, bottom = 8.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Settings", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = { showSettings = false }) { Icon(Icons.Default.Close, "Close settings") }
                }
                Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("General", "Privacy", "Appearance").forEachIndexed { index, label ->
                        FilterChip(selected = settingsTab == index, onClick = { settingsTab = index }, label = { Text(label) }, shape = RoundedCornerShape(50))
                    }
                }
                when (settingsTab) {
                    0 -> Column(Modifier.fillMaxWidth()) {
                        Text("Search engine", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("google" to "Google", "duckduckgo" to "DuckDuckGo", "startpage" to "Startpage", "custom" to "Custom").forEach { (value, label) ->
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
                        Text("Google is the default search provider for Orbit.", style = MaterialTheme.typography.bodySmall,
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
                        Text("Page-level ad and tracker filtering is disabled to keep WebView lightweight and stable. Google is the default search engine.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp))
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
                        Text("Toolbar layout", style = MaterialTheme.typography.labelLarge)
                        Text("Safari-style bottom controls are enabled by default. The toolbar contracts while scrolling and expands when you scroll back up.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 8.dp))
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
    onActivateSearch: () -> Unit,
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
    val page = if (darkMode) Color(0xFF1C1C1E) else Color(0xFFF2F2F7)
    val surface = if (darkMode) Color(0xFF2C2C2E) else Color.White
    val outline = if (darkMode) Color(0xFF48484A) else Color(0xFFD1D1D6)

    Column(
        Modifier.fillMaxSize()
            .background(page)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(top = 34.dp, bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(28.dp))
        Text(
            text = "orbit",
            color = ink,
            fontSize = 43.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-2.2).sp
        )
        Spacer(Modifier.height(42.dp))
        Row(
            Modifier.fillMaxWidth()
                .height(searchSize.coerceIn(72, 104).dp * 0.68f)
                .clip(RoundedCornerShape(50))
                .background(surface)
                .border(1.dp, outline.copy(alpha = 0.55f), RoundedCornerShape(50))
                .clickable { onActivateSearch() }
                .padding(start = 18.dp, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Default.Search, "Search", tint = muted, modifier = Modifier.size(22.dp))
            Spacer(Modifier.width(13.dp))
            Text("Search or enter address", color = muted, fontSize = 15.sp, modifier = Modifier.weight(1f), maxLines = 1)
            IconButton(onClick = onActivateSearch) {
                Icon(Icons.Default.ArrowForward, "Search", tint = ink)
            }
        }

        Spacer(Modifier.height(32.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Your shortcuts", color = ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onAdd, contentPadding = PaddingValues(horizontal = 8.dp)) {
                Icon(Icons.Default.Add, null, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(4.dp))
                Text("Add")
            }
        }
        Spacer(Modifier.height(8.dp))
        shortcuts.chunked(count).forEach { rowPins ->
            Row(
                Modifier.fillMaxWidth().padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                rowPins.forEach { link ->
                    val host = runCatching { java.net.URI(link).host?.removePrefix("www.") }.getOrNull() ?: link
                    Column(
                        Modifier.weight(1f)
                            .clip(shape)
                            .background(surface)
                            .combinedClickable(onClick = { onOpen(link) }, onLongClick = { onEditPin(link) })
                            .padding(vertical = 14.dp, horizontal = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            Modifier.size(42.dp).clip(RoundedCornerShape(15.dp))
                                .background(if (darkMode) Color(0xFF3A3A3C) else Color(0xFFE5E5EA)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                host.firstOrNull()?.uppercase() ?: "•",
                                color = if (darkMode) Color(0xFFE6E6E8) else MaterialTheme.colorScheme.onSecondaryContainer,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(host, color = ink, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                repeat(count - rowPins.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        if (shortcuts.isEmpty()) {
            Text("Add your favourite websites to get started.", color = muted, fontSize = 13.sp)
        }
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
