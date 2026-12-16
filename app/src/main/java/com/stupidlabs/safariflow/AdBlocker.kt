package com.stupidlabs.safariflow

import android.content.Context
import android.net.Uri
import org.json.JSONObject
import org.mlm.adblock.AdblockEngine
import org.mlm.adblock.RequestTypeMapper
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

/**
 * Brave adblock-rust integration for WebView. The native engine handles ABP/uBlock
 * network rules, cosmetic selectors and scriptlets; a hosts fallback keeps basic
 * protection available if the native library cannot load on a device.
 */
class AdBlocker(private val context: Context) : AutoCloseable {
    @Volatile private var blockedHosts: Set<String> = emptySet()
    @Volatile private var exceptionHosts: Set<String> = emptySet()
    @Volatile private var engine: AdblockEngine? = null
    private val engineLock = Any()
    @Volatile var isReady: Boolean = false
        private set
    @Volatile var nativeReady: Boolean = false
        private set
    @Volatile var lastUpdated: Long = 0L
        private set

    private val executor = Executors.newSingleThreadExecutor()
    private val prefs = context.getSharedPreferences("orbit_protection", Context.MODE_PRIVATE)
    private val lists = listOf(
        "https://easylist.to/easylist/easylist.txt",
        "https://easylist.to/easylist/easyprivacy.txt",
        "https://raw.githubusercontent.com/uBlockOrigin/uAssets/master/filters/filters.txt",
        "https://raw.githubusercontent.com/StevenBlack/hosts/master/hosts"
    )

    fun load() {
        executor.execute {
            val blocked = HashSet<String>(32_000)
            val exceptions = HashSet<String>(512)
            val bundledFilters = listOf(
                0 to "adblock/easylist.txt",
                2 to "adblock/ublock-filters.txt",
                3 to "adblock/hosts.txt"
            )
            bundledFilters.forEach { (index, assetPath) ->
                val target = File(context.filesDir, "filters_$index.txt")
                if (!target.exists()) {
                    runCatching {
                        context.assets.open(assetPath).use { input ->
                            target.outputStream().use { output -> input.copyTo(output) }
                        }
                    }
                }
            }
            lists.indices.forEach { index ->
                val file = File(context.filesDir, "filters_$index.txt")
                if (file.exists()) parse(file, blocked, exceptions)
            }
            blockedHosts = blocked
            exceptionHosts = exceptions
            lastUpdated = prefs.getLong("last_updated", 0L)
            // Bundled rules are already usable. Avoid downloading and rebuilding
            // several megabytes of rules during the first browser launch.
            if (lastUpdated == 0L && bundledFilters.any { File(context.filesDir, "filters_${it.first}.txt").isFile }) {
                lastUpdated = System.currentTimeMillis()
                prefs.edit().putLong("last_updated", lastUpdated).apply()
            }
            isReady = true
            installNativeEngine()
            if (System.currentTimeMillis() - lastUpdated > 24L * 60L * 60L * 1000L) refreshInternal()
        }
    }

    fun refresh(onComplete: ((Boolean) -> Unit)? = null) {
        executor.execute {
            val success = refreshInternal()
            onComplete?.invoke(success)
        }
    }

    private fun refreshInternal(): Boolean {
        var success = true
        val blocked = HashSet<String>(32_000)
        val exceptions = HashSet<String>(512)
        lists.forEachIndexed { index, url ->
            val file = File(context.filesDir, "filters_$index.txt")
            val downloaded = runCatching {
                val connection = URL(url).openConnection() as HttpURLConnection
                connection.connectTimeout = 12_000
                connection.readTimeout = 35_000
                connection.setRequestProperty("User-Agent", "OrbitBrowser/1.0")
                try {
                    val temp = File(context.filesDir, "filters_$index.tmp")
                    connection.inputStream.bufferedReader().use { reader ->
                        temp.bufferedWriter().use { writer -> reader.copyTo(writer) }
                    }
                    if (!temp.renameTo(file)) {
                        temp.copyTo(file, overwrite = true)
                        temp.delete()
                    }
                } finally {
                    connection.disconnect()
                }
            }.isSuccess
            if (!downloaded && !file.exists()) success = false
            if (file.exists()) parse(file, blocked, exceptions)
        }
        if (blocked.isNotEmpty()) {
            blockedHosts = blocked
            exceptionHosts = exceptions
            lastUpdated = System.currentTimeMillis()
            prefs.edit().putLong("last_updated", lastUpdated).apply()
            isReady = true
            installNativeEngine()
        } else {
            success = false
        }
        return success
    }

