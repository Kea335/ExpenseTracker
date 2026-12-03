package com.example.expensetracker.presentation

import com.example.expensetracker.presentation.components.charts.axisLabels
import com.example.expensetracker.presentation.components.charts.niceScale
import org.junit.Assert.assertEquals
import org.junit.Test

class AxisLabelsTest {

    @Test
    fun `thousands use K when the step allows it`() {
        assertEquals(listOf("0", "500", "1K", "1,5K", "2K"), axisLabels(listOf(0, 50_000, 100_000, 150_000, 200_000)))
    }

    @Test
    fun `narrow ranges never print the same label twice`() {
        val labels = axisLabels(listOf(600_000, 605_000, 610_000))
        assertEquals(listOf("6\u00A0000", "6\u00A0050", "6\u00A0100"), labels)
    }

    @Test
    fun `small steps keep decimals and negatives get a real minus`() {
        assertEquals(listOf("\u22125", "\u22122,5", "0", "2,5"), axisLabels(listOf(-500, -250, 0, 250)))
    }

    @Test
    fun `nice scale labels are always distinct`() {
        listOf(0L to 9_999L, 596_682L to 612_345L, -40_000L to 1_250_000L, 12_300_000L to 12_390_000L).forEach { (lo, hi) ->
            val labels = axisLabels(niceScale(lo, hi).ticks)
            assertEquals(labels.toString(), labels.size, labels.toSet().size)
        }
    }
}
