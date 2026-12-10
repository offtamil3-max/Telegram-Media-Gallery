package com.offtamil.telegrammediagallery

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.offtamil.telegrammediagallery.data.telegram.NativeTdLibGateway
import com.offtamil.telegrammediagallery.data.telegram.TdLibGatewayHolder
import com.offtamil.telegrammediagallery.data.telegram.TdLibParameters
import com.offtamil.telegrammediagallery.domain.model.TelegramAuthState
import com.offtamil.telegrammediagallery.domain.model.TelegramChat
import com.offtamil.telegrammediagallery.domain.model.TelegramMessage
import com.offtamil.telegrammediagallery.presentation.telegram.TelegramChatDetailsScreen
import com.offtamil.telegrammediagallery.presentation.telegram.TelegramChatsScreen
import com.offtamil.telegrammediagallery.presentation.telegram.TelegramConnectionScreen
import com.offtamil.telegrammediagallery.ui.components.GlassBackground
import com.offtamil.telegrammediagallery.ui.theme.GlassPalette
import com.offtamil.telegrammediagallery.ui.theme.TelegramMediaGalleryTheme
import java.io.File
import java.util.Locale
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        cacheDir.resolve("telegram-media-cache").mkdirs()
        setContent {
            TelegramMediaGalleryTheme {
                Surface(Modifier.fillMaxSize(), color = Color.Transparent) {
                    TelegramMediaGalleryApp()
                }
            }
        }
    }
}

