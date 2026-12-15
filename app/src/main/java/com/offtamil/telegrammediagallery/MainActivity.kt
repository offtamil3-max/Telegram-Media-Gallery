package com.offtamil.telegrammediagallery

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.core.content.FileProvider
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.offtamil.telegrammediagallery.data.telegram.NativeTdLibGateway
import com.offtamil.telegrammediagallery.data.telegram.TdLibParameters
import com.offtamil.telegrammediagallery.domain.model.TelegramAuthState
import com.offtamil.telegrammediagallery.domain.model.TelegramChat
import com.offtamil.telegrammediagallery.domain.model.TelegramMessage
import com.offtamil.telegrammediagallery.presentation.telegram.TelegramConnectionScreen
import com.offtamil.telegrammediagallery.presentation.telegram.TelegramChatsScreen
import com.offtamil.telegrammediagallery.presentation.telegram.TelegramChatDetailsScreen
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.distinctUntilChanged
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class TelegramAccountEntry(val id:String,val label:String)

class MainActivity : ComponentActivity() {
 override fun onCreate(savedInstanceState: Bundle?) {
  super.onCreate(savedInstanceState)
  setContent { MaterialTheme { Surface(Modifier.fillMaxSize(), color=MaterialTheme.colorScheme.background) { AppPasswordGate() } } }
 }
}

@Composable private fun AppPasswordGate() {
 val context=LocalContext.current
 val prefs=remember { context.getSharedPreferences("app_security",Context.MODE_PRIVATE) }
 var unlocked by remember { mutableStateOf(!AppPasswordStore.isConfigured(prefs)) }
 var password by remember { mutableStateOf("") }
 var error by remember { mutableStateOf("") }
 if (!unlocked) {
  Column(Modifier.fillMaxSize().padding(24.dp),verticalArrangement=Arrangement.Center) {
   Text("Enter Password",style=MaterialTheme.typography.headlineMedium)
   OutlinedTextField(value=password,onValueChange={password=it;error=""},label={Text("Password")},singleLine=true,visualTransformation=PasswordVisualTransformation(),keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Password),modifier=Modifier.fillMaxWidth())
   if(error.isNotBlank()) Text(error,color=MaterialTheme.colorScheme.error)
   Button(onClick={if(AppPasswordStore.verify(prefs,password)){unlocked=true;password=""}else error="Incorrect password"},modifier=Modifier.fillMaxWidth()){Text("Unlock")}
  }
 } else TelegramMediaGalleryApp()
}

