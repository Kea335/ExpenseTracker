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

    @Test
    fun `week label spans years`() {
        val week = Period.of(PeriodType.WEEK, LocalDate.of(2026, 12, 31))
        assertEquals("28 Dek 2026 – 3 Yan 2027", week.label())
    }

    @Test
    fun `custom range includes both days in either order`() {
        val range = Period.custom(LocalDate.of(2026, 12, 3), LocalDate.of(2026, 11, 28))
        assertEquals(PeriodType.CUSTOM, range.type)
        assertEquals(LocalDate.of(2026, 11, 28), range.start)
        assertEquals(LocalDate.of(2026, 12, 3), range.endInclusive)
        assertEquals(6, range.dayCount)
        assertTrue(LocalDate.of(2026, 12, 3) in range)
        assertFalse(LocalDate.of(2026, 12, 4) in range)
        assertEquals("28 Noy – 3 Dek 2026", range.label())
        assertEquals("əvvəlki 6 günə", range.previousPhrase())
    }

    @Test
    fun `custom range moves by its own length`() {
        val range = Period.custom(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 10))
        assertEquals(Period.custom(LocalDate.of(2026, 11, 21), LocalDate.of(2026, 11, 30)), range.previous())
        assertEquals(Period.custom(LocalDate.of(2026, 12, 11), LocalDate.of(2026, 12, 20)), range.next())
        assertEquals("1–10 Dek 2026", range.label())
    }

    @Test
    fun `last days end today and a single day reads as a date`() {
        val today = LocalDate.of(2026, 12, 4)
        val week = Period.lastDays(7, today)
        assertEquals(LocalDate.of(2026, 11, 28), week.start)
        assertEquals(today, week.endInclusive)
        val day = Period.custom(today, today)
        assertEquals(1, day.dayCount)
        assertEquals("4 Dekabr 2026", day.label())
        assertEquals("əvvəlki günə", day.previousPhrase())
    }
}
