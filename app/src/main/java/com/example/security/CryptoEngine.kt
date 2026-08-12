package com.example.security

import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Military-grade AES-256-GCM Encryption & E2EE Cryptographic Utilities.
 */
object CryptoEngine {
    private const val AES_KEY_SIZE = 256
    private const val GCM_IV_LENGTH = 12
    private const val GCM_TAG_LENGTH = 128
    private const val ALGORITHM = "AES/GCM/NoPadding"

    // Default master session key derived for demonstration and local encrypted storage
    private var masterSessionKey: SecretKey = generateAesKey("CypherMessengerDefaultSecretPassphrase2026")

    fun generateAesKey(seed: String): SecretKey {
        val digest = MessageDigest.getInstance("SHA-256")
        val keyBytes = digest.digest(seed.toByteArray(Charsets.UTF_8))
        return SecretKeySpec(keyBytes, "AES")
    }

    fun generateRandomKey(): SecretKey {
        val keyGen = KeyGenerator.getInstance("AES")
        keyGen.init(AES_KEY_SIZE)
        return keyGen.generateKey()
    }

    /**
     * Encrypts plaintext into AES-256-GCM format.
     * Output format: CYPHER_E2EE:<IV_BASE64>:<CIPHERTEXT_BASE64>
     */
    fun encryptMessage(plainText: String, customKey: SecretKey = masterSessionKey): String {
        return try {
            val cipher = Cipher.getInstance(ALGORITHM)
            val iv = ByteArray(GCM_IV_LENGTH)
            SecureRandom().nextBytes(iv)
            val gcmSpec = GCMParameterSpec(GCM_TAG_LENGTH, iv)
            cipher.init(Cipher.ENCRYPT_MODE, customKey, gcmSpec)

            val cipherTextBytes = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
            val ivBase64 = Base64.encodeToString(iv, Base64.NO_WRAP)
            val cipherBase64 = Base64.encodeToString(cipherTextBytes, Base64.NO_WRAP)

            "CYPHER_E2EE:$ivBase64:$cipherBase64"
        } catch (e: Exception) {
            e.printStackTrace()
            plainText
        }
    }

    /**
     * Decrypts ciphertext in CYPHER_E2EE format.
     */
    fun decryptMessage(encryptedPayload: String, customKey: SecretKey = masterSessionKey): String {
        if (!encryptedPayload.startsWith("CYPHER_E2EE:")) return encryptedPayload
        return try {
            val parts = encryptedPayload.split(":")
            if (parts.size < 3) return encryptedPayload

            val ivBytes = Base64.decode(parts[1], Base64.NO_WRAP)
            val cipherBytes = Base64.decode(parts[2], Base64.NO_WRAP)

            val cipher = Cipher.getInstance(ALGORITHM)
            val gcmSpec = GCMParameterSpec(GCM_TAG_LENGTH, ivBytes)
            cipher.init(Cipher.DECRYPT_MODE, customKey, gcmSpec)

            val decryptedBytes = cipher.doFinal(cipherBytes)
            String(decryptedBytes, Charsets.UTF_8)
        } catch (e: Exception) {
            "[قفل شده / Decryption Failed]"
        }
    }

    /**
     * Generates a 64-character SHA-256 Public Key Fingerprint for visual verification.
     */
    fun getFingerprint(keyData: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val hash = digest.digest(keyData.toByteArray(Charsets.UTF_8))
        return hash.joinToString("") { "%02X".format(it) }.chunked(4).joinToString(" ")
    }

    /**
     * Safety numbers generation (similar to Signal key verification).
     */
    fun generateSafetyNumber(myPubKey: String, peerPubKey: String): String {
        val combined = if (myPubKey < peerPubKey) myPubKey + peerPubKey else peerPubKey + myPubKey
        val digest = MessageDigest.getInstance("SHA-256")
        val hash = digest.digest(combined.toByteArray(Charsets.UTF_8))
        val numberString = hash.map { (it.toInt() and 0xFF) % 10 }.joinToString("")
        return numberString.take(30).chunked(5).joinToString(" - ")
    }
}
