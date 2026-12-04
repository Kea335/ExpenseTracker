package com.example.expensetracker.domain.model

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

enum class PeriodType(val title: String) {
    WEEK("Həftə"),
    MONTH("Ay"),
    YEAR("İl"),
    /** Any range of whole days the user picks. */
    CUSTOM("Aralıq")
}

/**
 * A whole calendar week (Monday first), month or year, or a [PeriodType.CUSTOM] range of
 * whole days. For the calendar types [endExclusive] follows from [start].
 */
data class Period(
    val type: PeriodType,
    val start: LocalDate,
    val endExclusive: LocalDate = calendarEnd(type, start)
) {
    init {
        require(endExclusive.isAfter(start)) { "A period has at least one day" }
    }

    /** The last day inside the period. */
    val endInclusive: LocalDate get() = endExclusive.minusDays(1)

    val dayCount: Int get() = ChronoUnit.DAYS.between(start, endExclusive).toInt()

    /** Calendar periods move by whole weeks, months or years; a custom range by its own length. */
    fun shift(steps: Long): Period = when (type) {
        PeriodType.WEEK -> Period(type, start.plusWeeks(steps))
        PeriodType.MONTH -> Period(type, start.plusMonths(steps))
        PeriodType.YEAR -> Period(type, start.plusYears(steps))
        PeriodType.CUSTOM -> {
            val days = dayCount * steps
            Period(type, start.plusDays(days), endExclusive.plusDays(days))
        }
    }

    fun previous(): Period = shift(-1)
    fun next(): Period = shift(1)

    operator fun contains(date: LocalDate): Boolean = !date.isBefore(start) && date.isBefore(endExclusive)

    fun startMillis(zone: ZoneId): Long = start.atStartOfDay(zone).toInstant().toEpochMilli()
    fun endMillisExclusive(zone: ZoneId): Long = endExclusive.atStartOfDay(zone).toInstant().toEpochMilli()

    fun label(): String = when (type) {
        PeriodType.WEEK, PeriodType.CUSTOM -> AzDates.range(start, endInclusive)
        PeriodType.MONTH -> "${AzDates.monthName(start)} ${start.year}"
        PeriodType.YEAR -> start.year.toString()
    }

    /**
     * Dative phrase for comparisons ("əvvəlki aya"); [partial] = only the same elapsed days
     * of the previous period are compared.
     */
    fun previousPhrase(partial: Boolean = false): String = when (type) {
        PeriodType.WEEK -> if (partial) "keçən həftənin eyni günlərinə" else "əvvəlki həftəyə"
        PeriodType.MONTH -> if (partial) "keçən ayın eyni günlərinə" else "əvvəlki aya"
        PeriodType.YEAR -> if (partial) "keçən ilin eyni dövrünə" else "əvvəlki ilə"
        PeriodType.CUSTOM -> when {
            partial -> "əvvəlki aralığın eyni günlərinə"
            dayCount == 1 -> "əvvəlki günə"
            else -> "əvvəlki $dayCount günə"
        }
    }

    companion object {
        fun of(type: PeriodType, date: LocalDate): Period = when (type) {
            PeriodType.WEEK -> Period(type, date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)))
            PeriodType.MONTH -> Period(type, date.withDayOfMonth(1))
            PeriodType.YEAR -> Period(type, date.withDayOfYear(1))
            PeriodType.CUSTOM -> custom(date, date)
        }

        /** A custom range with both days included; the order of the two days does not matter. */
        fun custom(first: LocalDate, last: LocalDate): Period {
            val from = minOf(first, last)
            val to = maxOf(first, last)
            return Period(PeriodType.CUSTOM, from, to.plusDays(1))
        }

        /** The [days] days that end with [today]. */
        fun lastDays(days: Int, today: LocalDate): Period = custom(today.minusDays(days - 1L), today)

        fun calendarEnd(type: PeriodType, start: LocalDate): LocalDate = when (type) {
            PeriodType.WEEK -> start.plusWeeks(1)
            PeriodType.MONTH -> start.plusMonths(1)
            PeriodType.YEAR -> start.plusYears(1)
            PeriodType.CUSTOM -> start.plusDays(1)
        }
    }
}
