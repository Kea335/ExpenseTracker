package com.example.expensetracker.presentation.components.charts

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow

/**
 * Tick labels with just enough precision for the step: "1,5K" when the step allows it,
 * whole manats with grouping ("6 050") when a K label would round neighbours together.
 */
fun axisLabels(ticks: List<Long>): List<String> {
    if (ticks.isEmpty()) return emptyList()
    val step = if (ticks.size > 1) abs(ticks[1] - ticks[0]) else 100L
    val maxAbs = ticks.maxOf { abs(it) }
    fun fits(unit: Long, decimals: Int) = (step * pow10(decimals)) % unit == 0L
    val (unit, suffix) = when {
        maxAbs >= 100_000_000 && fits(100_000_000, 1) -> 100_000_000L to "M"
        maxAbs >= 100_000 && fits(100_000, 1) -> 100_000L to "K"
        else -> 100L to ""
    }
    val decimals = when {
        fits(unit, 0) -> 0
        fits(unit, 1) -> 1
        else -> 2
    }
    return ticks.map { tick ->
        val value = abs(tick)
        // Values below the unit read better plainly: "500", not "0,5K".
        val plain = unit > 100L && value < unit && value % 100 == 0L
        val tickUnit = if (plain) 100L else unit
        val tickSuffix = if (plain) "" else suffix
        val tickDecimals = if (plain) 0 else decimals
        val whole = value / tickUnit
        val fraction = (value % tickUnit) * pow10(tickDecimals) / tickUnit
        val wholeText = if (tickSuffix.isEmpty()) group(whole) else whole.toString()
        val fractionText = if (tickDecimals == 0 || fraction == 0L) "" else "," + fraction.toString().padStart(tickDecimals, '0').trimEnd('0')
        (if (tick < 0) "\u2212" else "") + wholeText + fractionText + tickSuffix
    }
}

private fun pow10(n: Int): Long = when (n) { 0 -> 1L; 1 -> 10L; else -> 100L }

private fun group(value: Long): String =
    value.toString().reversed().chunked(3).joinToString("\u00A0").reversed()

/** Axis range and clean tick values (in qəpik), at least 1 ₼ apart. */
data class AxisScale(val min: Long, val max: Long, val ticks: List<Long>) {
    val span: Long get() = (max - min).coerceAtLeast(1)
    fun fraction(value: Long): Float = (value - min).toFloat() / span
}

fun niceScale(minValue: Long, maxValue: Long, targetTicks: Int = 4): AxisScale {
    var lo = minOf(minValue, maxValue)
    var hi = maxOf(minValue, maxValue)
    if (lo == hi) {
        if (hi == 0L) {
            hi = 100
        } else {
            val pad = maxOf(abs(hi) / 10, 100)
            lo -= pad
            hi += pad
        }
    }
    val rawStep = (hi - lo).toDouble() / targetTicks
    val magnitude = 10.0.pow(floor(log10(rawStep)))
    val normalized = rawStep / magnitude
    val nice = when {
        normalized <= 1.0 -> 1.0
        normalized <= 2.0 -> 2.0
        normalized <= 2.5 -> 2.5
        normalized <= 5.0 -> 5.0
        else -> 10.0
    }
    val step = (nice * magnitude).toLong().coerceAtLeast(100)
    val start = Math.floorDiv(lo, step) * step
    val end = -Math.floorDiv(-hi, step) * step
    val ticks = generateSequence(start) { it + step }.takeWhile { it <= end }.toList()
    return AxisScale(start, end, ticks)
}
