package com.offtamil.telegrammediagallery

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Share
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.offtamil.telegrammediagallery.ui.components.GlassCard
import com.offtamil.telegrammediagallery.ui.components.GlassEmptyState
import com.offtamil.telegrammediagallery.ui.components.GlassSecondaryButton
import com.offtamil.telegrammediagallery.ui.components.GlassSectionTitle
import com.offtamil.telegrammediagallery.ui.theme.GlassPalette
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.layout.size
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.offtamil.telegrammediagallery.data.telegram.NativeTdLibGateway
import com.offtamil.telegrammediagallery.domain.model.TelegramAuthState
import com.offtamil.telegrammediagallery.domain.model.TelegramMessage
import com.offtamil.telegrammediagallery.presentation.telegram.FolderMediaViewerBridge
import java.io.File
import org.json.JSONArray
import org.json.JSONObject

data class SavedTelegramMedia(
    val chatId: Long,
    val messageId: Long,
    val fileId: Int?,
    val thumbnailFileId: Int?,
    val mediaType: String,
    val title: String,
    val mimeType: String?,
    val dateUnix: Int,
    val size: Long,
) {
    fun key() = "$chatId:$messageId"

    fun json(): JSONObject = JSONObject()
        .put("chatId", chatId)
        .put("messageId", messageId)
        .put("fileId", fileId ?: JSONObject.NULL)
        .put("thumbnailFileId", thumbnailFileId ?: JSONObject.NULL)
        .put("mediaType", mediaType)
        .put("title", title)
        .put("mimeType", mimeType ?: JSONObject.NULL)
        .put("dateUnix", dateUnix)
        .put("size", size)

    fun toMessage(paths: Map<Int, String>): TelegramMessage {
        val local = fileId?.let(paths::get)?.takeIf { File(it).exists() }
        val thumb = thumbnailFileId?.let(paths::get)?.takeIf { File(it).exists() }
        return TelegramMessage(
            id = messageId,
            chatId = chatId,
            dateUnix = dateUnix,
            mediaType = mediaType,
            preview = title,
            fileId = fileId,
            thumbnailFileId = thumbnailFileId,
            fileName = title,
            mimeType = mimeType,
            localPath = local,
            thumbnailPath = thumb,
            fileSizeBytes = size,
        )
    }

    companion object {
        fun from(m: TelegramMessage) = SavedTelegramMedia(
            chatId = m.chatId,
            messageId = m.id,
            fileId = m.fileId,
            thumbnailFileId = m.thumbnailFileId,
            mediaType = m.mediaType,
            title = m.fileName?.takeIf { it.isNotBlank() } ?: m.preview,
            mimeType = m.mimeType?.takeIf { it.isNotBlank() && it != "null" },
            dateUnix = m.dateUnix,
            size = m.fileSizeBytes,
        )

        private fun JSONObject.optNonNullString(key: String): String? =
            if (isNull(key)) null else optString(key).takeIf { it.isNotBlank() && it != "null" }

        fun parse(o: JSONObject) = SavedTelegramMedia(
            chatId = o.optLong("chatId"),
            messageId = o.optLong("messageId"),
            fileId = if (o.isNull("fileId")) null else o.optInt("fileId"),
            thumbnailFileId = if (o.isNull("thumbnailFileId")) null else o.optInt("thumbnailFileId"),
            mediaType = o.optNonNullString("mediaType") ?: "",
            title = o.optNonNullString("title") ?: "",
            mimeType = o.optNonNullString("mimeType"),
            dateUnix = o.optInt("dateUnix"),
            size = o.optLong("size"),
        )
    }
}

class TelegramFolderStore(context: Context, accountId: String = "primary") {
    private val prefs = context.getSharedPreferences("telegram_media_folders_${accountId}", Context.MODE_PRIVATE)

    private fun read(k: String) = runCatching { JSONArray(prefs.getString(k, "[]")) }.getOrDefault(JSONArray())