@Composable private fun TelegramMediaGalleryApp() {
 val context=LocalContext.current
 val accountPrefs= remember { context.getSharedPreferences("telegram_accounts",Context.MODE_PRIVATE) }
 val accounts= remember {
  mutableStateListOf<TelegramAccountEntry>().apply {
   val saved=runCatching{JSONArray(accountPrefs.getString("accounts","[]"))}.getOrDefault(JSONArray())
   for(i in 0 until saved.length()) runCatching { saved.getJSONObject(i).let{add(TelegramAccountEntry(it.getString("id"),it.getString("label")))} }
   if(isEmpty()) add(TelegramAccountEntry("primary","Telegram account 1"))
  }
 }
 fun persistAccounts() {
  val array=JSONArray()
  accounts.forEach{array.put(JSONObject().put("id",it.id).put("label",it.label))}
  accountPrefs.edit().putString("accounts",array.toString()).apply()
 }
 var activeId by rememberSaveable { mutableStateOf(accounts.first().id) }
 val gateways= remember { mutableStateMapOf<String,NativeTdLibGateway>() }
 val gateway=remember(activeId){gateways.getOrPut(activeId){NativeTdLibGateway()}}
 val folders=remember(activeId){TelegramFolderStore(context,activeId)}
 val tdState by gateway.authorizationState.collectAsState()
 val chats by gateway.chats.collectAsState()
 val publicSearchResults by gateway.publicSearchResults.collectAsState()
 val messages by gateway.chatMessages.collectAsState()
 val downloadedFiles by gateway.downloadedFiles.collectAsState()
 val scope= rememberCoroutineScope()
 val missing=BuildConfig.TELEGRAM_API_ID<=0 || BuildConfig.TELEGRAM_API_HASH.isBlank()
 val auth=if(missing) TelegramAuthState.Error("Telegram API ID / API Hash are not configured in GitHub Actions secrets.") else tdState
 LaunchedEffect(activeId,missing) { if(!missing) gateway.initialize(TdLibParameters(
  apiId=BuildConfig.TELEGRAM_API_ID, apiHash=BuildConfig.TELEGRAM_API_HASH,
  databaseDirectory=context.getDir("tdlib_$activeId",Context.MODE_PRIVATE).absolutePath,
  filesDirectory=context.getDir("telegram_media_$activeId",Context.MODE_PRIVATE).absolutePath, useFileDatabase=true,
  systemLanguageCode=java.util.Locale.getDefault().toLanguageTag(), deviceModel=android.os.Build.MODEL ?: "Android",
  applicationVersion=BuildConfig.VERSION_NAME
 )) }
 var tab by rememberSaveable { mutableIntStateOf(0) }
 // Keep scroll state above conditional screens so Back restores the previous position.
 val chatsListState = rememberLazyListState()
 val chatMediaGridState = rememberLazyGridState()
 val chatFilesListState = rememberLazyListState()
 var chat by remember { mutableStateOf<TelegramChat?>(null) }
 val navigationPrefs = remember(activeId) { context.getSharedPreferences("telegram_chat_navigation_$activeId", Context.MODE_PRIVATE) }
 var pending by remember { mutableStateOf<TelegramMessage?>(null) }
 var folderDialog by remember { mutableStateOf(false) }
 var folderName by remember { mutableStateOf("") }
 var revision by remember { mutableIntStateOf(0) }
 var switchTarget by remember { mutableStateOf<String?>(null) }
 var switchPassword by remember { mutableStateOf("") }
 var switchError by remember { mutableStateOf("") }
 var showSetPassword by remember { mutableStateOf(false) }
 var showAccountActions by remember { mutableStateOf(false) }
 var newPassword by remember { mutableStateOf("") }
 var confirmPassword by remember { mutableStateOf("") }
 var passwordMessage by remember { mutableStateOf("") }
 LaunchedEffect(chat?.id, activeId) {
  val chatId = chat?.id ?: return@LaunchedEffect
  // Wait until TDLib has opened this chat before restoring its saved position.
  withTimeoutOrNull(12_000) {
   snapshotFlow { gateway.activeChatId.value to messages.size }
    .first { it.first == chatId && it.second > 0 }
  }
  val gridIndex = navigationPrefs.getInt("grid_${chatId}_index", 0)
  val gridOffset = navigationPrefs.getInt("grid_${chatId}_offset", 0)
  val filesIndex = navigationPrefs.getInt("files_${chatId}_index", 0)
  val filesOffset = navigationPrefs.getInt("files_${chatId}_offset", 0)
  chatMediaGridState.scrollToItem(gridIndex, gridOffset)
  chatFilesListState.scrollToItem(filesIndex, filesOffset)
  kotlinx.coroutines.coroutineScope {
   launch {
    snapshotFlow { chatMediaGridState.firstVisibleItemIndex to chatMediaGridState.firstVisibleItemScrollOffset }
     .distinctUntilChanged().collect { (index, offset) ->
      navigationPrefs.edit().putInt("grid_${chatId}_index", index).putInt("grid_${chatId}_offset", offset).apply()
     }
   }
   launch {
    snapshotFlow { chatFilesListState.firstVisibleItemIndex to chatFilesListState.firstVisibleItemScrollOffset }
     .distinctUntilChanged().collect { (index, offset) ->
      navigationPrefs.edit().putInt("files_${chatId}_index", index).putInt("files_${chatId}_offset", offset).apply()
     }
   }
  }
 }
 BackHandler(enabled = chat != null || tab != 0 || pending != null || folderDialog) {
  when {
   folderDialog -> { folderDialog=false; folderName="" }
   pending != null -> pending=null
   chat != null -> {
    // Android system Back intentionally starts the next visit at the top.
    val leavingChatId = chat?.id
    if (leavingChatId != null) navigationPrefs.edit()
     .remove("grid_${leavingChatId}_index").remove("grid_${leavingChatId}_offset")
     .remove("files_${leavingChatId}_index").remove("files_${leavingChatId}_offset").apply()
    chat=null
    scope.launch { chatMediaGridState.scrollToItem(0); chatFilesListState.scrollToItem(0) }
   }
   tab != 0 -> tab=0
  }
 }
 Scaffold(bottomBar={ NavigationBar {
  NavigationBarItem(selected=tab==0,onClick={tab=0;chat=null},icon={Icon(Icons.Default.Send,"Telegram")},label={Text("Telegram")})
  NavigationBarItem(selected=tab==1,onClick={tab=1;chat=null},icon={Icon(Icons.Default.Folder,"Folder")},label={Text("Folder")})
  NavigationBarItem(selected=tab==2,onClick={tab=2;chat=null},icon={Icon(Icons.Default.Settings,"Settings")},label={Text("Settings")})
 }}) { padding ->
  when {
   tab==2 -> AccountSettingsScreen(accounts,activeId,
    onSelect={id->if(id!=activeId){val p=context.getSharedPreferences("app_security",Context.MODE_PRIVATE);if(AppPasswordStore.isConfigured(p)){switchTarget=id;switchPassword="";switchError=""}else{activeId=id;chat=null}}},
    onAdd={
     val id=UUID.randomUUID().toString()
     accounts.add(TelegramAccountEntry(id,"Telegram account ${accounts.size+1}"))
     persistAccounts()
     activeId=id
     chat=null
    },
    onConnect={tab=0;chat=null},onSetPassword={showSetPassword=true},onShowAccountActions={showAccountActions=true},
    modifier=Modifier.padding(padding))
   tab==1 -> key(activeId,revision) { TelegramFoldersScreen(store=folders,gateway=gateway,modifier=Modifier.padding(padding),onCreateFolder={folderDialog=true},onShare={media->scope.launch{shareSavedMedia(context,gateway,media,true)}},onOpenFile={media->scope.launch{shareSavedMedia(context,gateway,media,false)}}) }
   auth==TelegramAuthState.Ready && chat!=null -> TelegramChatDetailsScreen(
    chatTitle=chat?.title.orEmpty(),messages=messages,onBack={chat=null},
    onLoadMore={scope.launch{gateway.loadMoreMessages()}},
    onDownloadMedia={id->scope.launch{gateway.downloadMedia(id)}},
    onLongPressMedia={pending=it},
    onAddToFavourite={media->folders.addFavourite(media);revision++;Toast.makeText(context,"Added to Favourites",Toast.LENGTH_SHORT).show()},
    onAddToFolder={media->pending=media;folderDialog=true},
    gateway=gateway,gridState=chatMediaGridState,listState=chatFilesListState,modifier=Modifier.padding(padding))
   auth==TelegramAuthState.Ready -> TelegramChatsScreen(chats,
    publicSearchResults,
    {query -> gateway.searchPublicChats(query)},
    {item -> gateway.joinPublicChat(item.id) { joined -> scope.launch { gateway.openChat(joined.id); chat = joined } }},
    {scope.launch{gateway.loadMoreChats()}},
    {c->scope.launch{gateway.openChat(c.id);chat=c}},
    {scope.launch{gateway.refreshChats()}},
    {target, shouldPin ->
     if (shouldPin && chats.count { it.isPinned } >= 10) {
      Toast.makeText(context, "You can pin up to 10 chats.", Toast.LENGTH_SHORT).show()
     } else {
      gateway.setChatPinned(target.id, shouldPin)
     }
    },
    downloadedFiles,
    Modifier.padding(padding),
    listState=chatsListState)
   else -> TelegramConnectionScreen(auth,
    {v->
     val index=accounts.indexOfFirst{it.id==activeId}
     if(index>=0){accounts[index]=accounts[index].copy(label=v);persistAccounts()}
     scope.launch{runCatching{gateway.setPhoneNumber(v)}}
    },
    {v->scope.launch{runCatching{gateway.checkAuthenticationCode(v)}}},
    {v->scope.launch{runCatching{gateway.checkAuthenticationPassword(v)}}},
    { gateway.retryInitialization() },
    Modifier.padding(padding))
  }
 }
 pending?.let { media ->
  AlertDialog(onDismissRequest={pending=null},title={Text("Media options")},text={Text("Choose an action for this Telegram ${media.mediaType.lowercase()}.")},
   confirmButton={TextButton(onClick={folders.addFavourite(media);revision++;pending=null}){Text("Favourite")}},
   dismissButton={TextButton(onClick={folderDialog=true}){Text("Add to Folder")}})
 }
 if(folderDialog) AlertDialog(onDismissRequest={folderDialog=false;folderName=""},title={Text(if(pending==null)"Create folder" else "Add to folder")},
  text={Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
   folders.folderNames().forEach { name->TextButton(onClick={pending?.let{folders.addToFolder(name,it)};revision++;pending=null;folderDialog=false}){Text("Add to $name")} }
   OutlinedTextField(value=folderName,onValueChange={folderName=it},label={Text("New folder name")},singleLine=true)
  }},
  confirmButton={TextButton(enabled=folderName.isNotBlank(),onClick={folders.createFolder(folderName.trim());pending?.let{folders.addToFolder(folderName.trim(),it)};revision++;pending=null;folderDialog=false;folderName=""}){Text("Create & Add")}},
  dismissButton={TextButton(onClick={folderDialog=false;pending=null;folderName=""}){Text("Cancel")}})
 if(switchTarget!=null) AlertDialog(onDismissRequest={switchTarget=null;switchPassword="";switchError=""},title={Text("Confirm Account Switch")},text={Column {
  Text("Enter your app password to switch Telegram account.")
  OutlinedTextField(value=switchPassword,onValueChange={switchPassword=it;switchError=""},label={Text("Password")},singleLine=true,visualTransformation=PasswordVisualTransformation(),keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Password))
  if(switchError.isNotBlank()) Text(switchError,color=MaterialTheme.colorScheme.error)
 }},confirmButton={TextButton(onClick={val p=context.getSharedPreferences("app_security",Context.MODE_PRIVATE);if(AppPasswordStore.verify(p,switchPassword)){activeId=switchTarget!!;chat=null;switchTarget=null;switchPassword=""}else switchError="Incorrect password"}){Text("Verify & Switch")}},dismissButton={TextButton(onClick={switchTarget=null;switchPassword="";switchError=""}){Text("Cancel")}})
 if(showAccountActions) AlertDialog(
  onDismissRequest={showAccountActions=false},
  title={Text("Telegram accounts")},
  text={Text("Choose whether to add another Telegram account or open the currently selected account.")},
  confirmButton={TextButton(onClick={showAccountActions=false;val id=UUID.randomUUID().toString();accounts.add(TelegramAccountEntry(id,"Telegram account ${accounts.size+1}"));persistAccounts();activeId=id;chat=null}){Text("＋ Add account")}},
  dismissButton={TextButton(onClick={showAccountActions=false;tab=0;chat=null}){Text("Open selected account")}}
 )
 if(showSetPassword) AlertDialog(onDismissRequest={showSetPassword=false;newPassword="";confirmPassword=""},title={Text("Set Password")},text={Column {
  OutlinedTextField(value=newPassword,onValueChange={newPassword=it;passwordMessage=""},label={Text("New password")},singleLine=true,visualTransformation=PasswordVisualTransformation(),keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Password))
  OutlinedTextField(value=confirmPassword,onValueChange={confirmPassword=it;passwordMessage=""},label={Text("Confirm password")},singleLine=true,visualTransformation=PasswordVisualTransformation(),keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Password))
  if(passwordMessage.isNotBlank()) Text(passwordMessage,color=MaterialTheme.colorScheme.error)
 }},confirmButton={TextButton(onClick={when {newPassword.length<4->passwordMessage="Password must be at least 4 characters";newPassword!=confirmPassword->passwordMessage="Passwords do not match";else->{AppPasswordStore.set(context.getSharedPreferences("app_security",Context.MODE_PRIVATE),newPassword);Toast.makeText(context,"Password set successfully",Toast.LENGTH_SHORT).show();showSetPassword=false;newPassword="";confirmPassword=""}}}){Text("Set Password")}},dismissButton={TextButton(onClick={showSetPassword=false;newPassword="";confirmPassword=""}){Text("Cancel")}})
}

