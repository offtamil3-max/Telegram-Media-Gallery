package com.offtamil.telegrammediagallery.presentation.telegram

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.offtamil.telegrammediagallery.domain.model.TelegramChat

@Composable
fun TelegramChatsScreen(
    chats: List<TelegramChat>,
    onLoadMore: () -> Unit,
    onChatClick: (TelegramChat) -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(chats, query) {
        if (query.isBlank()) chats else chats.filter { it.title.contains(query, ignoreCase = true) }
    }
    val listState = rememberLazyListState()

    LaunchedEffect(listState, chats.size, query) {
        var requestedForCount = -1
        snapshotFlow {
            val info = listState.layoutInfo
            info.totalItemsCount to (info.visibleItemsInfo.lastOrNull()?.index ?: -1)
        }.distinctUntilChanged().collect { (total, last) ->
            if (query.isBlank() && total > 0 && last >= total - 6 && requestedForCount != chats.size) {
                requestedForCount = chats.size
                onLoadMore()
            }
        }
    }

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                androidx.compose.foundation.layout.Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { Text("Telegram chats", style = MaterialTheme.typography.headlineMedium); IconButton(onClick = onRefresh) { Icon(Icons.Default.Refresh, contentDescription = "Refresh chats") } }
                Text(
                    "${chats.size} chats loaded from your Telegram account",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Search chats and channels") },
                    singleLine = true,
                )
            }
        }
        if (filtered.isEmpty()) {
            item {
                Text(
                    if (chats.isEmpty()) "Loading your chats… If this stays empty, check your internet connection."
                    else "No chats match your search.",
                    modifier = Modifier.padding(vertical = 20.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            items(filtered, key = { it.id }) { chat ->
                Card(
                    modifier = Modifier.fillMaxWidth().clickable { onChatClick(chat) },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(chat.title, style = MaterialTheme.typography.titleMedium)
                        Text(chat.kind, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        if (chat.lastMessagePreview.isNotBlank()) {
                            Text(chat.lastMessagePreview, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (chat.unreadCount > 0) {
                            Text("${chat.unreadCount} unread", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                        }
                    }
                }
            }
        }
    }
}
