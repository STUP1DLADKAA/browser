package com.stupidlabs.safariflow

import android.graphics.Bitmap
import android.os.Bundle
import android.view.ViewGroup
import android.webkit.*
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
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

private val Blue = Color(0xFF087FF5)
private val Ink = Color(0xFF17202C)
private val Muted = Color(0xFF7D8794)
private val Page = Color(0xFFF4F5F7)

private class BrowserTab(val id: Int, var url: String = "about:blank") {
    var title by mutableStateOf("Start Page")
    var progress by mutableIntStateOf(0)
    var web: WebView? = null
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(244,245,247)
        window.navigationBarColor = android.graphics.Color.rgb(244,245,247)
        window.decorView.systemUiVisibility =
            android.view.View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR or android.view.View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
        setContent { BrowserApp() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BrowserApp() {
    val context = LocalContext.current
    val keyboard = LocalSoftwareKeyboardController.current
    val prefs = remember { context.getSharedPreferences("browser", 0) }
    val tabs = remember { mutableStateListOf<BrowserTab>() }
    val bookmarks = remember {
        mutableStateListOf<String>().apply { addAll(prefs.getStringSet("bookmarks", emptySet()) ?: emptySet()) }
    }
    var nextId by remember { mutableIntStateOf(1) }
    var activeId by remember { mutableIntStateOf(0) }
    var address by remember { mutableStateOf("") }
    var editing by remember { mutableStateOf(false) }
    var showTabs by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    var showBookmarks by remember { mutableStateOf(false) }
    var showReadingList by remember { mutableStateOf(false) }
    var showAddShortcut by remember { mutableStateOf(false) }
    var shortcutInput by remember { mutableStateOf("") }
    var darkMode by remember { mutableStateOf(prefs.getBoolean("dark_mode", false)) }
    val shortcuts = remember { mutableStateListOf<String>().apply { addAll(prefs.getStringSet("shortcuts", setOf("https://google.com","https://youtube.com","https://wikipedia.org")) ?: emptySet()) } }
    val readingList = remember { mutableStateListOf<String>().apply { addAll(prefs.getStringSet("reading_list", emptySet()) ?: emptySet()) } }
    val history = remember { mutableStateListOf<String>().apply { addAll(prefs.getStringSet("history", emptySet()) ?: emptySet()) } }
    var progress by remember { mutableIntStateOf(0) }
    var canBack by remember { mutableStateOf(false) }
    var canForward by remember { mutableStateOf(false) }

    fun active() = tabs.firstOrNull { it.id == activeId }
    fun newTab() {
        val t = BrowserTab(nextId++)
        tabs.add(t); activeId = t.id; address = ""; progress = 0
    }
    fun navigate(input: String) {
        val q = input.trim()
        if (q.isEmpty()) return
        val target = when {
            q.startsWith("https://") || q.startsWith("http://") -> q
            q.contains(".") && !q.contains(" ") -> "https://$q"
            else -> "https://www.google.com/search?q=" + java.net.URLEncoder.encode(q, "UTF-8")
        }
        val t = active() ?: return
        t.url = target; address = target; editing = false; keyboard?.hide()
        if (target !in history) { history.add(0, target); while (history.size > 100) history.removeAt(history.lastIndex); prefs.edit().putStringSet("history", history.toSet()).apply() }
        t.web?.loadUrl(target)
    }
    LaunchedEffect(Unit) { if (tabs.isEmpty()) newTab() }
    LaunchedEffect(activeId) {
        val t = active()
        address = t?.url?.takeUnless { it == "about:blank" } ?: ""
        progress = t?.progress ?: 0
        canBack = t?.web?.canGoBack() == true
        canForward = t?.web?.canGoForward() == true
    }
    BackHandler(enabled = canBack) { active()?.web?.goBack() }

    val pageColor = if (darkMode) Color(0xFF101318) else Page
    val surfaceColor = if (darkMode) Color(0xFF1B2028) else Color.White
    val inkColor = if (darkMode) Color(0xFFF1F3F6) else Ink
    MaterialTheme(colorScheme = if (darkMode) darkColorScheme(primary = Color(0xFF80B7FF), background = pageColor, surface = surfaceColor, onSurface = inkColor) else lightColorScheme(primary = Blue, background = pageColor, surface = surfaceColor, onSurface = inkColor)) {
        Column(Modifier.fillMaxSize().background(pageColor)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 15.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(
                    Modifier.weight(1f).height(48.dp).animateContentSize(animationSpec = spring(stiffness = 500f, dampingRatio = 0.86f)).clip(RoundedCornerShape(17.dp)).background(surfaceColor)
                        .clickable { editing = true; address = active()?.url?.takeUnless { it == "about:blank" } ?: "" }
                        .padding(horizontal = 13.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Search, null, tint = Muted, modifier = Modifier.size(19.dp))
                    Spacer(Modifier.width(9.dp))
                    if (editing) {
                        BasicTextField(
                            value = address, onValueChange = { address = it }, modifier = Modifier.weight(1f),
                            singleLine = true, textStyle = TextStyle(color = Ink, fontSize = 14.sp),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                            keyboardActions = KeyboardActions(onGo = { navigate(address) }),
                            decorationBox = { inner -> Box {
                                if (address.isEmpty()) Text("Search or enter website", color = Muted, fontSize = 14.sp)
                                inner()
                            } }
                        )
                        IconButton(onClick = { navigate(address) }) { Icon(Icons.Default.ArrowForward, "Go", tint = Blue) }
                    } else {
                        Text(address.removePrefix("https://").removePrefix("http://").ifBlank { "Search or enter website" },
                            color = if (address.isBlank()) Muted else Ink, fontSize = 14.sp, maxLines = 1,
                            overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Icon(Icons.Default.Refresh, "Reload", tint = Muted,
                            modifier = Modifier.size(19.dp).clickable { active()?.web?.reload() })
                    }
                }
                IconButton(onClick = { showMenu = true }) { Icon(Icons.Default.MoreHoriz, "Menu", tint = Ink) }
            }
            if (progress in 1..99) LinearProgressIndicator(
                progress = { progress / 100f }, modifier = Modifier.fillMaxWidth().height(2.dp),
                color = Blue, trackColor = Color.Transparent
            )
            Box(Modifier.weight(1f).fillMaxWidth()) {
                val tab = active()
                AnimatedContent(
                    targetState = tab == null || tab.url == "about:blank",
                    transitionSpec = {
                        (fadeIn(animationSpec = spring(stiffness = 420f, dampingRatio = 0.88f)) +
                            slideInVertically(animationSpec = spring(stiffness = 420f, dampingRatio = 0.88f)) { it / 24 }) togetherWith
                            (fadeOut(animationSpec = spring(stiffness = 420f, dampingRatio = 0.92f)) +
                                slideOutVertically(animationSpec = spring(stiffness = 420f, dampingRatio = 0.92f)) { -it / 32 })
                    },
                    label = "browser-page-transition"
                ) { showStartPage ->
                    if (showStartPage || tab == null) {
                        StartPage(shortcuts = shortcuts, darkMode = darkMode, onSearch = { editing = true; address = it }, onOpen = { navigate(it) }, onAdd = { showAddShortcut = true })
                    } else {
                        key(tab.id) {
                            AndroidView(
                                modifier = Modifier.fillMaxSize(),
                                factory = { ctx ->
                                    WebView(ctx).apply {
                                        layoutParams = ViewGroup.LayoutParams(-1, -1)
                                        settings.javaScriptEnabled = true
                                        settings.domStorageEnabled = true
                                        settings.loadsImagesAutomatically = true
                                        settings.useWideViewPort = true
                                        settings.loadWithOverviewMode = true
                                        settings.builtInZoomControls = false
                                        settings.displayZoomControls = false
                                        settings.allowFileAccess = false
                                        settings.allowContentAccess = false
                                        settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                                        if (WebViewFeature.isFeatureSupported(WebViewFeature.SAFE_BROWSING_ENABLE))
                                            WebSettingsCompat.setSafeBrowsingEnabled(settings, true)
                                        webViewClient = object : WebViewClient() {
                                            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                                tab.url = url ?: tab.url; address = tab.url; progress = 5
                                            }
                                            override fun onPageFinished(view: WebView?, url: String?) {
                                                tab.url = url ?: tab.url; tab.title = view?.title ?: tab.url; address = tab.url
                                                canBack = view?.canGoBack() == true; canForward = view?.canGoForward() == true
                                                progress = 100
                                            }
                                        }
                                        webChromeClient = object : WebChromeClient() {
                                            override fun onProgressChanged(view: WebView?, value: Int) {
                                                tab.progress = value; progress = value
                                            }
                                            override fun onReceivedTitle(view: WebView?, title: String?) { tab.title = title ?: "Website" }
                                        }
                                        tab.web = this
                                        loadUrl(tab.url)
                                    }
                                }
                            )
                        }
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 17.dp, vertical = 9.dp)
                    .clip(RoundedCornerShape(25.dp)).background(surfaceColor).pointerInput(activeId, tabs.size) { var drag = 0f; detectHorizontalDragGestures(onHorizontalDrag = { _, amount -> drag += amount }, onDragEnd = { if (kotlin.math.abs(drag) > 65f && tabs.size > 1) { val i = tabs.indexOfFirst { it.id == activeId }; val next = (i + if (drag < 0) 1 else -1).coerceIn(0, tabs.lastIndex); activeId = tabs[next].id }; drag = 0f }) }.padding(horizontal = 7.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceAround, verticalAlignment = Alignment.CenterVertically
            ) {
                BrowserAction(Icons.Default.ChevronLeft, "Back", canBack) { active()?.web?.goBack() }
                BrowserAction(Icons.Default.ChevronRight, "Forward", canForward) { active()?.web?.goForward() }
                BrowserAction(Icons.Default.Share, "Share", address.isNotBlank()) {
                    val i = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
                        type = "text/plain"; putExtra(android.content.Intent.EXTRA_TEXT, address)
                    }
                    context.startActivity(android.content.Intent.createChooser(i, "Share page"))
                }
                BrowserAction(Icons.Default.BookmarkBorder, "Bookmark", address.isNotBlank()) {
                    if (address.isNotBlank() && address !in bookmarks) {
                        bookmarks.add(address); prefs.edit().putStringSet("bookmarks", bookmarks.toSet()).apply()
                    }
                }
                Box {
                    Box(Modifier.combinedClickable(onClick = { showTabs = true }, onLongClick = { newTab() }).padding(10.dp)) { Icon(Icons.Default.Tab, "Tabs", tint = Blue) }
                    Text(tabs.size.toString(), fontSize = 9.sp, color = Color.White,
                        modifier = Modifier.align(Alignment.TopEnd).background(Blue, RoundedCornerShape(8.dp)).padding(horizontal = 4.dp))
                }
            }
        }
        if (showMenu) DropdownMenu(expanded = true, onDismissRequest = { showMenu = false }) {
            DropdownMenuItem(text = { Text("New tab") }, leadingIcon = { Icon(Icons.Default.Add, null) },
                onClick = { showMenu = false; newTab() })
            DropdownMenuItem(text = { Text("Bookmarks") }, leadingIcon = { Icon(Icons.Default.Bookmarks, null) },
                onClick = { showMenu = false; showBookmarks = true })
            DropdownMenuItem(text = { Text("Reload") }, leadingIcon = { Icon(Icons.Default.Refresh, null) },
                onClick = { showMenu = false; active()?.web?.reload() })
            DropdownMenuItem(text = { Text("Reading list") }, leadingIcon = { Icon(Icons.Default.MenuBook, null) }, onClick = { showMenu = false; showReadingList = true })
            DropdownMenuItem(text = { Text("Save to reading list") }, leadingIcon = { Icon(Icons.Default.BookmarkAdd, null) }, onClick = { showMenu = false; if (address.isNotBlank() && address !in readingList) { readingList.add(0, address); prefs.edit().putStringSet("reading_list", readingList.toSet()).apply() } })
            DropdownMenuItem(text = { Text(if (darkMode) "Light appearance" else "Dark appearance") }, leadingIcon = { Icon(Icons.Default.DarkMode, null) }, onClick = { darkMode = !darkMode; prefs.edit().putBoolean("dark_mode", darkMode).apply(); showMenu = false })
            DropdownMenuItem(text = { Text("Add current page to shortcuts") }, leadingIcon = { Icon(Icons.Default.Add, null) }, onClick = { shortcutInput = address; showMenu = false; showAddShortcut = true })
        }
        if (showTabs) ModalBottomSheet(onDismissRequest = { showTabs = false }, containerColor = Color(0xFFF0F2F5)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Tabs", fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                TextButton(onClick = { newTab(); showTabs = false }) { Text("New tab") }
            }
            tabs.toList().forEach { item ->
                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp)
                    .clip(RoundedCornerShape(16.dp)).background(Color.White)
                    .clickable { activeId = item.id; showTabs = false }.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Language, null, tint = Blue); Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(item.title, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        Text(item.url, color = Muted, fontSize = 11.sp, maxLines = 1)
                    }
                    IconButton(onClick = {
                        item.web?.destroy(); tabs.remove(item)
                        if (tabs.isEmpty()) newTab() else if (activeId == item.id) activeId = tabs.last().id
                    }) { Icon(Icons.Default.Close, "Close tab", tint = Muted) }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
        if (showReadingList) ModalBottomSheet(onDismissRequest = { showReadingList = false }) {
            Text("Reading list", fontSize = 23.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(22.dp))
            if (readingList.isEmpty()) Text("Pages saved for later appear here.", color = Muted, modifier = Modifier.padding(22.dp))
            readingList.toList().forEach { link -> Row(Modifier.fillMaxWidth().clickable { showReadingList = false; navigate(link) }.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) { Text(link, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis); IconButton(onClick = { readingList.remove(link); prefs.edit().putStringSet("reading_list", readingList.toSet()).apply() }) { Icon(Icons.Default.Delete, "Remove") } } }
        }
        if (showAddShortcut) AlertDialog(onDismissRequest = { showAddShortcut = false }, title = { Text("Add shortcut") }, text = { OutlinedTextField(value = shortcutInput, onValueChange = { shortcutInput = it }, singleLine = true, label = { Text("Website or domain") }) }, confirmButton = { TextButton(onClick = { val raw = shortcutInput.trim(); val url = if (raw.startsWith("http://") || raw.startsWith("https://")) raw else "https://$raw"; if (raw.isNotBlank() && url !in shortcuts) { shortcuts.add(url); prefs.edit().putStringSet("shortcuts", shortcuts.toSet()).apply() }; showAddShortcut = false }) { Text("Add") } }, dismissButton = { TextButton(onClick = { showAddShortcut = false }) { Text("Cancel") } })
        if (showBookmarks) ModalBottomSheet(onDismissRequest = { showBookmarks = false }) {
            Text("Bookmarks", fontSize = 23.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(22.dp))
            if (bookmarks.isEmpty()) Text("Saved pages appear here.", color = Muted, modifier = Modifier.padding(22.dp))
            bookmarks.toList().forEach { link ->
                Text(link, modifier = Modifier.fillMaxWidth().clickable { showBookmarks = false; navigate(link) }.padding(16.dp),
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
private fun BrowserAction(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    IconButton(onClick = onClick, enabled = enabled) {
        Icon(icon, label, tint = if (enabled) Blue else Color(0xFFBBC2CB))
    }
}

@Composable
private fun StartPage(shortcuts: List<String>, darkMode: Boolean, onSearch: (String) -> Unit, onOpen: (String) -> Unit, onAdd: () -> Unit) {
    val page = if (darkMode) Color(0xFF101318) else Page
    val surface = if (darkMode) Color(0xFF1B2028) else Color.White
    val ink = if (darkMode) Color(0xFFF1F3F6) else Ink
    Column(Modifier.fillMaxSize().background(page).padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(75.dp))
        Text("Kite", fontSize = 34.sp, fontWeight = FontWeight.Bold, color = ink, letterSpacing = (-1).sp)
        Text("A calmer way to browse.", color = Muted, fontSize = 14.sp)
        Spacer(Modifier.height(38.dp))
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(19.dp)).background(surface)
            .clickable { onSearch("") }.padding(17.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Search, null, tint = Muted); Spacer(Modifier.width(10.dp))
            Text("Search or enter website", color = Muted, fontSize = 14.sp)
        }
        Spacer(Modifier.height(34.dp))
        Text("FAVOURITES", color = Muted, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.Start))
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            shortcuts.forEach { link -> val host = runCatching { java.net.URI(link).host?.removePrefix("www.") }.getOrNull() ?: link; Favourite(host.take(1).uppercase(), host, Blue, Modifier.width(92.dp)) { onOpen(link) } }
            Column(Modifier.width(92.dp).clip(RoundedCornerShape(17.dp)).background(surface).clickable { onAdd() }.padding(vertical = 16.dp), horizontalAlignment = Alignment.CenterHorizontally) { Icon(Icons.Default.Add, "Add shortcut", tint = Blue, modifier = Modifier.size(42.dp)); Spacer(Modifier.height(9.dp)); Text("Add", color = ink, fontSize = 12.sp) }
        }
    }
}

@Composable
private fun Favourite(letter: String, name: String, color: Color, modifier: Modifier, onClick: () -> Unit) {
    Column(modifier.clip(RoundedCornerShape(17.dp)).background(Color.White).clickable { onClick() }.padding(vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(42.dp).clip(RoundedCornerShape(14.dp)).background(color), contentAlignment = Alignment.Center) {
            Text(letter, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 19.sp)
        }
        Spacer(Modifier.height(9.dp)); Text(name, color = Ink, fontSize = 12.sp, fontWeight = FontWeight.Medium)
    }
}
