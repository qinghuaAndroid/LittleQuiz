package com.example.widgetapp.quiz

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import androidx.core.content.edit
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** User-entered gateway settings, stored locally instead of baked into the APK. */
data class QuizAiSettings(
    val apiKey: String = "",
    val baseUrl: String = DEFAULT_BASE_URL,
    val model: String = DEFAULT_MODEL,
) {
    /** A key is mandatory; URL and model fall back to the defaults when blank. */
    val isUsable: Boolean get() = apiKey.isNotBlank()

    val resolvedBaseUrl: String get() = baseUrl.trim().ifBlank { DEFAULT_BASE_URL }

    val resolvedModel: String get() = model.trim().ifBlank { DEFAULT_MODEL }

    companion object {
        const val DEFAULT_BASE_URL: String = "https://kuaijianai.cn/v1"
        const val DEFAULT_MODEL: String = "deepseek-v4.1-flash-1017"
    }
}

/**
 * Persists [QuizAiSettings] locally. The API key is encrypted with an AES/GCM key that
 * never leaves the Android Keystore; the URL and model name are stored in plain text
 * because they are not secrets.
 */
class QuizAiSettingsStore(context: Context) {
    private val appContext = context.applicationContext

    private val preferences by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        appContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
    }

    fun load(): QuizAiSettings {
        val storedKey = preferences.getString(KEY_API_KEY, null)
        return QuizAiSettings(
            apiKey = storedKey?.let(::decryptOrNull).orEmpty(),
            baseUrl = preferences.getString(KEY_BASE_URL, null).orEmpty()
                .ifBlank { QuizAiSettings.DEFAULT_BASE_URL },
            model = preferences.getString(KEY_MODEL, null).orEmpty()
                .ifBlank { QuizAiSettings.DEFAULT_MODEL },
        )
    }

    fun save(settings: QuizAiSettings) {
        val encryptedKey = encryptOrNull(settings.apiKey.trim())
        preferences.edit {
            if (encryptedKey != null) {
                putString(KEY_API_KEY, encryptedKey)
            } else {
                remove(KEY_API_KEY)
            }
            putString(KEY_BASE_URL, settings.resolvedBaseUrl)
            putString(KEY_MODEL, settings.resolvedModel)
        }
    }

    fun clearApiKey() {
        preferences.edit { remove(KEY_API_KEY) }
    }

    /** Returns null when the value cannot be read (e.g. keystore reset after a restore). */
    private fun decryptOrNull(payload: String): String? = runCatching {
        val (iv, cipherText) = payload.split(SEPARATOR).let { parts ->
            require(parts.size == 2) { "加密数据格式不正确" }
            Base64.decode(parts[0], Base64.NO_WRAP) to Base64.decode(parts[1], Base64.NO_WRAP)
        }
        val cipher = Cipher.getInstance(TRANSFORMATION).apply {
            init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
        }
        String(cipher.doFinal(cipherText), Charsets.UTF_8)
    }.getOrElse { error ->
        Log.w(TAG, "无法解密已保存的 API Key，需要重新登录。", error)
        clearApiKey()
        null
    }

    private fun encryptOrNull(plainText: String): String? {
        if (plainText.isBlank()) return null
        return runCatching {
            val cipher = Cipher.getInstance(TRANSFORMATION).apply {
                init(Cipher.ENCRYPT_MODE, secretKey())
            }
            val cipherText = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
            listOf(cipher.iv, cipherText)
                .joinToString(SEPARATOR.toString()) { Base64.encodeToString(it, Base64.NO_WRAP) }
        }.getOrElse { error ->
            Log.e(TAG, "无法加密 API Key，将不会保存本次登录信息。", error)
            null
        }
    }

    /** Loads the AES key from the Android Keystore, generating it on first use. */
    private fun secretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        (keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build(),
        )
        return generator.generateKey()
    }

    private companion object {
        const val TAG = "QuizAiSettingsStore"
        const val PREFERENCES_NAME = "quiz_ai_settings"
        const val KEY_API_KEY = "api_key_encrypted"
        const val KEY_BASE_URL = "base_url"
        const val KEY_MODEL = "model"
        const val KEYSTORE_PROVIDER = "AndroidKeyStore"
        const val KEY_ALIAS = "quiz_ai_api_key"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val GCM_TAG_BITS = 128
        const val SEPARATOR = ':'
    }
}