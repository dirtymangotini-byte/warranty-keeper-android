package com.mangotini.warranty.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.mangotini.warranty.data.SettingsRepository
import com.mangotini.warranty.data.WarrantyItem
import com.mangotini.warranty.data.WarrantyRepository
import com.mangotini.warranty.domain.ReminderPlan
import kotlinx.coroutines.flow.first
import java.time.Instant
import java.time.ZoneId

/** The app talks to reminders through this, so the emulator journey can use a fake. */
interface ReminderScheduler {
    suspend fun scheduleFor(item: WarrantyItem)
    suspend fun cancel(itemId: String)
    suspend fun reconcileAll()
    suspend fun cancelAll()
}

/**
 * One inexact system alarm per item. It needs no exact-alarm permission. A boot receiver
 * calls reconcileAll() after a restart so pending reminders come back.
 */
class AlarmReminderScheduler(
    context: Context,
    private val repository: WarrantyRepository,
    private val settingsRepository: SettingsRepository
) : ReminderScheduler {
    private val appContext = context.applicationContext
    private val alarmManager = appContext.getSystemService(AlarmManager::class.java)

    override suspend fun scheduleFor(item: WarrantyItem) {
        val settings = settingsRepository.settings.first()
        val whenToRun = if (!settings.remindersEnabled || item.reminderSentAtEpochMillis != null) {
            null
        } else {
            ReminderPlan.scheduleInstant(
                endDate = item.endDate,
                leadDays = settings.reminderLeadDays,
                now = Instant.now(),
                zone = ZoneId.systemDefault()
            )
        }
        val pendingIntent = pendingIntent(item.id)
        if (whenToRun == null) {
            alarmManager?.cancel(pendingIntent)
            return
        }
        val triggerAt = whenToRun.toEpochMilli()
        // Inexact, but allowed while the phone is asleep (Doze). It can be a little late.
        alarmManager?.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
    }

    override suspend fun cancel(itemId: String) {
        alarmManager?.cancel(pendingIntent(itemId))
    }

    override suspend fun reconcileAll() {
        val items = repository.getAll()
        val settings = settingsRepository.settings.first()
        for (item in items) {
            if (!settings.remindersEnabled || item.reminderSentAtEpochMillis != null) cancel(item.id)
            else scheduleFor(item)
        }
        // An alarm for an item deleted while it was queued does nothing: ReminderReceiver
        // checks that the item still exists before it sends a notification.
    }

    override suspend fun cancelAll() {
        for (item in repository.getAll()) cancel(item.id)
    }

    private fun pendingIntent(itemId: String): PendingIntent {
        val intent = Intent(appContext, ReminderReceiver::class.java).apply {
            action = ReminderReceiver.ACTION_REMIND
            data = Uri.parse("warranty-keeper://reminder/$itemId")
            putExtra(ReminderReceiver.EXTRA_ITEM_ID, itemId)
        }
        return PendingIntent.getBroadcast(
            appContext,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
