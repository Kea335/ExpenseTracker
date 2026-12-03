package com.example.expensetracker.domain.model

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import java.time.temporal.TemporalAdjusters

enum class PeriodType(val title: String) {
    WEEK("Həftə"),
    MONTH("Ay"),
    YEAR("İl")
}

/** A whole calendar week (Monday first), month or year. */
data class Period(val type: PeriodType, val start: LocalDate) {

    val endExclusive: LocalDate
        get() = when (type) {
            PeriodType.WEEK -> start.plusWeeks(1)
            PeriodType.MONTH -> start.plusMonths(1)
            PeriodType.YEAR -> start.plusYears(1)
        }

    val dayCount: Int get() = ChronoUnit.DAYS.between(start, endExclusive).toInt()

    fun shift(steps: Long): Period = Period(
        type,
        when (type) {
            PeriodType.WEEK -> start.plusWeeks(steps)
            PeriodType.MONTH -> start.plusMonths(steps)
            PeriodType.YEAR -> start.plusYears(steps)
        }
    )

    fun previous(): Period = shift(-1)
    fun next(): Period = shift(1)

    operator fun contains(date: LocalDate): Boolean = !date.isBefore(start) && date.isBefore(endExclusive)

    fun startMillis(zone: ZoneId): Long = start.atStartOfDay(zone).toInstant().toEpochMilli()
    fun endMillisExclusive(zone: ZoneId): Long = endExclusive.atStartOfDay(zone).toInstant().toEpochMilli()

    fun label(): String = when (type) {
        PeriodType.WEEK -> {
            val end = endExclusive.minusDays(1)
            if (start.month == end.month) {
                "${start.dayOfMonth}–${end.dayOfMonth} ${AzDates.monthShort(end)} ${end.year}"
            } else {
                "${start.dayOfMonth} ${AzDates.monthShort(start)} – ${end.dayOfMonth} ${AzDates.monthShort(end)} ${end.year}"
            }
        }
        PeriodType.MONTH -> "${AzDates.monthName(start)} ${start.year}"
        PeriodType.YEAR -> start.year.toString()
    }

    /** "əvvəlki həftəyə", "əvvəlki aya", "əvvəlki ilə" – used in comparisons. */
    /** Dative phrase for comparisons; [partial] = only the same elapsed days are compared. */
    fun previousPhrase(partial: Boolean = false): String = when (type) {
        PeriodType.WEEK -> if (partial) "keçən həftənin eyni günlərinə" else "əvvəlki həftəyə"
        PeriodType.MONTH -> if (partial) "keçən ayın eyni günlərinə" else "əvvəlki aya"
        PeriodType.YEAR -> if (partial) "keçən ilin eyni dövrünə" else "əvvəlki ilə"
    }

    companion object {
        fun of(type: PeriodType, date: LocalDate): Period = when (type) {
            PeriodType.WEEK -> Period(type, date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)))
            PeriodType.MONTH -> Period(type, date.withDayOfMonth(1))
            PeriodType.YEAR -> Period(type, date.withDayOfYear(1))
        }
    }
}
