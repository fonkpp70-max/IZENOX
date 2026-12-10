package com.example.core.security

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

interface ApiKeyVault {
    fun saveApiKey(sessionId: String, rawApiKey: String)
    fun getApiKey(sessionId: String): String?
    fun hasApiKey(sessionId: String): Boolean
    fun getMaskedApiKey(sessionId: String): String?
    fun deleteApiKey(sessionId: String)
    fun duplicateApiKey(fromSessionId: String, toSessionId: String)

    companion object {
        fun maskKey(raw: String): String {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return ""
            return if (trimmed.length <= 6) {
                "•".repeat(trimmed.length)
            } else {
                "••••••••••••" + trimmed.takeLast(4)
            }
        }
    }
}

class AndroidKeystoreApiKeyVault(
    context: Context
) : ApiKeyVault {

    private val prefs: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    override fun saveApiKey(sessionId: String, rawApiKey: String) {
        val cleaned = rawApiKey.trim()
        if (cleaned.isEmpty()) {
            deleteApiKey(sessionId)
            return
        }
        val encrypted = encryptString(cleaned)
        prefs.edit()
            .putString(keyPref(sessionId), encrypted)
            .putString(maskPref(sessionId), ApiKeyVault.maskKey(cleaned))
            .apply()
    }

    override fun getApiKey(sessionId: String): String? {
        val payload = prefs.getString(keyPref(sessionId), null) ?: return null
        return runCatching { decryptString(payload) }.getOrNull()
    }

    override fun hasApiKey(sessionId: String): Boolean {
        return prefs.contains(keyPref(sessionId))
    }

    override fun getMaskedApiKey(sessionId: String): String? {
        return prefs.getString(maskPref(sessionId), null)
    }

    override fun deleteApiKey(sessionId: String) {
        prefs.edit()
            .remove(keyPref(sessionId))
            .remove(maskPref(sessionId))
            .apply()
    }

    override fun duplicateApiKey(fromSessionId: String, toSessionId: String) {
        val existing = getApiKey(fromSessionId) ?: return
        saveApiKey(toSessionId, existing)
    }

    private fun encryptString(plainText: String): String {
        val secretKey = getOrCreateSecretKey()
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey)
        val iv = cipher.iv
        val cipherText = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
        val ctB64 = Base64.encodeToString(cipherText, Base64.NO_WRAP)
        return "$ivB64:$ctB64"
    }

    private fun decryptString(payload: String): String {
        val parts = payload.split(":")
        require(parts.size == 2) { "Invalid encrypted payload format" }
        val iv = Base64.decode(parts[0], Base64.NO_WRAP)
        val cipherText = Base64.decode(parts[1], Base64.NO_WRAP)
        val secretKey = getOrCreateSecretKey()
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(128, iv))
        val plainBytes = cipher.doFinal(cipherText)
        return String(plainBytes, Charsets.UTF_8)
    }

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry
        if (existing != null) return existing.secretKey

        val keyGenerator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            ANDROID_KEYSTORE
        )
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    private fun keyPref(sessionId: String) = "enc_key_$sessionId"
    private fun maskPref(sessionId: String) = "mask_key_$sessionId"

    companion object {
        private const val PREFS_NAME = "chronicle_keystore_vault"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "chronicle_session_api_aes_key"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}