    private fun write(k: String, a: JSONArray) {
        prefs.edit().putString(k, a.toString()).apply()
    }

    fun folderNames(): List<String> {
        val a = read("names")
        return (0 until a.length()).mapNotNull { i -> a.optString(i).takeIf { it.isNotBlank() } }
    }

    fun createFolder(name: String) {
        val n = name.trim()
        if (n.isBlank() || n.equals("Favourites", ignoreCase = true)) return
        if (n !in folderNames()) write("names", read("names").put(n))
        if (prefs.getString("folder:$n", null) == null) write("folder:$n", JSONArray())
    }

    private fun add(key: String, m: TelegramMessage) {
        val item = SavedTelegramMedia.from(m)
        val a = read(key)
        val exists = (0 until a.length()).any { i ->
            runCatching { SavedTelegramMedia.parse(a.getJSONObject(i)).key() == item.key() }.getOrDefault(false)
        }
        if (!exists) {
            a.put(item.json())
            write(key, a)
        }
    }

    fun addToFolder(name: String, m: TelegramMessage) {
        val n = name.trim()
        if (n.isBlank()) return
        if (n.equals("Favourites", ignoreCase = true)) {
            addFavourite(m)
            return
        }
        createFolder(n)
        add("folder:$n", m)
    }

    fun addFavourite(m: TelegramMessage) = add("favourites", m)

    private fun decode(a: JSONArray) =
        (0 until a.length()).mapNotNull { runCatching { SavedTelegramMedia.parse(a.getJSONObject(it)) }.getOrNull() }

    fun favourites() = decode(read("favourites"))

    fun contents(name: String) =
        decode(read(if (name.equals("Favourites", ignoreCase = true)) "favourites" else "folder:$name"))

    fun folderCounts(names: List<String>): Map<String, Int> =
        names.associateWith { contents(it).size }

    fun clear(name: String) =
        write(if (name.equals("Favourites", ignoreCase = true)) "favourites" else "folder:$name", JSONArray())
}

