package com.example.data.security

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Cryptographic utilities for Max Task:
 * - Salted PBKDF2-HMAC-SHA256 hashing & constant-time verification for admin credentials
 *   stored server-side in Firestore (/admin_security/config). No credentials are ever
 *   hardcoded in the APK.
 * - SHA-256 hashing for duplicate task-proof fingerprinting.
 */
object AdminCrypto {
    const val DEFAULT_ITERATIONS = 120_000
    private const val KEY_LENGTH_BITS = 256
    private const val SALT_BYTES = 16

    data class HashedSecret(
        val hashHex: String,
        val saltHex: String,
        val iterations: Int
    )

    fun hashPassword(password: String, iterations: Int = DEFAULT_ITERATIONS): HashedSecret {
        val salt = ByteArray(SALT_BYTES)
        SecureRandom().nextBytes(salt)
        val hash = pbkdf2(password, salt, iterations)
        return HashedSecret(
            hashHex = hash.toHex(),
            saltHex = salt.toHex(),
            iterations = iterations
        )
    }

    fun verifyPassword(
        candidate: String,
        expectedHashHex: String,
        saltHex: String,
        iterations: Int
    ): Boolean {
        if (candidate.isEmpty() || expectedHashHex.isBlank() || saltHex.isBlank()) return false
        val salt = saltHex.hexToBytesOrNull() ?: return false
        val expected = expectedHashHex.hexToBytesOrNull() ?: return false
        val computed = pbkdf2(candidate, salt, iterations.coerceIn(10_000, 500_000))
        return MessageDigest.isEqual(computed, expected)
    }

    fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(input.trim().lowercase().toByteArray(Charsets.UTF_8))
        return digest.toHex()
    }

    fun generateReferralCode(uid: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(uid.toByteArray(Charsets.UTF_8))
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val sb = StringBuilder("MX")
        for (i in 0 until 6) {
            val idx = (digest[i].toInt() and 0xFF) % alphabet.length
            sb.append(alphabet[idx])
        }
        return sb.toString()
    }

    private fun pbkdf2(password: String, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(password.toCharArray(), salt, iterations, KEY_LENGTH_BITS)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

    private fun String.hexToBytesOrNull(): ByteArray? {
        if (length % 2 != 0) return null
        return try {
            ByteArray(length / 2) { i ->
                substring(i * 2, i * 2 + 2).toInt(16).toByte()
            }
        } catch (_: NumberFormatException) {
            null
        }
    }
}
