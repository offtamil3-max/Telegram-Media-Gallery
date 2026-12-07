package com.offtamil.telegrammediagallery.presentation.telegram

import android.net.Uri
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.offtamil.telegrammediagallery.domain.model.TelegramMessage
import java.text.DateFormat
import java.util.Date

@Composable
fun TelegramChatDetailsScreen(
    chatTitle: String,
    messages: List<TelegramMessage>,
    onBack: () -> Unit,
    onLoadMore: () -> Unit,
    onDownloadMedia: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val filters = listOf("All", "Photo", "Video", "Audio", "Document", "Animation", "VoiceNote")
    var selectedFilter by remember { mutableStateOf("All") }
    var selectedMedia by remember { mutableStateOf<TelegramMessage?>(null) }
    val filtered = remember(messages, selectedFilter) {
        if (selectedFilter == "All") messages
        else messages.filter { it.mediaType.contains(selectedFilter, ignoreCase = true) }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            TextButton(onClick = onBack, contentPadding = PaddingValues(0.dp)) { Text("‹  Back to chats") }
            Text(chatTitle, style = MaterialTheme.typography.headlineSmall)
            Text(
                "${messages.size} recent messages loaded",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            filters.forEach { filter ->
                FilterChip(
                    selected = selectedFilter == filter,
                    onClick = { selectedFilter = filter },
                    label = { Text(filter) },
                )
            }
        }
        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (filtered.isEmpty()) {
                item {
                    Text(
                        if (messages.isEmpty()) "Loading messages from this chat…" else "No ${selectedFilter.lowercase()} messages in the loaded range.",
                        modifier = Modifier.padding(vertical = 24.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                items(filtered, key = { it.id }) { message ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(message.mediaType, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            Text(message.fileName?.takeIf { it.isNotBlank() } ?: message.preview, style = MaterialTheme.typography.bodyMedium, maxLines = 3)
                            if (message.fileId != null) {
                                if (message.localPath == null) {
                                    OutlinedButton(onClick = { onDownloadMedia(message.fileId) }) { Text("Download to open") }
                                } else {
                                    if (message.mediaType == "Photo") {
                                        AsyncImage(
                                            model = java.io.File(message.localPath),
                                            contentDescription = "Telegram photo",
                                            modifier = Modifier.fillMaxWidth().clickable { selectedMedia = message },
                                        )
                                    }
                                    OutlinedButton(onClick = { selectedMedia = message }) {
                                        Text(if (message.mediaType == "Photo") "Open image" else "Open ${message.mediaType}")
                                    }
                                }
                            }
                            Text(
                                DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(message.dateUnix * 1000L)),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
        OutlinedButton(
            onClick = onLoadMore,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        ) { Text("Load older messages") }
    }
    selectedMedia?.let { media ->
        TelegramMediaPlaybackDialog(message = media, onDismiss = { selectedMedia = null })
    }
}

@Composable
private fun TelegramMediaPlaybackDialog(message: TelegramMessage, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val player = remember(message.localPath) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(Uri.fromFile(java.io.File(message.localPath!!))))
            prepare()
            playWhenReady = message.mediaType != "Photo"
        }
    }
    DisposableEffect(player) { onDispose { player.release() } }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(message.fileName ?: message.mediaType) },
        text = {
            if (message.mediaType == "Photo") {
                AsyncImage(
                    model = java.io.File(message.localPath!!),
                    contentDescription = "Full-screen Telegram image",
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                AndroidView(
                    factory = { viewContext -> PlayerView(viewContext).apply { this.player = player } },
                    update = { it.player = player },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } },
    )
}
