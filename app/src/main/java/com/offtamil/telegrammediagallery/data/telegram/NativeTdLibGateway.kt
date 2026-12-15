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
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
import java.util.concurrent.atomic.AtomicBoolean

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
    private val mutablePublicSearchResults = MutableStateFlow<List<TelegramChat>>(emptyList())
    val publicSearchResults: StateFlow<List<TelegramChat>> = mutablePublicSearchResults
    @Volatile private var publicSearchQuery: String = ""
    private val mutableChatMessages = MutableStateFlow<List<TelegramMessage>>(emptyList())
    override val chatMessages: StateFlow<List<TelegramMessage>> = mutableChatMessages
    private val mutableMessageHistoryLoading = MutableStateFlow(false)
    val messageHistoryLoading: StateFlow<Boolean> = mutableMessageHistoryLoading
    private val mutableMessageHistoryError = MutableStateFlow<String?>(null)
    val messageHistoryError: StateFlow<String?> = mutableMessageHistoryError
    private val historyMutex = Mutex()
    private val tdlibParametersSubmitted = AtomicBoolean(false)
    @Volatile private var waitingForTdlibParameters = false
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
    @Volatile private var chatsRefreshInFlight = false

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
            is TdApi.AuthorizationStateWaitTdlibParameters -> {
                waitingForTdlibParameters = true
                configureTdLib()
            }
            is TdApi.AuthorizationStateWaitPhoneNumber -> {
                waitingForTdlibParameters = false
                mutableAuthorizationState.value = TelegramAuthState.WaitingForPhoneNumber
            }
            is TdApi.AuthorizationStateWaitEmailAddress -> {
                waitingForTdlibParameters = false
                mutableAuthorizationState.value = TelegramAuthState.WaitingForEmailAddress
            }
            is TdApi.AuthorizationStateWaitEmailCode -> {
                waitingForTdlibParameters = false
                mutableAuthorizationState.value = TelegramAuthState.WaitingForEmailCode
            }
            is TdApi.AuthorizationStateWaitCode -> {
                waitingForTdlibParameters = false
                mutableAuthorizationState.value = TelegramAuthState.WaitingForCode
            }
            is TdApi.AuthorizationStateWaitRegistration -> {
                waitingForTdlibParameters = false
                mutableAuthorizationState.value = TelegramAuthState.WaitingForRegistration
            }
            is TdApi.AuthorizationStateWaitPassword -> {
                waitingForTdlibParameters = false
                mutableAuthorizationState.value = TelegramAuthState.WaitingForPassword(state.passwordHint)
            }
            is TdApi.AuthorizationStateReady -> {
                waitingForTdlibParameters = false
                mutableAuthorizationState.value = TelegramAuthState.Ready
                if (!initialChatLoadRequested) {
                    initialChatLoadRequested = true
                    send(TdApi.LoadChats(TdApi.ChatListMain(), 100))
                }
            }
            is TdApi.AuthorizationStateLoggingOut -> {
                waitingForTdlibParameters = false
                mutableAuthorizationState.value = TelegramAuthState.LoggingOut
            }
            is TdApi.AuthorizationStateClosing -> {
                waitingForTdlibParameters = false
                mutableAuthorizationState.value = TelegramAuthState.Closing
            }
            is TdApi.AuthorizationStateClosed -> {
                waitingForTdlibParameters = false
                mutableAuthorizationState.value = TelegramAuthState.Closed
            }
            else -> {
                waitingForTdlibParameters = false
                mutableAuthorizationState.value = TelegramAuthState.Error("Unsupported Telegram authorization state")
            }
        }
    }

    /** Retry only while TDLib explicitly requests parameters; never resend after state advances. */
    fun retryInitialization() {
        if (client == null) {
            mutableAuthorizationState.value = TelegramAuthState.Error("Telegram client is not initialized. Return to the account and try again.")
        } else if (waitingForTdlibParameters) {
            tdlibParametersSubmitted.set(false)
            configureTdLib()
        }
    }

    private fun configureTdLib() {
        val p = parameters ?: return
        if (!waitingForTdlibParameters || !tdlibParametersSubmitted.compareAndSet(false, true)) return
        val request = TdApi.SetTdlibParameters(
            false, p.databaseDirectory, p.filesDirectory, ByteArray(0),
            p.useFileDatabase, true, p.useMessageDatabase, p.useSecretChats,
            p.apiId, p.apiHash,
            p.systemLanguageCode.ifBlank { Locale.getDefault().toLanguageTag() },
            p.deviceModel.ifBlank { Build.MODEL ?: "Android" },
            Build.VERSION.RELEASE ?: "", p.applicationVersion,
        )
        send(request) { result ->
            if (result is TdApi.Error && waitingForTdlibParameters) {
                tdlibParametersSubmitted.set(false)
                mutableAuthorizationState.value = TelegramAuthState.Error(
                    "TDLib setup failed (${result.code}): ${result.message}"
                )
            }
        }
    }

    override suspend fun openChat(chatId: Long, limit: Int) {
        mutableActiveChatId.value = chatId
        mutableChatMessages.value = emptyList()
        oldestLoadedMessageId = 0L
        mutableMessageHistoryError.value = null
        requestChatHistory(chatId, 0L, limit)
    }

    /** Refresh newest messages without clearing already loaded media pages. */
    suspend fun refreshActiveChat() {
        val chatId = mutableActiveChatId.value ?: return
        mutableMessageHistoryError.value = null
        requestChatHistory(chatId, 0L, 100)
    }

    override suspend fun loadMoreMessages(limit: Int) {
        val chatId = mutableActiveChatId.value ?: return
        if (oldestLoadedMessageId == 0L || historyMutex.isLocked) return
        requestChatHistory(chatId, oldestLoadedMessageId, limit)
    }

    private suspend fun requestChatHistory(chatId: Long, fromMessageId: Long, limit: Int) {
        historyMutex.withLock {
            mutableMessageHistoryLoading.value = true
            mutableMessageHistoryError.value = null
            try {
                val completed = withTimeoutOrNull(20_000L) {
                    suspendCancellableCoroutine<Unit> { continuation ->
                    send(TdApi.GetChatHistory(chatId, fromMessageId, 0, limit.coerceIn(1, 100), false)) { result ->
                        try {
                            if (mutableActiveChatId.value == chatId && result is TdApi.Messages) {
                                val mapped = result.messages.map(::toTelegramMessage)
                                val existing = mutableChatMessages.value.associateBy { it.id }
                                val combined = (existing.values + mapped).distinctBy { it.id }
                                    .map(::restoreCachedFilePaths)
                                    .sortedByDescending { it.dateUnix }
                                mutableChatMessages.value = combined
                                combined.forEach { it.thumbnailFileId?.let(::downloadThumbnail) }
                                if (mapped.isNotEmpty()) oldestLoadedMessageId = combined.minOfOrNull { it.id } ?: 0L
                                else if (combined.isEmpty()) oldestLoadedMessageId = 0L
                            } else if (mutableActiveChatId.value == chatId && result is TdApi.Error) {
                                mutableMessageHistoryError.value = result.message
                            }
                        } finally {
                            if (continuation.isActive) continuation.resume(Unit)
                        }
                    }
                    }
                }
                if (completed == null && mutableActiveChatId.value == chatId) {
                    mutableMessageHistoryError.value = "Telegram media refresh timed out. Pull to refresh again."
                }
            } finally {
                mutableMessageHistoryLoading.value = false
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
                // Prefer a useful gallery preview (about 240 px) instead of the
                // smallest 1:1 Telegram size, which can look blurred in the grid.
                val previewSize = sizes
                    .filter { maxOf(it.width, it.height) >= 240 }
                    .minByOrNull { it.width.toLong() * it.height }
                    ?: sizes.maxByOrNull { it.width.toLong() * it.height }
                thumbnailFileId = previewSize?.photo?.id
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

            // TDLib's downloadedPrefixSize is relative to local.downloadOffset,
            // not an absolute file position. synchronous=true returns only after
            // this requested range has completed or failed.
            val latch = java.util.concurrent.CountDownLatch(1)
            val response = java.util.concurrent.atomic.AtomicReference<TdApi.Object?>()
            activeClient.send(TdApi.DownloadFile(fileId, 1, offset, limit, true)) { result ->
                response.set(result)
                latch.countDown()
            }

            if (!latch.await(120, java.util.concurrent.TimeUnit.SECONDS)) {
                return@synchronized null
            }

            val result = response.get()
            if (result !is TdApi.File) return@synchronized null
            latestTdFiles[fileId] = result
            val local = result.local
            val path = local.path.takeIf { it.isNotBlank() } ?: return@synchronized null
            val localFile = java.io.File(path)
            val requiredEnd = offset + limit
            // TDLib may return a cached prefix that begins before the requested range.
            // Check whether the returned prefix covers the entire requested interval,
            // rather than requiring its starting offset to equal this request's offset.
            val prefixReady = local.isDownloadingCompleted ||
                (local.downloadOffset <= offset &&
                    local.downloadOffset + local.downloadedPrefixSize >= requiredEnd)
            val bytesPresent = localFile.exists() && localFile.length() >= requiredEnd
            if (prefixReady && bytesPresent) localFile else null
        }

    override fun deleteTemporaryMedia(fileId: Int) {
        if (fileId > 0) client?.send(TdApi.DeleteFile(fileId)) { }
    }
    /**
     * Download gallery thumbnails ahead of full media. Priority 1 is TDLib's
     * highest download priority, so small previews are not left behind large
     * media downloads. Process the returned File as well as UpdateFile: TDLib
     * can return an already-cached file without a later completion update.
     */
    /** Request a small preview for screens such as saved folders. */
    fun ensureThumbnail(fileId: Int) {
        downloadThumbnail(fileId)
    }

    private fun downloadThumbnail(fileId: Int) {
        if (fileId <= 0 || mutableDownloadedFiles.value.containsKey(fileId)) return
        if (requestedMediaFiles.add(fileId)) {
            send(TdApi.DownloadFile(fileId, 1, 0L, 0L, false)) { result ->
                when (result) {
                    is TdApi.File -> publishDownloadedFile(result)
                    is TdApi.Error -> requestedMediaFiles.remove(fileId)
                }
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
        // Chat rows hold avatarPath separately from media messages. Republish
        // them after a thumbnail finishes so downloaded avatars appear immediately.
        publishChats()
    }


    /**
     * Refreshes the visible chat list without touching the TDLib client or
     * authorization session. Existing rows stay visible while TDLib emits updates.
     */
    suspend fun refreshChats() {
        if (mutableAuthorizationState.value != TelegramAuthState.Ready || chatsRefreshInFlight) return
        chatsRefreshInFlight = true
        send(TdApi.LoadChats(TdApi.ChatListMain(), 100)) { result ->
            chatsRefreshInFlight = false
            if (result is TdApi.Error) {
                // A request failure is not an authorization failure. Keep the
                // signed-in session alive and let the user retry the list refresh.
            }
        }
    }

    /**
     * Searches Telegram's public directory by title or username. This is separate
     * from the local chat list, so channels the account has not joined can appear.
     */
    fun searchPublicChats(rawQuery: String) {
        val query = rawQuery.trim()
        publicSearchQuery = query
        mutablePublicSearchResults.value = emptyList()
        if (mutableAuthorizationState.value != TelegramAuthState.Ready || query.length < 2) return

        // Telegram usernames are case-insensitive. Accept @name, t.me/name and
        // a bare username; title search still runs for ordinary text queries.
        val username = query
            .removePrefix("https://t.me/")
            .removePrefix("http://t.me/")
            .removePrefix("t.me/")
            .removePrefix("@")
            .substringBefore("/")
            .trim()
            .lowercase(Locale.ROOT)
        val explicitlyUsername = query.startsWith("@", ignoreCase = true) ||
            query.contains("t.me/", ignoreCase = true)
        val bareUsername = !query.contains(" ") &&
            username.matches(Regex("^[a-z0-9_]{5,32}$"))

        val titleQuery = query.lowercase(Locale.ROOT)

        // Search chats already known to this Telegram account as well as Telegram's
        // public directory. This gateway is account-scoped, so results never leak
        // between signed-in accounts.
        send(TdApi.SearchChats(titleQuery, null, 100)) { result ->
            if (publicSearchQuery != query || result !is TdApi.Chats) return@send
            result.chatIds.forEach { id ->
                send(TdApi.GetChat(id)) { chatResult ->
                    if (publicSearchQuery != query || chatResult !is TdApi.Chat) return@send
                    publishPublicSearchChat(chatResult, query)
                }
            }
        }

        send(TdApi.SearchPublicChats(if (explicitlyUsername) username else titleQuery, null)) { result ->
            if (publicSearchQuery != query || result !is TdApi.Chats) return@send
            result.chatIds.forEach { id ->
                send(TdApi.GetChat(id)) { chatResult ->
                    if (publicSearchQuery != query || chatResult !is TdApi.Chat) return@send
                    publishPublicSearchChat(chatResult, query)
                }
            }
        }

        if ((explicitlyUsername || bareUsername) && username.isNotBlank()) {
            send(TdApi.SearchPublicChat(username)) { result ->
                if (publicSearchQuery == query && result is TdApi.Chat) {
                    publishPublicSearchChat(result, query)
                }
            }
        }
    }

    private fun publishPublicSearchChat(chat: TdApi.Chat, query: String) {
        val kind = when (val type = chat.type) {
            is TdApi.ChatTypeSupergroup -> if (type.isChannel) "Channel" else "Group"
            is TdApi.ChatTypeBasicGroup -> "Group"
            is TdApi.ChatTypePrivate -> "Private chat"
            else -> "Chat"
        }
        val avatarId = chat.photo?.small?.id
        if (avatarId != null) downloadThumbnail(avatarId)
        val item = TelegramChat(
            id = chat.id,
            title = chat.title,
            kind = kind,
            lastMessagePreview = "",
            unreadCount = chat.unreadCount,
            order = 0L,
            avatarFileId = avatarId,
            avatarPath = avatarId?.let { mutableDownloadedFiles.value[it] },
            isPinned = false,
            isMember = chat.positions.isNotEmpty(),
        )
        val current = mutablePublicSearchResults.value.filterNot { it.id == item.id }
        mutablePublicSearchResults.value = (current + item).take(30)
    }

    /** Join a discovered public channel; only publish it as joined after TDLib confirms. */
    fun joinPublicChat(chatId: Long, onJoined: (TelegramChat) -> Unit) {
        if (mutableAuthorizationState.value != TelegramAuthState.Ready) return
        send(TdApi.JoinChat(chatId)) { result ->
            if (result is TdApi.Chat) {
                chatCache[result.id] = result
                publishChats()
                val joined = mutableChats.value.firstOrNull { it.id == result.id }
                if (joined != null) onJoined(joined)
            }
        }
    }

    /** Pin or unpin a chat in Telegram's main chat list. */
    fun setChatPinned(chatId: Long, pinned: Boolean, onResult: (Boolean, String?) -> Unit = { _, _ -> }) {
        if (mutableAuthorizationState.value != TelegramAuthState.Ready) {
            onResult(false, "Telegram is not connected.")
            return
        }
        send(TdApi.ToggleChatIsPinned(TdApi.ChatListMain(), chatId, pinned)) { result ->
            when (result) {
                is TdApi.Ok -> onResult(true, null)
                is TdApi.Error -> onResult(false, result.message)
                else -> onResult(false, "Telegram did not confirm the pin change.")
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
            val avatarId = chat.photo?.small?.id
            if (avatarId != null) downloadThumbnail(avatarId)
            TelegramChat(
                id = chat.id,
                title = chat.title,
                kind = kind,
                lastMessagePreview = preview,
                unreadCount = chat.unreadCount,
                order = order,
                avatarFileId = avatarId,
                avatarPath = avatarId?.let { mutableDownloadedFiles.value[it] },
                isPinned = chat.positions.any { it.list is TdApi.ChatListMain && it.isPinned },
                isMember = chat.positions.isNotEmpty(),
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
            // TDLib request errors (including transient network errors) must not
            // be converted into authorization errors. Only
            // UpdateAuthorizationState controls the login/session state.

        }
    }
}
