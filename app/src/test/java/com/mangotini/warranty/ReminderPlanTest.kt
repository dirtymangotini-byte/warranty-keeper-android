package com.mangotini.warranty

import com.mangotini.warranty.domain.ReminderPlan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

class ReminderPlanTest {
    private val utc = ZoneOffset.UTC

    @Test
    fun leadDaysAreLimitedToAllowedValues() {
        assertEquals(listOf(7, 14, 30, 60), ReminderPlan.ALLOWED_LEAD_DAYS)
        assertEquals(30, ReminderPlan.normaliseLeadDays(30))
        assertEquals(30, ReminderPlan.normaliseLeadDays(1))
        assertEquals(7, ReminderPlan.normaliseLeadDays(7))
        assertEquals(60, ReminderPlan.normaliseLeadDays(60))
    }

    @Test
    fun schedulesNineAmOnEndDateMinusLeadTime() {
        val now = Instant.parse("2026-12-28T08:00:00Z")
        val end = LocalDate.of(2027, 2, 1)
        val runAt = ReminderPlan.scheduleInstant(end, 30, now, utc)
        assertEquals(Instant.parse("2027-01-02T09:00:00Z"), runAt)
    }

    @Test
    fun pastWindowButActiveRunsSoon() {
        val now = Instant.parse("2026-12-28T08:00:00Z")
        val end = LocalDate.of(2027, 1, 5)
        val runAt = ReminderPlan.scheduleInstant(end, 30, now, utc)
        assertEquals(now.plusSeconds(10), runAt)
        assertTrue(runAt!!.isAfter(now))
    }

    @Test
    fun expiredItemGetsNoReminder() {
        val now = Instant.parse("2026-12-28T08:00:00Z")
        assertNull(ReminderPlan.scheduleInstant(LocalDate.of(2026, 12, 27), 7, now, utc))
    }

    @Test
    fun reminderTextUsesLocalToday() {
        val today = LocalDate.of(2026, 12, 28)
        assertEquals("Warranty ends today", ReminderPlan.notificationTitle(today, today))
        assertEquals("Warranty ends tomorrow", ReminderPlan.notificationTitle(today.plusDays(1), today))
        assertEquals("Warranty ends in 12 days", ReminderPlan.notificationTitle(today.plusDays(12), today))
        assertTrue(
            ReminderPlan.notificationBody("Oven", LocalDate.of(2027, 1, 9))
                .startsWith("Oven ends on ")
        )
    }

    @Test
    fun timeZoneIsUsedForNineAm() {
        val zone = ZoneId.of("Europe/London")
        val now = Instant.parse("2026-12-28T08:00:00Z")
        val runAt = ReminderPlan.scheduleInstant(LocalDate.of(2027, 1, 27), 30, now, zone)
        // 09:00 GMT in January is 09:00 UTC.
        assertEquals(Instant.parse("2026-12-28T09:00:00Z"), runAt)
    }
}
