package com.offtamil.telegrammediagallery.presentation.telegram

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.offtamil.telegrammediagallery.domain.model.TelegramChat
import com.offtamil.telegrammediagallery.ui.components.GlassCard
import com.offtamil.telegrammediagallery.ui.components.GlassEmptyState
import com.offtamil.telegrammediagallery.ui.components.GlassSectionTitle
import com.offtamil.telegrammediagallery.ui.components.GlassStatusPill
import com.offtamil.telegrammediagallery.ui.theme.GlassPalette
import kotlinx.coroutines.flow.distinctUntilChanged

@Composable
fun TelegramChatsScreen(
    chats: List<TelegramChat>,
    onLoadMore: () -> Unit,
    onChatClick: (TelegramChat) -> Unit,
    modifier: Modifier = Modifier,
) {
    var query by rememberSaveable { mutableStateOf("") }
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

    val channelCount = remember(chats) { chats.count { it.kind.contains("channel", true) || it.kind.contains("supergroup", true) } }
    val unreadChats = remember(chats) { chats.count { it.unreadCount > 0 } }

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Telegram Media Gallery", style = MaterialTheme.typography.labelLarge, color = GlassPalette.SoftCyan, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(4.dp))
                        Text("Your media universe", style = MaterialTheme.typography.headlineMedium, color = GlassPalette.TextPrimary, fontWeight = FontWeight.Bold)
                        Text("Beautiful glass view of your Telegram chats and channels.", style = MaterialTheme.typography.bodyMedium, color = GlassPalette.TextSecondary)
                    }
                    GlassStatusPill(text = if (chats.isEmpty()) "Syncing" else "Connected")
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OverviewCard(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Default.Image,
                        label = "Chats",
                        value = chats.size.toString(),
                        note = "Loaded"
                    )
                    OverviewCard(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Default.VideoLibrary,
                        label = "Channels",
                        value = channelCount.toString(),
                        note = "Available"
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    OverviewCard(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Default.Folder,
                        label = "Unread",
                        value = unreadChats.toString(),
                        note = "Chats"
                    )
                    OverviewCard(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Default.Search,
                        label = "Search",
                        value = if (query.isBlank()) "Ready" else "On",
                        note = "Local filter"
                    )
                }

                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Search chats and channels") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = GlassPalette.TextSecondary) },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = GlassPalette.TextPrimary,
                        unfocusedTextColor = GlassPalette.TextPrimary,
                        focusedBorderColor = GlassPalette.SoftCyan,
                        unfocusedBorderColor = GlassPalette.GlassBorder,
                        focusedLabelColor = GlassPalette.SoftCyan,
                        unfocusedLabelColor = GlassPalette.TextSecondary,
                        cursorColor = GlassPalette.SoftCyan,
                        focusedContainerColor = Color(0x18FFFFFF),
                        unfocusedContainerColor = Color(0x10FFFFFF),
                        focusedLeadingIconColor = GlassPalette.SoftCyan,
                        unfocusedLeadingIconColor = GlassPalette.TextSecondary,
                    ),
                )

                GlassSectionTitle(
                    title = "Telegram channels & chats",
                    subtitle = "${chats.size} chats loaded from your Telegram account",
                )
            }
        }

        if (filtered.isEmpty()) {
            item {
                GlassEmptyState(
                    title = if (chats.isEmpty()) "Loading your chats" else "No matches",
                    message = if (chats.isEmpty()) "Loading your chats… If this stays empty, check your internet connection." else "No chats match your search.",
                )
            }
        } else {
            items(filtered, key = { it.id }) { chat ->
                ChatGlassCard(chat = chat, onClick = { onChatClick(chat) })
            }
            item { Spacer(Modifier.height(80.dp)) }
        }
    }
}

@Composable
private fun OverviewCard(
    modifier: Modifier = Modifier,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    note: String,
) {
    GlassCard(modifier = modifier, contentPadding = PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0x332B8CFF))
                    .border(1.dp, GlassPalette.GlassBorder, RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = GlassPalette.IceBlue, modifier = Modifier.size(20.dp))
            }
            Column {
                Text(label, style = MaterialTheme.typography.labelMedium, color = GlassPalette.TextSecondary)
                Text(value, style = MaterialTheme.typography.titleLarge, color = GlassPalette.TextPrimary, fontWeight = FontWeight.Bold)
                Text(note, style = MaterialTheme.typography.labelSmall, color = GlassPalette.TextMuted)
            }
        }
    }
}

@Composable
private fun ChatGlassCard(chat: TelegramChat, onClick: () -> Unit) {
    GlassCard(modifier = Modifier.fillMaxWidth(), onClick = onClick) {
        Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(Color(0x334A9DFF))
                    .border(1.dp, GlassPalette.GlassBorderStrong, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = chat.title.trim().take(1).ifBlank { "T" }.uppercase(),
                    color = GlassPalette.TextPrimary,
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleMedium,
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(chat.title, style = MaterialTheme.typography.titleMedium, color = GlassPalette.TextPrimary, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    if (chat.unreadCount > 0) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(Color(0x553A9DFF))
                                .border(1.dp, GlassPalette.GlassBorderStrong, RoundedCornerShape(999.dp))
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text("${chat.unreadCount}", color = GlassPalette.TextPrimary, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                Text(chat.kind, style = MaterialTheme.typography.labelMedium, color = GlassPalette.SoftCyan)
                if (chat.lastMessagePreview.isNotBlank()) {
                    Text(chat.lastMessagePreview, style = MaterialTheme.typography.bodyMedium, color = GlassPalette.TextSecondary, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}
