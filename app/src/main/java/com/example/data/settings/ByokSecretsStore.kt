package com.example.data.settings

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.example.data.ai.AiProviderType
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

interface ByokSecretsStore {
    fun getApiKey(provider: AiProviderType): String
    fun setApiKey(provider: AiProviderType, apiKey: String)
    fun clearApiKey(provider: AiProviderType)
    fun hasApiKey(provider: AiProviderType): Boolean
    fun maskedApiKey(provider: AiProviderType): String
}

class AndroidKeyStoreByokSecretsStore(
    context: Context,
    private val prefsName: String = SECRETS_PREFS_NAME
) : ByokSecretsStore {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(prefsName, Context.MODE_PRIVATE)

    override fun getApiKey(provider: AiProviderType): String {
        val stored = prefs.getString(keyFor(provider), null) ?: return ""
        return decrypt(stored).trim()
    }

    override fun setApiKey(provider: AiProviderType, apiKey: String) {
        val clean = apiKey.trim()
        if (clean.isBlank()) {
            clearApiKey(provider)
            return
        }
        val encrypted = encrypt(clean)
        prefs.edit().putString(keyFor(provider), encrypted).apply()
    }

    override fun clearApiKey(provider: AiProviderType) {
        prefs.edit().remove(keyFor(provider)).apply()
    }

    override fun hasApiKey(provider: AiProviderType): Boolean =
        getApiKey(provider).isNotBlank()

    override fun maskedApiKey(provider: AiProviderType): String {
        val raw = getApiKey(provider)
        return maskSecret(raw)
    }

    private fun keyFor(provider: AiProviderType): String = "byok_key_${provider.name.lowercase()}"

    private fun getOrCreateAesKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = (keyStore.getEntry(KEYSTORE_ALIAS, null) as? KeyStore.SecretKeyEntry)?.secretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            KEYSTORE_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    private fun encrypt(plainText: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateAesKey())
        val iv = cipher.iv
        val encrypted = cipher.doFinal(plainText.toByteArray(StandardCharsets.UTF_8))
        val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
        val cipherB64 = Base64.encodeToString(encrypted, Base64.NO_WRAP)
        return "$ENC_PREFIX$ivB64:$cipherB64"
    }

    private fun decrypt(payload: String): String {
        if (!payload.startsWith(ENC_PREFIX)) return ""
        val parts = payload.removePrefix(ENC_PREFIX).split(":", limit = 2)
        if (parts.size != 2) return ""
        return runCatching {
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val cipherBytes = Base64.decode(parts[1], Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateAesKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(cipherBytes), StandardCharsets.UTF_8)
        }.getOrDefault("")
    }

    companion object {
        const val SECRETS_PREFS_NAME = "kadim_zar_byok_secrets"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEYSTORE_ALIAS = "kadim_zar_byok_master_key"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_BITS = 128
        private const val ENC_PREFIX = "v1:"

        fun maskSecret(raw: String): String {
            val trimmed = raw.trim()
            if (trimmed.isBlank()) return ""
            return when {
                trimmed.length <= 8 -> "${trimmed.take(2)}••••"
                else -> "${trimmed.take(4)}••••${trimmed.takeLast(4)}"
            }
        }
    }
}

class InMemoryByokSecretsStore : ByokSecretsStore {
    private val map = mutableMapOf<AiProviderType, String>()
    override fun getApiKey(provider: AiProviderType): String = map[provider].orEmpty()
    override fun setApiKey(provider: AiProviderType, apiKey: String) {
        val clean = apiKey.trim()
        if (clean.isBlank()) map.remove(provider) else map[provider] = clean
    }
    override fun clearApiKey(provider: AiProviderType) {
        map.remove(provider)
    }
    override fun hasApiKey(provider: AiProviderType): Boolean = getApiKey(provider).isNotBlank()
    override fun maskedApiKey(provider: AiProviderType): String =
        AndroidKeyStoreByokSecretsStore.maskSecret(getApiKey(provider))
}
