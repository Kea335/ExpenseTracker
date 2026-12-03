package com.example.expensetracker.domain

import com.example.expensetracker.domain.model.Money
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MoneyTest {

    private fun ok(input: String): Long = (Money.parse(input) as Money.ParseResult.Ok).minor
    private fun isError(input: String) = Money.parse(input) is Money.ParseResult.Error

    @Test
    fun `accepts comma and dot decimals`() {
        assertEquals(1250L, ok("12,50"))
        assertEquals(1250L, ok("12.5"))
        assertEquals(1200L, ok("12"))
        assertEquals(50L, ok(",5"))
        assertEquals(1200L, ok("12."))
    }

    @Test
    fun `ignores spaces, grouping and currency sign`() {
        assertEquals(123456L, ok("1 234,56"))
        assertEquals(123456L, ok("1 234,56"))
        assertEquals(1000L, ok("₼ 10"))
    }

    @Test
    fun `rejects bad input`() {
        assertTrue(isError(""))
        assertTrue(isError("0"))
        assertTrue(isError("0,00"))
        assertTrue(isError("-5"))
        assertTrue(isError("12,345"))
        assertTrue(isError("1.2.3"))
        assertTrue(isError("abc"))
        assertTrue(isError("123456789012345"))
    }

    @Test
    fun `formats in Azerbaijani style`() {
        assertEquals("1 234,56 ₼", Money.format(123456))
        assertEquals("0,05 ₼", Money.format(5))
        assertEquals("−12,00 ₼", Money.format(-1200))
        assertEquals("+12,00 ₼", Money.format(1200, withSign = true))
        assertEquals("1 000 000,00", Money.format(100_000_000, withCurrency = false))
    }

    @Test
    fun `input text never uses scientific notation`() {
        assertEquals("10000000", Money.toInput(1_000_000_000))
        assertEquals("12,50", Money.toInput(1250))
        assertEquals("12", Money.toInput(1200))
    }

    @Test
    fun `compact axis labels`() {
        assertEquals("850", Money.compact(85_000))
        assertEquals("1,5K", Money.compact(150_000))
        assertEquals("2K", Money.compact(200_000))
        assertEquals("1,2M", Money.compact(120_000_000))
    }

    @Test
    fun `parse and format round trip`() {
        listOf(1L, 99L, 100L, 12345L, 987654321L).forEach { minor ->
            assertEquals(minor, ok(Money.format(minor)))
            assertEquals(minor, ok(Money.toInput(minor)))
        }
    }
}
