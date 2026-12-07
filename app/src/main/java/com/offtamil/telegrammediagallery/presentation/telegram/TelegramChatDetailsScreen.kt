package com.offtamil.telegrammediagallery.presentation.telegram

import android.net.Uri
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import com.offtamil.telegrammediagallery.data.telegram.NativeTdLibGateway
import com.offtamil.telegrammediagallery.data.telegram.LocalTelegramStreamingServer
import coil.compose.AsyncImage
import com.offtamil.telegrammediagallery.domain.model.TelegramMessage
import java.io.File
import java.text.DateFormat
import java.util.Date

@Composable
fun TelegramChatDetailsScreen(
    chatTitle: String,
    messages: List<TelegramMessage>,
    onBack: () -> Unit,
    onLoadMore: () -> Unit,
    onDownloadMedia: (Int) -> Unit,
    gateway: NativeTdLibGateway,
    modifier: Modifier = Modifier,
) {
    val filters = listOf("All", "Photo", "Video", "Audio", "Document", "Animation", "VoiceNote")
    var selectedFilter by remember { mutableStateOf("All") }
    var selectedMediaId by remember { mutableStateOf<Long?>(null) }
    val filtered = remember(messages, selectedFilter) {
        if (selectedFilter == "All") messages
        else messages.filter { it.mediaType.contains(selectedFilter, ignoreCase = true) }
    }
    val visualMedia = remember(filtered) {
        filtered.filter {
            it.mediaType == "Photo" || it.mediaType == "Video" ||
                it.mediaType == "Animation" || it.mediaType == "VideoNote"
        }
    }
    val listMedia = remember(filtered) { filtered.filterNot { it in visualMedia } }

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
        if (filtered.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(
                    if (messages.isEmpty()) "Loading messages from this chat…" else "No ${selectedFilter.lowercase()} messages in the loaded range.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else if (selectedFilter in listOf("All", "Photo", "Video", "Animation", "VideoNote")) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(3.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                items(visualMedia, key = { it.id }) { message ->
                    MediaGridTile(message = message, onOpen = {
                        selectedMediaId = message.id
                        if (message.mediaType != "Video" && message.mediaType != "VideoNote") message.fileId?.let(onDownloadMedia)
                    })
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(listMedia, key = { it.id }) { message ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(message.mediaType, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelLarge)
                                Text(message.fileName?.takeIf { it.isNotBlank() } ?: message.preview, maxLines = 2)
                                Text(
                                    DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(message.dateUnix * 1000L)),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            if (message.localPath == null && message.fileId != null) {
                                OutlinedButton(onClick = { onDownloadMedia(message.fileId) }) { Text("Download") }
                            } else if (message.localPath != null) {
                                OutlinedButton(onClick = { onDownloadMedia(message.fileId ?: return@OutlinedButton) }) { Text("Open") }
                            }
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

    selectedMediaId?.let { mediaId ->
        val start = visualMedia.indexOfFirst { it.id == mediaId }.coerceAtLeast(0)
        FullscreenTelegramMediaViewer(
            items = visualMedia,
            initialPage = start,
            onRequestDownload = onDownloadMedia,
            gateway = gateway,
            onDismiss = { selectedMediaId = null },
        )
    }
}

@Composable
private fun MediaGridTile(message: TelegramMessage, onOpen: () -> Unit) {
    val previewPath = message.thumbnailPath ?: message.localPath
    Box(
        modifier = Modifier.fillMaxWidth().aspectRatio(1f).clipToBounds()
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(onClick = onOpen),
        contentAlignment = Alignment.Center,
    ) {
        if (previewPath != null) {
            AsyncImage(
                model = File(previewPath),
                contentDescription = message.fileName ?: "Telegram ${message.mediaType.lowercase()}",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        } else {
            Text(
                message.mediaType,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.labelLarge,
            )
        }
        if (message.mediaType == "Video" || message.mediaType == "VideoNote") {
            Text(
                "▶",
                modifier = Modifier.align(Alignment.BottomEnd).padding(8.dp)
                    .background(Color.Black.copy(alpha = 0.68f), MaterialTheme.shapes.small)
                    .padding(horizontal = 8.dp, vertical = 3.dp),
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
    val pagerState = rememberPagerState(initialPage = initialPage, pageCount = { items.size })

    // The selected item and its neighbours are fetched automatically. Swiping
    // never requires a separate Download tap.
    LaunchedEffect(pagerState.currentPage, items) {
        for (index in (pagerState.currentPage - 1)..(pagerState.currentPage + 1)) {
            items.getOrNull(index)?.let { item ->
                if (item.mediaType != "Video" && item.mediaType != "VideoNote") item.fileId?.let(onRequestDownload)
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
                key = { page -> items[page].id },
            ) { page ->
                val message = items[page]
                when {
                    message.mediaType == "Video" || message.mediaType == "VideoNote" ->
                        FullscreenTelegramVideo(message, gateway, isActive = page == pagerState.currentPage)
                    message.localPath == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = Color.White)
                        Text(
                            "Loading media…",
                            modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 64.dp),
                            color = Color.White,
                        )
                    }
                    message.mediaType == "Photo" || message.mediaType == "Animation" ->
                        ZoomableTelegramImage(message)
                    else -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("Preview is not available for this media type", color = Color.White)
                    }
                }
            }
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.align(Alignment.TopEnd).padding(12.dp),
            ) { Text("Close", color = Color.White) }
            Text(
                "${pagerState.currentPage + 1} / ${items.size}",
                modifier = Modifier.align(Alignment.BottomCenter).padding(18.dp),
                color = Color.White,
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ZoomableTelegramImage(message: TelegramMessage) {
    var scale by remember(message.id) { mutableFloatStateOf(1f) }
    var pan by remember(message.id) { mutableStateOf(Offset.Zero) }
    BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
        val maxPanX = constraints.maxWidth * (scale - 1f) / 2f
        val maxPanY = constraints.maxHeight * (scale - 1f) / 2f
        val clampedPan = Offset(pan.x.coerceIn(-maxPanX, maxPanX), pan.y.coerceIn(-maxPanY, maxPanY))
        AsyncImage(
            model = File(message.localPath!!),
            contentDescription = message.fileName ?: "Telegram image",
            modifier = Modifier.fillMaxSize()
                .graphicsLayer { scaleX = scale; scaleY = scale; translationX = clampedPan.x; translationY = clampedPan.y }
                .transformable(
                    state = rememberTransformableState { zoomChange, panChange, _ ->
                        val nextScale = (scale * zoomChange).coerceIn(1f, 5f)
                        scale = nextScale
                        if (nextScale <= 1.01f) pan = Offset.Zero else {
                            val limitX = constraints.maxWidth * (nextScale - 1f) / 2f
                            val limitY = constraints.maxHeight * (nextScale - 1f) / 2f
                            pan = Offset((pan.x + panChange.x).coerceIn(-limitX, limitX), (pan.y + panChange.y).coerceIn(-limitY, limitY))
                        }
                    },
                    canPan = { scale > 1.01f },
                ),
            contentScale = if (scale > 1.01f) ContentScale.Crop else ContentScale.Fit,
        )
    }
}
@Composable
private fun FullscreenTelegramVideo(message: TelegramMessage, gateway: NativeTdLibGateway, isActive: Boolean) {
    val fileId = message.fileId
    val server = remember(message.id, fileId) {
        if (fileId == null || fileId <= 0) null
        else runCatching {
            LocalTelegramStreamingServer(
                gateway = gateway,
                fileId = fileId,
                fileSizeBytes = message.fileSizeBytes,
                mimeType = message.mimeType,
            ).also { it.start() }
        }.getOrNull()
    }

    if (server == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Unable to start local Telegram video stream", color = Color.White)
        }
    } else {
        LocalHttpTelegramVideoPlayer(message, gateway, server, isActive)
    }
}

@Composable
private fun LocalHttpTelegramVideoPlayer(
    message: TelegramMessage,
    gateway: NativeTdLibGateway,
    server: LocalTelegramStreamingServer,
    isActive: Boolean,
) {
    val context = LocalContext.current
    val player = remember(message.id, server.url) {
        ExoPlayer.Builder(context).build().apply {
            val mediaItem = MediaItem.Builder()
                .setUri(Uri.parse(server.url))
                .setMimeType(message.mimeType?.takeIf { it.isNotBlank() } ?: "video/mp4")
                .build()
            val httpFactory = DefaultHttpDataSource.Factory()
                .setConnectTimeoutMs(15_000)
                .setReadTimeoutMs(30_000)
                .setAllowCrossProtocolRedirects(false)
            setMediaSource(ProgressiveMediaSource.Factory(httpFactory).createMediaSource(mediaItem))
            playWhenReady = false
            prepare()
        }
    }

    LaunchedEffect(player, isActive) {
        if (isActive) player.play() else player.pause()
    }

    DisposableEffect(player, server) {
        onDispose {
            player.release()
            server.close()
            message.fileId?.let(gateway::deleteTemporaryMedia)
        }
    }

    AndroidView(
        factory = { viewContext ->
            PlayerView(viewContext).apply {
                this.player = player
                useController = true
            }
        },
        update = { it.player = player },
        modifier = Modifier.fillMaxSize(),
    )
}
