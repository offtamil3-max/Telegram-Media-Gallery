package com.offtamil.telegrammediagallery.domain.model

/**
 * Authorization states emitted by TDLib.
 *
 * These states mirror the official TDLib authorization flow. The native TDLib
 * runtime will translate updateAuthorizationState updates into these values.
 */
sealed interface TelegramAuthState {
    data object EngineNotConfigured : TelegramAuthState
    data object WaitingForTdLibParameters : TelegramAuthState
    data object WaitingForPhoneNumber : TelegramAuthState
    data object WaitingForEmailAddress : TelegramAuthState
    data object WaitingForEmailCode : TelegramAuthState
    data object WaitingForCode : TelegramAuthState
    data object WaitingForRegistration : TelegramAuthState
    data class WaitingForPassword(val passwordHint: String?) : TelegramAuthState
    data object Ready : TelegramAuthState
    data object LoggingOut : TelegramAuthState
    data object Closing : TelegramAuthState
    data object Closed : TelegramAuthState
    data class Error(val message: String) : TelegramAuthState
}
