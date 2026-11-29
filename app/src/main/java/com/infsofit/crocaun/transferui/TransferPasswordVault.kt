package com.infsofit.crocaun.transferui

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Stores the most recently entered Croc passwords encrypted with a device-bound Android Keystore key. */
internal class TransferPasswordVault(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE)

    fun loadSendPassword(): String = load(SEND_KEY)

    fun saveSendPassword(value: String): Boolean = save(SEND_KEY, value)

    fun loadReceivePassword(): String = load(RECEIVE_KEY)

    fun saveReceivePassword(value: String): Boolean = save(RECEIVE_KEY, value)

    private fun load(name: String): String {
        val encoded = preferences.getString(name, null) ?: return ""
        return runCatching {
            val payload = Base64.decode(encoded, Base64.NO_WRAP)
            require(payload.size > IV_BYTES)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(name), GCMParameterSpec(TAG_BITS, payload, 0, IV_BYTES))
            cipher.updateAAD(name.toByteArray(Charsets.UTF_8))
            String(cipher.doFinal(payload, IV_BYTES, payload.size - IV_BYTES), Charsets.UTF_8)
        }.getOrElse {
            preferences.edit().remove(name).apply()
            ""
        }
    }

    private fun save(name: String, value: String): Boolean {
        if (value.isEmpty()) {
            return runCatching {
                preferences.edit().remove(name).apply()
                true
            }.getOrDefault(false)
        }
        return runCatching {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey(name))
            cipher.updateAAD(name.toByteArray(Charsets.UTF_8))
            val encrypted = cipher.doFinal(value.toByteArray(Charsets.UTF_8))
            val payload = cipher.iv + encrypted
            preferences.edit().putString(name, Base64.encodeToString(payload, Base64.NO_WRAP)).apply()
            true
        }.getOrDefault(false)
    }

    private fun getOrCreateKey(name: String): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEY_STORE).apply { load(null) }
        (keyStore.getKey(name, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEY_STORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                name,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build(),
        )
        return generator.generateKey()
    }

    private companion object {
        const val PREFERENCES = "crocaun-transfer-secrets"
        const val SEND_KEY = "last-send-password"
        const val RECEIVE_KEY = "last-receive-password"
        const val ANDROID_KEY_STORE = "AndroidKeyStore"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_BYTES = 12
        const val TAG_BITS = 128
    }
}
