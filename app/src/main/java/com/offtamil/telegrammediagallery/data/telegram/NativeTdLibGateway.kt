package com.offtamil.telegrammediagallery.data.telegram

import android.os.Build
import com.offtamil.telegrammediagallery.domain.model.TelegramAuthState
import com.offtamil.telegrammediagallery.domain.model.TelegramChat
import com.offtamil.telegrammediagallery.domain.model.TelegramMessage
import org.drinkless.tdlib.Client
import org.drinkless.tdlib.TdApi
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * TDLib Java/JNI implementation. TDLib callbacks arrive on its receiver thread;
 * the StateFlow safely publishes authorization changes to the Compose UI.
 */
class NativeTdLibGateway : TdLibGateway {
    private val mutableAuthorizationState =
        MutableStateFlow<TelegramAuthState>(TelegramAuthState.EngineNotConfigured)

    override val authorizationState: StateFlow<TelegramAuthState> =
        mutableAuthorizationState

    private val mutableChats = MutableStateFlow<List<TelegramChat>>(emptyList())
    override val chats: StateFlow<List<TelegramChat>> = mutableChats
    private val mutableChatMessages = MutableStateFlow<List<TelegramMessage>>(emptyList())
    override val chatMessages: StateFlow<List<TelegramMessage>> = mutableChatMessages
    private val mutableActiveChatId = MutableStateFlow<Long?>(null)
    override val activeChatId: StateFlow<Long?> = mutableActiveChatId
    private val mutableDownloadedFiles = MutableStateFlow<Map<Int, String>>(emptyMap())
    override val downloadedFiles: StateFlow<Map<Int, String>> = mutableDownloadedFiles
    @Volatile private var oldestLoadedMessageId: Long = 0L
    private val chatCache = java.util.concurrent.ConcurrentHashMap<Long, TdApi.Chat>()
    private val requestedMediaFiles = java.util.concurrent.ConcurrentHashMap.newKeySet<Int>()
    private val mediaRangeLock = Any()
    private val fileProgressLock = Object()
    private val latestTdFiles = java.util.concurrent.ConcurrentHashMap<Int, TdApi.File>()
    @Volatile private var initialChatLoadRequested = false

    @Volatile
    private var client: Client? = null

    @Volatile
    private var parameters: TdLibParameters? = null

    override suspend fun initialize(parameters: TdLibParameters) {
        if (client != null) return
        this.parameters = parameters
        mutableAuthorizationState.value = TelegramAuthState.WaitingForTdLibParameters
        try {
            client = Client.create(
                { update ->
                    when (update) {
                        is TdApi.UpdateAuthorizationState -> handleAuthorizationState(update.authorizationState)
                        is TdApi.UpdateNewChat -> upsertChat(update.chat)
                        is TdApi.UpdateNewMessage -> appendMessage(update.message)
                        is TdApi.UpdateFile -> publishDownloadedFile(update.file)
                        is TdApi.UpdateChatTitle -> updateChat(update.chatId) { it.title = update.title }
                        is TdApi.UpdateChatLastMessage -> {
                            updateChat(update.chatId) { it.lastMessage = update.lastMessage }
                            updatePositions(update.chatId, update.positions)
                        }
                        is TdApi.UpdateChatPosition -> updateSinglePosition(update.chatId, update.position)
                        is TdApi.UpdateChatReadInbox -> updateChat(update.chatId) { it.unreadCount = update.unreadCount }
                    }
                },
                { error ->
                    mutableAuthorizationState.value =
                        TelegramAuthState.Error(error.message ?: "TDLib callback error")
                },
                { error ->
                    mutableAuthorizationState.value =
                        TelegramAuthState.Error(error.message ?: "TDLib request error")
                },
            )
        } catch (error: Throwable) {
            mutableAuthorizationState.value =
                TelegramAuthState.Error(error.message ?: "Unable to start TDLib")
        }
    }

