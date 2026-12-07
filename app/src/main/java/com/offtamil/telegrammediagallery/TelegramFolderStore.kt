package com.offtamil.telegrammediagallery
import android.content.Context
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.offtamil.telegrammediagallery.domain.model.TelegramMessage
import org.json.JSONArray
import org.json.JSONObject

data class SavedTelegramMedia(val chatId:Long,val messageId:Long,val fileId:Int?,val thumbnailFileId:Int?,val mediaType:String,val title:String,val mimeType:String?,val dateUnix:Int,val size:Long){
 fun key()="$chatId:$messageId"
 fun json()=JSONObject().put("chatId",chatId).put("messageId",messageId).put("fileId",fileId?:JSONObject.NULL).put("thumbnailFileId",thumbnailFileId?:JSONObject.NULL).put("mediaType",mediaType).put("title",title).put("mimeType",mimeType?:JSONObject.NULL).put("dateUnix",dateUnix).put("size",size)
 companion object{
  fun from(m:TelegramMessage)=SavedTelegramMedia(m.chatId,m.id,m.fileId,m.thumbnailFileId,m.mediaType,m.fileName?.takeIf{it.isNotBlank()}?:m.preview,m.mimeType,m.dateUnix,m.fileSizeBytes)
  fun parse(o:JSONObject)=SavedTelegramMedia(o.optLong("chatId"),o.optLong("messageId"),if(o.isNull("fileId"))null else o.optInt("fileId"),if(o.isNull("thumbnailFileId"))null else o.optInt("thumbnailFileId"),o.optString("mediaType"),o.optString("title"),o.optString("mimeType").takeIf{it.isNotBlank()},o.optInt("dateUnix"),o.optLong("size"))
 }
}
class TelegramFolderStore(context:Context){
 private val prefs=context.getSharedPreferences("telegram_media_folders",Context.MODE_PRIVATE)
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
@Composable fun TelegramFoldersScreen(store:TelegramFolderStore,modifier:Modifier=Modifier,onCreateFolder:()->Unit){
 var selected by remember{mutableStateOf<String?>(null)};var revision by remember{mutableIntStateOf(0)}
 val names=remember(revision){listOf("Favourites")+store.folderNames()}
 Column(modifier.fillMaxSize().padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)){
  Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=Alignment.CenterVertically){Text("Folders",style=MaterialTheme.typography.headlineMedium);TextButton(onClick=onCreateFolder){Text("+ New folder")}}
  if(selected==null)LazyColumn(verticalArrangement=Arrangement.spacedBy(8.dp)){items(names){n->val count=store.contents(n).size;Card(Modifier.fillMaxWidth().clickable{selected=n}){Row(Modifier.fillMaxWidth().padding(18.dp),horizontalArrangement=Arrangement.SpaceBetween){Text(n,style=MaterialTheme.typography.titleMedium);Text("$count items")}}}}
  else{
   val n=selected!!
   Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){TextButton(onClick={selected=null;revision++}){Text("‹ Folders")};TextButton(onClick={store.clear(n);revision++}){Text("Clear Folder")}}
   Text(n,style=MaterialTheme.typography.titleLarge)
   val list=remember(revision,n){store.contents(n)}
   if(list.isEmpty())Text("This folder is empty.") else LazyColumn(verticalArrangement=Arrangement.spacedBy(8.dp)){items(list, key = { it.key() }){m->Card(Modifier.fillMaxWidth()){Column(Modifier.padding(14.dp)){Text(m.title,style=MaterialTheme.typography.titleMedium);Text("${m.mediaType} • Telegram message ${m.messageId}",style=MaterialTheme.typography.bodySmall)}}}}
  }
 }
}
