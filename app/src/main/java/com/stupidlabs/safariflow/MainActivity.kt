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
    var title by mutableStateOf("Start Page")
    var progress by mutableIntStateOf(0)
    var web: WebView? = null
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
    var themeMode by remember { mutableStateOf(prefs.getString("theme_mode", if (prefs.getBoolean("dark_mode", false)) "dark" else "system") ?: "system") }
    val systemDark = androidx.compose.foundation.isSystemInDarkTheme()
    val darkMode = when (themeMode) {
        "light" -> false
        "dark" -> true
        else -> systemDark
    }
    val shortcuts = remember { mutableStateListOf<String>().apply { addAll(prefs.getStringSet("shortcuts", setOf("https://google.com","https://youtube.com","https://wikipedia.org")) ?: emptySet()) } }
    val readingList = remember { mutableStateListOf<String>().apply { addAll(prefs.getStringSet("reading_list", emptySet()) ?: emptySet()) } }
    val history = remember { mutableStateListOf<String>().apply { addAll(prefs.getStringSet("history", emptySet()) ?: emptySet()) } }
    var progress by remember { mutableIntStateOf(0) }
    var canBack by remember { mutableStateOf(false) }
    var canForward by remember { mutableStateOf(false) }
    var chromeCompact by remember { mutableStateOf(false) }
    val chromeHeight by animateDpAsState(if (chromeCompact) 38.dp else 46.dp, browserSpring(), label = "chrome-height")
    val addressHeight by animateDpAsState(if (editing) 52.dp else chromeHeight, browserSpring(), label = "address-height")
    val chromeControlSize by animateDpAsState(if (chromeCompact) 36.dp else navControlSize, browserSpring(), label = "chrome-controls")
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
        val target = when {
            q.startsWith("https://") || q.startsWith("http://") -> q
            q.contains(".") && !q.contains(" ") -> "https://$q"
            else -> "https://search.brave.com/search?q=" + java.net.URLEncoder.encode(q, "UTF-8")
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
        item.web?.destroy()
        tabs.remove(item)
        if (tabs.isEmpty()) newTab() else if (activeId == item.id) activeId = tabs.last().id
        persistTabs()
    }
    LaunchedEffect(Unit) { adBlocker.load(); protectionStatus = "Maintained ad and tracker domain lists; automatic daily refresh" }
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

    val pageColor = if (darkMode) Color(0xFF111216) else Color(0xFFF5F5F7)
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
    MaterialTheme(colorScheme = browserColorScheme(context, darkMode, themeMode == "dynamic")) {
        Column(Modifier.fillMaxSize().background(pageColor).windowInsetsPadding(WindowInsets.safeDrawing).imePadding()) {
            if (!fullscreen) {
                if (progress in 1..99) LinearProgressIndicator(
                    progress = { animatedProgress },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp).height(3.dp).clip(RoundedCornerShape(3.dp)),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                )
                Row(
                    Modifier.fillMaxWidth().animateContentSize(browserSpring()).padding(horizontal = if (screenWidthDp < 360) 6.dp else 12.dp, vertical = if (chromeCompact) 4.dp else 8.dp)
                        .pointerInput(activeId, tabs.size, gestureEnabled, gestureSensitivity) {
                            if (gestureEnabled) {
                                var dx=0f; var dy=0f
                                detectDragGestures(onDrag={ change,delta -> dx+=delta.x; dy+=delta.y; change.consume() },onDragEnd={
                                    val threshold=gestureSensitivity*density
                                    if(kotlin.math.abs(dx)>threshold && tabs.size>1){
                                        val i=tabs.indexOfFirst{it.id==activeId}; val n=(i+if(dx<0)1 else -1).coerceIn(0,tabs.lastIndex); activeId=tabs[n].id
                                    } else if(dy < -threshold){
                                        val t=active()
                                        if(t!=null){
                                            if(t.kind!=TabKind.PRIVATE){val closed=ClosedTab(t.url,t.title,t.group,t.kind.name);closedTabs.add(0,closed);lastClosed=closed;showUndo=true}
                                            t.web?.destroy(); tabs.remove(t); if(tabs.isEmpty())newTab() else activeId=tabs.last().id; newTab()
                                        }
                                    }
                                    dx=0f; dy=0f
                                })
                            }
                        }.padding(horizontal = 4.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick={active()?.web?.goBack()}, enabled=canBack, modifier=Modifier.size(chromeControlSize)) {
                        Icon(Icons.Default.ArrowBack, "Back", tint=if(canBack) Blue else Muted)
                    }
                    Row(
                        Modifier.weight(1f).height(addressHeight).clip(RoundedCornerShape(24.dp)).browserMaterialSurface(24.dp)
                            .graphicsLayer { scaleX = addressPressScale; scaleY = addressPressScale }
                            .animateContentSize(browserSpring())
                            .clickable(interactionSource = addressInteractionSource, indication = null) {
                                editing=true; address=active()?.url?.takeUnless{it=="about:blank"} ?: ""
                            }
                            .padding(start=12.dp, end=4.dp),
                        verticalAlignment=Alignment.CenterVertically
                    ) {
                        Icon(if(editing || address.isBlank()) Icons.Default.Search else if(address.startsWith("https://")) Icons.Default.Lock else Icons.Default.Language,
                            null, tint=Muted, modifier=Modifier.size(17.dp))
                        Spacer(Modifier.width(8.dp))
                        if(editing) {
                            Text(address.ifBlank { "Search or type a URL" }, color=if(address.isBlank()) Muted else inkColor,
                                fontSize=13.sp, maxLines=1, overflow=TextOverflow.Ellipsis, modifier=Modifier.weight(1f))
                            IconButton(onClick={navigate(address)}, modifier=Modifier.size(36.dp)){Icon(Icons.Default.ArrowForward,"Go",tint=Blue)}
                        } else {
                            Text(if (address.startsWith("https://search.brave.com/search")) "search.brave.com" else displayAddress(address).ifBlank{"Search or website"},
                                color=if(address.isBlank()) Muted else inkColor,fontSize=13.sp,maxLines=1,
                                overflow=TextOverflow.Ellipsis,modifier=Modifier.weight(1f))
                            IconButton(onClick={if (progress in 1..99) active()?.web?.stopLoading() else active()?.web?.reload()},modifier=Modifier.size(36.dp)){Icon(if (progress in 1..99) Icons.Default.Close else Icons.Default.Refresh, if (progress in 1..99) "Stop" else "Reload",tint=Muted,modifier=Modifier.size(18.dp))}
                        }
                    }
                    AnimatedVisibility(
                        visible = !editing,
                        enter = fadeIn(browserSoftSpring()) + expandHorizontally(animationSpec = browserSoftSpring()),
                        exit = fadeOut(browserSoftSpring()) + shrinkHorizontally(animationSpec = browserSoftSpring())
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box {
                                IconButton(onClick={showTabs=true},modifier=Modifier.size(chromeControlSize)) {
                                    Box(Modifier.size(22.dp).border(1.5.dp, inkColor, RoundedCornerShape(5.dp)),
                                        contentAlignment = Alignment.Center) {
                                        Text(tabs.size.toString(), color = inkColor, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }
                            }
                            IconButton(onClick={showMenu=true},modifier=Modifier.size(chromeControlSize)){Icon(Icons.Default.MoreVert,"More",tint=inkColor)}
                        }
                    }
                }
                if (toolbarRows > 1) Row(Modifier.fillMaxWidth().padding(horizontal=18.dp),horizontalArrangement=Arrangement.SpaceEvenly){
                    BrowserAction(Icons.Default.Home,"Home",true){active()?.web?.loadUrl("about:blank")}
                    BrowserAction(Icons.Default.Share,"Share",address.isNotBlank()){val i=android.content.Intent(android.content.Intent.ACTION_SEND).apply{type="text/plain";putExtra(android.content.Intent.EXTRA_TEXT,address)};context.startActivity(android.content.Intent.createChooser(i,"Share page"))}
                    BrowserAction(Icons.Default.BookmarkBorder,"Bookmark",address.isNotBlank()){if(address.isNotBlank()&&address !in bookmarks){bookmarks.add(address);prefs.edit().putStringSet("bookmarks",bookmarks.toSet()).apply()}}
                    BrowserAction(Icons.Default.FindInPage,"Find",address.isNotBlank()){showFind=true}
                    BrowserAction(Icons.Default.Tune,"Controls",true){showSettings=true}
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                val tab = active()
                AnimatedContent(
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
                        StartPage(shortcuts = shortcuts, darkMode = darkMode, onSearch = { editing = true; address = it }, onOpen = { navigate(it) }, onAdd = { showAddShortcut = true }, onVoice = { launchVoiceSearch() })
                    } else {
                        key(displayedTab.id) {
                            AndroidView(
                                modifier = Modifier.fillMaxSize(),
                                factory = { ctx ->
                                    WebView(ctx).apply {
                                        layoutParams = ViewGroup.LayoutParams(-1, -1)
                                        settings.javaScriptEnabled = true
                                        CookieManager.getInstance().setAcceptCookie(true)
                                        CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                                        settings.javaScriptCanOpenWindowsAutomatically = !popupBlock
                                        settings.setSupportMultipleWindows(!popupBlock)
                                        settings.domStorageEnabled = true
                                        settings.loadsImagesAutomatically = true
                                        settings.cacheMode = WebSettings.LOAD_DEFAULT
                                        settings.offscreenPreRaster = true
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
                                                chromeCompact = false
                                                displayedTab.url = url ?: displayedTab.url; address = displayedTab.url; progress = 5
                                            }
                                            override fun onPageFinished(view: WebView?, url: String?) {
                                                val pageView = view ?: return
                                                displayedTab.url = url ?: displayedTab.url; displayedTab.title = pageView.title ?: displayedTab.url; address = displayedTab.url
                                                canBack = pageView.canGoBack(); canForward = pageView.canGoForward()
                                                progress = 100; persistTabs()
                                                pageView.evaluateJavascript(if (url?.contains("youtube.com") == true) YOUTUBE_COSMETIC_FILTER else GENERIC_COSMETIC_FILTER, null)
                                                pageView.post {
                                                    runCatching {
                                                        if (pageView.width > 0 && pageView.height > 0) {
                                                            val thumb = Bitmap.createBitmap(360, 240, Bitmap.Config.RGB_565)
                                                            val canvas = Canvas(thumb)
                                                            canvas.scale(360f / pageView.width, 240f / pageView.height)
                                                            pageView.draw(canvas)
                                                            displayedTab.preview = thumb
                                                        }
                                                    }
                                                }
                                            }
                                            override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): WebResourceResponse? {
                                                val host = request?.url?.host ?: return null
                                                if (adBlock && !isBraveSearchHost(host) && adBlocker.shouldBlock(host)) return WebResourceResponse("text/plain","utf-8",204,"Blocked",emptyMap(),java.io.ByteArrayInputStream(ByteArray(0)))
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
                                            if (scrollY > oldScrollY + 4) chromeCompact = true
                                            else if (scrollY < oldScrollY - 4) chromeCompact = false
                                        }
                                        displayedTab.web = this
                                        loadUrl(displayedTab.url)
                                    }
                                }
                            )
                        }
                    }
                }
            }

        }
        if (showMenu) DropdownMenu(expanded = true, onDismissRequest = { showMenu = false }) {
            DropdownMenuItem(text = { Text("New tab") }, leadingIcon = { Icon(Icons.Default.Add, null) },
                onClick = { showMenu = false; newTab() })
            DropdownMenuItem(text = { Text("Bookmarks") }, leadingIcon = { Icon(Icons.Default.Bookmarks, null) },
                onClick = { showMenu = false; showBookmarks = true })
            DropdownMenuItem(text = { Text("Forward") }, leadingIcon = { Icon(Icons.Default.ArrowForward, null) },
                onClick = { showMenu = false; if(canForward) active()?.web?.goForward() })
            DropdownMenuItem(text = { Text("Reload") }, leadingIcon = { Icon(Icons.Default.Refresh, null) },
                onClick = { showMenu = false; active()?.web?.reload() })
            DropdownMenuItem(text = { Text("Ask Gemini") }, leadingIcon = { Icon(Icons.Default.AutoAwesome, null) },
                onClick = { showMenu = false; newTab(); navigate("https://gemini.google.com/app") })
            DropdownMenuItem(text = { Text("Gmail") }, leadingIcon = { Icon(Icons.Default.Mail, null) },
                onClick = { showMenu = false; newTab(); navigate("https://mail.google.com") })
            DropdownMenuItem(text = { Text("Google Drive") }, leadingIcon = { Icon(Icons.Default.Cloud, null) },
                onClick = { showMenu = false; newTab(); navigate("https://drive.google.com") })
            DropdownMenuItem(text = { Text("Google Translate") }, leadingIcon = { Icon(Icons.Default.Translate, null) },
                onClick = { showMenu = false; newTab(); navigate("https://translate.google.com") })
            DropdownMenuItem(text = { Text("Reading list") }, leadingIcon = { Icon(Icons.Default.MenuBook, null) }, onClick = { showMenu = false; showReadingList = true })
            DropdownMenuItem(text = { Text("Save to reading list") }, leadingIcon = { Icon(Icons.Default.BookmarkAdd, null) }, onClick = { showMenu = false; if (address.isNotBlank() && address !in readingList) { readingList.add(0, address); prefs.edit().putStringSet("reading_list", readingList.toSet()).apply() } })
            DropdownMenuItem(text = { Text(if (darkMode) "Light appearance" else "Dark appearance") }, leadingIcon = { Icon(Icons.Default.DarkMode, null) }, onClick = { themeMode = if (darkMode) "light" else "dark"; prefs.edit().putString("theme_mode", themeMode).apply(); showMenu = false })
            DropdownMenuItem(text = { Text("Add current page to shortcuts") }, leadingIcon = { Icon(Icons.Default.Add, null) }, onClick = { shortcutInput = address; showMenu = false; showAddShortcut = true })
            DropdownMenuItem(text = { Text("Tabs and groups") }, leadingIcon = { Icon(Icons.Default.Tab,null) }, onClick={showMenu=false;showTabs=true})
            DropdownMenuItem(text = { Text("Settings / Control Center") }, leadingIcon = { Icon(Icons.Default.Tune,null) }, onClick={showMenu=false;showSettings=true})
            DropdownMenuItem(text = { Text("Private tab") }, leadingIcon = { Icon(Icons.Default.VisibilityOff,null) }, onClick={showMenu=false;newTab(TabKind.PRIVATE)})
            DropdownMenuItem(text = { Text("Safe workspace") }, leadingIcon = { Icon(Icons.Default.Shield,null) }, onClick={showMenu=false;newTab(TabKind.SAFE)})
            DropdownMenuItem(text = { Text("Find in page") }, leadingIcon = { Icon(Icons.Default.FindInPage,null) }, onClick={showMenu=false;showFind=true})
            DropdownMenuItem(text = { Text("Desktop site") }, leadingIcon = { Icon(Icons.Default.Computer,null) }, onClick={desktop=!desktop;active()?.web?.settings?.userAgentString=if(desktop) WebSettings.getDefaultUserAgent(context).replace("Mobile","X11; Linux x86_64") else WebSettings.getDefaultUserAgent(context);active()?.web?.reload();showMenu=false})
            DropdownMenuItem(text = { Text("Fullscreen") }, leadingIcon = { Icon(Icons.Default.Fullscreen,null) }, onClick={fullscreen=!fullscreen;showMenu=false})
            DropdownMenuItem(text = { Text("Reading list") }, leadingIcon = { Icon(Icons.Default.MenuBook,null) }, onClick={showMenu=false;showLibrary="Reading list"})
            DropdownMenuItem(text = { Text("History") }, leadingIcon = { Icon(Icons.Default.History,null) }, onClick={showMenu=false;showLibrary="History"})
            DropdownMenuItem(text = { Text("Scrapbook") }, leadingIcon = { Icon(Icons.Default.Collections,null) }, onClick={showMenu=false;showLibrary="Scrapbook"})
            DropdownMenuItem(text = { Text("Downloads") }, leadingIcon = { Icon(Icons.Default.Download,null) }, onClick={showMenu=false;showLibrary="Downloads"})
            DropdownMenuItem(text = { Text("Save selected text to scrapbook") }, leadingIcon = { Icon(Icons.Default.Collections,null) }, onClick={showMenu=false;active()?.web?.evaluateJavascript("(function(){return window.getSelection().toString()})()"){ value -> val clean=value?.trim()?.trim('"') ?: ""; if(clean.isNotBlank() && clean!="null"){snippets.add(0,clean+"\n"+address);prefs.edit().putStringSet("snippets",snippets.toSet()).apply()} }})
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
                        tabs.filter { it.kind != TabKind.PRIVATE && !it.pinned }.toList().forEach { it.web?.destroy(); tabs.remove(it) }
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
            Surface(Modifier.fillMaxSize().animateContentSize(browserSoftSpring()), color = MaterialTheme.colorScheme.surface) {
                Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 20.dp, vertical = 12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(onClick = { editing = false; keyboard?.hide() }) { Icon(Icons.Default.ArrowBack, "Close search") }
                        Text("Search", style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.weight(1f))
                        Text("Brave", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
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
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                            keyboardActions = KeyboardActions(onGo = { navigate(address) }),
                            decorationBox = { inner -> Box {
                                if (address.isEmpty()) Text("Search Brave or enter a website", color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                    Surface(shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                        Column(Modifier.fillMaxWidth().padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.AutoAwesome, null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(8.dp))
                                Text("Brave AI answers", style = MaterialTheme.typography.titleSmall)
                            }
                            Spacer(Modifier.height(6.dp))
                            Text("AI summaries appear in Brave Search when available. JavaScript, DOM storage and cookies are enabled for search sessions.",
                                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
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
                }
            }
        }

        if (showSettings) ModalBottomSheet(
            onDismissRequest = { showSettings = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            Column(Modifier.fillMaxWidth().heightIn(max = 560.dp).padding(horizontal = 20.dp).navigationBarsPadding().imePadding()) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Settings", style = MaterialTheme.typography.headlineSmall)
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = { showSettings = false }) { Icon(Icons.Default.Close, "Close settings") }
                }
                Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("General", "Privacy", "Appearance").forEachIndexed { index, label ->
                        FilterChip(selected = settingsTab == index, onClick = { settingsTab = index }, label = { Text(label) },
                            leadingIcon = if (settingsTab == index) ({ Icon(Icons.Default.Check, null, Modifier.size(16.dp)) }) else null)
                    }
                }
                when (settingsTab) {
                    0 -> Column(Modifier.fillMaxWidth()) {
                        Text("Search engine", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Surface(Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 10.dp), shape = RoundedCornerShape(18.dp), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                            Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Default.Search, null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text("Brave Search", style = MaterialTheme.typography.titleSmall)
                                    Text("Default for address bar and new tab searches", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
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
                        if (updateDownloadId >= 0L) {
                            TextButton(onClick = { updateStatus = OrbitUpdates.installDownloaded(context, updateDownloadId) }) {
                                Icon(Icons.Default.InstallMobile, null); Spacer(Modifier.width(8.dp)); Text("Install downloaded update")
                            }
                        }
                    }
                    1 -> Column(Modifier.fillMaxWidth()) {
                        SettingRow("Ad and tracker blocker", adBlock) { enabled ->
                            adBlock = enabled
                            prefs.edit().putBoolean("ad_block", enabled).apply()
                            active()?.web?.reload()
                        }
                        Text(protectionStatus, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp))
                        Text("Brave Search and its AI result resources are allowlisted. Network filtering uses EasyList, EasyPrivacy and hosts rules.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp))
                        TextButton(onClick = {
                            protectionStatus = "Updating filter lists…"
                            adBlocker.refresh { ok -> (context as? Activity)?.runOnUiThread {
                                protectionStatus = if (ok) "Protection lists updated" else "Update failed; existing lists retained"
                            } }
                        }) { Icon(Icons.Default.Refresh, null); Spacer(Modifier.width(8.dp)); Text("Update protection lists") }
                        OutlinedButton(onClick = { showClearDataConfirm = true }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                            Icon(Icons.Default.DeleteSweep, null); Spacer(Modifier.width(8.dp)); Text("Clear browsing data")
                        }
                    }
                    else -> Column(Modifier.fillMaxWidth()) {
                        Text("Theme", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("system" to "System", "light" to "Light", "dark" to "Dark", "dynamic" to "Dynamic").forEach { (value, label) ->
                                FilterChip(selected = themeMode == value, onClick = { themeMode = value; prefs.edit().putString("theme_mode", value).apply() }, label = { Text(label) })
                            }
                        }
                        Text("Dynamic color uses Android wallpaper colors on Android 12 and newer.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(10.dp))
                        Text("Toolbar rows: $toolbarRows", style = MaterialTheme.typography.labelLarge)
                        Slider(toolbarRows.toFloat(), { toolbarRows = it.toInt().coerceIn(1, 2); prefs.edit().putInt("toolbar_rows", toolbarRows).apply() }, valueRange = 1f..2f, steps = 0)
                        Text("Gesture sensitivity: ${gestureSensitivity.toInt()}", style = MaterialTheme.typography.labelLarge)
                        Slider(gestureSensitivity, { gestureSensitivity = it; prefs.edit().putFloat("gesture_sensitivity", it).apply() }, valueRange = 35f..120f)
                        Text("Page text size: ${textScale.toInt()}%", style = MaterialTheme.typography.labelLarge)
                        Slider(textScale, { textScale = it; prefs.edit().putFloat("text_scale", it).apply(); active()?.web?.settings?.textZoom = it.toInt() }, valueRange = 75f..175f)
                        TextButton(onClick = { fullscreen = !fullscreen; showSettings = false }) { Text("Toggle fullscreen") }
                    }
                }
                Spacer(Modifier.height(12.dp))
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
        if (showAddShortcut) AlertDialog(onDismissRequest = { showAddShortcut = false }, title = { Text("Add shortcut") }, text = { OutlinedTextField(value = shortcutInput, onValueChange = { shortcutInput = it }, singleLine = true, label = { Text("Website or domain") }) }, confirmButton = { TextButton(onClick = { val raw = shortcutInput.trim(); val url = if (raw.startsWith("http://") || raw.startsWith("https://")) raw else "https://$raw"; if (raw.isNotBlank() && url !in shortcuts) { shortcuts.add(url); prefs.edit().putStringSet("shortcuts", shortcuts.toSet()).apply() }; showAddShortcut = false }) { Text("Add") } }, dismissButton = { TextButton(onClick = { showAddShortcut = false }) { Text("Cancel") } })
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

@Composable
private fun StartPage(shortcuts: List<String>, darkMode: Boolean, onSearch: (String) -> Unit, onOpen: (String) -> Unit, onAdd: () -> Unit, onVoice: () -> Unit) {
    val page = MaterialTheme.colorScheme.surfaceContainerLowest
    val surface = MaterialTheme.colorScheme.surfaceContainerLow
    val ink = if (darkMode) Color(0xFFF7F7F8) else Color(0xFF17181B)
    val muted = if (darkMode) Color(0xFF9A9EAA) else Color(0xFF697181)
    val edge = MaterialTheme.colorScheme.outlineVariant
    BoxWithConstraints(Modifier.fillMaxSize().background(page)) {
        val compact = maxWidth < 360.dp || maxHeight < 650.dp
        Column(
            Modifier.fillMaxWidth().widthIn(max = 560.dp).align(Alignment.TopCenter)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = if (maxWidth < 360.dp) 20.dp else 26.dp)
                .padding(top = if (compact) 54.dp else 86.dp, bottom = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("orbit", fontSize = if (compact) 34.sp else 40.sp, fontWeight = FontWeight.Bold,
                color = ink, letterSpacing = (-2).sp)
            Spacer(Modifier.height(if (compact) 30.dp else 42.dp))
            Row(
                Modifier.fillMaxWidth().height(64.dp).clip(RoundedCornerShape(34.dp))
                    .browserMaterialSurface(28.dp)
                    .clickable { onSearch("") }.padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Search, null, tint = Blue, modifier = Modifier.size(23.dp))
                Spacer(Modifier.width(14.dp))
                Text("Search Brave or type a URL", color = muted, fontSize = 15.sp,
                    modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                IconButton(onClick = onVoice) { Icon(Icons.Default.Mic, "Voice search", tint = muted, modifier = Modifier.size(21.dp)) }
            }
            if (shortcuts.isNotEmpty()) {
                Spacer(Modifier.height(if (compact) 28.dp else 38.dp))
                Column(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
                        .background(surface).border(1.dp, edge, RoundedCornerShape(24.dp))
                        .padding(horizontal = 10.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    shortcuts.take(8).chunked(3).forEach { shortcutRow ->
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            shortcutRow.forEach { link ->
                                val host = runCatching { java.net.URI(link).host?.removePrefix("www.") }.getOrNull() ?: link
                                Column(
                                    Modifier.weight(1f).clip(RoundedCornerShape(18.dp)).clickable { onOpen(link) }.padding(vertical = 5.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Box(Modifier.size(48.dp).clip(RoundedCornerShape(18.dp))
                                        .background(MaterialTheme.colorScheme.secondaryContainer), contentAlignment = Alignment.Center) {
                                        Text(host.take(1).uppercase(), color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            fontWeight = FontWeight.Bold, fontSize = 18.sp)
                                    }
                                    Spacer(Modifier.height(7.dp))
                                    Text(host, color = ink, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            repeat(3 - shortcutRow.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Add, null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(8.dp))
                        TextButton(onClick = onAdd) { Text("Add shortcut") }
                    }
                }
            }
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
