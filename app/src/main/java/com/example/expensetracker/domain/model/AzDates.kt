package com.example.expensetracker.domain.model

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId

/** Azerbaijani date wording, independent of the device language. */
object AzDates {
    private val months = listOf(
        "Yanvar", "Fevral", "Mart", "Aprel", "May", "İyun",
        "İyul", "Avqust", "Sentyabr", "Oktyabr", "Noyabr", "Dekabr"
    )
    private val monthsShort = listOf(
        "Yan", "Fev", "Mar", "Apr", "May", "İyn",
        "İyl", "Avq", "Sen", "Okt", "Noy", "Dek"
    )
    private val weekdays = listOf(
        "Bazar ertəsi", "Çərşənbə axşamı", "Çərşənbə", "Cümə axşamı", "Cümə", "Şənbə", "Bazar"
    )
    private val weekdaysShort = listOf("B.e", "Ç.a", "Çər", "C.a", "Cüm", "Şən", "Baz")
    private val weekdayLetters = listOf("B", "Ç", "Ç", "C", "C", "Ş", "B")

    fun monthName(date: LocalDate): String = months[date.monthValue - 1]
    fun monthShort(date: LocalDate): String = monthsShort[date.monthValue - 1]
    fun weekday(day: DayOfWeek): String = weekdays[day.value - 1]
    fun weekdayShort(day: DayOfWeek): String = weekdaysShort[day.value - 1]
    fun weekdayLetter(day: DayOfWeek): String = weekdayLetters[day.value - 1]

    fun toDate(timestamp: Long, zone: ZoneId = ZoneId.systemDefault()): LocalDate =
        Instant.ofEpochMilli(timestamp).atZone(zone).toLocalDate()

    fun toDateTime(timestamp: Long, zone: ZoneId = ZoneId.systemDefault()): LocalDateTime =
        Instant.ofEpochMilli(timestamp).atZone(zone).toLocalDateTime()

    /** "3 Dekabr 2026" */
    fun full(date: LocalDate): String = "${date.dayOfMonth} ${monthName(date)} ${date.year}"

    /** "3 Dek" */
    fun short(date: LocalDate): String = "${date.dayOfMonth} ${monthShort(date)}"

    /** "3–9 Dek 2026", "30 Noy – 6 Dek 2026", "29 Dek 2026 – 4 Yan 2027"; one day reads as [full]. */
    fun range(first: LocalDate, last: LocalDate): String = when {
        first == last -> full(first)
        first.year != last.year -> "${short(first)} ${first.year} – ${short(last)} ${last.year}"
        first.month == last.month -> "${first.dayOfMonth}–${last.dayOfMonth} ${monthShort(last)} ${last.year}"
        else -> "${short(first)} – ${short(last)} ${last.year}"
    }

    /** "Bu gün", "Dünən", "1 Dekabr, Bazar ertəsi" (year added when not the current one). */
    fun dayHeader(date: LocalDate, today: LocalDate): String = when (date) {
        today -> "Bu gün"
        today.minusDays(1) -> "Dünən"
        today.plusDays(1) -> "Sabah"
        else -> buildString {
            append("${date.dayOfMonth} ${monthName(date)}")
            if (date.year != today.year) append(" ${date.year}")
            append(", ${weekday(date.dayOfWeek)}")
        }
    }

    /** "14:05" */
    fun time(timestamp: Long, zone: ZoneId = ZoneId.systemDefault()): String {
        val t = toDateTime(timestamp, zone)
        return "%02d:%02d".format(t.hour, t.minute)
    }
}
