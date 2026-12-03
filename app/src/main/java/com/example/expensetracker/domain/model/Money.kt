package com.example.expensetracker.domain.model

import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * Money is always kept in minor units (qəpik) as [Long] so sums never drift the way
 * Double does. Formatting is fixed to the Azerbaijani convention (1 234,50 ₼) instead
 * of the device locale, so what is shown and what is typed always agree.
 */
object Money {
    const val CURRENCY = "₼"
    private const val GROUP_SEPARATOR = ' '
    private const val MINUS = '−'

    sealed interface ParseResult {
        data class Ok(val minor: Long) : ParseResult
        data class Error(val message: String) : ParseResult
    }

    /** Accepts "12", "12,5", "12.50", "1 234,56" and "₼ 12". Rejects zero and negatives. */
    fun parse(input: String): ParseResult {
        val cleaned = input.trim()
            .replace(CURRENCY, "")
            .filterNot { it == ' ' || it == ' ' || it == ' ' }
        if (cleaned.isEmpty()) return ParseResult.Error("Məbləği daxil edin")
        if (cleaned.startsWith("-") || cleaned.startsWith(MINUS)) {
            return ParseResult.Error("Məbləğ mənfi ola bilməz")
        }
        val normalized = cleaned.replace(',', '.')
        if (!normalized.all { it.isDigit() || it == '.' }) return ParseResult.Error("Yalnız rəqəm daxil edin")
        if (normalized.count { it == '.' } > 1) return ParseResult.Error("Məbləğ düzgün yazılmayıb")

        val whole = normalized.substringBefore('.').ifEmpty { "0" }
        val fraction = if ('.' in normalized) normalized.substringAfter('.') else ""
        if (fraction.length > 2) return ParseResult.Error("Qəpik hissəsi ən çox 2 rəqəm ola bilər")
        if (whole.trimStart('0').length > 11) return ParseResult.Error("Məbləğ çox böyükdür")

        val minor = whole.toLong() * 100 + fraction.padEnd(2, '0').toLong()
        if (minor <= 0) return ParseResult.Error("Məbləğ sıfırdan böyük olmalıdır")
        return ParseResult.Ok(minor)
    }

    /** "1 234,50 ₼", "−12,00 ₼" or with [withSign] "+12,00 ₼". */
    fun format(minor: Long, withSign: Boolean = false, withCurrency: Boolean = true): String {
        val sign = when {
            minor < 0 -> MINUS.toString()
            withSign && minor > 0 -> "+"
            else -> ""
        }
        val absolute = abs(minor)
        val body = "${group(absolute / 100)},${(absolute % 100).toString().padStart(2, '0')}"
        return if (withCurrency) "$sign$body $CURRENCY" else "$sign$body"
    }

    /** Short form for chart axes and tight spaces: "850", "1,5K", "2M". */
    fun compact(minor: Long): String {
        val sign = if (minor < 0) MINUS.toString() else ""
        val value = abs(minor) / 100.0
        val body = when {
            value >= 1_000_000 -> oneDecimal(value / 1_000_000) + "M"
            value >= 1_000 -> oneDecimal(value / 1_000) + "K"
            else -> value.roundToLong().toString()
        }
        return sign + body
    }

    /** Value to pre-fill an input with: "12,5" style, never scientific notation. */
    fun toInput(minor: Long): String {
        val absolute = abs(minor)
        val whole = absolute / 100
        val fraction = absolute % 100
        return if (fraction == 0L) whole.toString() else "$whole,${fraction.toString().padStart(2, '0')}"
    }

    private fun oneDecimal(value: Double): String {
        val tenths = (value * 10).roundToLong()
        return if (tenths % 10 == 0L) (tenths / 10).toString() else "${tenths / 10},${tenths % 10}"
    }

    private fun group(value: Long): String {
        val digits = value.toString()
        val out = StringBuilder()
        digits.forEachIndexed { index, c ->
            if (index > 0 && (digits.length - index) % 3 == 0) out.append(GROUP_SEPARATOR)
            out.append(c)
        }
        return out.toString()
    }
}
