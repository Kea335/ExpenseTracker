package com.example.expensetracker.data.security

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * The PIN is never stored: only a salted PBKDF2 hash of it. (The old lock kept the PIN
 * itself in plain text in the settings file.)
 */
object PinHasher {
    const val ITERATIONS = 120_000
    private const val KEY_BITS = 256
    private const val ALGORITHM = "PBKDF2WithHmacSHA256"

    fun newSalt(): ByteArray = ByteArray(16).also { SecureRandom().nextBytes(it) }

    fun hash(pin: String, salt: ByteArray, iterations: Int = ITERATIONS): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, iterations, KEY_BITS)
        return try {
            SecretKeyFactory.getInstance(ALGORITHM).generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    /** Constant-time comparison, so timing does not leak how many bytes matched. */
    fun matches(pin: String, salt: ByteArray, iterations: Int, expected: ByteArray): Boolean =
        MessageDigest.isEqual(hash(pin, salt, iterations), expected)
}

object PinRules {
    const val LENGTH = 4

    /** Wrong PINs allowed before the first timed lockout. */
    const val FREE_ATTEMPTS = 5
    private const val FIRST_LOCKOUT_MS = 30_000L
    private const val MAX_LOCKOUT_MS = 15 * 60_000L

    fun isWellFormed(pin: String): Boolean = pin.length == LENGTH && pin.all { it in '0'..'9' }

    /** A reason to reject a PIN that is trivial to guess, or null if it is fine. */
    fun weaknessOf(pin: String): String? {
        if (!isWellFormed(pin)) return "PIN $LENGTH rəqəmdən ibarət olmalıdır"
        if (pin.toSet().size == 1) return "Bütün rəqəmlər eynidir — asan təxmin edilir"
        val steps = pin.zipWithNext { a, b -> b - a }.toSet()
        if (steps == setOf(1) || steps == setOf(-1)) return "Ardıcıl rəqəmlər asan təxmin edilir"
        return null
    }

    /** 0 while free attempts remain, then 30 s, 1 min, 2 min … capped at 15 min. */
    fun lockoutMillis(failures: Int): Long {
        if (failures < FREE_ATTEMPTS) return 0
        val doublings = minOf(failures - FREE_ATTEMPTS, 6)
        return minOf(FIRST_LOCKOUT_MS shl doublings, MAX_LOCKOUT_MS)
    }
}
