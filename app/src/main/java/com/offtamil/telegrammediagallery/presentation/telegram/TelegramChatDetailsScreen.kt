package com.offtamil.telegrammediagallery.presentation.telegram
import android.net.Uri
import android.content.res.Configuration
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.ui.geometry.Offset
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.mediacodec.MediaCodecSelector
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.extractor.DefaultExtractorsFactory
import androidx.media3.ui.PlayerView
import androidx.media3.ui.TrackSelectionDialogBuilder
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import com.offtamil.telegrammediagallery.data.telegram.NativeTdLibGateway
import com.offtamil.telegrammediagallery.data.telegram.LocalTelegramStreamingServer
import coil.compose.AsyncImage
import com.offtamil.telegrammediagallery.domain.model.TelegramMessage
import java.io.File
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.launch

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3Api::class)
@Composable fun TelegramChatDetailsScreen(chatTitle:String,messages:List<TelegramMessage>,onBack:()->Unit,onLoadMore:()->Unit,onDownloadMedia:(Int)->Unit,onLongPressMedia:(TelegramMessage)->Unit,onAddToFavourite:(TelegramMessage)->Unit,onAddToFolder:(TelegramMessage)->Unit,gateway:NativeTdLibGateway,gridState:LazyGridState,listState:LazyListState,modifier:Modifier=Modifier) {
 val filters=listOf("All","Photo","Video","Audio","Document","Animation","VoiceNote")
 var filter by rememberSaveable{mutableStateOf("All")}
 var selected by rememberSaveable{mutableStateOf<Long?>(null)}
 var viewerPage by remember { mutableIntStateOf(0) }
 var isRefreshing by remember{mutableStateOf(false)}
 val historyLoading by gateway.messageHistoryLoading.collectAsState()
 val historyError by gateway.messageHistoryError.collectAsState()
 val screenScope= rememberCoroutineScope()
 val filtered=remember(messages,filter){if(filter=="All")messages else messages.filter{it.mediaType.contains(filter,true)}}
 val visual=remember(filtered){filtered.filter{it.mediaType in listOf("Photo","Video","Animation","VideoNote")}}
 val other=remember(filtered){filtered.filterNot{it in visual}}
 // Scroll states are hoisted by MainActivity and survive this screen being hidden.
 LaunchedEffect(gridState,visual.size,filter){
  var requestedForCount=-1
  snapshotFlow{val info=gridState.layoutInfo;info.totalItemsCount to (info.visibleItemsInfo.lastOrNull()?.index?:-1)}.distinctUntilChanged().collect{(total,last)->
   if(total>0&&last>=total-8&&requestedForCount!=total){requestedForCount=total;onLoadMore()}
  }
 }
 LaunchedEffect(listState,other.size,filter){
  var requestedForCount=-1
  snapshotFlow{val info=listState.layoutInfo;info.totalItemsCount to (info.visibleItemsInfo.lastOrNull()?.index?:-1)}.distinctUntilChanged().collect{(total,last)->
   if(total>0&&last>=total-8&&requestedForCount!=total){requestedForCount=total;onLoadMore()}
  }
 }
 PullToRefreshBox(isRefreshing=isRefreshing,onRefresh={if(!isRefreshing)screenScope.launch{isRefreshing=true;try{gateway.refreshActiveChat();gridState.animateScrollToItem(0);listState.animateScrollToItem(0)}finally{isRefreshing=false}}},modifier=modifier.fillMaxSize()){
 Column(Modifier.fillMaxSize()){
  Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement=Arrangement.spacedBy(4.dp)){
   Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween){
    TextButton(onClick=onBack,contentPadding=PaddingValues(0.dp)){Text("‹ Back to chats")}
   }
   Text(chatTitle,style=MaterialTheme.typography.headlineSmall)
   Text("${messages.size} recent messages loaded",style=MaterialTheme.typography.bodySmall)
  }
  Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal=12.dp),horizontalArrangement=Arrangement.spacedBy(8.dp)){
   filters.forEach{FilterChip(selected=filter==it,onClick={filter=it},label={Text(it)})}
  }
  if(filtered.isEmpty()) Box(Modifier.weight(1f).fillMaxWidth(),contentAlignment=Alignment.Center){
   Column(horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(12.dp)){
    if(historyLoading){CircularProgressIndicator();Text("Loading files from Telegram…")}
    else if(historyError!=null){Text("Could not load files: $historyError");Button(onClick={screenScope.launch{gateway.refreshActiveChat()}}){Text("Try again")}}
    else Text(if(messages.isEmpty())"No files found in this chat." else "No matching messages.")
   }
  }
  else if(filter in listOf("All","Photo","Video","Animation","VideoNote")) LazyVerticalGrid(GridCells.Fixed(3),Modifier.weight(1f).fillMaxWidth(),state=gridState,contentPadding=PaddingValues(3.dp),horizontalArrangement=Arrangement.spacedBy(3.dp),verticalArrangement=Arrangement.spacedBy(3.dp)){
   items(visual,key={it.id}){m->MediaGridTile(m,{selected=m.id;viewerPage=visual.indexOfFirst{item->item.id==m.id}.coerceAtLeast(0);if(m.mediaType!="Video"&&m.mediaType!="VideoNote")m.fileId?.let(onDownloadMedia)},{onLongPressMedia(m)},{id->gateway.ensureThumbnail(id)})}
  } else LazyColumn(state=listState,modifier=Modifier.weight(1f),contentPadding=PaddingValues(12.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
   items(other,key={it.id}){m->Card(Modifier.fillMaxWidth()){Row(Modifier.fillMaxWidth().combinedClickable(onClick={m.fileId?.let(onDownloadMedia)},onLongClick={onLongPressMedia(m)}).padding(14.dp),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){
    Column(Modifier.weight(1f)){Text(m.mediaType,color=MaterialTheme.colorScheme.primary);Text(m.fileName?.takeIf{it.isNotBlank()}?:m.preview,maxLines=2);Text(DateFormat.getDateTimeInstance().format(Date(m.dateUnix*1000L)),style=MaterialTheme.typography.labelSmall)}
    if(m.fileId!=null)OutlinedButton(onClick={onDownloadMedia(m.fileId)}){Text(if(m.localPath==null)"Download" else "Open")}
   }}}
  }
  if(historyLoading && messages.isNotEmpty()) Row(Modifier.fillMaxWidth().padding(8.dp),horizontalArrangement=Arrangement.Center,verticalAlignment=Alignment.CenterVertically){CircularProgressIndicator(Modifier.size(18.dp),strokeWidth=2.dp);Text(" Loading more…",style=MaterialTheme.typography.labelSmall)}
 }
 }
 selected?.let { selectedId ->
  val startIndex = visual.indexOfFirst { it.id == selectedId }.coerceAtLeast(0)
  FullscreenTelegramMediaViewer(
   items=visual,
   initialPage=startIndex,
   onRequestDownload=onDownloadMedia,
   onAddToFavourite=onAddToFavourite,
   onAddToFolder=onAddToFolder,
   gateway=gateway,
   onPageChanged={ page -> viewerPage=page; visual.getOrNull(page)?.let { current -> selected = current.id } },
   onDismiss={ currentPage ->
    val returnIndex = currentPage.coerceIn(0,(visual.size-1).coerceAtLeast(0))
    screenScope.launch {
     if (visual.isNotEmpty()) gridState.animateScrollToItem(returnIndex)
     selected = null
    }
   }
  )
 }
}
@OptIn(ExperimentalFoundationApi::class)
@Composable private fun MediaGridTile(m:TelegramMessage,onOpen:()->Unit,onLong:()->Unit,onThumbnailRequest:(Int)->Unit){
 val path=m.thumbnailPath?:m.localPath
 LaunchedEffect(m.id,m.thumbnailFileId,m.thumbnailPath) {
  if(m.thumbnailPath.isNullOrBlank()) m.thumbnailFileId?.let(onThumbnailRequest)
 }
 Box(Modifier.fillMaxWidth().aspectRatio(1f).clipToBounds().background(MaterialTheme.colorScheme.surfaceVariant).combinedClickable(onClick=onOpen,onLongClick=onLong),contentAlignment=Alignment.Center){
  if(path!=null)AsyncImage(File(path),m.fileName?: "Telegram media",Modifier.fillMaxSize(),contentScale=ContentScale.Crop) else Text(m.mediaType)
  if(m.mediaType=="Video"||m.mediaType=="VideoNote")Text("▶",Modifier.align(Alignment.BottomEnd).padding(8.dp).background(Color.Black.copy(alpha=.7f)).padding(6.dp),color=Color.White)
 }
}
@Composable private fun FullscreenTelegramMediaViewer(items:List<TelegramMessage>,initialPage:Int,onRequestDownload:(Int)->Unit,onAddToFavourite:(TelegramMessage)->Unit,onAddToFolder:(TelegramMessage)->Unit,gateway:NativeTdLibGateway,onPageChanged:(Int)->Unit,onDismiss:(Int)->Unit){
 val pager=rememberPagerState(initialPage=initialPage,pageCount={items.size})
 LaunchedEffect(pager.currentPage,items){onPageChanged(pager.currentPage);for(i in pager.currentPage-1..pager.currentPage+1)items.getOrNull(i)?.let{if(it.mediaType!="Video"&&it.mediaType!="VideoNote")it.fileId?.let(onRequestDownload)}}
 var actionsExpanded by remember { mutableStateOf(false) }
 Dialog(onDismissRequest={onDismiss(pager.currentPage)},properties=DialogProperties(usePlatformDefaultWidth=false,decorFitsSystemWindows=false)){
  Box(Modifier.fillMaxSize().background(Color.Black)){
   HorizontalPager(state=pager,modifier=Modifier.fillMaxSize(),key={items[it].id}){page->val m=items[page];when{
    m.mediaType=="Video"||m.mediaType=="VideoNote"->FullscreenTelegramVideo(m,gateway,page==pager.currentPage,onAddToFavourite)
    m.localPath==null->Box(Modifier.fillMaxSize(),contentAlignment=Alignment.Center){CircularProgressIndicator(color=Color.White);Text("Loading media…",Modifier.align(Alignment.BottomCenter).padding(48.dp),color=Color.White)}
    m.mediaType=="Photo"||m.mediaType=="Animation"->ZoomableTelegramImage(m)
    else->Box(Modifier.fillMaxSize(),contentAlignment=Alignment.Center){Text("Preview unavailable",color=Color.White)}
   }}
   items.getOrNull(pager.currentPage)?.let { current ->
    TextButton(onClick={onAddToFavourite(current)},modifier=Modifier.align(Alignment.CenterEnd).padding(8.dp)) {
     Text("♡ Save",color=Color.White)
    }
   }
   TextButton(onClick={onDismiss(pager.currentPage)},Modifier.align(Alignment.TopEnd).padding(12.dp)){Text("Close",color=Color.White)}
   Text("${pager.currentPage+1} / ${items.size}",Modifier.align(Alignment.BottomCenter).padding(18.dp),color=Color.White)
  }
 }
}
@OptIn(ExperimentalFoundationApi::class)
@Composable private fun ZoomableTelegramImage(m:TelegramMessage){
 var scale by remember(m.id){mutableFloatStateOf(1f)};var pan by remember(m.id){mutableStateOf(Offset.Zero)}
 BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black),contentAlignment=Alignment.Center){
  val maxX=constraints.maxWidth*(scale-1f)/2f;val maxY=constraints.maxHeight*(scale-1f)/2f
  AsyncImage(File(m.localPath!!),m.fileName?:"Telegram image",Modifier.fillMaxSize().graphicsLayer{scaleX=scale;scaleY=scale;translationX=pan.x.coerceIn(-maxX,maxX);translationY=pan.y.coerceIn(-maxY,maxY)}.transformable(rememberTransformableState{z,p,_->scale=(scale*z).coerceIn(1f,5f);pan=if(scale<=1.01f)Offset.Zero else Offset((pan.x+p.x).coerceIn(-constraints.maxWidth*(scale-1f)/2f,constraints.maxWidth*(scale-1f)/2f),(pan.y+p.y).coerceIn(-constraints.maxHeight*(scale-1f)/2f,constraints.maxHeight*(scale-1f)/2f))},canPan={scale>1.01f}),contentScale=if(scale>1.01f)ContentScale.Crop else ContentScale.Fit)
 }
}
@Composable private fun FullscreenTelegramVideo(m:TelegramMessage,gateway:NativeTdLibGateway,active:Boolean,onAddToFavourite:(TelegramMessage)->Unit){
 val server=remember(m.id,m.fileId){val id=m.fileId;if(id==null||id<=0)null else runCatching{LocalTelegramStreamingServer(gateway = gateway, fileId = id, fileSizeBytes = m.fileSizeBytes, mimeType = m.mimeType).also{it.start()}}.getOrNull()}
 if(server==null)Box(Modifier.fillMaxSize(),contentAlignment=Alignment.Center){Text("Unable to start Telegram video stream",color=Color.White)}else LocalHttpTelegramVideoPlayer(m,gateway,server,active,onAddToFavourite)
}
@OptIn(UnstableApi::class)
@Composable private fun LocalHttpTelegramVideoPlayer(m:TelegramMessage,gateway:NativeTdLibGateway,server:LocalTelegramStreamingServer,active:Boolean,onAddToFavourite:(TelegramMessage)->Unit){
 val context=LocalContext.current
 val configuration=LocalConfiguration.current
 val isLandscape=configuration.orientation==Configuration.ORIENTATION_LANDSCAPE
 val activity=context as? android.app.Activity
 val composeView=LocalView.current
 val trackSelector=remember(context,m.id){DefaultTrackSelector(context)}
 val codecSelector=remember {
  object:MediaCodecSelector {
   override fun getDecoderInfos(mimeType:String,requiresSecureDecoder:Boolean,requiresTunnelingDecoder:Boolean) =
    MediaCodecSelector.DEFAULT.getDecoderInfos(mimeType,requiresSecureDecoder,requiresTunnelingDecoder)
     .sortedByDescending { it.softwareOnly }
  }
 }
 val renderersFactory=remember(context,codecSelector) {
  DefaultRenderersFactory(context).setEnableDecoderFallback(true).setMediaCodecSelector(codecSelector)
 }
 val player=remember(m.id,server.url){ExoPlayer.Builder(context,renderersFactory).setTrackSelector(trackSelector).build().apply{
  // Do not force every Telegram file to video/mp4. Let Media3 sniff the container
  // so Matroska/MKV, WebM and other supported extractor formats can be detected.
  val item=MediaItem.Builder().setUri(Uri.parse(server.url)).build()
  val httpFactory=DefaultHttpDataSource.Factory().setConnectTimeoutMs(15000).setReadTimeoutMs(120000).setAllowCrossProtocolRedirects(false)
  val extractors=DefaultExtractorsFactory()
  setMediaSource(ProgressiveMediaSource.Factory(httpFactory,extractors).createMediaSource(item))
  playWhenReady=false
  prepare()
 }}
 var playerError by remember(m.id) { mutableStateOf<String?>(null) }
 DisposableEffect(player) {
  val listener=object:Player.Listener {
   override fun onPlayerError(error:PlaybackException) {
    playerError=if(error.errorCode==PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED) "இந்த வீடியோவின் 4K / 60 FPS format-ஐ சாதன decoder ஆதரிக்கவில்லை. Software decoder fallback முயற்சிக்கப்பட்டது." else (error.message ?: "This video could not be streamed. Please retry.")
   }
   override fun onPlaybackStateChanged(playbackState:Int) {
    if(playbackState==Player.STATE_READY) playerError=null
   }
  }
  player.addListener(listener)
  onDispose { player.removeListener(listener) }
 }
 // Start in fill-screen mode so landscape videos cover the display; users can switch back to Fit.
 var resizeMode by remember(m.id){mutableIntStateOf(AspectRatioFrameLayout.RESIZE_MODE_ZOOM)}
 var speedMenu by remember(m.id){mutableStateOf(false)}
 val speedOptions=listOf(0.5f,0.75f,1.0f,1.25f,1.5f,1.75f,2.0f,2.5f,3.0f)
 // Keep the video's original aspect ratio by default. Cropping is an explicit user choice.
 // The video is hosted inside Compose Dialog, which owns a separate Android Window.
 // Hiding bars on Activity.window leaves the Dialog window inset, causing the visible
 // top/bottom gaps in landscape. Apply immersive mode to the actual dialog window.
 DisposableEffect(activity,composeView,isLandscape){
  val dialogWindow=(composeView.parent as? DialogWindowProvider)?.window
  val window=dialogWindow ?: activity?.window
  val decor=window?.decorView
  val controller=if(window!=null&&decor!=null) WindowInsetsControllerCompat(window,decor) else null
  val originalCutoutMode=window?.attributes?.layoutInDisplayCutoutMode
  if(window!=null&&controller!=null){
   if(isLandscape && android.os.Build.VERSION.SDK_INT>=28){
    window.attributes=window.attributes.apply {
     layoutInDisplayCutoutMode=if(android.os.Build.VERSION.SDK_INT>=30)
      android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
     else android.view.WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
    }
   }
   // The player Dialog has its own window: let its black surface extend behind
   // the camera cutout and hide the navigation/status bars in landscape.
   WindowCompat.setDecorFitsSystemWindows(window,!isLandscape)
   if(isLandscape){
    window.decorView.setBackgroundColor(android.graphics.Color.BLACK)
    controller.systemBarsBehavior=WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    controller.hide(WindowInsetsCompat.Type.systemBars())
   }else controller.show(WindowInsetsCompat.Type.systemBars())
  }
  onDispose{
   if(window!=null&&controller!=null){
    controller.show(WindowInsetsCompat.Type.systemBars())
    WindowCompat.setDecorFitsSystemWindows(window,true)
    if(originalCutoutMode!=null && android.os.Build.VERSION.SDK_INT>=28){
     window.attributes=window.attributes.apply { layoutInDisplayCutoutMode=originalCutoutMode }
    }
   }
  }
 }
 LaunchedEffect(player,active){if(active)player.play()else player.pause()}
 DisposableEffect(player,server){onDispose{player.release();server.close();m.fileId?.let(gateway::deleteTemporaryMedia)}}
 Box(Modifier.fillMaxSize()){
  AndroidView(
   factory={ctx->PlayerView(ctx).apply{
    this.player=player
    useController=true
    setControllerAutoShow(true)
    setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
    setResizeMode(resizeMode)
    keepScreenOn=true
   }},
   update={view->
    view.player=player
    view.setResizeMode(resizeMode)
    view.keepScreenOn=true
   },
   modifier=Modifier.fillMaxSize()
  )
  if(playerError!=null) {
   Column(Modifier.align(Alignment.Center).padding(24.dp),horizontalAlignment=Alignment.CenterHorizontally,verticalArrangement=Arrangement.spacedBy(12.dp)) {
    Text(playerError!!,color=Color.White)
    Button(onClick={playerError=null;player.seekTo(0);player.prepare();player.play()}) { Text("Retry video") }
   }
  }
  Row(Modifier.align(Alignment.TopStart).padding(8.dp),horizontalArrangement=Arrangement.spacedBy(6.dp),verticalAlignment=Alignment.CenterVertically){
   TextButton(onClick={
    TrackSelectionDialogBuilder(context,"Audio track",player,C.TRACK_TYPE_AUDIO)
     .setShowDisableOption(true).build().show()
   }){Text("Audio",color=Color.White)}
   TextButton(onClick={
    TrackSelectionDialogBuilder(context,"Video quality / track",player,C.TRACK_TYPE_VIDEO)
     .setAllowAdaptiveSelections(true).build().show()
   }){Text("Quality",color=Color.White)}
   Box{
    TextButton(onClick={speedMenu=true}){Text("${player.playbackParameters.speed}×",color=Color.White)}
    DropdownMenu(expanded=speedMenu,onDismissRequest={speedMenu=false}){
     speedOptions.forEach{speed->DropdownMenuItem(text={Text("${speed}×")},onClick={player.setPlaybackSpeed(speed);speedMenu=false})}
    }
   }
   TextButton(onClick={resizeMode=if(resizeMode==AspectRatioFrameLayout.RESIZE_MODE_FIT)AspectRatioFrameLayout.RESIZE_MODE_ZOOM else AspectRatioFrameLayout.RESIZE_MODE_FIT}){
    Text(if(resizeMode==AspectRatioFrameLayout.RESIZE_MODE_FIT)"Fit" else "Crop",color=Color.White)
   }
  }
 }
}


@Composable
fun FolderMediaViewerBridge(items:List<TelegramMessage>,initialPage:Int,gateway:NativeTdLibGateway,onShare:(TelegramMessage)->Unit,onDismiss:()->Unit){
 val scope= rememberCoroutineScope()
 FullscreenTelegramMediaViewer(items,initialPage,{id->scope.launch{gateway.downloadMedia(id)}},{},{},gateway,{}, { _ -> onDismiss() })
}