@Composable
private fun TelegramMediaGalleryApp() {
    val context = LocalContext.current
    val gateway = remember { TdLibGatewayHolder.instance }
    val folders = remember { TelegramFolderStore(context.applicationContext) }
    val tdState by gateway.authorizationState.collectAsState()
    val authError by gateway.authError.collectAsState()
    val chats by gateway.chats.collectAsState()
    val messages by gateway.chatMessages.collectAsState()
    val scope = rememberCoroutineScope()
    val missing = BuildConfig.TELEGRAM_API_ID <= 0 || BuildConfig.TELEGRAM_API_HASH.isBlank()
    val auth = if (missing) {
        TelegramAuthState.Error("Telegram API ID / API Hash are not configured in GitHub Actions secrets.")
    } else {
        tdState
    }

    LaunchedEffect(missing) {
        if (!missing) {
            gateway.initialize(
                TdLibParameters(
                    apiId = BuildConfig.TELEGRAM_API_ID,
                    apiHash = BuildConfig.TELEGRAM_API_HASH,
                    databaseDirectory = context.getDir("tdlib", Context.MODE_PRIVATE).absolutePath,
                    filesDirectory = context.cacheDir.resolve("telegram-media-cache").absolutePath,
                    useFileDatabase = false,
                    systemLanguageCode = Locale.getDefault().toLanguageTag(),
                    deviceModel = Build.MODEL ?: "Android",
                    applicationVersion = BuildConfig.VERSION_NAME,
                ),
            )
        }
    }

    var tab by rememberSaveable { mutableIntStateOf(0) }
    var chat by remember { mutableStateOf<TelegramChat?>(null) }
    var pending by remember { mutableStateOf<TelegramMessage?>(null) }
    var folderDialog by remember { mutableStateOf(false) }
    var folderName by remember { mutableStateOf("") }
    var revision by remember { mutableIntStateOf(0) }

    BackHandler(enabled = chat != null || tab != 0 || pending != null || folderDialog) {
        when {
            folderDialog -> {
                folderDialog = false
                pending = null
                folderName = ""
            }
            pending != null -> pending = null
            chat != null -> chat = null
            tab != 0 -> tab = 0
        }
    }

    GlassBackground {
        Column(Modifier.fillMaxSize()) {
            Box(Modifier.weight(1f).fillMaxWidth()) {
                if (tab == 1) {
                    key(revision) {
                        TelegramFoldersScreen(
                            store = folders,
                            gateway = gateway,
                            modifier = Modifier.fillMaxSize(),
                            onCreateFolder = { folderDialog = true },
                            onShare = { media -> scope.launch { shareSavedMedia(context, gateway, media, true) } },
                            onOpenFile = { media -> scope.launch { shareSavedMedia(context, gateway, media, false) } },
                        )
                    }
                } else if (auth == TelegramAuthState.Ready && chat != null) {
                    TelegramChatDetailsScreen(
                        chatTitle = chat?.title.orEmpty(),
                        messages = messages,
                        onBack = { chat = null },
                        onLoadMore = { scope.launch { gateway.loadMoreMessages() } },
                        onDownloadMedia = { id -> scope.launch { gateway.downloadMedia(id) } },
                        onOpenFile = { media -> scope.launch { shareSavedMedia(context, gateway, media, false) } },
                        onLongPressMedia = { pending = it },
                        gateway = gateway,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else if (auth == TelegramAuthState.Ready) {
                    TelegramChatsScreen(
                        chats = chats,
                        onLoadMore = { scope.launch { gateway.loadMoreChats() } },
                        onChatClick = { c -> chat = c; scope.launch { gateway.openChat(c.id) } },
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    TelegramConnectionScreen(
                        authorizationState = auth,
                        onSubmitPhone = { v -> scope.launch { runCatching { gateway.setPhoneNumber(v) } } },
                        onSubmitCode = { v -> scope.launch { runCatching { gateway.checkAuthenticationCode(v) } } },
                        onSubmitPassword = { v -> scope.launch { runCatching { gateway.checkAuthenticationPassword(v) } } },
                        modifier = Modifier.fillMaxSize(),
                        errorMessage = authError,
                        onRetry = if (missing) null else { { scope.launch { gateway.retryInitialization() } } },
                    )
                }
            }

            GlassBottomBar(
                selectedTab = tab,
                onSelect = { index ->
                    tab = index
                    if (index != 0) chat = null
                },
            )
        }
    }

    if (pending != null && !folderDialog) {
        val media = pending!!
        AlertDialog(
            onDismissRequest = { pending = null },
            containerColor = Color(0xF2142A4A),
            titleContentColor = GlassPalette.TextPrimary,
            textContentColor = GlassPalette.TextSecondary,
            title = { Text("Media options") },
            text = { Text("Choose an action for this Telegram ${media.mediaType.lowercase()}.") },
            confirmButton = {
                TextButton(onClick = { folders.addFavourite(media); revision++; pending = null }) {
                    Text("Favourite", color = GlassPalette.SoftCyan)
                }
            },
            dismissButton = {
                TextButton(onClick = { folderDialog = true }) {
                    Text("Add to Folder", color = GlassPalette.TextPrimary)
                }
            },
        )
    }

    if (folderDialog) {
        val trimmedName = folderName.trim()
        val isReserved = trimmedName.equals("Favourites", ignoreCase = true)
        AlertDialog(
            onDismissRequest = { folderDialog = false; pending = null; folderName = "" },
            containerColor = Color(0xF2142A4A),
            titleContentColor = GlassPalette.TextPrimary,
            textContentColor = GlassPalette.TextSecondary,
            title = { Text(if (pending == null) "Create folder" else "Add to folder") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    folders.folderNames().forEach { name ->
                        TextButton(
                            onClick = {
                                pending?.let { folders.addToFolder(name, it) }
                                revision++
                                pending = null
                                folderDialog = false
                                folderName = ""
                            },
                        ) {
                            Text("Add to $name", color = GlassPalette.SoftCyan)
                        }
                    }
                    OutlinedTextField(
                        value = folderName,
                        onValueChange = { folderName = it },
                        label = { Text("New folder name") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = GlassPalette.TextPrimary,
                            unfocusedTextColor = GlassPalette.TextPrimary,
                            focusedBorderColor = GlassPalette.SoftCyan,
                            unfocusedBorderColor = GlassPalette.GlassBorder,
                            focusedLabelColor = GlassPalette.SoftCyan,
                            unfocusedLabelColor = GlassPalette.TextSecondary,
                            cursorColor = GlassPalette.SoftCyan,
                            focusedContainerColor = Color(0x14FFFFFF),
                            unfocusedContainerColor = Color(0x0FFFFFFF),
                        ),
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = trimmedName.isNotBlank() && !isReserved,
                    onClick = {
                        folders.createFolder(trimmedName)
                        pending?.let { folders.addToFolder(trimmedName, it) }
                        revision++
                        pending = null
                        folderDialog = false
                        folderName = ""
                    },
                ) {
                    Text(if (pending == null) "Create" else "Create & Add", color = if (trimmedName.isNotBlank() && !isReserved) GlassPalette.SoftCyan else GlassPalette.TextMuted)
                }
            },
            dismissButton = {
                TextButton(onClick = { folderDialog = false; pending = null; folderName = "" }) {
                    Text("Cancel", color = GlassPalette.TextPrimary)
                }
            },
        )
    }
}

@Composable
private fun GlassBottomBar(selectedTab: Int, onSelect: (Int) -> Unit) {
    val shape = RoundedCornerShape(28.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(shape)
                .background(Color(0x2E10284A))
                .border(1.dp, GlassPalette.GlassBorderStrong, shape)
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            GlassNavItem(
                modifier = Modifier.weight(1f),
                selected = selectedTab == 0,
                icon = { Icon(Icons.Default.Send, contentDescription = "Telegram", tint = GlassPalette.TextPrimary) },
                label = "Telegram",
                onClick = { onSelect(0) },
            )
            GlassNavItem(
                modifier = Modifier.weight(1f),
                selected = selectedTab == 1,
                icon = { Icon(Icons.Default.Folder, contentDescription = "Folder", tint = GlassPalette.TextPrimary) },
                label = "Folder",
                onClick = { onSelect(1) },
            )
        }
    }
}

@Composable
private fun GlassNavItem(
    modifier: Modifier = Modifier,
    selected: Boolean,
    icon: @Composable () -> Unit,
    label: String,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(20.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(if (selected) Color(0x3D2B8CFF) else Color.Transparent)
            .border(1.dp, if (selected) GlassPalette.GlassBorderStrong else Color.Transparent, shape)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) { icon() }
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) GlassPalette.TextPrimary else GlassPalette.TextSecondary,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}

private suspend fun shareSavedMedia(
    context: Context,
    gateway: NativeTdLibGateway,
    media: TelegramMessage,
    share: Boolean,
) {
    val resolved = if (media.chatId != 0L && media.id > 0L) {
        gateway.resolveMessage(media.chatId, media.id) ?: media
    } else {
        media
    }

    val existingLocal = resolved.localPath?.takeIf { File(it).exists() }
    val path = if (existingLocal != null) {
        existingLocal
    } else {
        val id = resolved.fileId
        if (id == null || id <= 0) {
            Toast.makeText(context, "This item has no downloadable file.", Toast.LENGTH_SHORT).show()
            return
        }
        Toast.makeText(context, "Preparing file…", Toast.LENGTH_SHORT).show()
        gateway.downloadMediaAndAwait(id)
    }

    if (path.isNullOrBlank()) {
        Toast.makeText(context, "Unable to download file. Please try again.", Toast.LENGTH_LONG).show()
        return
    }
    val file = File(path)
    if (!file.exists()) {
        Toast.makeText(context, "Downloaded file is not available.", Toast.LENGTH_SHORT).show()
        return
    }
    val uri = FileProvider.getUriForFile(context, BuildConfig.APPLICATION_ID + ".fileprovider", file)
    val mime = resolved.mimeType?.takeIf {
        it.isNotBlank() && it != "null" && it != "image/*"
    } ?: when (resolved.mediaType) {
        "Photo" -> "image/jpeg"
        "Video", "VideoNote" -> "video/*"
        "Audio", "VoiceNote" -> "audio/*"
        else -> "*/*"
    }
    val intent = if (share) {
        Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    } else {
        Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
    runCatching {
        context.startActivity(if (share) Intent.createChooser(intent, "Share Telegram media") else intent)
    }.onFailure {
        Toast.makeText(context, "No app can open this file.", Toast.LENGTH_SHORT).show()
    }
}
