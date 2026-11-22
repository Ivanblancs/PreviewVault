package com.example.previewvault.core.crypto

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

/**
 * Owns the two Android Keystore keys: a non-exportable AES-256 key for payload encryption and a
 * separate HMAC-SHA256 key for dedupe signatures. Whether a key is hardware-backed depends on the
 * device; that is not claimed. Keys are not bound to user authentication so that background capture
 * keeps working while the phone is locked.
 */
class KeystoreKeys(
    private val aesAlias: String = AES_ALIAS,
    private val hmacAlias: String = HMAC_ALIAS,
) {
    private val lock = Any()
    private var aesKey: SecretKey? = null
    private var hmacKey: SecretKey? = null

    fun aesKey(): SecretKey = synchronized(lock) {
        aesKey ?: loadOrCreate(aesAlias, aes = true).also { aesKey = it }
    }

    fun hmacKey(): SecretKey = synchronized(lock) {
        hmacKey ?: loadOrCreate(hmacAlias, aes = false).also { hmacKey = it }
    }

    /**
     * Deletes both keys so fresh ones are generated on next use. Only called after the user has
     * explicitly confirmed clearing history, because existing ciphertext becomes unreadable.
     */
    fun reset() = synchronized(lock) {
        val store = keyStore()
        listOf(aesAlias, hmacAlias).forEach { alias ->
            if (store.containsAlias(alias)) store.deleteEntry(alias)
        }
        aesKey = null
        hmacKey = null
    }

    private fun keyStore(): KeyStore = KeyStore.getInstance(PROVIDER).apply { load(null) }

    private fun loadOrCreate(alias: String, aes: Boolean): SecretKey {
        val store = keyStore()
        (store.getKey(alias, null) as? SecretKey)?.let { return it }
        return if (aes) {
            val spec = KeyGenParameterSpec.Builder(
                alias,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
            KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, PROVIDER).apply { init(spec) }.generateKey()
        } else {
            val spec = KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_SIGN).build()
            KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_HMAC_SHA256, PROVIDER).apply { init(spec) }.generateKey()
        }
    }

    companion object {
        const val PROVIDER = "AndroidKeyStore"
        const val AES_ALIAS = "previewvault_local_aes_v1"
        const val HMAC_ALIAS = "previewvault_dedupe_hmac_v1"
    }
}
