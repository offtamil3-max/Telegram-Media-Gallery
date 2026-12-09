package com.offtamil.telegrammediagallery.presentation.telegram

import android.net.Uri
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import com.offtamil.telegrammediagallery.data.telegram.LocalTelegramStreamingServer
import com.offtamil.telegrammediagallery.data.telegram.NativeTdLibGateway
import com.offtamil.telegrammediagallery.domain.model.TelegramMessage
import java.io.File
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

private val VISUAL_MEDIA_TYPES = setOf("Photo", "Video", "Animation", "VideoNote")
private val VISUAL_FILTERS = setOf("All", "Photo", "Video", "Animation", "VideoNote")

private fun isVideoStreamMedia(m: TelegramMessage): Boolean =
    m.mediaType == "Video" ||
        m.mediaType == "VideoNote" ||
        (m.mediaType == "Animation" && m.mimeType?.startsWith("image/", ignoreCase = true) != true)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TelegramChatDetailsScreen(
    chatTitle: String,
    messages: List<TelegramMessage>,
    onBack: () -> Unit,
    onLoadMore: () -> Unit,
    onDownloadMedia: (Int) -> Unit,
    onOpenFile: (TelegramMessage) -> Unit,
    onLongPressMedia: (TelegramMessage) -> Unit,
    gateway: NativeTdLibGateway,
    modifier: Modifier = Modifier,
) {
    val filters = listOf("All", "Photo", "Video", "Audio", "Document", "Animation", "VoiceNote")
    var filter by remember { mutableStateOf("All") }
    var selected by remember { mutableStateOf<Long?>(null) }
    var menuExpanded by remember { mutableStateOf(false) }
    val historyLoading by gateway.messageHistoryLoading.collectAsState()
    val historyError by gateway.messageHistoryError.collectAsState()
    val canLoadMore by gateway.canLoadMoreMessages.collectAsState()
    val screenScope = rememberCoroutineScope()

    val filtered = remember(messages, filter) {
        if (filter == "All") messages else messages.filter { it.mediaType.contains(filter, true) }
    }
    val visual = remember(filtered) { filtered.filter { it.mediaType in VISUAL_MEDIA_TYPES } }
    val other = remember(filtered) { filtered.filterNot { it.mediaType in VISUAL_MEDIA_TYPES } }
    val isVisualTab = filter in VISUAL_FILTERS
    val gridState = rememberLazyGridState()
    val listState = rememberLazyListState()

    LaunchedEffect(gridState, messages.size, filter, historyLoading, canLoadMore) {
        if (!isVisualTab || historyLoading || !canLoadMore) return@LaunchedEffect
        var requestedForMessageCount = -1
        snapshotFlow {
            val info = gridState.layoutInfo
            info.totalItemsCount to (info.visibleItemsInfo.lastOrNull()?.index ?: -1)
        }.distinctUntilChanged().collect { (total, last) ->
            if (total > 0 && last >= total - 8 && requestedForMessageCount != messages.size) {
                requestedForMessageCount = messages.size
                onLoadMore()
            }
        }
    }

    LaunchedEffect(listState, messages.size, filter, historyLoading, canLoadMore) {
        if (isVisualTab || historyLoading || !canLoadMore) return@LaunchedEffect
        var requestedForMessageCount = -1
        snapshotFlow {
            val info = listState.layoutInfo
            info.totalItemsCount to (info.visibleItemsInfo.lastOrNull()?.index ?: -1)
        }.distinctUntilChanged().collect { (total, last) ->
            if (total > 0 && last >= total - 8 && requestedForMessageCount != messages.size) {
                requestedForMessageCount = messages.size
                onLoadMore()
            }
        }
    }

    Column(modifier.fillMaxSize()) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                TextButton(onClick = onBack, contentPadding = PaddingValues(0.dp)) {
                    Text("‹ Back to chats")
                }
                Box {
                    IconButton(onClick = { menuExpanded = true }) {
                        Icon(Icons.Default.MoreVert, "More options")
                    }
                    DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                        DropdownMenuItem(
                            text = { Text("Refresh") },
                            onClick = {
                                menuExpanded = false
                                screenScope.launch { gateway.refreshActiveChat() }
                            },
                        )
                    }
                }
            }
            Text(chatTitle, style = MaterialTheme.typography.headlineSmall)
            Text("${messages.size} recent messages loaded", style = MaterialTheme.typography.bodySmall)
        }

        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            filters.forEach {
                FilterChip(selected = filter == it, onClick = { filter = it }, label = { Text(it) })
            }
        }

        val activeItemsEmpty = if (isVisualTab) visual.isEmpty() else other.isEmpty()
        if (activeItemsEmpty) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(24.dp),
                ) {
                    if (historyLoading) {
                        CircularProgressIndicator()
                        Text("Loading files from Telegram…")
                    } else if (historyError != null) {
                        Text("Could not load files: $historyError")
                        Button(onClick = { screenScope.launch { gateway.refreshActiveChat() } }) {
                            Text("Try again")
                        }
                    } else if (messages.isEmpty()) {
                        Text("No files found in this chat.")
                    } else {
                        Text(
                            if (filter == "All") "No photos or videos in the ${messages.size} loaded messages."
                            else "No matching $filter messages in the ${messages.size} loaded messages."
                        )
                        if (canLoadMore) {
                            Button(onClick = onLoadMore) { Text("Load older messages") }
                        }
                    }
                }
            }
        } else if (isVisualTab) {
            LazyVerticalGrid(
                GridCells.Fixed(3),
                Modifier.weight(1f).fillMaxWidth(),
                state = gridState,
                contentPadding = PaddingValues(3.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                items(visual, key = { it.id }) { m ->
                    MediaGridTile(
                        m = m,
                        onOpen = {
                            selected = m.id
                            if (!isVideoStreamMedia(m)) m.fileId?.let(onDownloadMedia)
                        },
                        onLong = { onLongPressMedia(m) },
                    )
                }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(other, key = { it.id }) { m ->
                    val localReady = m.localPath?.let(::File)?.exists() == true
                    Card(Modifier.fillMaxWidth()) {
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .combinedClickable(
                                    onClick = {
                                        if (m.fileId != null) {
                                            if (localReady) onOpenFile(m) else onDownloadMedia(m.fileId)
                                        }
                                    },
                                    onLongClick = { onLongPressMedia(m) },
                                )
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(m.mediaType, color = MaterialTheme.colorScheme.primary)
                                Text(m.fileName?.takeIf { it.isNotBlank() } ?: m.preview, maxLines = 2)
                                Text(
                                    DateFormat.getDateTimeInstance().format(Date(m.dateUnix * 1000L)),
                                    style = MaterialTheme.typography.labelSmall,
                                )
                            }
                            if (m.fileId != null) {
                                OutlinedButton(
                                    onClick = {
                                        if (localReady) onOpenFile(m) else onDownloadMedia(m.fileId)
                                    },
                                ) {
                                    Text(if (localReady) "Open" else "Download")
                                }
                            }
                        }
                    }
                }
            }
        }

        if (historyLoading && messages.isNotEmpty()) {
            Row(
                Modifier.fillMaxWidth().padding(8.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                Text(" Loading more…", style = MaterialTheme.typography.labelSmall)
            }
        }
    }

    selected?.let { id ->
        if (visual.isNotEmpty()) {
            val start = visual.indexOfFirst { it.id == id }.coerceAtLeast(0)
            FullscreenTelegramMediaViewer(visual, start, onDownloadMedia, gateway) { selected = null }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MediaGridTile(m: TelegramMessage, onOpen: () -> Unit, onLong: () -> Unit) {
    val path = (m.thumbnailPath ?: m.localPath)?.takeIf { File(it).exists() }
    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clipToBounds()
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .combinedClickable(onClick = onOpen, onLongClick = onLong),
        contentAlignment = Alignment.Center,
    ) {
        if (path != null) {
            AsyncImage(
                model = File(path),
                contentDescription = m.fileName ?: "Telegram media",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        } else {
            Text(m.mediaType)
        }
        if (m.mediaType == "Video" || m.mediaType == "VideoNote") {
            Text(
                "▶",
                Modifier.align(Alignment.BottomEnd).padding(8.dp).background(Color.Black.copy(alpha = 0.7f)).padding(6.dp),
                color = Color.White,
            )
        }
    }
}

@Composable
private fun FullscreenTelegramMediaViewer(
    items: List<TelegramMessage>,
    initialPage: Int,
    onRequestDownload: (Int) -> Unit,
    gateway: NativeTdLibGateway,
    onDismiss: () -> Unit,
) {
    val safeInitialPage = initialPage.coerceIn(0, (items.size - 1).coerceAtLeast(0))
    val pager = rememberPagerState(initialPage = safeInitialPage, pageCount = { items.size })
    LaunchedEffect(pager.currentPage, items) {
        for (i in pager.currentPage - 1..pager.currentPage + 1) {
            items.getOrNull(i)?.let { item ->
                if (!isVideoStreamMedia(item)) item.fileId?.let(onRequestDownload)
            }
        }
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            HorizontalPager(
                state = pager,
                modifier = Modifier.fillMaxSize(),
                key = { items[it].id },
            ) { page ->
                val m = items[page]
                val localFile = m.localPath?.let(::File)?.takeIf { it.exists() }
                when {
                    isVideoStreamMedia(m) -> FullscreenTelegramVideo(m, gateway, page == pager.currentPage)
                    localFile == null -> {
                        LaunchedEffect(m.id, m.fileId) {
                            m.fileId?.let(onRequestDownload)
                        }
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(color = Color.White)
                            Text(
                                "Loading media…",
                                Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.safeDrawing).padding(48.dp),
                                color = Color.White,
                            )
                        }
                    }
                    m.mediaType == "Photo" || m.mediaType == "Animation" -> ZoomableTelegramImage(m, localFile)
                    else -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("Preview unavailable", color = Color.White)
                    }
                }
            }
            TextButton(
                onClick = onDismiss,
                Modifier.align(Alignment.TopEnd).windowInsetsPadding(WindowInsets.safeDrawing).padding(12.dp),
            ) {
                Text("Close", color = Color.White)
            }
            Text(
                "${pager.currentPage + 1} / ${items.size}",
                Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.safeDrawing).padding(18.dp),
                color = Color.White,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ZoomableTelegramImage(m: TelegramMessage, localFile: File) {
    var scale by remember(m.id) { mutableFloatStateOf(1f) }
    var pan by remember(m.id) { mutableStateOf(Offset.Zero) }
    BoxWithConstraints(
        Modifier.fillMaxSize().background(Color.Black),
        contentAlignment = Alignment.Center,
    ) {
        val maxX = constraints.maxWidth * (scale - 1f) / 2f
        val maxY = constraints.maxHeight * (scale - 1f) / 2f
        AsyncImage(
            model = localFile,
            contentDescription = m.fileName ?: "Telegram image",
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = pan.x.coerceIn(-maxX, maxX)
                    translationY = pan.y.coerceIn(-maxY, maxY)
                }
                .transformable(
                    state = rememberTransformableState { zoomChange, panChange, _ ->
                        val nextScale = (scale * zoomChange).coerceIn(1f, 5f)
                        scale = nextScale
                        pan = if (nextScale <= 1.01f) {
                            Offset.Zero
                        } else {
                            val nextMaxX = constraints.maxWidth * (nextScale - 1f) / 2f
                            val nextMaxY = constraints.maxHeight * (nextScale - 1f) / 2f
                            Offset(
                                (pan.x + panChange.x).coerceIn(-nextMaxX, nextMaxX),
                                (pan.y + panChange.y).coerceIn(-nextMaxY, nextMaxY),
                            )
                        }
                    },
                    canPan = { scale > 1.01f },
                ),
            contentScale = ContentScale.Fit,
        )
    }
}

