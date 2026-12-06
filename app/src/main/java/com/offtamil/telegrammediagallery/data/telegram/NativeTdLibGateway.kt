package com.offtamil.telegrammediagallery.data.telegram

import android.os.Build
import com.offtamil.telegrammediagallery.domain.model.TelegramAuthState
import com.offtamil.telegrammediagallery.domain.model.TelegramChat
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
    private val chatCache = java.util.concurrent.ConcurrentHashMap<Long, TdApi.Chat>()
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
        val result = chatCache.values.map { chat ->
            val mainOrder = chat.positions.firstOrNull { it.list is TdApi.ChatListMain }?.order ?: 0L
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
                order = mainOrder,
            )
        }.sortedWith(compareByDescending<TelegramChat> { it.order }.thenByDescending { it.id })
        mutableChats.value = result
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

    private fun send(function: TdApi.Function<*>) {
        val activeClient = client
        if (activeClient == null) {
            mutableAuthorizationState.value =
                TelegramAuthState.Error("Telegram client is not initialized")
            return
        }
        activeClient.send(function) { result ->
            if (result is TdApi.Error) {
                mutableAuthorizationState.value =
                    TelegramAuthState.Error(result.message)
            }
        }
    }
}
