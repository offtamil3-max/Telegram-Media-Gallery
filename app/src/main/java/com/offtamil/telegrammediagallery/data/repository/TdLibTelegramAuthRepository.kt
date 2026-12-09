package com.offtamil.telegrammediagallery.data.repository

import android.content.Context
import android.os.Build
import com.offtamil.telegrammediagallery.BuildConfig
import com.offtamil.telegrammediagallery.data.telegram.TdLibGateway
import com.offtamil.telegrammediagallery.data.telegram.TdLibParameters
import com.offtamil.telegrammediagallery.domain.model.TelegramAuthState
import com.offtamil.telegrammediagallery.domain.repository.TelegramAuthRepository
import java.util.Locale
import java.io.File
import kotlinx.coroutines.flow.StateFlow

/**
 * Repository that prepares app-specific directories and initializes TDLib.
 * A concrete JNI-backed TdLibGateway is supplied in the native-runtime milestone.
 */
class TdLibTelegramAuthRepository(
    private val context: Context,
    private val gateway: TdLibGateway,
    private val apiId: Int,
    private val apiHash: String,
) : TelegramAuthRepository {

    override val authorizationState: StateFlow<TelegramAuthState>
        get() = gateway.authorizationState

    override suspend fun initialize() {
        require(apiId > 0) { "Telegram API ID is not configured." }
        require(apiHash.isNotBlank()) { "Telegram API hash is not configured." }

        val databaseDirectory = context.getDir("tdlib", Context.MODE_PRIVATE).absolutePath
        // Media downloads live in cache, separate from the persistent TDLib account database.
        // Clear leftovers from a previous app session before starting a fresh temporary cache.
        val temporaryMediaDirectory = File(context.cacheDir, "telegram-media-cache")
        temporaryMediaDirectory.deleteRecursively()
        temporaryMediaDirectory.mkdirs()
        val filesDirectory = temporaryMediaDirectory.absolutePath

        gateway.initialize(
            TdLibParameters(
                apiId = apiId,
                apiHash = apiHash,
                databaseDirectory = databaseDirectory,
                filesDirectory = filesDirectory,
                systemLanguageCode = Locale.getDefault().toLanguageTag(),
                deviceModel = Build.MODEL ?: "Android device",
                applicationVersion = BuildConfig.VERSION_NAME,
            ),
        )
    }

    override suspend fun submitPhoneNumber(phoneNumber: String) {
        require(phoneNumber.isNotBlank()) { "Enter a phone number." }
        gateway.setPhoneNumber(phoneNumber.trim())
    }

    override suspend fun submitCode(code: String) {
        require(code.isNotBlank()) { "Enter the login code." }
        gateway.checkAuthenticationCode(code.trim())
    }

    override suspend fun submitPassword(password: String) {
        require(password.isNotBlank()) { "Enter your Telegram 2-step verification password." }
        gateway.checkAuthenticationPassword(password)
    }

    override suspend fun close() = gateway.close()
}
