package com.example.expensetracker.data.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PinSecurityTest {

    @Test
    fun hashMatchesOnlyTheSamePin() {
        val salt = PinHasher.newSalt()
        val hash = PinHasher.hash("2580", salt, iterations = 1_000)
        assertTrue(PinHasher.matches("2580", salt, 1_000, hash))
        assertFalse(PinHasher.matches("2581", salt, 1_000, hash))
        assertFalse(PinHasher.matches("", salt, 1_000, hash))
    }

    @Test
    fun saltMakesEqualPinsHashDifferently() {
        val a = PinHasher.hash("2580", PinHasher.newSalt(), 1_000)
        val b = PinHasher.hash("2580", PinHasher.newSalt(), 1_000)
        assertFalse(a.contentEquals(b))
        assertEquals(32, a.size)
    }

    @Test
    fun hashDoesNotContainThePinInPlainText() {
        val hash = PinHasher.hash("2580", PinHasher.newSalt(), 1_000)
        assertFalse(String(hash, Charsets.ISO_8859_1).contains("2580"))
    }

    @Test
    fun wellFormedMeansExactlyFourDigits() {
        assertTrue(PinRules.isWellFormed("0942"))
        assertFalse(PinRules.isWellFormed("094"))
        assertFalse(PinRules.isWellFormed("09421"))
        assertFalse(PinRules.isWellFormed("09a2"))
        assertFalse(PinRules.isWellFormed("٠٩٤٢")) // non-ASCII digits are rejected too
    }

    @Test
    fun trivialPinsAreRejected() {
        listOf("0000", "7777", "1234", "6789", "4321", "9876").forEach {
            assertNotNull("$it should be rejected", PinRules.weaknessOf(it))
        }
        listOf("2580", "1357", "1122", "9012", "0942").forEach {
            assertNull("$it should be accepted", PinRules.weaknessOf(it))
        }
    }

    @Test
    fun lockoutStartsAfterFreeAttemptsAndGrowsToACap() {
        repeat(PinRules.FREE_ATTEMPTS) { assertEquals(0L, PinRules.lockoutMillis(it)) }
        assertEquals(30_000L, PinRules.lockoutMillis(5))
        assertEquals(60_000L, PinRules.lockoutMillis(6))
        assertEquals(120_000L, PinRules.lockoutMillis(7))
        assertEquals(15 * 60_000L, PinRules.lockoutMillis(11))
        assertEquals(15 * 60_000L, PinRules.lockoutMillis(1_000))
    }
}