    private fun handleAuthorizationState(state: TdApi.AuthorizationState) {
        when (state) {
            is TdApi.AuthorizationStateWaitTdlibParameters -> configureTdLib()
            is TdApi.AuthorizationStateWaitPhoneNumber ->
                mutableAuthorizationState.value = TelegramAuthState.WaitingForPhoneNumber
            is TdApi.AuthorizationStateWaitEmailAddress ->
                mutableAuthorizationState.value = TelegramAuthState.WaitingForEmailAddress
            is TdApi.AuthorizationStateWaitEmailCode ->
                mutableAuthorizationState.value = TelegramAuthState.WaitingForEmailCode
            is TdApi.AuthorizationStateWaitCode ->
                mutableAuthorizationState.value = TelegramAuthState.WaitingForCode
            is TdApi.AuthorizationStateWaitRegistration ->
                mutableAuthorizationState.value = TelegramAuthState.WaitingForRegistration
            is TdApi.AuthorizationStateWaitPassword ->
                mutableAuthorizationState.value =
                    TelegramAuthState.WaitingForPassword(state.passwordHint)
            is TdApi.AuthorizationStateReady -> {
                mutableAuthorizationState.value = TelegramAuthState.Ready
                if (!initialChatLoadRequested) {
                    initialChatLoadRequested = true
                    send(TdApi.LoadChats(TdApi.ChatListMain(), 100))
                }
            }
            is TdApi.AuthorizationStateLoggingOut ->
                mutableAuthorizationState.value = TelegramAuthState.LoggingOut
            is TdApi.AuthorizationStateClosing ->
                mutableAuthorizationState.value = TelegramAuthState.Closing
            is TdApi.AuthorizationStateClosed ->
                mutableAuthorizationState.value = TelegramAuthState.Closed
            else ->
                mutableAuthorizationState.value =
                    TelegramAuthState.Error("Unsupported Telegram authorization state")
        }
    }

    private fun configureTdLib() {
        val p = parameters ?: return
        val request = TdApi.SetTdlibParameters(
            false,
            p.databaseDirectory,
            p.filesDirectory,
            ByteArray(0),
            p.useFileDatabase,
            true,
            p.useMessageDatabase,
            p.useSecretChats,
            p.apiId,
            p.apiHash,
            p.systemLanguageCode.ifBlank { Locale.getDefault().toLanguageTag() },
            p.deviceModel.ifBlank { Build.MODEL ?: "Android" },
            Build.VERSION.RELEASE ?: "",
            p.applicationVersion,
        )
        send(request)
    }



    override suspend fun openChat(chatId: Long, limit: Int) {
        mutableActiveChatId.value = chatId
        mutableChatMessages.value = emptyList()
        oldestLoadedMessageId = 0L
        requestChatHistory(chatId, 0L, limit)
    }

    override suspend fun loadMoreMessages(limit: Int) {
        val chatId = mutableActiveChatId.value ?: return
        if (oldestLoadedMessageId == 0L) return
        requestChatHistory(chatId, oldestLoadedMessageId, limit)
    }

    private fun requestChatHistory(chatId: Long, fromMessageId: Long, limit: Int) {
        send(TdApi.GetChatHistory(chatId, fromMessageId, 0, limit.coerceIn(1, 100), false)) { result ->
            if (result is TdApi.Messages) {
                val mapped = result.messages.map { message -> toTelegramMessage(message) }
                if (mapped.isNotEmpty()) {
                    val existing = mutableChatMessages.value.associateBy { it.id }
                    val combined = (existing.values + mapped).distinctBy { it.id }
                        .map(::restoreCachedFilePaths)
                        .sortedByDescending { it.dateUnix }
                    mutableChatMessages.value = combined
                    // Fetch small Telegram thumbnails in the background so the
                    // gallery grid fills itself without requiring a tap.
                    combined.forEach { it.thumbnailFileId?.let(::downloadThumbnail) }
                    oldestLoadedMessageId = combined.minOfOrNull { it.id } ?: 0L
                }
            }
        }
    }

    private fun appendMessage(message: TdApi.Message) {
        if (message.chatId != mutableActiveChatId.value) return
        val mapped = restoreCachedFilePaths(toTelegramMessage(message))
        mutableChatMessages.value = (listOf(mapped) + mutableChatMessages.value)
            .distinctBy { it.id }
            .sortedByDescending { it.dateUnix }
        mapped.thumbnailFileId?.let(::downloadThumbnail)
    }

