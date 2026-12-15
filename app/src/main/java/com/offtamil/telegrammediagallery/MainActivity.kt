package com.offtamil.telegrammediagallery

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.fragment.app.FragmentActivity
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import android.content.ContextWrapper
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.core.content.FileProvider
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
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
import java.util.concurrent.Executor

data class TelegramAccountEntry(val id:String,val label:String)

/** Keeps one TDLib client per account alive while the app-lock UI is shown/hidden. */
private object TelegramGatewayRegistry {
 private val gateways = mutableMapOf<String, NativeTdLibGateway>()
 @Synchronized fun get(accountId: String): NativeTdLibGateway =
  gateways.getOrPut(accountId) { NativeTdLibGateway() }
}

class MainActivity : FragmentActivity() {
 override fun onCreate(savedInstanceState: Bundle?) {
  super.onCreate(savedInstanceState)
  setContent { MaterialTheme { Surface(Modifier.fillMaxSize(), color=MaterialTheme.colorScheme.background) { AppPasswordGate() } } }
 }
}

@Composable private fun AppPasswordGate() {
 val context=LocalContext.current
 val lifecycleOwner=androidx.lifecycle.compose.LocalLifecycleOwner.current
 val prefs=remember { context.getSharedPreferences("app_security",Context.MODE_PRIVATE) }
 val configured=AppPasswordStore.isConfigured(prefs)
 val biometricEnabled=prefs.getBoolean(AppPasswordStore.BIOMETRIC_ENABLED,false)
 val biometricAvailable=BiometricManager.from(context).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK)==BiometricManager.BIOMETRIC_SUCCESS
 var unlocked by remember { mutableStateOf(!configured) }
 var credential by remember { mutableStateOf("") }
 var error by remember { mutableStateOf("") }
 var manualFallback by rememberSaveable { mutableStateOf(false) }
 var promptActive by remember { mutableStateOf(false) }
 var lifecycleAttempt by remember { mutableIntStateOf(0) }
 val type=AppPasswordStore.credentialType(prefs)

 LaunchedEffect(unlocked,biometricEnabled,biometricAvailable,manualFallback,lifecycleAttempt) {
  if(configured && !unlocked && biometricEnabled && biometricAvailable && !manualFallback && !promptActive) {
   promptActive=true
   showBiometricPrompt(context,"Unlock Telegram Media Gallery",{
    promptActive=false;unlocked=true;credential="";error=""
   },{
    promptActive=false;manualFallback=true;error=it
   })
  }
 }
 DisposableEffect(lifecycleOwner,configured,promptActive) {
  val observer=androidx.lifecycle.LifecycleEventObserver { _,event ->
   when(event) {
    androidx.lifecycle.Lifecycle.Event.ON_STOP -> {
     if(configured && !promptActive) {
      unlocked=false
      credential=""
      error=""
      manualFallback=false
     }
    }
    androidx.lifecycle.Lifecycle.Event.ON_START -> {
     if(configured && !unlocked) {
      manualFallback=false
      error=""
      lifecycleAttempt++
     }
    }
    else -> Unit
   }
  }
  lifecycleOwner.lifecycle.addObserver(observer)
  onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
 }
 if (!unlocked) {
  Column(Modifier.fillMaxSize().padding(24.dp),verticalArrangement=Arrangement.Center) {
   Text("Unlock Telegram Media Gallery",style=MaterialTheme.typography.headlineMedium)
   if(biometricEnabled && biometricAvailable && !manualFallback) {
    Text("Confirm with fingerprint or supported face unlock.",style=MaterialTheme.typography.bodyMedium)
    if(error.isNotBlank()) Text(error,color=MaterialTheme.colorScheme.error)
    OutlinedButton(onClick={manualFallback=true;error=""},modifier=Modifier.fillMaxWidth()) { Text("Use PIN / Password") }
   } else {
    CredentialEntry(type,credential,{credential=it;error=""}, "Password")
    if(error.isNotBlank()) Text(error,color=MaterialTheme.colorScheme.error)
    Button(onClick={if(AppPasswordStore.verify(prefs,credential)){unlocked=true;credential="";error="";manualFallback=false}else error="Incorrect credential"},modifier=Modifier.fillMaxWidth(),enabled=credential.isNotBlank()){Text("Unlock")}
    if(biometricEnabled && biometricAvailable) TextButton(onClick={manualFallback=false;error=""}) { Text("Try fingerprint again") }
   }
  }
 } else TelegramMediaGalleryApp()
}

