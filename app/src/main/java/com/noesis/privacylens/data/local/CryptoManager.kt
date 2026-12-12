package com.noesis.privacylens.data.local

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

internal interface KeystoreAead {
    fun encrypt(plainBytes: ByteArray): Pair<ByteArray, ByteArray>
    fun decrypt(iv: ByteArray, cipherBytes: ByteArray): ByteArray
}

private object AndroidKeystoreAead : KeystoreAead {
    private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val KEY_ALIAS = "noesis_local_audit_aes_key"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val TAG_SIZE_BITS = 128

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        val existing = (keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.secretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    override fun encrypt(plainBytes: ByteArray): Pair<ByteArray, ByteArray> {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        return cipher.iv to cipher.doFinal(plainBytes)
    }

    override fun decrypt(iv: ByteArray, cipherBytes: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(TAG_SIZE_BITS, iv))
        return cipher.doFinal(cipherBytes)
    }
}

/**
 * Encrypts sensitive local audit history and user notes using an Android Keystore AES-256-GCM key.
 */
@Singleton
class CryptoManager internal constructor(
    private val aead: KeystoreAead
) {
    @Inject
    constructor() : this(AndroidKeystoreAead)

    private companion object {
        const val IV_SIZE_BYTES = 12
        const val PREFIX = "v1:"
    }

    fun encrypt(plainText: String): String {
        if (plainText.isEmpty()) return ""
        return runCatching {
            val (iv, cipherBytes) = aead.encrypt(plainText.toByteArray(Charsets.UTF_8))
            val combined = ByteArray(iv.size + cipherBytes.size)
            System.arraycopy(iv, 0, combined, 0, iv.size)
            System.arraycopy(cipherBytes, 0, combined, iv.size, cipherBytes.size)
            PREFIX + Base64.encodeToString(combined, Base64.NO_WRAP)
        }.getOrElse { err ->
            // Fail closed: never silently downgrade encrypted storage to plaintext.
            throw IllegalStateException("Android Keystore encryption failed; refusing to store unencrypted data", err)
        }
    }

    fun decrypt(storedText: String): String {
        if (storedText.isEmpty()) return ""
        if (!storedText.startsWith(PREFIX)) return storedText
        return runCatching {
            val payload = Base64.decode(storedText.removePrefix(PREFIX), Base64.NO_WRAP)
            if (payload.size <= IV_SIZE_BYTES) return@runCatching ""
            val iv = payload.copyOfRange(0, IV_SIZE_BYTES)
            val cipherBytes = payload.copyOfRange(IV_SIZE_BYTES, payload.size)
            String(aead.decrypt(iv, cipherBytes), Charsets.UTF_8)
        }.getOrElse { "" }
    }
}
