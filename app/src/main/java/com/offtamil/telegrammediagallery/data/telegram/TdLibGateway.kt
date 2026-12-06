package com.offtamil.telegrammediagallery.data.telegram

import com.offtamil.telegrammediagallery.domain.model.TelegramAuthState
import kotlinx.coroutines.flow.StateFlow

/**
 * Boundary around the official TDLib client.
 *
 * Implementations must preserve TDLib's asynchronous request/update ordering.
 * Never log phone numbers, login codes, passwords, api_hash, or database keys.
 */
interface TdLibGateway {
    val authorizationState: StateFlow<TelegramAuthState>

    suspend fun initialize(parameters: TdLibParameters)
    suspend fun setPhoneNumber(phoneNumber: String)
    suspend fun checkAuthenticationCode(code: String)
    suspend fun checkAuthenticationPassword(password: String)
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