private fun showBiometricPrompt(context: Context, title: String, onSuccess: () -> Unit, onError: (String) -> Unit) {
 val activity = generateSequence(context) { (it as? ContextWrapper)?.baseContext }.filterIsInstance<FragmentActivity>().firstOrNull()
 if (activity == null) { onError("Biometric authentication is unavailable in this screen."); return }
 val manager = BiometricManager.from(activity)
 val authenticators = BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL
 val availability = manager.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK)
 if (availability != BiometricManager.BIOMETRIC_SUCCESS) { onError("Set up fingerprint or supported face unlock in Android Settings first."); return }
 val prompt = BiometricPrompt(activity, ContextCompat.getMainExecutor(activity), object : BiometricPrompt.AuthenticationCallback() {
  override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) { onSuccess() }
  override fun onAuthenticationError(errorCode: Int, errString: CharSequence) { onError(errString.toString()) }
  // A non-matching fingerprint is not a terminal prompt error. Android keeps
  // the biometric sheet open so the user can retry without falling back to PIN.
  override fun onAuthenticationFailed() { }
 })
 val info = BiometricPrompt.PromptInfo.Builder()
  .setTitle(title)
  .setSubtitle("Use an enrolled fingerprint or supported face biometric")
  .setAllowedAuthenticators(authenticators)
  .build()
 prompt.authenticate(info)
}

