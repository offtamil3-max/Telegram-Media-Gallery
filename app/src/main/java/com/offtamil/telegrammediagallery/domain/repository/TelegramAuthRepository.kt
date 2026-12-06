package com.offtamil.telegrammediagallery.domain.repository

import com.offtamil.telegrammediagallery.domain.model.TelegramAuthState
import kotlinx.coroutines.flow.StateFlow

interface TelegramAuthRepository {
    val authorizationState: StateFlow<TelegramAuthState>

    suspend fun initialize()
    suspend fun submitPhoneNumber(phoneNumber: String)
    suspend fun submitCode(code: String)
    suspend fun submitPassword(password: String)
    suspend fun close()
}
