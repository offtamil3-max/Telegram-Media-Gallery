package com.offtamil.telegrammediagallery.data.telegram

import android.os.Build
import com.offtamil.telegrammediagallery.domain.model.TelegramAuthState
import com.offtamil.telegrammediagallery.domain.model.TelegramChat
import com.offtamil.telegrammediagallery.domain.model.TelegramMessage
import java.io.File
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.resume
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import org.drinkless.tdlib.Client
import org.drinkless.tdlib.TdApi

/** Holds a single process-wide TDLib gateway so Activity recreation never opens duplicate clients. */
object TdLibGatewayHolder {
    val instance: NativeTdLibGateway by lazy { NativeTdLibGateway() }
}

/**
 * TDLib Java/JNI implementation. TDLib callbacks arrive on its receiver thread;
 * the StateFlow safely publishes authorization changes to the Compose UI.
 */
class NativeTdLibGateway : TdLibGateway {
    private val mutableAuthorizationState =
        MutableStateFlow<TelegramAuthState>(TelegramAuthState.EngineNotConfigured)

    override val authorizationState: StateFlow<TelegramAuthState> =
        mutableAuthorizationState

    private val mutableAuthError = MutableStateFlow<String?>(null)
    override val authError: StateFlow<String?> = mutableAuthError

    private val mutableChats = MutableStateFlow<List<TelegramChat>>(emptyList())
    override val chats: StateFlow<List<TelegramChat>> = mutableChats
    private val mutableChatMessages = MutableStateFlow<List<TelegramMessage>>(emptyList())
    override val chatMessages: StateFlow<List<TelegramMessage>> = mutableChatMessages
    private val mutableMessageHistoryLoading = MutableStateFlow(false)
    val messageHistoryLoading: StateFlow<Boolean> = mutableMessageHistoryLoading
    private val mutableMessageHistoryError = MutableStateFlow<String?>(null)
    val messageHistoryError: StateFlow<String?> = mutableMessageHistoryError
    private val mutableCanLoadMoreMessages = MutableStateFlow(true)
    val canLoadMoreMessages: StateFlow<Boolean> = mutableCanLoadMoreMessages

    @Volatile private var historyRequestInFlight = false
    @Volatile private var activeHistoryRequestToken = 0L
    private val chatSessionToken = AtomicLong(0L)

    private val mutableActiveChatId = MutableStateFlow<Long?>(null)
    override val activeChatId: StateFlow<Long?> = mutableActiveChatId
    private val mutableDownloadedFiles = MutableStateFlow<Map<Int, String>>(emptyMap())
    override val downloadedFiles: StateFlow<Map<Int, String>> = mutableDownloadedFiles
    @Volatile private var oldestLoadedMessageId: Long = 0L
    private val chatCache = ConcurrentHashMap<Long, TdApi.Chat>()
    private val resolvedMessageCache = ConcurrentHashMap<Pair<Long, Long>, TelegramMessage>()
    private val requestedMediaFiles = ConcurrentHashMap.newKeySet<Int>()
    private val mediaRangeLock = Any()
    private val fileProgressLock = Object()
    private val latestTdFiles = ConcurrentHashMap<Int, TdApi.File>()
    @Volatile private var initialChatLoadRequested = false
    @Volatile private var allChatsLoaded = false
    @Volatile private var loadChatsInFlight = false

    @Volatile
    private var client: Client? = null

    @Volatile
    private var parameters: TdLibParameters? = null