@Composable private fun TelegramMediaGalleryApp() {
 val context=LocalContext.current
 val accountPrefs= remember { context.getSharedPreferences("telegram_accounts",Context.MODE_PRIVATE) }
 val accounts= remember {
  mutableStateListOf<TelegramAccountEntry>().apply {
   val saved=runCatching{JSONArray(accountPrefs.getString("accounts","[]"))}.getOrDefault(JSONArray())
   for(i in 0 until saved.length()) runCatching {
    saved.getJSONObject(i).let { item ->
     val entry = TelegramAccountEntry(item.getString("id"), item.getString("label"))
     // Legacy placeholder rows were created before phone/OTP authorization completed.
     // Keep real phone-number labels; discard generic unverified account placeholders.
     if (!entry.label.matches(Regex("(?i)^Telegram\\s+account\\s+\\d+$"))) add(entry)
    }
   }
   if(isEmpty()) add(TelegramAccountEntry("primary","Telegram account 1"))
   val cleaned = JSONArray()
   forEach { cleaned.put(JSONObject().put("id",it.id).put("label",it.label)) }
   if (cleaned.toString() != saved.toString()) accountPrefs.edit().putString("accounts", cleaned.toString()).apply()
  }
 }
 fun persistAccounts() {
  val array=JSONArray()
  accounts.forEach{array.put(JSONObject().put("id",it.id).put("label",it.label))}
  accountPrefs.edit().putString("accounts",array.toString()).apply()
 }
 var activeId by remember {
  mutableStateOf(
   accountPrefs.getString("active_account_id", accounts.first().id)
    ?.takeIf { savedId -> accounts.any { it.id == savedId } }
    ?: accounts.first().id
  )
 }
 LaunchedEffect(activeId) { accountPrefs.edit().putString("active_account_id", activeId).apply() }
 var pendingNewAccountId by rememberSaveable { mutableStateOf<String?>(null) }
 var pendingNewAccountPhone by rememberSaveable { mutableStateOf("") }
 val gateway=remember(activeId){TelegramGatewayRegistry.get(activeId)}
 val folders=remember(activeId){TelegramFolderStore(context,activeId)}
 val tdState by gateway.authorizationState.collectAsState()
 val chats by gateway.chats.collectAsState()
 val publicSearchResults by gateway.publicSearchResults.collectAsState()
 val messages by gateway.chatMessages.collectAsState()
 val downloadedFiles by gateway.downloadedFiles.collectAsState()
 val scope= rememberCoroutineScope()
 val missing=BuildConfig.TELEGRAM_API_ID<=0 || BuildConfig.TELEGRAM_API_HASH.isBlank()
 val auth=if(missing) TelegramAuthState.Error("Telegram API ID / API Hash are not configured in GitHub Actions secrets.") else tdState
 LaunchedEffect(pendingNewAccountId, auth) {
  val newId = pendingNewAccountId
  if (newId != null && pendingNewAccountPhone.isNotBlank() && auth == TelegramAuthState.Ready) {
   accounts.add(TelegramAccountEntry(newId, pendingNewAccountPhone))
   persistAccounts()
   pendingNewAccountId = null
   pendingNewAccountPhone = ""
  }
 }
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
 var switchCredential by remember { mutableStateOf("") }
 var showSetPassword by remember { mutableStateOf(false) }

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
    onSelect={id->if(id!=activeId){
     val p=context.getSharedPreferences("app_security",Context.MODE_PRIVATE)
     val biometric=p.getBoolean(AppPasswordStore.BIOMETRIC_ENABLED,false) &&
      BiometricManager.from(context).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK)==BiometricManager.BIOMETRIC_SUCCESS
     if(biometric) showBiometricPrompt(context,"Confirm account switch",{
      activeId=id;chat=null;switchTarget=null;switchCredential="";switchError=""
     },{message->switchTarget=id;switchPassword="";switchCredential="";switchError=message})
     else if(AppPasswordStore.isConfigured(p)){switchTarget=id;switchPassword="";switchCredential="";switchError=""}
     else{activeId=id;chat=null}
    }},
    onAdd={
     val id=UUID.randomUUID().toString()
     pendingNewAccountId=id
     pendingNewAccountPhone=""
     activeId=id
     tab=0
     chat=null
    },
    onConnect={tab=0;chat=null},onSetPassword={showSetPassword=true},onBiometricToggle={enabled,complete ->
     val prefs=context.getSharedPreferences("app_security",Context.MODE_PRIVATE)
     if(!enabled) { prefs.edit().putBoolean(AppPasswordStore.BIOMETRIC_ENABLED,false).apply(); complete(false) }
     else showBiometricPrompt(context,"Enable biometric app unlock",{prefs.edit().putBoolean(AppPasswordStore.BIOMETRIC_ENABLED,true).apply();complete(true)},{message->complete(false);Toast.makeText(context,message,Toast.LENGTH_LONG).show()})
    },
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
      gateway.setChatPinned(target.id, shouldPin) { success, message ->
        android.os.Handler(android.os.Looper.getMainLooper()).post {
         Toast.makeText(context, if(success) { if(shouldPin) "Chat pinned" else "Chat unpinned" } else "Pin update failed: ${message ?: "Unknown error"}", Toast.LENGTH_SHORT).show()
        }
       }
     }
    },
    downloadedFiles,
    searchScopeKey=activeId,
    modifier=Modifier.padding(padding),
    listState=chatsListState)
   else -> TelegramConnectionScreen(auth,
    {v->
     if (pendingNewAccountId == activeId) pendingNewAccountPhone = v.trim()
     val index=accounts.indexOfFirst{it.id==activeId}
     if(index>=0){accounts[index]=accounts[index].copy(label=v.trim());persistAccounts()}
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
 if(switchTarget!=null) AlertDialog(onDismissRequest={switchTarget=null;switchPassword="";switchCredential="";switchError=""},title={Text("Confirm Account Switch")},text={Column {
  Text("Verify your app lock to switch Telegram account.")
  CredentialEntry(AppPasswordStore.credentialType(context.getSharedPreferences("app_security",Context.MODE_PRIVATE)),switchCredential,{switchCredential=it;switchError=""})
  if(switchError.isNotBlank()) Text(switchError,color=MaterialTheme.colorScheme.error)
 }},confirmButton={Row(horizontalArrangement=Arrangement.spacedBy(8.dp),verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){
  TextButton(onClick={val p=context.getSharedPreferences("app_security",Context.MODE_PRIVATE);if(AppPasswordStore.verify(p,switchCredential)){activeId=switchTarget!!;chat=null;switchTarget=null;switchPassword="";switchCredential=""}else switchError="Incorrect app lock"}){Text("Verify & Switch")}
  if(context.getSharedPreferences("app_security",Context.MODE_PRIVATE).getBoolean(AppPasswordStore.BIOMETRIC_ENABLED,false)) TextButton(onClick={showBiometricPrompt(context,"Confirm account switch",{activeId=switchTarget!!;chat=null;switchTarget=null;switchCredential=""},{switchError=it})}){Text("Biometric")}
 }},dismissButton={TextButton(onClick={switchTarget=null;switchPassword="";switchCredential="";switchError=""}){Text("Cancel")}})
 if(showSetPassword) SetCredentialDialog(onDismiss={showSetPassword=false},onSave={credentialType,secret ->
  AppPasswordStore.set(context.getSharedPreferences("app_security",Context.MODE_PRIVATE),secret,credentialType)
  Toast.makeText(context,"App lock saved successfully",Toast.LENGTH_SHORT).show()
  showSetPassword=false
 })
}

@Composable private fun AccountSettingsScreen(
 accounts:List<TelegramAccountEntry>,activeId:String,onSelect:(String)->Unit,onAdd:()->Unit,onConnect:()->Unit,onSetPassword:()->Unit,onBiometricToggle:(Boolean,(Boolean)->Unit)->Unit,modifier:Modifier=Modifier
){
 val context=LocalContext.current
 val securityPrefs=context.getSharedPreferences("app_security",Context.MODE_PRIVATE)
 var securityExpanded by rememberSaveable { mutableStateOf(false) }
 var biometricEnabled by remember { mutableStateOf(securityPrefs.getBoolean(AppPasswordStore.BIOMETRIC_ENABLED,false)) }
 val biometricAvailable=BiometricManager.from(context).canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_WEAK)==BiometricManager.BIOMETRIC_SUCCESS
 Column(
  modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal=16.dp, vertical=12.dp),
  verticalArrangement=Arrangement.spacedBy(14.dp)
 ){
  Text("Settings",style=MaterialTheme.typography.headlineMedium)
  Card(Modifier.fillMaxWidth()) {
   Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
    Row(Modifier.fillMaxWidth().clickable { securityExpanded=!securityExpanded },horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=androidx.compose.ui.Alignment.CenterVertically) {
     Column(Modifier.weight(1f)) {
      Text("Security",style=MaterialTheme.typography.titleLarge)
      Text("App password, PIN, pattern and biometrics",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
     }
     Text(if(securityExpanded)"⌃" else "⌄",style=MaterialTheme.typography.headlineSmall,color=MaterialTheme.colorScheme.primary)
    }
    if(securityExpanded) {
     HorizontalDivider()
     OutlinedButton(onClick=onSetPassword,modifier=Modifier.fillMaxWidth()){Text("Set Password / PIN / Pattern")}
     Text("Choose a full password, 4/6/8-digit PIN or pattern. Biometrics can be enabled after setting an app lock.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
     Row(Modifier.fillMaxWidth(),verticalAlignment=androidx.compose.ui.Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween){
      Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(3.dp)){
       Text("Fingerprint / Face unlock",style=MaterialTheme.typography.titleSmall)
       Text(if(biometricAvailable)"Use your phone biometrics to unlock the app." else "Enroll a supported fingerprint or face lock in Android Settings.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
      }
      Switch(checked=biometricEnabled,onCheckedChange={enabled -> onBiometricToggle(enabled){biometricEnabled=it}},enabled=AppPasswordStore.isConfigured(securityPrefs)&&biometricAvailable)
     }
    }
   }
  }
  Card(Modifier.fillMaxWidth()) {
   Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
    Text("App updates",style=MaterialTheme.typography.titleLarge)
    Text("Check GitHub for a newer Clone build.",style=MaterialTheme.typography.bodyMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
    UpdateCheckerCard()
   }
  }
  Card(Modifier.fillMaxWidth()) {
   Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement=Arrangement.spacedBy(10.dp)) {
    Text("Telegram accounts",style=MaterialTheme.typography.titleLarge)
    Text("Each verified account keeps its own Telegram session, saved folders and favourites.",style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
    accounts.forEach { account ->
     Card(
      Modifier.fillMaxWidth().clickable { if(account.id!=activeId) onSelect(account.id) },
      colors=CardDefaults.cardColors(containerColor=if(account.id==activeId)MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainer)
     ) {
      Row(Modifier.fillMaxWidth().padding(14.dp),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=androidx.compose.ui.Alignment.CenterVertically) {
       Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(3.dp)) {
        Text(account.label,style=MaterialTheme.typography.titleMedium)
        Text(if(account.id==activeId)"Selected account" else "Tap to switch",style=MaterialTheme.typography.bodySmall)
       }
       if(account.id==activeId) Text("Active",color=MaterialTheme.colorScheme.primary,style=MaterialTheme.typography.labelLarge)
      }
     }
    }
    Button(onClick=onAdd,modifier=Modifier.fillMaxWidth()){Text("＋ Add Telegram account")}
   }
  }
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
