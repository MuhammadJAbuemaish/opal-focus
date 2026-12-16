package com.opalfocus.app.domain.engine

import java.security.MessageDigest
import java.security.SecureRandom

/**
 * Cryptographic helper for hashing and verifying the user's protection PIN.
 * Stores salted SHA-256 digests (`sha256v1:<saltHex>:<digestHex>`) instead of plaintext PINs,
 * while remaining backwards-compatible with any legacy plaintext PIN stored by older versions.
 */
object PinSecurity {

    private const val PREFIX = "sha256v1:"
    private val random = SecureRandom()

    fun hashPin(rawPin: String): String {
        val clean = rawPin.trim()
        require(clean.isNotEmpty()) { "PIN must not be blank" }
        val salt = ByteArray(16).also(random::nextBytes)
        val digest = computeDigest(salt, clean)
        return "$PREFIX${salt.toHex()}:${digest.toHex()}"
    }

    fun verifyPin(candidate: String, stored: String?): Boolean {
        if (stored.isNullOrBlank() || candidate.isBlank()) return false
        val cleanCandidate = candidate.trim()
        if (!stored.startsWith(PREFIX)) {
            return MessageDigest.isEqual(
                cleanCandidate.toByteArray(Charsets.UTF_8),
                stored.trim().toByteArray(Charsets.UTF_8)
            )
        }
        val parts = stored.removePrefix(PREFIX).split(':')
        if (parts.size != 2) return false
        val salt = hexToBytes(parts[0]) ?: return false
        val expected = hexToBytes(parts[1]) ?: return false
        val actual = computeDigest(salt, cleanCandidate)
        return MessageDigest.isEqual(actual, expected)
    }

    private fun computeDigest(salt: ByteArray, pin: String): ByteArray {
        val md = MessageDigest.getInstance("SHA-256")
        md.update(salt)
        md.update(pin.toByteArray(Charsets.UTF_8))
        return md.digest()
    }

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

    private fun hexToBytes(hex: String): ByteArray? {
        if (hex.length % 2 != 0) return null
        return runCatching {
            ByteArray(hex.length / 2) { i ->
                hex.substring(i * 2, i * 2 + 2).toInt(16).toByte()
            }
        }.getOrNull()
    }
}
