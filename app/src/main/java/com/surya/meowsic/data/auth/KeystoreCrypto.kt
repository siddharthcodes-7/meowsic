package com.surya.meowsic.data.auth

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Android Keystore AES-256-GCM helper for encrypting sensitive local credentials at rest.
 * Format: "v1:" + Base64(12-byte IV || GCM ciphertext+tag).
 */
object KeystoreCrypto {

    private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val KEY_ALIAS = "meowsic_yt_auth_aes256"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val KEY_SIZE_BITS = 256
    private const val IV_LENGTH_BYTES = 12
    private const val TAG_LENGTH_BITS = 128
    private const val FORMAT_PREFIX = "v1:"

    /**
     * Encrypts [plaintext] using the hardware/Keystore-backed AES-256-GCM key.
     * Returns null if Keystore operations fail rather than persisting cleartext.
     */
    fun encrypt(plaintext: String): String? {
        if (plaintext.isEmpty()) return null
        return runCatching {
            val key = getOrCreateSecretKey()
            encryptWithKey(plaintext, key)
        }.getOrNull()
    }

    /**
     * Decrypts a previously encrypted payload produced by [encrypt].
     * Returns null on malformed input, tampering, or invalidated Keystore key.
     */
    fun decrypt(encodedPayload: String): String? {
        if (!encodedPayload.startsWith(FORMAT_PREFIX)) return null
        return runCatching {
            val key = getExistingSecretKey() ?: return@runCatching null
            decryptWithKey(encodedPayload, key)
        }.getOrElse {
            null
        }
    }

    /**
     * Deletes the Keystore key alias so old ciphertext cannot be decrypted after sign-out.
     */
    fun clearKey() {
        runCatching {
            val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
            if (keyStore.containsAlias(KEY_ALIAS)) {
                keyStore.deleteEntry(KEY_ALIAS)
            }
        }
    }

    internal fun encryptWithKey(plaintext: String, key: SecretKey): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val iv = cipher.iv
        require(iv != null && iv.size == IV_LENGTH_BYTES) {
            "Unexpected GCM IV length: ${iv?.size ?: -1}"
        }
        val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        val combined = ByteArray(IV_LENGTH_BYTES + ciphertext.size)
        System.arraycopy(iv, 0, combined, 0, IV_LENGTH_BYTES)
        System.arraycopy(ciphertext, 0, combined, IV_LENGTH_BYTES, ciphertext.size)
        return FORMAT_PREFIX + Base64.getEncoder().encodeToString(combined)
    }

    internal fun decryptWithKey(encodedPayload: String, key: SecretKey): String? {
        if (!encodedPayload.startsWith(FORMAT_PREFIX)) return null
        return runCatching {
            val raw = Base64.getDecoder().decode(encodedPayload.removePrefix(FORMAT_PREFIX))
            val minTagBytes = TAG_LENGTH_BITS / 8
            if (raw.size <= IV_LENGTH_BYTES + minTagBytes) return@runCatching null

            val iv = raw.copyOfRange(0, IV_LENGTH_BYTES)
            val ciphertext = raw.copyOfRange(IV_LENGTH_BYTES, raw.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(TAG_LENGTH_BITS, iv))
            String(cipher.doFinal(ciphertext), Charsets.UTF_8)
        }.getOrNull()
    }

    private fun getExistingSecretKey(): SecretKey? {
        val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        if (!keyStore.containsAlias(KEY_ALIAS)) return null
        return keyStore.getKey(KEY_ALIAS, null) as? SecretKey
    }

    private fun getOrCreateSecretKey(): SecretKey {
        getExistingSecretKey()?.let { return it }
        val keyGenerator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            KEYSTORE_PROVIDER
        )
        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(KEY_SIZE_BITS)
            .setRandomizedEncryptionRequired(true)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }
}
