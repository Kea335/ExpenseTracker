package com.example.expensetracker.domain

import com.example.expensetracker.domain.model.Period
import com.example.expensetracker.domain.model.PeriodType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class PeriodTest {

    @Test
    fun `week starts on Monday even when today is Sunday`() {
        val sunday = LocalDate.of(2026, 12, 6)
        val week = Period.of(PeriodType.WEEK, sunday)
        assertEquals(LocalDate.of(2026, 11, 30), week.start)
        assertEquals(LocalDate.of(2026, 12, 7), week.endExclusive)
        assertTrue(sunday in week)
        assertFalse(LocalDate.of(2026, 12, 7) in week)
    }

    @Test
    fun `month and year cover whole calendar periods`() {
        val month = Period.of(PeriodType.MONTH, LocalDate.of(2026, 2, 17))
        assertEquals(LocalDate.of(2026, 2, 1), month.start)
        assertEquals(28, month.dayCount)
        assertEquals("Fevral 2026", month.label())

        val year = Period.of(PeriodType.YEAR, LocalDate.of(2024, 7, 1))
        assertEquals(366, year.dayCount)
        assertEquals("2024", year.label())
    }

    @Test
    fun `shifting moves by whole periods`() {
        val dec = Period.of(PeriodType.MONTH, LocalDate.of(2026, 12, 3))
        assertEquals(LocalDate.of(2026, 11, 1), dec.previous().start)
        assertEquals(LocalDate.of(2027, 1, 1), dec.next().start)
        assertEquals("Yanvar 2027", dec.next().label())
    }

    @Test
    fun `week label spans months`() {
        val week = Period.of(PeriodType.WEEK, LocalDate.of(2026, 12, 2))
        assertEquals("30 Noy – 6 Dek 2026", week.label())
    }
}