    private fun toTelegramMessage(message: TdApi.Message): TelegramMessage {
        val content = message.content
        var fullFileId: Int? = null
        var thumbnailFileId: Int? = null
        var mimeType: String? = null
        var fileName: String? = null
        var fileSizeBytes = 0L
        val type = when (content) {
            is TdApi.MessagePhoto -> {
                val sizes = content.photo.sizes
                fullFileId = sizes.maxByOrNull { it.width.toLong() * it.height }?.photo?.id
                thumbnailFileId = sizes.minByOrNull { it.width.toLong() * it.height }?.photo?.id
                mimeType = "image/*"
                fileName = "photo"
                "Photo"
            }
            is TdApi.MessageVideo -> {
                fullFileId = content.video.video.id
                fileSizeBytes = content.video.video.size
                thumbnailFileId = content.video.thumbnail?.file?.id
                mimeType = content.video.mimeType
                fileName = content.video.fileName.ifBlank { "video" }
                "Video"
            }
            is TdApi.MessageDocument -> {
                fullFileId = content.document.document.id
                mimeType = content.document.mimeType
                fileName = content.document.fileName.ifBlank { "document" }
                "Document"
            }
            is TdApi.MessageAudio -> {
                fullFileId = content.audio.audio.id
                mimeType = content.audio.mimeType
                fileName = content.audio.fileName.ifBlank { "audio" }
                "Audio"
            }
            is TdApi.MessageAnimation -> {
                fullFileId = content.animation.animation.id
                fileSizeBytes = content.animation.animation.size
                thumbnailFileId = content.animation.thumbnail?.file?.id
                mimeType = content.animation.mimeType
                fileName = content.animation.fileName.ifBlank { "animation" }
                "Animation"
            }
            is TdApi.MessageVoiceNote -> {
                fullFileId = content.voiceNote.voice.id
                mimeType = content.voiceNote.mimeType
                fileName = "voice-message"
                "VoiceNote"
            }
            is TdApi.MessageVideoNote -> {
                fullFileId = content.videoNote.video.id
                fileSizeBytes = content.videoNote.video.size
                thumbnailFileId = content.videoNote.thumbnail?.file?.id
                mimeType = "video/mp4"
                fileName = "video-message"
                "VideoNote"
            }
            is TdApi.MessageText -> "Text"
            else -> content.javaClass.simpleName.removePrefix("Message").ifBlank { "Message" }
        }
        val preview = when (content) {
            is TdApi.MessageText -> content.text.text
            is TdApi.MessagePhoto -> "Photo"
            is TdApi.MessageVideo -> "Video"
            is TdApi.MessageDocument -> content.document.fileName
            is TdApi.MessageAudio -> content.audio.fileName
            is TdApi.MessageAnimation -> "Animation"
            is TdApi.MessageVoiceNote -> "Voice message"
            is TdApi.MessageVideoNote -> "Video message"
            else -> type
        }
        return TelegramMessage(
            id = message.id,
            chatId = message.chatId,
            dateUnix = message.date,
            mediaType = type,
            preview = preview,
            fileId = fullFileId,
            thumbnailFileId = thumbnailFileId,
            fileName = fileName,
            mimeType = mimeType,
            fileSizeBytes = fileSizeBytes,
        )
    }

    // A file can finish downloading before its message is inserted into the UI list.
    // Restore paths from the TDLib file cache when that message arrives later.
    private fun restoreCachedFilePaths(message: TelegramMessage): TelegramMessage {
        val cache = mutableDownloadedFiles.value
        return message.copy(
            localPath = message.fileId?.let(cache::get) ?: message.localPath,
            thumbnailPath = message.thumbnailFileId?.let(cache::get) ?: message.thumbnailPath,
        )
    }

    override suspend fun downloadMedia(fileId: Int) {
        if (fileId <= 0 || mutableDownloadedFiles.value.containsKey(fileId)) return
        if (requestedMediaFiles.add(fileId)) {
            send(TdApi.DownloadFile(fileId, 32, 0L, 0L, false)) { result ->
                if (result is TdApi.Error) requestedMediaFiles.remove(fileId)
            }
        }
    }

    override fun downloadMediaRangeBlocking(fileId: Int, offset: Long, limit: Long): java.io.File? =
        synchronized(mediaRangeLock) {
            val activeClient = client ?: return@synchronized null
            if (fileId <= 0 || offset < 0L || limit <= 0L) return@synchronized null

            val requiredEnd = offset + limit
            var requestError: String? = null
            activeClient.send(TdApi.DownloadFile(fileId, 32, offset, limit, true)) { result ->
                synchronized(fileProgressLock) {
                    when (result) {
                        is TdApi.File -> latestTdFiles[fileId] = result
                        is TdApi.Error -> requestError = result.message
                    }
                    fileProgressLock.notifyAll()
                }
            }

            val deadline = System.nanoTime() + java.util.concurrent.TimeUnit.SECONDS.toNanos(120)
            synchronized(fileProgressLock) {
                while (true) {
                    requestError?.let { return@synchronized null }
                    val file = latestTdFiles[fileId]
                    if (file != null && file.local.path.isNotBlank()) {
                        val localFile = java.io.File(file.local.path)
                        val rangeReady = file.local.isDownloadingCompleted ||
                            file.local.downloadedPrefixSize >= requiredEnd
                        if (rangeReady && localFile.exists() && localFile.length() >= requiredEnd) {
                            return@synchronized localFile
                        }
                    }
                    val remaining = deadline - System.nanoTime()
                    if (remaining <= 0L) return@synchronized null
                    val waitMillis = (remaining / 1_000_000L).coerceAtLeast(1L)
                    fileProgressLock.wait(waitMillis)
                }
                @Suppress("UNREACHABLE_CODE") null
            }
        }

