package com.mangotini.warranty.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.mangotini.warranty.AppGraph
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Sends the one reminder for an item, then marks it so it never sends again. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val itemId = intent.getStringExtra(EXTRA_ITEM_ID) ?: return
        val appContext = context.applicationContext
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                sendReminder(appContext, itemId)
            } finally {
                pending.finish()
            }
        }
    }

    private suspend fun sendReminder(context: Context, itemId: String) {
        val container = AppGraph.container
        val item = container.repository.getById(itemId) ?: return
        val settings = container.settingsRepository.settings.first()
        if (!settings.remindersEnabled || item.reminderSentAtEpochMillis != null) return
        if (item.endDate.isBefore(LocalDate.now())) return
        if (!NotificationHelper.areNotificationsEnabled(context)) return

        // Only one claim can win, even if an old alarm and a rescheduled one overlap.
        val claimed = container.repository.markReminderSent(itemId, System.currentTimeMillis())
        if (claimed != 1) return
        val shown = NotificationHelper.showReminder(context, item)
        if (!shown) container.repository.clearReminderSent(itemId)
    }

    companion object {
        const val ACTION_REMIND = "com.mangotini.warranty.action.REMIND"
        const val EXTRA_ITEM_ID = "item_id"
    }
}

/**
 * Restores pending alarms after a reboot or app update, and uses the right local 9am after
 * a time or time-zone change. No reminder is sent from here.
 */
class RescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                AppGraph.container.reminderScheduler.reconcileAll()
            } finally {
                pending.finish()
            }
        }
    }
}
