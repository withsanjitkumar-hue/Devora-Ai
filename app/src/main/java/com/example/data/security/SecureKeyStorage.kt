package com.example.data.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Encrypts user-supplied API keys (Gemini and ElevenLabs) at rest using an Android Keystore
 * AES-256-GCM key with per-write randomized IVs.
 *
 * Security note: This protects keys from plaintext inspection in app preferences and Android
 * backups. Like any client-side app connecting directly from the device to third-party APIs,
 * it cannot prevent extraction by an attacker with full root/debugger access to the process.
 */
class SecureKeyStorage(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    // Gemini API Key (preserves existing storage slot names)
    fun saveApiKey(rawKey: String) = saveSecret(GEMINI_IV_KEY, GEMINI_DATA_KEY, rawKey)
    fun readApiKey(): String = readSecret(GEMINI_IV_KEY, GEMINI_DATA_KEY)
    fun clearApiKey() = clearSecret(GEMINI_IV_KEY, GEMINI_DATA_KEY)

    // ElevenLabs API Key (independent encrypted slot)
    fun saveElevenLabsApiKey(rawKey: String) = saveSecret(ELEVENLABS_IV_KEY, ELEVENLABS_DATA_KEY, rawKey)
    fun readElevenLabsApiKey(): String = readSecret(ELEVENLABS_IV_KEY, ELEVENLABS_DATA_KEY)
    fun clearElevenLabsApiKey() = clearSecret(ELEVENLABS_IV_KEY, ELEVENLABS_DATA_KEY)

    @Synchronized
    private fun saveSecret(ivPrefKey: String, dataPrefKey: String, rawValue: String) {
        val cleaned = rawValue.trim()
        if (cleaned.isEmpty()) {
            clearSecret(ivPrefKey, dataPrefKey)
            return
        }
        val secretKey = getOrCreateSecretKey()
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey)
        val iv = cipher.iv
        val ciphertext = cipher.doFinal(cleaned.toByteArray(StandardCharsets.UTF_8))

        val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
        val dataB64 = Base64.encodeToString(ciphertext, Base64.NO_WRAP)
        prefs.edit()
            .putString(ivPrefKey, ivB64)
            .putString(dataPrefKey, dataB64)
            .apply()
    }

    @Synchronized
    private fun readSecret(ivPrefKey: String, dataPrefKey: String): String {
        val ivB64 = prefs.getString(ivPrefKey, null) ?: return ""
        val dataB64 = prefs.getString(dataPrefKey, null) ?: return ""
        return try {
            val iv = Base64.decode(ivB64, Base64.NO_WRAP)
            val ciphertext = Base64.decode(dataB64, Base64.NO_WRAP)
            val secretKey = getOrCreateSecretKey()
            val cipher = Cipher.getInstance(TRANSFORMATION)
            val spec = GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv)
            cipher.init(Cipher.DECRYPT_MODE, secretKey, spec)
            val plaintextBytes = cipher.doFinal(ciphertext)
            String(plaintextBytes, StandardCharsets.UTF_8).trim()
        } catch (_: Exception) {
            // Keystore entry invalidated or ciphertext corrupted: fail closed by clearing.
            clearSecret(ivPrefKey, dataPrefKey)
            ""
        }
    }

    @Synchronized
    private fun clearSecret(ivPrefKey: String, dataPrefKey: String) {
        prefs.edit()
            .remove(ivPrefKey)
            .remove(dataPrefKey)
            .apply()
    }

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null)
        if (existing is SecretKey) {
            return existing
        }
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
            .setRandomizedEncryptionRequired(true)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "devora_gemini_api_key_v1"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_LENGTH_BITS = 128
        private const val PREFS_NAME = "devora_secure_keystore_prefs"
        private const val GEMINI_IV_KEY = "api_key_iv"
        private const val GEMINI_DATA_KEY = "api_key_ciphertext"
        private const val ELEVENLABS_IV_KEY = "elevenlabs_api_key_iv"
        private const val ELEVENLABS_DATA_KEY = "elevenlabs_api_key_ciphertext"
    }
}
