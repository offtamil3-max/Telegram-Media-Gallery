package com.offtamil.telegrammediagallery

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.offtamil.telegrammediagallery.data.telegram.NativeTdLibGateway
import com.offtamil.telegrammediagallery.domain.model.TelegramMessage
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import coil.compose.AsyncImage

data class SavedTelegramMedia(val chatId:Long,val messageId:Long,val fileId:Int?,val thumbnailFileId:Int?,val mediaType:String,val title:String,val mimeType:String?,val dateUnix:Int,val size:Long){
 fun key()="$chatId:$messageId"
 fun json()=JSONObject().put("chatId",chatId).put("messageId",messageId).put("fileId",fileId?:JSONObject.NULL).put("thumbnailFileId",thumbnailFileId?:JSONObject.NULL).put("mediaType",mediaType).put("title",title).put("mimeType",mimeType?:JSONObject.NULL).put("dateUnix",dateUnix).put("size",size)
 fun toMessage(paths:Map<Int,String>)=TelegramMessage(id=messageId,chatId=chatId,dateUnix=dateUnix,mediaType=mediaType,preview=title,fileId=fileId,thumbnailFileId=thumbnailFileId,fileName=title,mimeType=mimeType,localPath=fileId?.let(paths::get),thumbnailPath=thumbnailFileId?.let(paths::get),fileSizeBytes=size)
 companion object{
  fun from(m:TelegramMessage)=SavedTelegramMedia(m.chatId,m.id,m.fileId,m.thumbnailFileId,m.mediaType,m.fileName?.takeIf{it.isNotBlank()}?:m.preview,m.mimeType,m.dateUnix,m.fileSizeBytes)
  fun parse(o:JSONObject)=SavedTelegramMedia(o.optLong("chatId"),o.optLong("messageId"),if(o.isNull("fileId"))null else o.optInt("fileId"),if(o.isNull("thumbnailFileId"))null else o.optInt("thumbnailFileId"),o.optString("mediaType"),o.optString("title"),o.optString("mimeType").takeIf{it.isNotBlank()},o.optInt("dateUnix"),o.optLong("size"))
 }
}
class TelegramFolderStore(context:Context, accountId:String = "primary"){
 private val prefs=context.getSharedPreferences("telegram_media_folders_$accountId",Context.MODE_PRIVATE)
 private fun read(k:String)=runCatching{JSONArray(prefs.getString(k,"[]"))}.getOrDefault(JSONArray())
 private fun write(k:String,a:JSONArray){prefs.edit().putString(k,a.toString()).apply()}
 fun folderNames():List<String>{val a=read("names");return (0 until a.length()).map{a.optString(it)}}
 fun createFolder(name:String){val n=name.trim();if(n.isBlank()||n=="Favourites")return;if(n !in folderNames())write("names",read("names").put(n));if(prefs.getString("folder:$n",null)==null)write("folder:$n",JSONArray())}
 private fun add(key:String,m:TelegramMessage){val item=SavedTelegramMedia.from(m);val a=read(key);if((0 until a.length()).none{SavedTelegramMedia.parse(a.getJSONObject(it)).key()==item.key()})a.put(item.json());write(key,a)}
 fun addToFolder(name:String,m:TelegramMessage){createFolder(name);add("folder:$name",m)}
 fun addFavourite(m:TelegramMessage)=add("favourites",m)
 private fun decode(a:JSONArray)=(0 until a.length()).mapNotNull{runCatching{SavedTelegramMedia.parse(a.getJSONObject(it))}.getOrNull()}
 fun favourites()=decode(read("favourites"))
 fun contents(name:String)=decode(read(if(name=="Favourites")"favourites" else "folder:$name"))
 fun clear(name:String)=write(if(name=="Favourites")"favourites" else "folder:$name",JSONArray())
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable fun TelegramFoldersScreen(
 store:TelegramFolderStore,
 gateway:NativeTdLibGateway,
 modifier:Modifier=Modifier,
 onCreateFolder:()->Unit,
 onShare:(TelegramMessage)->Unit,
 onOpenFile:(TelegramMessage)->Unit
){
 var selected by remember{mutableStateOf<String?>(null)}
 var revision by remember{mutableIntStateOf(0)}
 var openedMedia by remember{mutableStateOf<Long?>(null)}
 val screenScope= rememberCoroutineScope()
 var isRefreshing by remember{mutableStateOf(false)}
 val downloaded by gateway.downloadedFiles.collectAsState()
 val names=remember(revision){listOf("Favourites")+store.folderNames()}
 // Saved entries persist file IDs, not local paths. Re-request their preview
 // files whenever the opened folder changes; TDLib/cache deduplicates requests.
 LaunchedEffect(saved) {
  saved.mapNotNull { it.thumbnailFileId }.distinct().forEach(gateway::ensureThumbnail)
 }
 val currentName=selected
 val saved=remember(revision,currentName){currentName?.let(store::contents).orEmpty()}
 val messages=remember(saved,downloaded){saved.map{it.toMessage(downloaded)}}
 val visual=remember(messages){messages.filter{it.mediaType in listOf("Photo","Video","Animation","VideoNote")}}
 PullToRefreshBox(isRefreshing=isRefreshing,onRefresh={if(!isRefreshing)screenScope.launch{isRefreshing=true;try{revision++;gateway.refreshChats();delay(500)}finally{isRefreshing=false}}},modifier=modifier.fillMaxSize()){
 Column(Modifier.fillMaxSize().padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
  if(currentName==null){
   Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){Text("Folders",style=MaterialTheme.typography.headlineMedium);TextButton(onClick=onCreateFolder){Text("+ New folder")}}
   LazyColumn(verticalArrangement=Arrangement.spacedBy(8.dp)){items(names){n->val count=store.contents(n).size;Card(Modifier.fillMaxWidth().clickable{selected=n}){Row(Modifier.fillMaxWidth().padding(18.dp),horizontalArrangement=Arrangement.SpaceBetween){Text(n,style=MaterialTheme.typography.titleMedium);Text("$count items")}}}}
  }else{
   Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){
    TextButton(onClick={selected=null;openedMedia=null;revision++}){Text("‹ Folders")}
    TextButton(onClick={store.clear(currentName);revision++}){Text("Clear Folder")}
   }
   Text(currentName,style=MaterialTheme.typography.titleLarge)
   if(saved.isEmpty()) Text("This folder is empty.")
   else LazyVerticalGrid(columns=GridCells.Adaptive(112.dp),modifier=Modifier.weight(1f),contentPadding=PaddingValues(2.dp),horizontalArrangement=Arrangement.spacedBy(8.dp),verticalArrangement=Arrangement.spacedBy(8.dp)){
    gridItems(saved,key={it.key()}){item->
     val m=item.toMessage(downloaded)
     Card {
      Column {
       Box(Modifier.fillMaxWidth().height(112.dp).background(MaterialTheme.colorScheme.surfaceVariant).clickable{
        if(m.mediaType in listOf("Photo","Video","Animation","VideoNote")) openedMedia=m.id
        else { m.fileId?.let{id->screenScope.launch{gateway.downloadMedia(id)}};onOpenFile(m) }
       },contentAlignment=Alignment.Center){
        val path=m.thumbnailPath?:m.localPath
        if(path!=null) AsyncImage(File(path),item.title,Modifier.fillMaxSize(),contentScale=ContentScale.Crop)
        else Text(if(m.mediaType=="Video"||m.mediaType=="VideoNote")"▶" else item.mediaType)
       }
       Text(item.title,Modifier.padding(start=8.dp,end=8.dp,top=6.dp),maxLines=2,style=MaterialTheme.typography.bodyMedium)
       Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){
        Text(item.mediaType,Modifier.padding(start=8.dp,bottom=6.dp),style=MaterialTheme.typography.labelSmall)
        IconButton(onClick={onShare(m)}){Icon(Icons.Default.Share,"Share")}
       }
      }
     }
    }
   }
  }
 }
 }
 openedMedia?.let{id->
  val start=visual.indexOfFirst{it.id==id}.coerceAtLeast(0)
  com.offtamil.telegrammediagallery.presentation.telegram.FolderMediaViewerBridge(visual,start,gateway,onShare){openedMedia=null}
 }
}