@Composable
private fun FullscreenTelegramVideo(
    m: TelegramMessage,
    gateway: NativeTdLibGateway,
    active: Boolean,
) {
    val existingLocalFile = m.localPath?.let(::File)?.takeIf { it.exists() }
    if (existingLocalFile != null) {
        TelegramVideoPlayer(
            m = m,
            mediaUri = Uri.fromFile(existingLocalFile),
            isLocalFile = true,
            gateway = gateway,
            server = null,
            active = active,
        )
        return
    }
    val server = remember(m.id, m.fileId) {
        val id = m.fileId
        if (id == null || id <= 0 || m.fileSizeBytes <= 0L) null
        else runCatching {
            LocalTelegramStreamingServer(
                gateway = gateway,
                fileId = id,
                fileSizeBytes = m.fileSizeBytes,
                mimeType = m.mimeType,
            ).also { it.start() }
        }.getOrNull()
    }
    if (server == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Unable to start Telegram video stream", color = Color.White)
        }
    } else {
        TelegramVideoPlayer(
            m = m,
            mediaUri = Uri.parse(server.url),
            isLocalFile = false,
            gateway = gateway,
            server = server,
            active = active,
        )
    }
}

@Composable
private fun TelegramVideoPlayer(
    m: TelegramMessage,
    mediaUri: Uri,
    isLocalFile: Boolean,
    gateway: NativeTdLibGateway,
    server: LocalTelegramStreamingServer?,
    active: Boolean,
) {
    val context = LocalContext.current
    val player = remember(m.id, mediaUri) {
        ExoPlayer.Builder(context).build().apply {
            val itemBuilder = MediaItem.Builder().setUri(mediaUri)
            val validMime = m.mimeType?.takeIf {
                it.isNotBlank() && it != "null" && it != "application/octet-stream"
            }
            if (validMime != null) itemBuilder.setMimeType(validMime)
            val mediaItem = itemBuilder.build()
            if (isLocalFile) {
                setMediaItem(mediaItem)
            } else {
                val factory = DefaultHttpDataSource.Factory()
                    .setConnectTimeoutMs(15000)
                    .setReadTimeoutMs(30000)
                    .setAllowCrossProtocolRedirects(false)
                setMediaSource(ProgressiveMediaSource.Factory(factory).createMediaSource(mediaItem))
            }
            if (m.mediaType == "Animation") {
                repeatMode = Player.REPEAT_MODE_ONE
                volume = 0f
            }
            playWhenReady = false
            prepare()
        }
    }
    LaunchedEffect(player, active) { if (active) player.play() else player.pause() }
    DisposableEffect(player, server) {
        onDispose {
            player.release()
            if (server != null) {
                server.close()
                m.fileId?.let(gateway::deleteTemporaryMedia)
            }
        }
    }
    AndroidView(
        factory = { PlayerView(it).apply { this.player = player; useController = m.mediaType != "Animation" } },
        update = { it.player = player },
        modifier = Modifier.fillMaxSize(),
    )
}

@Composable
fun FolderMediaViewerBridge(
    items: List<TelegramMessage>,
    initialPage: Int,
    gateway: NativeTdLibGateway,
    onShare: (TelegramMessage) -> Unit,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    FullscreenTelegramMediaViewer(items, initialPage, { id -> scope.launch { gateway.downloadMedia(id) } }, gateway, onDismiss)
}