@Composable private fun AccountSettingsScreen(
 accounts:List<TelegramAccountEntry>,activeId:String,onSelect:(String)->Unit,onAdd:()->Unit,onConnect:()->Unit,onSetPassword:()->Unit,onShowAccountActions:()->Unit,modifier:Modifier=Modifier
){
 Column(modifier.fillMaxSize().padding(16.dp),verticalArrangement=Arrangement.spacedBy(14.dp)){
  Text("Settings",style=MaterialTheme.typography.headlineMedium)
  Text("Security",style=MaterialTheme.typography.titleMedium)
  OutlinedButton(onClick=onSetPassword,modifier=Modifier.fillMaxWidth()){Text("Set Password")}
  Text("App password is required to open the app and switch accounts.",style=MaterialTheme.typography.bodySmall)
  UpdateCheckerCard()
  Text("Account switch",style=MaterialTheme.typography.titleMedium)
  Text("Each account uses its own Telegram session, saved folders and favourites.",style=MaterialTheme.typography.bodyMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
  LazyColumn(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(8.dp)){
   items(accounts,key={it.id}){account->
    Card(Modifier.fillMaxWidth().clickable{onSelect(account.id)},colors=CardDefaults.cardColors(containerColor=if(account.id==activeId)MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainer)){
     Row(Modifier.fillMaxWidth().padding(16.dp),horizontalArrangement=Arrangement.SpaceBetween){
      Column(Modifier.weight(1f)){Text(account.label,style=MaterialTheme.typography.titleMedium);Text(if(account.id==activeId)"Selected account" else "Tap to switch",style=MaterialTheme.typography.bodySmall)}
      if(account.id==activeId)Text("Active",color=MaterialTheme.colorScheme.primary)
     }
    }
   }
  }
  Button(onClick=onShowAccountActions,modifier=Modifier.fillMaxWidth()){Text("Manage / Add Telegram account") }
 }
}

private suspend fun shareSavedMedia(context: Context, gateway: NativeTdLibGateway, media: TelegramMessage, share: Boolean) {
 val id=media.fileId
 if(id==null||id<=0){Toast.makeText(context,"This item has no downloadable file.",Toast.LENGTH_SHORT).show();return}
 gateway.downloadMedia(id)
 val path=withTimeoutOrNull(120_000){gateway.downloadedFiles.first{it.containsKey(id)}[id]}
 if(path.isNullOrBlank()){Toast.makeText(context,"File is still downloading. Please try again.",Toast.LENGTH_LONG).show();return}
 val file=File(path)
 if(!file.exists()){Toast.makeText(context,"Downloaded file is not available.",Toast.LENGTH_SHORT).show();return}
 val uri=FileProvider.getUriForFile(context,BuildConfig.APPLICATION_ID+".fileprovider",file)
 val mime=media.mimeType?.takeIf{it.isNotBlank()&&it!="image/*"}?:when(media.mediaType){"Photo"->"image/jpeg";"Video","VideoNote"->"video/*";"Audio","VoiceNote"->"audio/*";else->"*/*"}
 val intent=if(share)Intent(Intent.ACTION_SEND).apply{type=mime;putExtra(Intent.EXTRA_STREAM,uri);addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)}else Intent(Intent.ACTION_VIEW).apply{setDataAndType(uri,mime);addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)}
 runCatching{context.startActivity(if(share)Intent.createChooser(intent,"Share Telegram media")else intent)}.onFailure{Toast.makeText(context,"No app can open this file.",Toast.LENGTH_SHORT).show()}
}
