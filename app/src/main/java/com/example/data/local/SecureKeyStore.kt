package com.example.data.local

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import com.example.data.model.AiProviderMode
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private const val TAG = "SecureKeyStore"
private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
private const val KEY_ALIAS = "astroai_user_gemini_api_key_v1"
private const val TRANSFORMATION = "AES/GCM/NoPadding"
private const val GCM_TAG_BITS = 128

private const val PREFS_NAME = "astroai_secure_prefs"
private const val PREF_CIPHER_KEY = "enc_gemini_api_key"
private const val PREF_IV = "enc_gemini_api_iv"
private const val PREF_USE_CUSTOM = "use_custom_api_key"
private const val PREF_PROVIDER_MODE = "ai_provider_mode"
private const val PREF_KEY_SUFFIX = "key_last4"

/**
 * Encrypts and stores an optional user-supplied Gemini API key strictly on-device
 * using a hardware/TEE-backed AES-GCM key inside Android Keystore.
 *
 * The key is NEVER written to Firestore, NEVER logged, and NEVER returned in full
 * to display UI components.
 */
class SecureKeyStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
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

    fun saveApiKey(rawKey: String): Result<Unit> {
        val trimmed = rawKey.trim()
        if (trimmed.length < 10) {
            return Result.failure(IllegalArgumentException("API key is too short."))
        }
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateSecretKey())
            val iv = cipher.iv
            val ciphertext = cipher.doFinal(trimmed.toByteArray(StandardCharsets.UTF_8))
            val last4 = trimmed.takeLast(4)
            prefs.edit()
                .putString(PREF_CIPHER_KEY, Base64.encodeToString(ciphertext, Base64.NO_WRAP))
                .putString(PREF_IV, Base64.encodeToString(iv, Base64.NO_WRAP))
                .putString(PREF_KEY_SUFFIX, last4)
                .putBoolean(PREF_USE_CUSTOM, true)
                .putString(PREF_PROVIDER_MODE, AiProviderMode.CUSTOM_API_KEY.name)
                .commit()
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to encrypt API key in Android Keystore", e)
            Result.failure(e)
        }
    }

    fun decryptApiKey(): String? {
        val cipherB64 = prefs.getString(PREF_CIPHER_KEY, null) ?: return null
        val ivB64 = prefs.getString(PREF_IV, null) ?: return null
        return try {
            val ciphertext = Base64.decode(cipherB64, Base64.NO_WRAP)
            val iv = Base64.decode(ivB64, Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateSecretKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(ciphertext), StandardCharsets.UTF_8)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to decrypt API key from Android Keystore", e)
            null
        }
    }

    fun hasSavedKey(): Boolean =
        !prefs.getString(PREF_CIPHER_KEY, null).isNullOrBlank() &&
            !prefs.getString(PREF_IV, null).isNullOrBlank()

    fun getMaskedKey(): String? {
        if (!hasSavedKey()) return null
        val last4 = prefs.getString(PREF_KEY_SUFFIX, null).orEmpty()
        return if (last4.length == 4) "••••••••••••$last4" else "••••••••••••••••"
    }

    fun getProviderMode(): AiProviderMode {
        val saved = prefs.getString(PREF_PROVIDER_MODE, null)
        return when (saved) {
            AiProviderMode.LOCAL_FALLBACK.name -> AiProviderMode.LOCAL_FALLBACK
            AiProviderMode.CUSTOM_API_KEY.name -> if (hasSavedKey()) AiProviderMode.CUSTOM_API_KEY else AiProviderMode.FIREBASE_AI_LOGIC
            AiProviderMode.FIREBASE_AI_LOGIC.name -> AiProviderMode.FIREBASE_AI_LOGIC
            else -> if (hasSavedKey() && prefs.getBoolean(PREF_USE_CUSTOM, false)) {
                AiProviderMode.CUSTOM_API_KEY
            } else {
                AiProviderMode.FIREBASE_AI_LOGIC
            }
        }
    }

    fun setProviderMode(mode: AiProviderMode) {
        val resolved = if (mode == AiProviderMode.CUSTOM_API_KEY && !hasSavedKey()) {
            AiProviderMode.FIREBASE_AI_LOGIC
        } else mode
        prefs.edit()
            .putString(PREF_PROVIDER_MODE, resolved.name)
            .putBoolean(PREF_USE_CUSTOM, resolved == AiProviderMode.CUSTOM_API_KEY)
            .commit()
    }

    fun setUseCustomKey(enabled: Boolean) {
        setProviderMode(if (enabled && hasSavedKey()) AiProviderMode.CUSTOM_API_KEY else AiProviderMode.FIREBASE_AI_LOGIC)
    }

    fun deleteApiKey() {
        val nextMode = if (getProviderMode() == AiProviderMode.LOCAL_FALLBACK) {
            AiProviderMode.LOCAL_FALLBACK
        } else {
            AiProviderMode.FIREBASE_AI_LOGIC
        }
        prefs.edit()
            .remove(PREF_CIPHER_KEY)
            .remove(PREF_IV)
            .remove(PREF_KEY_SUFFIX)
            .putBoolean(PREF_USE_CUSTOM, false)
            .putString(PREF_PROVIDER_MODE, nextMode.name)
            .commit()
    }
}