    override suspend fun initialize(parameters: TdLibParameters) {
        if (client != null) return
        this.parameters = parameters
        mutableAuthError.value = null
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
                    mutableAuthError.value = error.message ?: "TDLib callback error"
                },
                { error ->
                    mutableAuthError.value = error.message ?: "TDLib request error"
                },
            )
        } catch (error: Throwable) {
            client = null
            mutableAuthorizationState.value =
                TelegramAuthState.Error(error.message ?: "Unable to start TDLib")
        }
    }

    override suspend fun retryInitialization() {
        val currentParams = parameters ?: return
        client = null
        initialChatLoadRequested = false
        allChatsLoaded = false
        loadChatsInFlight = false
        initialize(currentParams)
    }

    private fun handleAuthorizationState(state: TdApi.AuthorizationState) {
        mutableAuthError.value = null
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
                    requestLoadChats(100)
                }
            }
            is TdApi.AuthorizationStateLoggingOut ->
                mutableAuthorizationState.value = TelegramAuthState.LoggingOut
            is TdApi.AuthorizationStateClosing ->
                mutableAuthorizationState.value = TelegramAuthState.Closing
            is TdApi.AuthorizationStateClosed -> {
                client = null
                initialChatLoadRequested = false
                allChatsLoaded = false
                loadChatsInFlight = false
                mutableAuthorizationState.value = TelegramAuthState.Closed
            }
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
        send(request) { result ->
            if (result is TdApi.Error) {
                mutableAuthorizationState.value = TelegramAuthState.Error(result.message)
            }
        }
    }

    override suspend fun openChat(chatId: Long, limit: Int) {
        val token = chatSessionToken.incrementAndGet()
        mutableActiveChatId.value = chatId
        mutableChatMessages.value = emptyList()
        oldestLoadedMessageId = 0L
        mutableCanLoadMoreMessages.value = true
        mutableMessageHistoryError.value = null
        requestChatHistory(chatId, 0L, limit, token, force = true)
    }

    override suspend fun refreshActiveChat() {
        val chatId = mutableActiveChatId.value ?: return
        val token = chatSessionToken.incrementAndGet()
        mutableChatMessages.value = emptyList()
        oldestLoadedMessageId = 0L
        mutableCanLoadMoreMessages.value = true
        mutableMessageHistoryError.value = null
        requestChatHistory(chatId, 0L, 50, token, force = true)
    }

    override suspend fun loadMoreMessages(limit: Int) {
        val chatId = mutableActiveChatId.value ?: return
        val token = chatSessionToken.get()
        if (oldestLoadedMessageId == 0L || historyRequestInFlight || !mutableCanLoadMoreMessages.value) return
        requestChatHistory(chatId, oldestLoadedMessageId, limit, token, force = false)
    }

    private fun requestChatHistory(
        chatId: Long,
        fromMessageId: Long,
        limit: Int,
        sessionToken: Long,
        force: Boolean,
    ) {
        if (!force && historyRequestInFlight) return
        historyRequestInFlight = true
        activeHistoryRequestToken = sessionToken
        mutableMessageHistoryLoading.value = true
        mutableMessageHistoryError.value = null
        send(TdApi.GetChatHistory(chatId, fromMessageId, 0, limit.coerceIn(1, 100), false)) { result ->
            try {
                // Ignore stale responses if the user switched chats or refreshed.
                if (sessionToken != chatSessionToken.get() || chatId != mutableActiveChatId.value) return@send
                if (result is TdApi.Messages) {
                    val mapped = result.messages.map { message -> toTelegramMessage(message) }
                    val existing = mutableChatMessages.value.associateBy { it.id }
                    val combined = (existing.values + mapped)
                        .distinctBy { it.id }
                        .map(::restoreCachedFilePaths)
                        .sortedWith(compareByDescending<TelegramMessage> { it.dateUnix }.thenByDescending { it.id })
                    mutableChatMessages.value = combined
                    combined.forEach { it.thumbnailFileId?.let(::downloadThumbnail) }
                    if (mapped.isNotEmpty()) {
                        oldestLoadedMessageId = combined.minOfOrNull { it.id } ?: 0L
                    } else if (fromMessageId != 0L) {
                        mutableCanLoadMoreMessages.value = false
                    } else if (combined.isEmpty()) {
                        oldestLoadedMessageId = 0L
                        mutableCanLoadMoreMessages.value = false
                    }
                } else if (result is TdApi.Error) {
                    mutableMessageHistoryError.value = result.message
                }
            } finally {
                if (activeHistoryRequestToken == sessionToken) {
                    historyRequestInFlight = false
                    mutableMessageHistoryLoading.value = false
                }
            }
        }
    }

    private fun appendMessage(message: TdApi.Message) {
        if (message.chatId != mutableActiveChatId.value) return
        val mapped = restoreCachedFilePaths(toTelegramMessage(message))
        mutableChatMessages.value = (listOf(mapped) + mutableChatMessages.value)
            .distinctBy { it.id }
            .sortedWith(compareByDescending<TelegramMessage> { it.dateUnix }.thenByDescending { it.id })
        mapped.thumbnailFileId?.let(::downloadThumbnail)
    }

    private fun toTelegramMessage(message: TdApi.Message): TelegramMessage {
        val content = message.content
        var fullFile: TdApi.File? = null
        var thumbnailFile: TdApi.File? = null
        var mimeType: String? = null
        var fileName: String? = null
        val type = when (content) {
            is TdApi.MessagePhoto -> {
                val sizes = content.photo.sizes
                fullFile = sizes.maxByOrNull { it.width.toLong() * it.height }?.photo
                thumbnailFile = sizes.minByOrNull { it.width.toLong() * it.height }?.photo
                mimeType = "image/*"
                fileName = "photo"
                "Photo"
            }
            is TdApi.MessageVideo -> {
                fullFile = content.video.video
                thumbnailFile = content.video.thumbnail?.file
                mimeType = content.video.mimeType
                fileName = content.video.fileName.ifBlank { "video" }
                "Video"
            }
            is TdApi.MessageDocument -> {
                fullFile = content.document.document
                thumbnailFile = content.document.thumbnail?.file
                mimeType = content.document.mimeType
                fileName = content.document.fileName.ifBlank { "document" }
                "Document"
            }
            is TdApi.MessageAudio -> {
                fullFile = content.audio.audio
                thumbnailFile = content.audio.albumCoverThumbnail?.file
                mimeType = content.audio.mimeType
                fileName = content.audio.fileName.ifBlank { "audio" }
                "Audio"
            }
            is TdApi.MessageAnimation -> {
                fullFile = content.animation.animation
                thumbnailFile = content.animation.thumbnail?.file
                mimeType = content.animation.mimeType
                fileName = content.animation.fileName.ifBlank { "animation" }
                "Animation"
            }
            is TdApi.MessageVoiceNote -> {
                fullFile = content.voiceNote.voice
                mimeType = content.voiceNote.mimeType
                fileName = "voice-message"
                "VoiceNote"
            }
            is TdApi.MessageVideoNote -> {
                fullFile = content.videoNote.video
                thumbnailFile = content.videoNote.thumbnail?.file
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
        val localPath = recordCompletedFileIfPresent(fullFile)
        val thumbnailPath = recordCompletedFileIfPresent(thumbnailFile)
        val fileSizeBytes = fullFile?.let { it.size.takeIf { s -> s > 0L } ?: it.expectedSize } ?: 0L
        return TelegramMessage(
            id = message.id,
            chatId = message.chatId,
            dateUnix = message.date,
            mediaType = type,
            preview = preview,
            fileId = fullFile?.id,
            thumbnailFileId = thumbnailFile?.id,
            fileName = fileName,
            mimeType = mimeType?.takeIf { it.isNotBlank() },
            localPath = localPath,
            thumbnailPath = thumbnailPath,
            fileSizeBytes = fileSizeBytes,
        )
    }

    private fun recordCompletedFileIfPresent(file: TdApi.File?): String? {
        if (file == null) return null
        latestTdFiles[file.id] = file
        val path = file.local.path
        if (!file.local.isDownloadingCompleted || path.isBlank()) return null
        if (!File(path).exists()) return null
        mutableDownloadedFiles.value = mutableDownloadedFiles.value + (file.id to path)
        return path
    }

    // A file can finish downloading before its message is inserted into the UI list.
    // Restore paths from the TDLib file cache when that message arrives later.
    private fun restoreCachedFilePaths(message: TelegramMessage): TelegramMessage {
        val cache = mutableDownloadedFiles.value
        val cachedLocal = message.fileId?.let(cache::get)?.takeIf { File(it).exists() }
        val cachedThumb = message.thumbnailFileId?.let(cache::get)?.takeIf { File(it).exists() }
        return message.copy(
            localPath = cachedLocal ?: message.localPath?.takeIf { File(it).exists() },
            thumbnailPath = cachedThumb ?: message.thumbnailPath?.takeIf { File(it).exists() },
        )
    }

    override suspend fun downloadMedia(fileId: Int) {
        if (fileId <= 0) return
        val existingPath = mutableDownloadedFiles.value[fileId]
        if (existingPath != null && File(existingPath).exists()) return
        if (existingPath != null) {
            mutableDownloadedFiles.value = mutableDownloadedFiles.value - fileId
        }
        if (requestedMediaFiles.add(fileId)) {
            send(TdApi.DownloadFile(fileId, 32, 0L, 0L, false)) { result ->
                if (result is TdApi.Error) requestedMediaFiles.remove(fileId)
            }
        }
    }

    override suspend fun downloadMediaAndAwait(fileId: Int, timeoutMs: Long): String? {
        if (fileId <= 0) return null
        val existingPath = mutableDownloadedFiles.value[fileId]
        if (existingPath != null && File(existingPath).exists()) return existingPath
        if (existingPath != null) {
            mutableDownloadedFiles.value = mutableDownloadedFiles.value - fileId
        }
        val activeClient = client ?: return null
        return withTimeoutOrNull(timeoutMs) {
            suspendCancellableCoroutine { continuation ->
                activeClient.send(TdApi.DownloadFile(fileId, 32, 0L, 0L, true)) { result ->
                    val path = when (result) {
                        is TdApi.File -> {
                            publishDownloadedFile(result)
                            val local = result.local
                            if (local.isDownloadingCompleted && local.path.isNotBlank() && File(local.path).exists()) {
                                local.path
                            } else {
                                null
                            }
                        }
                        else -> null
                    }
                    if (continuation.isActive) continuation.resume(path)
                }
            }
        }
    }

    override suspend fun resolveMessage(chatId: Long, messageId: Long): TelegramMessage? {
        if (chatId == 0L || messageId <= 0L) return null
        val cacheKey = chatId to messageId
        resolvedMessageCache[cacheKey]?.let { cached ->
            return restoreCachedFilePaths(cached)
        }
        val activeClient = client ?: return null
        val message = withTimeoutOrNull(15_000L) {
            suspendCancellableCoroutine<TelegramMessage?> { continuation ->
                activeClient.send(TdApi.GetMessage(chatId, messageId)) { result ->
                    val mapped = if (result is TdApi.Message) {
                        restoreCachedFilePaths(toTelegramMessage(result)).also { msg ->
                            resolvedMessageCache[cacheKey] = msg
                            msg.thumbnailFileId?.let(::downloadThumbnail)
                        }
                    } else {
                        null
                    }
                    if (continuation.isActive) continuation.resume(mapped)
                }
            }
        }
        return message
    }

    override fun downloadMediaRangeBlocking(fileId: Int, offset: Long, limit: Long): File? =
        synchronized(mediaRangeLock) {
            val activeClient = client ?: return@synchronized null
            if (fileId <= 0 || offset < 0L || limit <= 0L) return@synchronized null

            val latch = CountDownLatch(1)
            val response = AtomicReference<TdApi.Object?>()
            activeClient.send(TdApi.DownloadFile(fileId, 32, offset, limit, true)) { result ->
                response.set(result)
                latch.countDown()
            }

            val completed = try {
                latch.await(120, TimeUnit.SECONDS)
            } catch (_: InterruptedException) {
                Thread.currentThread().interrupt()
                activeClient.send(TdApi.CancelDownloadFile(fileId, false)) { }
                return@synchronized null
            }
            if (!completed) {
                activeClient.send(TdApi.CancelDownloadFile(fileId, false)) { }
                return@synchronized null
            }

            val result = response.get()
            if (result !is TdApi.File) return@synchronized null
            latestTdFiles[fileId] = result
            val local = result.local
            val path = local.path.takeIf { it.isNotBlank() } ?: return@synchronized null
            val localFile = File(path)
            val requiredEnd = offset + limit
            val downloadedStart = local.downloadOffset
            val downloadedEnd = local.downloadOffset + local.downloadedPrefixSize
            val prefixReady = local.isDownloadingCompleted ||
                (downloadedStart <= offset && downloadedEnd >= requiredEnd)
            val bytesPresent = localFile.exists() && localFile.length() >= requiredEnd
            if (prefixReady && bytesPresent) localFile else null
        }

    override fun deleteTemporaryMedia(fileId: Int) {
        if (fileId <= 0) return
        requestedMediaFiles.remove(fileId)
        mutableDownloadedFiles.value = mutableDownloadedFiles.value - fileId
        mutableChatMessages.value = mutableChatMessages.value.map { message ->
            if (message.fileId == fileId) message.copy(localPath = null) else message
        }
        resolvedMessageCache.replaceAll { _, msg ->
            if (msg.fileId == fileId) msg.copy(localPath = null) else msg
        }
        client?.send(TdApi.DeleteFile(fileId)) { }
    }

    private fun downloadThumbnail(fileId: Int) {
        if (fileId <= 0) return
        val existingPath = mutableDownloadedFiles.value[fileId]
        if (existingPath != null && File(existingPath).exists()) return
        if (existingPath != null) {
            mutableDownloadedFiles.value = mutableDownloadedFiles.value - fileId
        }
        if (requestedMediaFiles.add(fileId)) {
            send(TdApi.DownloadFile(fileId, 16, 0L, 0L, false)) { result ->
                if (result is TdApi.Error) requestedMediaFiles.remove(fileId)
            }
        }
    }

    private fun publishDownloadedFile(file: TdApi.File) {
        latestTdFiles[file.id] = file
        synchronized(fileProgressLock) { fileProgressLock.notifyAll() }
        val path = file.local.path
        val isReady = file.local.isDownloadingCompleted && path.isNotBlank() && File(path).exists()
        if (!isReady) {
            if (mutableDownloadedFiles.value.containsKey(file.id)) {
                mutableDownloadedFiles.value = mutableDownloadedFiles.value - file.id
                mutableChatMessages.value = mutableChatMessages.value.map { message ->
                    message.copy(
                        localPath = if (message.fileId == file.id) null else message.localPath,
                        thumbnailPath = if (message.thumbnailFileId == file.id) null else message.thumbnailPath,
                    )
                }
            }
            return
        }
        mutableDownloadedFiles.value = mutableDownloadedFiles.value + (file.id to path)
        requestedMediaFiles.remove(file.id)
        mutableChatMessages.value = mutableChatMessages.value.map { message ->
            val updatedLocal = if (message.fileId == file.id) path else message.localPath
            val updatedThumb = if (message.thumbnailFileId == file.id) path else message.thumbnailPath
            if (updatedLocal != message.localPath || updatedThumb != message.thumbnailPath) {
                message.copy(localPath = updatedLocal, thumbnailPath = updatedThumb)
            } else {
                message
            }
        }
    }

    override suspend fun loadMoreChats(limit: Int) {
        if (mutableAuthorizationState.value != TelegramAuthState.Ready) return
        requestLoadChats(limit)
    }

    private fun requestLoadChats(limit: Int) {
        if (allChatsLoaded || loadChatsInFlight) return
        loadChatsInFlight = true
        send(TdApi.LoadChats(TdApi.ChatListMain(), limit.coerceIn(1, 100))) { result ->
            loadChatsInFlight = false
            if (result is TdApi.Error && result.code == 404) {
                allChatsLoaded = true
            }
        }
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
        if (position.list !is TdApi.ChatListMain) return
        val chat = chatCache[chatId] ?: return
        synchronized(chat) {
            val otherLists = chat.positions.filterNot { it.list is TdApi.ChatListMain }
            chat.positions = if (position.order != 0L) {
                (otherLists + position).toTypedArray()
            } else {
                otherLists.toTypedArray()
            }
        }
        publishChats()
    }

    private fun publishChats() {
        mutableChats.value = chatCache.values.mapNotNull { chat ->
            synchronized(chat) {
                val order = chat.positions.firstOrNull { it.list is TdApi.ChatListMain }?.order ?: 0L
                if (order <= 0L) return@mapNotNull null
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
            }
        }.sortedWith(compareByDescending<TelegramChat> { it.order }.thenByDescending { it.id })
    }

    override suspend fun setPhoneNumber(phoneNumber: String) {
        mutableAuthError.value = null
        send(TdApi.SetAuthenticationPhoneNumber(phoneNumber.trim(), null)) { result ->
            if (result is TdApi.Error) mutableAuthError.value = result.message
        }
    }

    override suspend fun checkAuthenticationCode(code: String) {
        mutableAuthError.value = null
        send(TdApi.CheckAuthenticationCode(code.trim())) { result ->
            if (result is TdApi.Error) mutableAuthError.value = result.message
        }
    }

    override suspend fun checkAuthenticationPassword(password: String) {
        mutableAuthError.value = null
        send(TdApi.CheckAuthenticationPassword(password)) { result ->
            if (result is TdApi.Error) mutableAuthError.value = result.message
        }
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
        }
    }
}
