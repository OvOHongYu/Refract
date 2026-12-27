package com.refract.study.core.datastore

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Small envelope-encryption helper: API keys are encrypted with an AES/GCM key that never
 * leaves Android Keystore, and only ciphertext + IV are stored in preferences.
 */
class SecretStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("refract_secrets", Context.MODE_PRIVATE)
    private val keyStore: KeyStore? = runCatching {
        KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
    }.getOrNull()

    fun save(alias: String, value: String): Boolean {
        if (value.isBlank()) {
            prefs.edit().remove(alias).apply()
            return true
        }
        return runCatching {
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
            val encrypted = cipher.doFinal(value.toByteArray(Charsets.UTF_8))
            val payload = cipher.iv + encrypted
            prefs.edit().putString(alias, Base64.encodeToString(payload, Base64.NO_WRAP)).apply()
            true
        }.getOrDefault(false)
    }

    fun read(alias: String): String {
        val encoded = prefs.getString(alias, null) ?: return ""
        return runCatching {
            val payload = Base64.decode(encoded, Base64.NO_WRAP)
            if (payload.size <= 12) return ""
            val iv = payload.copyOfRange(0, 12)
            val encrypted = payload.copyOfRange(12, payload.size)
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(128, iv))
            String(cipher.doFinal(encrypted), Charsets.UTF_8)
        }.getOrDefault("")
    }

    fun has(alias: String): Boolean = prefs.contains(alias)

    fun hint(alias: String): String {
        val value = read(alias)
        return when {
            value.isBlank() -> ""
            value.length <= 4 -> "••••"
            else -> "••••" + value.takeLast(4)
        }
    }

    fun clear(alias: String) {
        prefs.edit().remove(alias).apply()
    }

    private fun getOrCreateKey(): SecretKey {
        val store = keyStore ?: error("AndroidKeyStore unavailable")
        (store.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.secretKey?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    companion object {
        private const val KEY_ALIAS = "refract_api_secret_key"
        const val AI_KEY = "deepseek_api_key"
        const val ASR_KEY = "asr_api_key"
    }
}
