package com.offtamil.telegrammediagallery.presentation.telegram

import android.net.Uri
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowCompat
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.TrackSelectionDialogBuilder
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.common.util.UnstableApi
import androidx.media3.common.C
import androidx.compose.ui.platform.LocalConfiguration
import android.content.res.Configuration
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
import com.offtamil.telegrammediagallery.ui.components.GlassCard
import com.offtamil.telegrammediagallery.ui.components.GlassEmptyState
import com.offtamil.telegrammediagallery.ui.components.GlassFilterChip
import com.offtamil.telegrammediagallery.ui.components.GlassIconAction
import com.offtamil.telegrammediagallery.ui.components.GlassLoading
import com.offtamil.telegrammediagallery.ui.components.GlassSecondaryButton
import com.offtamil.telegrammediagallery.ui.components.GlassTopBar
import com.offtamil.telegrammediagallery.ui.theme.GlassPalette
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

    Column(modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 12.dp)) {
        GlassTopBar(
            title = chatTitle.ifBlank { "Telegram chat" },
            subtitle = "${messages.size} recent messages loaded",
            leading = { GlassSecondaryButton(text = "‹ Back", onClick = onBack) },
            trailing = {
                Box {
                    GlassIconAction(icon = Icons.Default.MoreVert, contentDescription = "More options", onClick = { menuExpanded = true })
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                        containerColor = Color(0xF2142A4A),
                    ) {
                        DropdownMenuItem(
                            text = { Text("Refresh", color = GlassPalette.TextPrimary) },
                            onClick = {
                                menuExpanded = false
                                screenScope.launch { gateway.refreshActiveChat() }
                            },
                        )
                    }
                }
            },
        )

        Spacer(Modifier.size(14.dp))
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            filters.forEach {
                GlassFilterChip(label = it, selected = filter == it, onClick = { filter = it })
            }
        }
        Spacer(Modifier.size(14.dp))

        val activeItemsEmpty = if (isVisualTab) visual.isEmpty() else other.isEmpty()
        if (activeItemsEmpty) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(8.dp),
                ) {
                    if (historyLoading) {
                        GlassLoading("Loading files from Telegram…")
                    } else if (historyError != null) {
                        GlassEmptyState(
                            title = "Could not load files",
                            message = historyError ?: "Unknown error",
                            actionLabel = "Try again",
                            onAction = { screenScope.launch { gateway.refreshActiveChat() } },
                        )
                    } else if (messages.isEmpty()) {
                        GlassEmptyState(title = "No files found", message = "No files found in this chat.")
                    } else {
                        GlassEmptyState(
                            title = "Nothing to show",
                            message = if (filter == "All") "No photos or videos in the ${messages.size} loaded messages." else "No matching $filter messages in the ${messages.size} loaded messages.",
                            actionLabel = if (canLoadMore) "Load older messages" else null,
                            onAction = if (canLoadMore) onLoadMore else null,
                        )
                    }
                }
            }
        } else if (isVisualTab) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier.weight(1f).fillMaxWidth(),
                state = gridState,
                contentPadding = PaddingValues(bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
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
                contentPadding = PaddingValues(bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(other, key = { it.id }) { m ->
                    val localReady = m.localPath?.let(::File)?.exists() == true
                    GlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            if (m.fileId != null) {
                                if (localReady) onOpenFile(m) else onDownloadMedia(m.fileId)
                            }
                        },
                        contentPadding = PaddingValues(14.dp),
                    ) {
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(Modifier.weight(1f).padding(end = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(m.mediaType, color = GlassPalette.SoftCyan, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                                Text(
                                    m.fileName?.takeIf { it.isNotBlank() } ?: m.preview,
                                    maxLines = 2,
                                    color = GlassPalette.TextPrimary,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    DateFormat.getDateTimeInstance().format(Date(m.dateUnix * 1000L)),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = GlassPalette.TextMuted,
                                )
                            }
                            if (m.fileId != null) {
                                GlassSecondaryButton(
                                    text = if (localReady) "Open" else "Download",
                                    onClick = {
                                        if (localReady) onOpenFile(m) else onDownloadMedia(m.fileId)
                                    },
                                )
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
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = GlassPalette.SoftCyan)
                Text(" Loading more…", style = MaterialTheme.typography.labelSmall, color = GlassPalette.TextSecondary)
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
    val shape = RoundedCornerShape(18.dp)
    Box(
        Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clip(shape)
            .background(Color(0x1FFFFFFF))
            .border(1.dp, GlassPalette.GlassBorder, shape)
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
            Text(m.mediaType, color = GlassPalette.TextSecondary, style = MaterialTheme.typography.labelMedium)
        }
        if (m.mediaType == "Video" || m.mediaType == "VideoNote") {
            Box(
                Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(0x80203355))
                    .border(1.dp, Color(0x66FFFFFF), RoundedCornerShape(10.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text("▶", color = Color.White, style = MaterialTheme.typography.labelSmall)
            }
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
        Box(Modifier.fillMaxSize().background(Color(0xFF040B16))) {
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
                        LaunchedEffect(m.id, m.fileId) { m.fileId?.let(onRequestDownload) }
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            GlassLoading("Loading media…")
                        }
                    }
                    m.mediaType == "Photo" || m.mediaType == "Animation" -> ZoomableTelegramImage(m, localFile)
                    else -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text("Preview unavailable", color = GlassPalette.TextPrimary)
                    }
                }
            }

            Row(
                Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0x55203355))
                        .border(1.dp, GlassPalette.GlassBorder, RoundedCornerShape(14.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text("${pager.currentPage + 1} / ${items.size}", color = GlassPalette.TextPrimary, style = MaterialTheme.typography.labelLarge)
                }
                GlassSecondaryButton(text = "Close", onClick = onDismiss)
            }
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
            Text("Unable to start Telegram video stream", color = GlassPalette.TextPrimary)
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

@OptIn(UnstableApi::class)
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
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val activity = context as? android.app.Activity
    val trackSelector = remember(context, m.id) { DefaultTrackSelector(context) }
    val player = remember(m.id, mediaUri) {
        ExoPlayer.Builder(context)
            .setTrackSelector(trackSelector)
            .build()
            .apply {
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
                    setMediaSource(
                        ProgressiveMediaSource.Factory(factory, DefaultExtractorsFactory())
                            .createMediaSource(mediaItem)
                    )
                }
                if (m.mediaType == "Animation") {
                    repeatMode = Player.REPEAT_MODE_ONE
                    volume = 0f
                }
                playWhenReady = false
                prepare()
            }
    }
    var resizeMode by remember(m.id) { mutableIntStateOf(AspectRatioFrameLayout.RESIZE_MODE_FIT) }
    var speedMenu by remember(m.id) { mutableStateOf(false) }
    val speedOptions = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f, 2.5f, 3.0f)

    // Restore system bars when leaving landscape playback.
    DisposableEffect(activity, isLandscape) {
        val window = activity?.window
        val decor = window?.decorView
        val controller = if (window != null && decor != null) WindowInsetsControllerCompat(window, decor) else null
        if (window != null && controller != null) {
            WindowCompat.setDecorFitsSystemWindows(window, !isLandscape)
            if (isLandscape) {
                controller.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                controller.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose {
            if (window != null && controller != null) {
                controller.show(WindowInsetsCompat.Type.systemBars())
                WindowCompat.setDecorFitsSystemWindows(window, true)
            }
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
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        AndroidView(
            factory = { PlayerView(it).apply {
                this.player = player
                useController = m.mediaType != "Animation"
                setControllerAutoShow(true)
                setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                setResizeMode(resizeMode)
                keepScreenOn = true
            } },
            update = {
                it.player = player
                it.setResizeMode(resizeMode)
                it.keepScreenOn = true
            },
            modifier = Modifier.fillMaxSize(),
        )
        if (m.mediaType != "Animation") {
            Row(
                Modifier.align(Alignment.TopStart).padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = {
                    TrackSelectionDialogBuilder(context, "Audio track", player, C.TRACK_TYPE_AUDIO)
                        .setShowDisableOption(true)
                        .build()
                        .show()
                }) { Text("Audio", color = Color.White) }

                TextButton(onClick = {
                    TrackSelectionDialogBuilder(context, "Video quality / track", player, C.TRACK_TYPE_VIDEO)
                        .setAllowAdaptiveSelections(true)
                        .build()
                        .show()
                }) { Text("Quality", color = Color.White) }

                Box {
                    TextButton(onClick = { speedMenu = true }) {
                        Text("${player.playbackParameters.speed}×", color = Color.White)
                    }
                    DropdownMenu(expanded = speedMenu, onDismissRequest = { speedMenu = false }) {
                        speedOptions.forEach { speed ->
                            DropdownMenuItem(
                                text = { Text("${speed}×") },
                                onClick = {
                                    player.setPlaybackSpeed(speed)
                                    speedMenu = false
                                },
                            )
                        }
                    }
                }

                TextButton(onClick = {
                    resizeMode = if (resizeMode == AspectRatioFrameLayout.RESIZE_MODE_FIT) {
                        AspectRatioFrameLayout.RESIZE_MODE_ZOOM
                    } else {
                        AspectRatioFrameLayout.RESIZE_MODE_FIT
                    }
                }) {
                    Text(
                        if (resizeMode == AspectRatioFrameLayout.RESIZE_MODE_FIT) "Fit" else "Crop",
                        color = Color.White,
                    )
                }
            }
        }
    }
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
