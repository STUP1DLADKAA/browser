package com.stupidlabs.safariflow

import android.content.Context
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Executors

/**
 * Lightweight EasyList/EasyPrivacy network-domain filter for WebView.
 * It intentionally supports host rules only; it is not a full ABP cosmetic engine.
 */
class AdBlocker(private val context: Context) {
    @Volatile private var blockedHosts: Set<String> = emptySet()
    @Volatile private var exceptionHosts: Set<String> = emptySet()
    @Volatile var isReady: Boolean = false
        private set
    @Volatile var lastUpdated: Long = 0L
        private set

    private val executor = Executors.newSingleThreadExecutor()
    private val prefs = context.getSharedPreferences("orbit_protection", Context.MODE_PRIVATE)
    private val lists = listOf(
        "https://easylist.to/easylist/easylist.txt",
        "https://easylist.to/easylist/easyprivacy.txt"
    )

    fun load() {
        executor.execute {
            val blocked = HashSet<String>(24_000)
            val exceptions = HashSet<String>(512)
            lists.forEachIndexed { index, url ->
                val file = File(context.filesDir, "filters_$index.txt")
                if (file.exists()) parse(file, blocked, exceptions)
            }
            blockedHosts = blocked
            exceptionHosts = exceptions
            lastUpdated = prefs.getLong("last_updated", 0L)
            isReady = true
            if (System.currentTimeMillis() - lastUpdated > 24L * 60L * 60L * 1000L) refresh()
        }
    }

    fun refresh(onComplete: ((Boolean) -> Unit)? = null) {
        executor.execute {
            var success = true
            val blocked = HashSet<String>(24_000)
            val exceptions = HashSet<String>(512)
            lists.forEachIndexed { index, url ->
                val file = File(context.filesDir, "filters_$index.txt")
                val downloaded = runCatching {
                    val connection = URL(url).openConnection() as HttpURLConnection
                    connection.connectTimeout = 12_000
                    connection.readTimeout = 18_000
                    connection.setRequestProperty("User-Agent", "OrbitBrowser/0.5")
                    try {
                        connection.inputStream.bufferedReader().use { reader ->
                            val temp = File(context.filesDir, "filters_$index.tmp")
                            temp.bufferedWriter().use { writer -> reader.copyTo(writer) }
                            temp.renameTo(file)
                        }
                    } finally { connection.disconnect() }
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
            } else success = false
            onComplete?.invoke(success)
        }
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
        val domainRule = Regex("^\\|\\|([a-z0-9.-]+)\\^")
        file.useLines { lines ->
            lines.forEach { raw ->
                val line = raw.trim()
                if (line.isEmpty() || line.startsWith("!") || line.startsWith("[") ||
                    line.contains("$") || line.contains("*") && !line.startsWith("||")) return@forEach
                val exception = line.startsWith("@@")
                val candidate = if (exception) line.removePrefix("@@") else line
                val match = domainRule.find(candidate) ?: return@forEach
                val host = match.groupValues[1].lowercase().trim('.')
                if (host.contains('.') && host.length <= 253) {
                    if (exception) exceptions.add(host) else blocked.add(host)
                }
            }
        }
    }
}
