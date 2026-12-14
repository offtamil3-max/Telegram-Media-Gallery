package com.offtamil.telegrammediagallery

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

private data class CloneUpdate(val versionCode: Int, val versionName: String, val apkUrl: String)

@Composable
internal fun UpdateCheckerCard() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var update by remember { mutableStateOf<CloneUpdate?>(null) }
    var message by remember { mutableStateOf("Check GitHub for a newer Clone build.") }

    suspend fun check(): CloneUpdate? = withContext(Dispatchers.IO) {
        val connection = (URL("https://api.github.com/repos/offtamil3-max/Telegram-Media-Gallery/releases?per_page=30").openConnection() as HttpURLConnection)
        try {
            connection.connectTimeout = 15000
            connection.readTimeout = 15000
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            connection.setRequestProperty("X-GitHub-Api-Version", "2022-11-28")
            val releases = JSONArray(connection.inputStream.bufferedReader().use { it.readText() })
            for (i in 0 until releases.length()) {
                val release = releases.getJSONObject(i)
                if (!release.optBoolean("prerelease")) continue
                val assets = release.optJSONArray("assets") ?: continue
                for (j in 0 until assets.length()) {
                    val asset = assets.getJSONObject(j)
                    if (asset.optString("name") == "telegram-media-gallery.apk") {
                        val tag = release.optString("tag_name")
                        val code = Regex("code-(\\d+)").find(tag)?.groupValues?.get(1)?.toIntOrNull()
                            ?: release.optInt("version_code", 0)
                        val name = release.optString("name", tag)
                        if (code > BuildConfig.VERSION_CODE) return@withContext CloneUpdate(code, name, asset.getString("browser_download_url"))
                    }
                }
            }
            null
        } finally {
            connection.disconnect()
        }
    }

    suspend fun installLatest(item: CloneUpdate) = withContext(Dispatchers.IO) {
        val connection = URL(item.apkUrl).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = 20000
            connection.readTimeout = 60000
            connection.instanceFollowRedirects = true
            val apk = File(context.cacheDir, "telegram-media-gallery-update.apk")
            connection.inputStream.use { input -> apk.outputStream().use { output -> input.copyTo(output) } }
            if (!apk.exists() || apk.length() < 1_000_000L) error("Downloaded APK is incomplete.")
            withContext(Dispatchers.Main) {
                val uri = FileProvider.getUriForFile(context, BuildConfig.APPLICATION_ID + ".fileprovider", apk)
                val intent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, "application/vnd.android.package-archive")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
            }
        } finally {
            connection.disconnect()
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        Text("App updates")
        Text(message)
        if (busy) CircularProgressIndicator()
        update?.let { item ->
            Text("New build available: ${item.versionName}")
            Button(enabled = !busy, onClick = {
                scope.launch {
                    busy = true
                    message = "Downloading update…"
                    runCatching { installLatest(item) }
                        .onFailure { message = "Could not start installer: ${it.message ?: "unknown error"}" }
                    busy = false
                }
            }, modifier = Modifier.fillMaxWidth()) { Text("Download & Install Update") }
        }
        OutlinedButton(enabled = !busy, onClick = {
            scope.launch {
                busy = true
                update = null
                message = "Checking for updates…"
                runCatching { check() }
                    .onSuccess { found ->
                        update = found
                        message = if (found == null) "This Clone build is up to date." else "An update is ready."
                    }
                    .onFailure { message = "Update check failed: ${it.message ?: "network error"}" }
                busy = false
            }
        }, modifier = Modifier.fillMaxWidth()) { Text("Check for Updates") }
    }
}