    private fun installNativeEngine() {
        val rules = lists.indices.mapNotNull { index ->
            File(context.filesDir, "filters_$index.txt").takeIf { it.isFile }?.readText()
        }.filter { it.isNotBlank() }.joinToString("\n")
        if (rules.isBlank()) return
        val candidate = runCatching { AdblockEngine.create() }.getOrNull() ?: return
        val loaded = runCatching { candidate.loadFilterList(rules) }.getOrDefault(false)
        if (!loaded) {
            candidate.close()
            return
        }
        runCatching {
            val resources = context.assets.open("adblock/resources.json").bufferedReader().use { it.readText() }
            candidate.loadResources(resources)
        }
        val previous = synchronized(engineLock) {
            val old = engine
            engine = candidate
            nativeReady = true
            old
        }
        previous?.close()
    }

    fun shouldBlockRequest(url: String, sourceUrl: String, accept: String?, isMainFrame: Boolean = false): Boolean {
        val parsed = Uri.parse(url)
        synchronized(engineLock) {
            val native = engine
            if (native != null) {
                val type = if (isMainFrame) "document" else RequestTypeMapper.from(parsed, accept)
                val decision = native.checkNetworkRequest(url, sourceUrl, type)
                if (decision.matched) return true
                if (decision.exception) return false
            }
        }
        return shouldBlock(parsed.host.orEmpty())
    }

    /** CSS and scriptlets returned by Brave's cosmetic engine for this document. */
    fun cosmeticInjection(pageUrl: String): String? = synchronized(engineLock) {
        // Cosmetic lookups use the same lock as network checks and engine swaps.
        // This prevents a filter refresh from closing the JNI engine mid-call.
        val resources = engine?.cosmeticResources(pageUrl) ?: return@synchronized null
        val css = resources.css()
        val js = resources.js
        if (css.isBlank() && js.isBlank()) return@synchronized null
        "(function(){try{" +
            "var css=${JSONObject.quote(css)};" +
            "if(css){var s=document.createElement('style');s.textContent=css;(document.head||document.documentElement).appendChild(s);}" +
            js +
            "}catch(e){}})();"
    }

    fun shouldBlock(host: String): Boolean {
        if (!isReady || host.isBlank()) return false
        val normalized = host.lowercase().trimEnd('.')
        var candidate = normalized
        while (candidate.contains('.')) {
            if (candidate in exceptionHosts) return false
            if (candidate in blockedHosts) return true
            candidate = candidate.substringAfter('.')
        }
        return false
    }

    private fun parse(file: File, blocked: MutableSet<String>, exceptions: MutableSet<String>) {
        file.useLines { lines ->
            lines.forEach { raw ->
                val line = raw.trim()
                if (line.isEmpty() || line.startsWith("!") || line.startsWith("[") || line.startsWith("#")) return@forEach
                val exception = line.startsWith("@@")
                val rule = if (exception) line.removePrefix("@@") else line
                val host = when {
                    rule.startsWith("||") -> rule.removePrefix("||").substringBefore('^').substringBefore('/').substringBefore('$')
                    line.startsWith("0.0.0.0 ") || line.startsWith("127.0.0.1 ") ->
                        line.split(Regex("\\s+")).getOrNull(1)
                    else -> null
                }?.lowercase()?.trim('.')
                if (host != null && host.contains('.') && host.length <= 253 &&
                    host != "localhost" && !host.endsWith(".local") && host.none { it == '*' || it == ' ' }) {
                    if (exception) exceptions.add(host) else blocked.add(host)
                }
            }
        }
    }

    override fun close() {
        executor.shutdownNow()
        val previous = synchronized(engineLock) {
            val old = engine
            engine = null
            nativeReady = false
            old
        }
        previous?.close()
    }
}