    override fun deleteTemporaryMedia(fileId: Int) {
        if (fileId > 0) client?.send(TdApi.DeleteFile(fileId)) { }
    }
    private fun downloadThumbnail(fileId: Int) {
        if (fileId > 0 && !mutableDownloadedFiles.value.containsKey(fileId) && requestedMediaFiles.add(fileId)) {
            send(TdApi.DownloadFile(fileId, 16, 0L, 0L, false)) { result ->
                if (result is TdApi.Error) requestedMediaFiles.remove(fileId)
            }
        }
    }

    private fun publishDownloadedFile(file: TdApi.File) {
        latestTdFiles[file.id] = file
        synchronized(fileProgressLock) { fileProgressLock.notifyAll() }
        if (!file.local.isDownloadingCompleted || file.local.path.isBlank()) return
        mutableDownloadedFiles.value = mutableDownloadedFiles.value + (file.id to file.local.path)
        requestedMediaFiles.remove(file.id)
        mutableChatMessages.value = mutableChatMessages.value.map { message ->
            when {
                message.fileId == file.id -> message.copy(localPath = file.local.path)
                message.thumbnailFileId == file.id -> message.copy(thumbnailPath = file.local.path)
                else -> message
            }
        }
    }


    override suspend fun loadMoreChats(limit: Int) {
        if (mutableAuthorizationState.value != TelegramAuthState.Ready) return
        send(TdApi.LoadChats(TdApi.ChatListMain(), limit.coerceIn(1, 100)))
    }

    private fun upsertChat(chat: TdApi.Chat) {
        chatCache[chat.id] = chat
        publishChats()
    }

    private fun updateChat(chatId: Long, change: (TdApi.Chat) -> Unit) {
        val chat = chatCache[chatId] ?: return
        synchronized(chat) { change(chat) }
        publishChats()
    }

    private fun updatePositions(chatId: Long, positions: Array<TdApi.ChatPosition>) {
        val chat = chatCache[chatId] ?: return
        synchronized(chat) { chat.positions = positions }
        publishChats()
    }

    private fun updateSinglePosition(chatId: Long, position: TdApi.ChatPosition) {
        val chat = chatCache[chatId] ?: return
        synchronized(chat) {
            val current = chat.positions.filterNot { it.list is TdApi.ChatListMain }
            chat.positions = if (position.list is TdApi.ChatListMain && position.order != 0L) {
                (current + position).toTypedArray()
            } else current.toTypedArray()
        }
        publishChats()
    }

    private fun publishChats() {
        mutableChats.value = chatCache.values.map { chat ->
            val order = chat.positions.firstOrNull { it.list is TdApi.ChatListMain }?.order ?: 0L
            val kind = when (val type = chat.type) {
                is TdApi.ChatTypePrivate -> "Private chat"
                is TdApi.ChatTypeBasicGroup -> "Group"
                is TdApi.ChatTypeSupergroup -> if (type.isChannel) "Channel" else "Group"
                is TdApi.ChatTypeSecret -> "Secret chat"
                else -> "Chat"
            }
            val preview = chat.lastMessage?.content?.javaClass?.simpleName
                ?.removePrefix("Message")?.takeIf { it.isNotBlank() } ?: ""
            TelegramChat(
                id = chat.id,
                title = chat.title,
                kind = kind,
                lastMessagePreview = preview,
                unreadCount = chat.unreadCount,
                order = order,
            )
        }.sortedWith(compareByDescending<TelegramChat> { it.order }.thenByDescending { it.id })
    }

    override suspend fun setPhoneNumber(phoneNumber: String) {
        send(TdApi.SetAuthenticationPhoneNumber(phoneNumber, null))
    }

    override suspend fun checkAuthenticationCode(code: String) {
        send(TdApi.CheckAuthenticationCode(code))
    }

    override suspend fun checkAuthenticationPassword(password: String) {
        send(TdApi.CheckAuthenticationPassword(password))
    }

    override suspend fun close() {
        mutableAuthorizationState.value = TelegramAuthState.Closing
        send(TdApi.Close())
        client = null
    }

    private fun send(function: TdApi.Function<*>, onResult: ((TdApi.Object) -> Unit)? = null) {
        val activeClient = client
        if (activeClient == null) {
            mutableAuthorizationState.value = TelegramAuthState.Error("Telegram client is not initialized")
            return
        }
        activeClient.send(function) { result ->
            onResult?.invoke(result)
            if (result is TdApi.Error) {
                mutableAuthorizationState.value = TelegramAuthState.Error(result.message)
            }
        }
    }
}
