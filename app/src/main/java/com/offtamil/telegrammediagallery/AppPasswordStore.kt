package com.offtamil.telegrammediagallery

import android.content.SharedPreferences
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

internal object AppPasswordStore {
    private const val SALT = "password_salt"
    private const val HASH = "password_hash"
    private const val ITERATIONS = 120000
    private const val TYPE = "credential_type"
    const val BIOMETRIC_ENABLED = "biometric_unlock_enabled"
    const val TYPE_PASSWORD = "password"
    const val TYPE_PIN = "pin"
    const val TYPE_PATTERN = "pattern"

    fun credentialType(prefs: SharedPreferences): String = prefs.getString(TYPE, TYPE_PASSWORD) ?: TYPE_PASSWORD

    fun isConfigured(prefs: SharedPreferences): Boolean =
        !prefs.getString(SALT, null).isNullOrBlank() &&
            !prefs.getString(HASH, null).isNullOrBlank()

    fun set(prefs: SharedPreferences, password: String, type: String = TYPE_PASSWORD) {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        prefs.edit().putString(SALT, salt.toHex())
            .putString(HASH, derive(password, salt).toHex())
            .putString(TYPE, type).apply()
    }

    fun verify(prefs: SharedPreferences, password: String): Boolean {
        val salt = prefs.getString(SALT, null)?.decodeHex() ?: return false
        val expected = prefs.getString(HASH, null)?.decodeHex() ?: return false
        return MessageDigest.isEqual(expected, derive(password, salt))
    }

    private fun derive(password: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(password.toCharArray(), salt, ITERATIONS, 256)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally { spec.clearPassword() }
    }

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }
    private fun String.decodeHex(): ByteArray? =
        if (length % 2 != 0) null else runCatching {
            chunked(2).map { it.toInt(16).toByte() }.toByteArray()
        }.getOrNull()
}
