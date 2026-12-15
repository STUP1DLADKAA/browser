package com.stupidlabs.safariflow

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.Settings
import android.os.Build
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

data class OrbitRelease(val version: String, val fileName: String, val downloadUrl: String)

object OrbitUpdates {
    fun check(context: Context, callback: (Result<OrbitRelease?>) -> Unit) {
        Thread {
            val result = runCatching {
                val connection = URL("https://api.github.com/repos/STUP1DLADKAA/browser/releases/latest").openConnection() as HttpURLConnection
                connection.connectTimeout = 12_000
                connection.readTimeout = 12_000
                connection.setRequestProperty("Accept", "application/vnd.github+json")
                connection.setRequestProperty("User-Agent", "Orbit-Android")
                try {
                    val json = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
                    val version = Regex("v([0-9]+\\.[0-9]+\\.[0-9]+)").find(json.optString("name") + " " + json.optString("tag_name"))?.groupValues?.get(1)
                        ?: throw IllegalStateException("Release version is missing")
                    val assets = json.optJSONArray("assets") ?: throw IllegalStateException("Release has no APK assets")
                    var release: OrbitRelease? = null
                    for (i in 0 until assets.length()) {
                        val asset = assets.optJSONObject(i) ?: continue
                        val name = asset.optString("name")
                        val url = asset.optString("browser_download_url")
                        if (name.startsWith("Orbit-Browser-") && name.endsWith(".apk") && url.startsWith("https://")) {
                            release = OrbitRelease(version, name, url)
                            break
                        }
                    }
                    release
                } finally { connection.disconnect() }
            }
            callback(result.map { release ->
                if (release != null) {
                    val installedName = context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "0.0.0"
                    fun versionCode(value: String) = value.split(".").fold(0L) { acc, part -> acc * 1000L + (part.toLongOrNull() ?: 0L) }
                    if (versionCode(release.version) > versionCode(installedName)) release else null
                } else null
            })
        }.start()
    }

    fun download(context: Context, release: OrbitRelease): Long {
        val request = DownloadManager.Request(Uri.parse(release.downloadUrl))
            .setTitle("Orbit ${release.version}")
            .setDescription("Downloading browser update")
            .setMimeType("application/vnd.android.package-archive")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, release.fileName)
        return (context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager).enqueue(request)
    }

    fun installDownloaded(context: Context, downloadId: Long): String {
        val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val uri = manager.getUriForDownloadedFile(downloadId) ?: return "The update is not downloaded yet."
        if (Build.VERSION.SDK_INT >= 26 && !context.packageManager.canRequestPackageInstalls()) {
            context.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + context.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return "Allow Orbit to install updates, then tap Install again."
        }
        val install = Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(install)
        return "Opening Android package installer."
    }
}
