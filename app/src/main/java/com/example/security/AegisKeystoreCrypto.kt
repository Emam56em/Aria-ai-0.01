package com.example.security

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

private const val ANDROID_KEYSTORE = "AndroidKeyStore"
private const val DEFAULT_KEY_ALIAS = "aegis_ai_master_gcm_v1"
private const val AES_GCM_TRANSFORMATION = "AES/GCM/NoPadding"
private const val GCM_TAG_BITS = 128
private const val GCM_IV_BYTES = 12
private const val ENCRYPTED_PREFIX = "v1:"

interface AegisCipher {
    fun encrypt(plainText: String): String
    fun decrypt(cipherText: String): String
    fun isKeyAvailable(): Boolean
}

/**
 * Hardware-backed Android Keystore AES-256-GCM cipher.
 */
class AndroidKeystoreCipher(
    private val keyAlias: String = DEFAULT_KEY_ALIAS,
) : AegisCipher {

    private fun getOrCreateKey(): SecretKey {
        val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = (ks.getEntry(keyAlias, null) as? KeyStore.SecretKeyEntry)?.secretKey
        if (existing != null) return existing

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            keyAlias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .build()
        generator.init(spec)
        return generator.generateKey()
    }

    override fun isKeyAvailable(): Boolean = runCatching { getOrCreateKey() }.isSuccess

    override fun encrypt(plainText: String): String {
        val key = getOrCreateKey()
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val iv = cipher.iv
        val cipherBytes = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
        val ctB64 = Base64.encodeToString(cipherBytes, Base64.NO_WRAP)
        return "$ENCRYPTED_PREFIX$ivB64:$ctB64"
    }

    override fun decrypt(cipherText: String): String {
        if (!cipherText.startsWith(ENCRYPTED_PREFIX)) return cipherText
        val payload = cipherText.removePrefix(ENCRYPTED_PREFIX)
        val sep = payload.indexOf(':')
        require(sep > 0) { "Invalid encrypted envelope format." }
        val iv = Base64.decode(payload.substring(0, sep), Base64.NO_WRAP)
        val ct = Base64.decode(payload.substring(sep + 1), Base64.NO_WRAP)
        val key = getOrCreateKey()
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        return String(cipher.doFinal(ct), Charsets.UTF_8)
    }
}

/**
 * Pure JVM AES-256-GCM cipher used in local unit/Robolectric tests where AndroidKeyStore is absent.
 */
class AesGcmSecretKeyCipher(
    keyBytes: ByteArray = ByteArray(32).apply { SecureRandom().nextBytes(this) },
) : AegisCipher {
    private val secretKey: SecretKey = SecretKeySpec(keyBytes.copyOf(32), "AES")
    private val random = SecureRandom()

    override fun isKeyAvailable(): Boolean = true

    override fun encrypt(plainText: String): String {
        val iv = ByteArray(GCM_IV_BYTES).also { random.nextBytes(it) }
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
        val cipherBytes = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
        val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
        val ctB64 = Base64.encodeToString(cipherBytes, Base64.NO_WRAP)
        return "$ENCRYPTED_PREFIX$ivB64:$ctB64"
    }

    override fun decrypt(cipherText: String): String {
        if (!cipherText.startsWith(ENCRYPTED_PREFIX)) return cipherText
        val payload = cipherText.removePrefix(ENCRYPTED_PREFIX)
        val sep = payload.indexOf(':')
        require(sep > 0) { "Invalid encrypted envelope format." }
        val iv = Base64.decode(payload.substring(0, sep), Base64.NO_WRAP)
        val ct = Base64.decode(payload.substring(sep + 1), Base64.NO_WRAP)
        val cipher = Cipher.getInstance(AES_GCM_TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
        return String(cipher.doFinal(ct), Charsets.UTF_8)
    }
}
