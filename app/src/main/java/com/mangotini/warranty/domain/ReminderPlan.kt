package com.mangotini.warranty.domain

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/** Pure reminder timing. The alarm scheduler only carries out this plan. */
object ReminderPlan {
    val ALLOWED_LEAD_DAYS = listOf(7, 14, 30, 60)
    const val DEFAULT_LEAD_DAYS = 30
    const val REMINDER_HOUR = 9

    fun normaliseLeadDays(value: Int): Int =
        if (value in ALLOWED_LEAD_DAYS) value else DEFAULT_LEAD_DAYS

    /**
     * The instant to show the one reminder, or null when it should not be scheduled.
     * A reminder is set for 09:00 local time on (end date - lead days). If that moment
     * has passed but the warranty has not ended, it runs shortly after the app opens.
     */
    fun scheduleInstant(
        endDate: LocalDate,
        leadDays: Int,
        now: Instant,
        zone: ZoneId
    ): Instant? {
        val today = now.atZone(zone).toLocalDate()
        if (endDate.isBefore(today)) return null
        val targetDate = endDate.minusDays(leadDays.toLong())
        val target = targetDate.atTime(REMINDER_HOUR, 0).atZone(zone).toInstant()
        return if (target.isAfter(now)) target else now.plusSeconds(10)
    }

    fun notificationTitle(endDate: LocalDate, today: LocalDate): String {
        val days = ChronoUnit.DAYS.between(today, endDate)
        return when (days) {
            0L -> "Warranty ends today"
            1L -> "Warranty ends tomorrow"
            else -> "Warranty ends in $days days"
        }
    }

    fun notificationBody(name: String, endDate: LocalDate): String =
        "$name ends on ${WarrantyMath.formatDate(endDate)}."
}
