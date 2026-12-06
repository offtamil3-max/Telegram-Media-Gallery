package com.offtamil.telegrammediagallery.data.telegram

import com.offtamil.telegrammediagallery.domain.model.TelegramAuthState
import com.offtamil.telegrammediagallery.domain.model.TelegramChat
import kotlinx.coroutines.flow.StateFlow

/** TDLib boundary. Never log credentials, login codes, or passwords. */
interface TdLibGateway {
    val authorizationState: StateFlow<TelegramAuthState>
    val chats: StateFlow<List<TelegramChat>>
    suspend fun initialize(parameters: TdLibParameters)
    suspend fun setPhoneNumber(phoneNumber: String)
    suspend fun checkAuthenticationCode(code: String)
    suspend fun checkAuthenticationPassword(password: String)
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
