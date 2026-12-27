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
private const val PREF_KEY_SUFFIX = "key_last4"

private const val PREF_OPENAI_CIPHER = "enc_openai_api_key"
private const val PREF_OPENAI_IV = "enc_openai_api_iv"
private const val PREF_OPENAI_SUFFIX = "openai_key_last4"

private const val PREF_CLAUDE_CIPHER = "enc_claude_api_key"
private const val PREF_CLAUDE_IV = "enc_claude_api_iv"
private const val PREF_CLAUDE_SUFFIX = "claude_key_last4"

private const val PREF_USE_CUSTOM = "use_custom_api_key"
private const val PREF_PROVIDER_MODE = "ai_provider_mode"

/**
 * Encrypts and stores optional user-supplied API keys (Gemini, OpenAI/ChatGPT, Claude/Anthropic)
 * strictly on-device using a hardware/TEE-backed AES-GCM key inside Android Keystore.
 *
 * Keys are NEVER written to Firestore, NEVER logged, and NEVER returned in full to UI components.
 */
class SecureKeyStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private data class PrefSlot(val cipherKey: String, val ivKey: String, val suffixKey: String)

    private fun slotFor(mode: AiProviderMode): PrefSlot? = when (mode) {
        AiProviderMode.CUSTOM_API_KEY -> PrefSlot(PREF_CIPHER_KEY, PREF_IV, PREF_KEY_SUFFIX)
        AiProviderMode.OPENAI_API_KEY -> PrefSlot(PREF_OPENAI_CIPHER, PREF_OPENAI_IV, PREF_OPENAI_SUFFIX)
        AiProviderMode.CLAUDE_API_KEY -> PrefSlot(PREF_CLAUDE_CIPHER, PREF_CLAUDE_IV, PREF_CLAUDE_SUFFIX)
        else -> null
    }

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

    fun saveProviderKey(mode: AiProviderMode, rawKey: String): Result<Unit> {
        val slot = slotFor(mode) ?: return Result.failure(IllegalArgumentException("Unsupported key provider."))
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
                .putString(slot.cipherKey, Base64.encodeToString(ciphertext, Base64.NO_WRAP))
                .putString(slot.ivKey, Base64.encodeToString(iv, Base64.NO_WRAP))
                .putString(slot.suffixKey, last4)
                .putBoolean(PREF_USE_CUSTOM, mode == AiProviderMode.CUSTOM_API_KEY)
                .putString(PREF_PROVIDER_MODE, mode.name)
                .commit()
            Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to encrypt API key in Android Keystore", e)
            Result.failure(e)
        }
    }

    fun decryptProviderKey(mode: AiProviderMode): String? {
        val slot = slotFor(mode) ?: return null
        val cipherB64 = prefs.getString(slot.cipherKey, null) ?: return null
        val ivB64 = prefs.getString(slot.ivKey, null) ?: return null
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

    fun hasSavedKey(mode: AiProviderMode): Boolean {
        val slot = slotFor(mode) ?: return false
        return !prefs.getString(slot.cipherKey, null).isNullOrBlank() &&
            !prefs.getString(slot.ivKey, null).isNullOrBlank()
    }

    fun getMaskedKey(mode: AiProviderMode): String? {
        val slot = slotFor(mode) ?: return null
        if (!hasSavedKey(mode)) return null
        val last4 = prefs.getString(slot.suffixKey, null).orEmpty()
        return if (last4.length == 4) "••••••••••••$last4" else "••••••••••••••••"
    }

    fun deleteProviderKey(mode: AiProviderMode) {
        val slot = slotFor(mode) ?: return
        val current = getProviderMode()
        val nextMode = if (current == mode) AiProviderMode.FIREBASE_AI_LOGIC else current
        prefs.edit()
            .remove(slot.cipherKey)
            .remove(slot.ivKey)
            .remove(slot.suffixKey)
            .putBoolean(PREF_USE_CUSTOM, nextMode == AiProviderMode.CUSTOM_API_KEY)
            .putString(PREF_PROVIDER_MODE, nextMode.name)
            .commit()
    }

    // Backwards-compatible helpers for Gemini key
    fun saveApiKey(rawKey: String): Result<Unit> = saveProviderKey(AiProviderMode.CUSTOM_API_KEY, rawKey)
    fun decryptApiKey(): String? = decryptProviderKey(AiProviderMode.CUSTOM_API_KEY)
    fun hasSavedKey(): Boolean = hasSavedKey(AiProviderMode.CUSTOM_API_KEY)
    fun getMaskedKey(): String? = getMaskedKey(AiProviderMode.CUSTOM_API_KEY)
    fun deleteApiKey() = deleteProviderKey(AiProviderMode.CUSTOM_API_KEY)

    fun getProviderMode(): AiProviderMode {
        val saved = prefs.getString(PREF_PROVIDER_MODE, null)
        return when (saved) {
            AiProviderMode.LOCAL_FALLBACK.name -> AiProviderMode.LOCAL_FALLBACK
            AiProviderMode.CUSTOM_API_KEY.name -> if (hasSavedKey(AiProviderMode.CUSTOM_API_KEY)) AiProviderMode.CUSTOM_API_KEY else AiProviderMode.FIREBASE_AI_LOGIC
            AiProviderMode.OPENAI_API_KEY.name -> if (hasSavedKey(AiProviderMode.OPENAI_API_KEY)) AiProviderMode.OPENAI_API_KEY else AiProviderMode.FIREBASE_AI_LOGIC
            AiProviderMode.CLAUDE_API_KEY.name -> if (hasSavedKey(AiProviderMode.CLAUDE_API_KEY)) AiProviderMode.CLAUDE_API_KEY else AiProviderMode.FIREBASE_AI_LOGIC
            AiProviderMode.FIREBASE_AI_LOGIC.name -> AiProviderMode.FIREBASE_AI_LOGIC
            else -> if (hasSavedKey(AiProviderMode.CUSTOM_API_KEY) && prefs.getBoolean(PREF_USE_CUSTOM, false)) {
                AiProviderMode.CUSTOM_API_KEY
            } else {
                AiProviderMode.FIREBASE_AI_LOGIC
            }
        }
    }

    fun setProviderMode(mode: AiProviderMode) {
        val needsKey = slotFor(mode) != null
        val resolved = if (needsKey && !hasSavedKey(mode)) {
            AiProviderMode.FIREBASE_AI_LOGIC
        } else mode
        prefs.edit()
            .putString(PREF_PROVIDER_MODE, resolved.name)
            .putBoolean(PREF_USE_CUSTOM, resolved == AiProviderMode.CUSTOM_API_KEY)
            .commit()
    }

    fun setUseCustomKey(enabled: Boolean) {
        setProviderMode(if (enabled && hasSavedKey(AiProviderMode.CUSTOM_API_KEY)) AiProviderMode.CUSTOM_API_KEY else AiProviderMode.FIREBASE_AI_LOGIC)
    }
}