@Composable
fun TelegramFoldersScreen(
    store: TelegramFolderStore,
    gateway: NativeTdLibGateway,
    modifier: Modifier = Modifier,
    onCreateFolder: () -> Unit,
    onShare: (TelegramMessage) -> Unit,
    onOpenFile: (TelegramMessage) -> Unit,
) {
    var selected by remember { mutableStateOf<String?>(null) }
    var revision by remember { mutableIntStateOf(0) }
    var openedMedia by remember { mutableStateOf<Long?>(null) }
    val downloaded by gateway.downloadedFiles.collectAsState()
    val authState by gateway.authorizationState.collectAsState()
    var resolvedMap by remember { mutableStateOf<Map<String, TelegramMessage>>(emptyMap()) }

    val names = remember(revision) { listOf("Favourites") + store.folderNames() }
    val counts = remember(revision, names) { store.folderCounts(names) }
    val currentName = selected
    val saved = remember(revision, currentName) { currentName?.let(store::contents).orEmpty() }

    BackHandler(enabled = selected != null || openedMedia != null) {
        if (openedMedia != null) {
            openedMedia = null
        } else {
            selected = null
            revision++
        }
    }

    LaunchedEffect(saved, authState) {
        if (authState != TelegramAuthState.Ready || saved.isEmpty()) return@LaunchedEffect
        val updated = HashMap(resolvedMap)
        var changed = false
        for (item in saved) {
            val key = item.key()
            if (!updated.containsKey(key) && item.chatId != 0L && item.messageId > 0L) {
                val resolved = gateway.resolveMessage(item.chatId, item.messageId)
                if (resolved != null) {
                    updated[key] = resolved
                    changed = true
                }
            }
        }
        if (changed) resolvedMap = updated
    }

    val messages = remember(saved, downloaded, resolvedMap) {
        saved.map { item ->
            val base = resolvedMap[item.key()] ?: item.toMessage(downloaded)
            val local = base.fileId?.let(downloaded::get)?.takeIf { File(it).exists() }
                ?: base.localPath?.takeIf { File(it).exists() }
            val thumb = base.thumbnailFileId?.let(downloaded::get)?.takeIf { File(it).exists() }
                ?: base.thumbnailPath?.takeIf { File(it).exists() }
            base.copy(localPath = local, thumbnailPath = thumb)
        }
    }
    val visual = remember(messages) {
        messages.filter { it.mediaType in listOf("Photo", "Video", "Animation", "VideoNote") }
    }

    Column(modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (currentName == null) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GlassSectionTitle(title = "Folders", subtitle = "Your saved Telegram media collections")
                GlassSecondaryButton(text = "+ New folder", onClick = onCreateFolder)
            }
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = 90.dp)) {
                items(names, key = { it }) { n ->
                    val count = counts[n] ?: 0
                    GlassCard(modifier = Modifier.fillMaxWidth(), onClick = { selected = n }) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Color(0x332B8CFF))
                                        .border(1.dp, GlassPalette.GlassBorder, RoundedCornerShape(14.dp)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(Icons.Default.Folder, contentDescription = null, tint = GlassPalette.IceBlue)
                                }
                                Column {
                                    Text(n, style = MaterialTheme.typography.titleMedium, color = GlassPalette.TextPrimary, fontWeight = FontWeight.SemiBold)
                                    Text("$count items", style = MaterialTheme.typography.bodySmall, color = GlassPalette.TextSecondary)
                                }
                            }
                            Text("Open", color = GlassPalette.SoftCyan, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        } else {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GlassSecondaryButton(text = "‹ Folders", onClick = { selected = null; openedMedia = null; revision++ })
                GlassSecondaryButton(text = "Clear Folder", onClick = { store.clear(currentName); revision++ })
            }
            GlassSectionTitle(title = currentName, subtitle = "${messages.size} saved items")
            if (messages.isEmpty()) {
                GlassEmptyState(title = "This folder is empty", message = "Long-press media in a chat and add it to this folder.")
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(120.dp),
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = 90.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    gridItems(messages, key = { "${it.chatId}:${it.id}" }) { m ->
                        val title = m.fileName?.takeIf { it.isNotBlank() } ?: m.preview
                        GlassCard(contentPadding = PaddingValues(0.dp)) {
                            Column {
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .height(120.dp)
                                        .background(Color(0x1AFFFFFF))
                                        .clickable {
                                            if (m.mediaType in listOf("Photo", "Video", "Animation", "VideoNote")) {
                                                openedMedia = m.id
                                            } else {
                                                onOpenFile(m)
                                            }
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    val path = (m.thumbnailPath ?: m.localPath)?.takeIf { File(it).exists() }
                                    if (path != null) {
                                        AsyncImage(
                                            model = File(path),
                                            contentDescription = title,
                                            modifier = Modifier.fillMaxSize(),
                                            contentScale = ContentScale.Crop,
                                        )
                                    } else {
                                        Text(if (m.mediaType == "Video" || m.mediaType == "VideoNote") "▶" else m.mediaType, color = GlassPalette.TextSecondary)
                                    }
                                }
                                Text(
                                    title,
                                    Modifier.padding(start = 10.dp, end = 10.dp, top = 8.dp),
                                    maxLines = 2,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = GlassPalette.TextPrimary,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Row(
                                    Modifier.fillMaxWidth().padding(start = 4.dp, end = 2.dp, bottom = 2.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        m.mediaType,
                                        Modifier.padding(start = 6.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = GlassPalette.TextSecondary,
                                    )
                                    IconButton(onClick = { onShare(m) }) {
                                        Icon(Icons.Default.Share, "Share", tint = GlassPalette.SoftCyan)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    openedMedia?.let { id ->
        if (visual.isNotEmpty()) {
            val start = visual.indexOfFirst { it.id == id }.coerceAtLeast(0)
            FolderMediaViewerBridge(visual, start, gateway, onShare) { openedMedia = null }
        }
    }
}
