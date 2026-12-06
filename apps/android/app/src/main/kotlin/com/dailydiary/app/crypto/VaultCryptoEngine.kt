package com.dailydiary.app.crypto

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Handles Zero-Knowledge Vault encryption:
 * - Random 256-bit DEK generated on device
 * - Wrapped with user passphrase + Gmail salt (PBKDF2WithHmacSHA256 210k iters; swap to native Argon2id when C-lib bundled)
 * - Local SQLCipher key protected in Android Keystore
 * - AES-256-GCM encryption for diary photos & Drive sync snapshots
 */
object VaultCryptoEngine {
    private const val KEYSTORE_ALIAS = "daily_diary_local_master_key"
    private const val GCM_TAG_BITS = 128
    private const val GCM_IV_BYTES = 12

    fun generateDek(): ByteArray = ByteArray(32).apply { SecureRandom().nextBytes(this) }

    fun deriveKek(passphrase: String, gmail: String, saltBase64: String): SecretKey {
        val salt = ("${gmail.lowercase()}:$saltBase64").toByteArray(Charsets.UTF_8)
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, 210_000, 256)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        return SecretKeySpec(factory.generateSecret(spec).encoded, "AES")
    }

    fun wrapDek(dek: ByteArray, kek: SecretKey): String {
        val iv = ByteArray(GCM_IV_BYTES).apply { SecureRandom().nextBytes(this) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, kek, GCMParameterSpec(GCM_TAG_BITS, iv))
        val encrypted = cipher.doFinal(dek)
        return Base64.encodeToString(iv + encrypted, Base64.NO_WRAP)
    }

    fun unwrapDek(wrappedBase64: String, kek: SecretKey): ByteArray {
        val raw = Base64.decode(wrappedBase64, Base64.NO_WRAP)
        val iv = raw.copyOfRange(0, GCM_IV_BYTES)
        val ciphertext = raw.copyOfRange(GCM_IV_BYTES, raw.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, kek, GCMParameterSpec(GCM_TAG_BITS, iv))
        return cipher.doFinal(ciphertext)
    }

    fun encryptBytes(plain: ByteArray, dek: ByteArray): ByteArray {
        val iv = ByteArray(GCM_IV_BYTES).apply { SecureRandom().nextBytes(this) }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(dek, "AES"), GCMParameterSpec(GCM_TAG_BITS, iv))
        return iv + cipher.doFinal(plain)
    }

    fun decryptBytes(payload: ByteArray, dek: ByteArray): ByteArray {
        val iv = payload.copyOfRange(0, GCM_IV_BYTES)
        val ct = payload.copyOfRange(GCM_IV_BYTES, payload.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(dek, "AES"), GCMParameterSpec(GCM_TAG_BITS, iv))
        return cipher.doFinal(ct)
    }

    fun getOrCreateKeystoreKey(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(KEYSTORE_ALIAS, null) as? SecretKey)?.let { return it }

        val kg = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        kg.init(
            KeyGenParameterSpec.Builder(
                KEYSTORE_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
        )
        return kg.generateKey()
    }
}
