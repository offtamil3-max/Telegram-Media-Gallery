package com.offtamil.telegrammediagallery.data.telegram

import android.os.Build
import com.offtamil.telegrammediagallery.domain.model.TelegramAuthState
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
                    if (update is TdApi.UpdateAuthorizationState) {
                        handleAuthorizationState(update.authorizationState)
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
            is TdApi.AuthorizationStateWaitEncryptionKey ->
                send(TdApi.CheckDatabaseEncryptionKey(ByteArray(0)))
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
            is TdApi.AuthorizationStateReady ->
                mutableAuthorizationState.value = TelegramAuthState.Ready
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
