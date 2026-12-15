package com.offtamil.telegrammediagallery.presentation.telegram

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import java.io.File
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import com.offtamil.telegrammediagallery.domain.model.TelegramChat

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun TelegramChatsScreen(
    chats: List<TelegramChat>,
    publicSearchResults: List<TelegramChat>,
    onSearchPublicChats: (String) -> Unit,
    onJoinPublicChat: (TelegramChat) -> Unit,
    onLoadMore: () -> Unit,
    onChatClick: (TelegramChat) -> Unit,
    onRefresh: () -> Unit,
    onPinChat: (TelegramChat, Boolean) -> Unit,
    downloadedFiles: Map<Int, String>,
    searchScopeKey: String,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
) {
    var query by remember { mutableStateOf("") }
    var isRefreshing by remember { mutableStateOf(false) }
    val refreshScope = rememberCoroutineScope()
    // Hoisted by MainActivity to retain position while a chat is open.
    val pinned = remember(chats) { chats.filter { it.isPinned }.take(10) }
    val ordinary = remember(chats, pinned) { chats.filterNot { chat -> pinned.any { it.id == chat.id } } }
    val normalizedQuery = query.trim()
    val filteredPinned = remember(pinned, normalizedQuery) { pinned.filter { it.title.contains(normalizedQuery, ignoreCase = true) } }
    val filteredOrdinary = remember(ordinary, normalizedQuery) { ordinary.filter { it.title.contains(normalizedQuery, ignoreCase = true) } }

    // Search must run again when the selected Telegram account changes,
    // even when the text in the search box remains exactly the same.
    LaunchedEffect(searchScopeKey, normalizedQuery) {
        kotlinx.coroutines.delay(450)
        if (normalizedQuery.length >= 2) onSearchPublicChats(normalizedQuery)
        else onSearchPublicChats("")
    }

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

    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = {
            if (!isRefreshing) refreshScope.launch {
                isRefreshing = true
                try { onRefresh(); delay(900) } finally { isRefreshing = false }
            }
        },
        modifier = modifier.fillMaxSize(),
    ) {
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 18.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("Messages", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Text("${chats.size} chats and channels", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                placeholder = { Text("Search chats and channels") },
            )
        }
        if (normalizedQuery.length >= 2 && publicSearchResults.isNotEmpty()) {
            item {
                Text("Global Search Results", Modifier.padding(top = 10.dp), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }
            items(publicSearchResults, key = { "public-${it.id}" }) { result ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(result.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(result.kind + if (result.isMember) " • Joined" else " • Public", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                    if (result.isMember) {
                        TextButton(onClick = { onChatClick(result) }) { Text("Open") }
                    } else {
                        Button(onClick = { onJoinPublicChat(result) }) { Text("Join") }
                    }
                }
            }
        }
        if (filteredPinned.isNotEmpty()) {
            item {
                Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Pinned", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.width(8.dp))
                    Text("${filteredPinned.size}/10", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            items(filteredPinned, key = { "pinned-${it.id}" }) { chat ->
                ChatRow(chat, downloadedFiles, onChatClick, onPinChat, pinned = true)
            }
        }
        if (filteredOrdinary.isNotEmpty()) {
            item {
                Text(if (filteredPinned.isEmpty()) "Chats & Channels" else "All chats", Modifier.padding(top = 12.dp, bottom = 2.dp), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            }
            items(filteredOrdinary, key = { "chat-${it.id}" }) { chat ->
                ChatRow(chat, downloadedFiles, onChatClick, onPinChat, pinned = false)
            }
        }
        if (filteredPinned.isEmpty() && filteredOrdinary.isEmpty()) {
            item {
                Box(Modifier.fillMaxWidth().padding(vertical = 44.dp), contentAlignment = Alignment.Center) {
                    Text(if (chats.isEmpty()) "Connecting to Telegram…" else "No chats match your search.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChatRow(chat: TelegramChat, downloadedFiles: Map<Int, String>, onClick: (TelegramChat) -> Unit, onPinChat: (TelegramChat, Boolean) -> Unit, pinned: Boolean) {
    val avatar = chat.avatarFileId?.let(downloadedFiles::get) ?: chat.avatarPath
    var menuExpanded by remember(chat.id) { mutableStateOf(false) }
    Surface(
        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
            .combinedClickable(onClick = { onClick(chat) }, onLongClick = { menuExpanded = true }),
        color = if (pinned) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.42f) else MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(18.dp),
    ) {
        Row(Modifier.padding(horizontal = 12.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(54.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
                if (!avatar.isNullOrBlank() && File(avatar).exists()) {
                    AsyncImage(File(avatar), chat.title, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                } else {
                    Text(chat.title.trim().take(1).uppercase().ifBlank { "T" }, color = MaterialTheme.colorScheme.onPrimaryContainer, fontSize = 21.sp, fontWeight = FontWeight.SemiBold)
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(chat.title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (pinned) Text("PIN", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
                Text(chat.kind, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                if (chat.lastMessagePreview.isNotBlank()) Text(chat.lastMessagePreview, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (chat.unreadCount > 0) {
                Spacer(Modifier.width(8.dp))
                Box(Modifier.defaultMinSize(minWidth = 24.dp, minHeight = 24.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary).padding(horizontal = 6.dp), contentAlignment = Alignment.Center) {
                    Text(chat.unreadCount.toString(), color = MaterialTheme.colorScheme.onPrimary, style = MaterialTheme.typography.labelSmall)
                }
            }
            Box {
                IconButton(onClick = { menuExpanded = true }) { Icon(Icons.Default.MoreVert, contentDescription = "Chat options") }
                DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                    DropdownMenuItem(
                        text = { Text(if (pinned) "Unpin chat" else "Pin chat") },
                        onClick = { menuExpanded = false; onPinChat(chat, !pinned) }
                    )
                }
            }
        }
    }
}
