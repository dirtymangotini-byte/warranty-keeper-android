package com.mangotini.warranty.domain

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.temporal.ChronoUnit

/** Calendar-date rules for warranties. Pure Kotlin, so unit tests cover them directly. */
object WarrantyMath {
    /** Purchase date plus months. A day past the end of a short month moves to its last day. */
    fun calculatedEnd(purchaseDate: LocalDate, months: Int): LocalDate =
        purchaseDate.plusMonths(months.toLong())

    fun daysLeft(endDate: LocalDate, today: LocalDate): Long =
        ChronoUnit.DAYS.between(today, endDate)

    fun isInWarranty(endDate: LocalDate, today: LocalDate): Boolean =
        !endDate.isBefore(today)

    fun isEndingSoon(endDate: LocalDate, today: LocalDate, leadDays: Int): Boolean =
        isInWarranty(endDate, today) && !endDate.isAfter(today.plusDays(leadDays.toLong()))

    fun statusText(daysLeft: Long): String = when {
        daysLeft == 0L -> "Ends today"
        daysLeft == 1L -> "1 day left"
        daysLeft > 1L -> "$daysLeft days left"
        daysLeft == -1L -> "Expired yesterday"
        else -> "Expired ${-daysLeft} days ago"
    }

    fun formatDate(date: LocalDate): String =
        date.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))

    fun formatIso(date: LocalDate): String = date.toString()

    fun parseIso(value: String): LocalDate = LocalDate.parse(value)
}
