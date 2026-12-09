package com.offtamil.telegrammediagallery.data.telegram

import com.offtamil.telegrammediagallery.domain.model.TelegramAuthState
import com.offtamil.telegrammediagallery.domain.model.TelegramChat
import com.offtamil.telegrammediagallery.domain.model.TelegramMessage
import kotlinx.coroutines.flow.StateFlow

/** TDLib boundary. Never log credentials, login codes, or passwords. */
interface TdLibGateway {
    val authorizationState: StateFlow<TelegramAuthState>
    val authError: StateFlow<String?>
    val chatMessages: StateFlow<List<TelegramMessage>>
    val downloadedFiles: StateFlow<Map<Int, String>>
    val activeChatId: StateFlow<Long?>
    val chats: StateFlow<List<TelegramChat>>
    suspend fun initialize(parameters: TdLibParameters)
    suspend fun retryInitialization()
    suspend fun setPhoneNumber(phoneNumber: String)
    suspend fun checkAuthenticationCode(code: String)
    suspend fun checkAuthenticationPassword(password: String)
    suspend fun openChat(chatId: Long, limit: Int = 50)
    suspend fun refreshActiveChat()
    suspend fun downloadMedia(fileId: Int)
    suspend fun downloadMediaAndAwait(fileId: Int, timeoutMs: Long = 120_000L): String?
    suspend fun resolveMessage(chatId: Long, messageId: Long): TelegramMessage?
    fun downloadMediaRangeBlocking(fileId: Int, offset: Long, limit: Long): java.io.File?
    fun deleteTemporaryMedia(fileId: Int)
    suspend fun loadMoreMessages(limit: Int = 50)
    suspend fun loadMoreChats(limit: Int = 100)
    suspend fun close()
}

data class TdLibParameters(
    val apiId: Int,
    val apiHash: String,
    val databaseDirectory: String,
    val filesDirectory: String,
    val systemLanguageCode: String,
    val deviceModel: String,
    val applicationVersion: String,
    val useMessageDatabase: Boolean = true,
    val useFileDatabase: Boolean = true,
    val useSecretChats: Boolean = false,
)
