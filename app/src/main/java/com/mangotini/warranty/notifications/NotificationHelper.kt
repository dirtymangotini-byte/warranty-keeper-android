package com.mangotini.warranty.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.mangotini.warranty.MainActivity
import com.mangotini.warranty.R
import com.mangotini.warranty.data.WarrantyItem
import com.mangotini.warranty.domain.ReminderPlan
import java.time.LocalDate

object NotificationHelper {
    const val CHANNEL_ID = "warranty_reminders"
    const val EXTRA_ITEM_ID = "open_item_id"

    fun ensureChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Warranty reminders",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "One reminder before a warranty ends."
        }
        manager.createNotificationChannel(channel)
    }

    fun areNotificationsEnabled(context: Context): Boolean =
        NotificationManagerCompat.from(context).areNotificationsEnabled()

    /** Shows one reminder. Returns false when Android did not accept it. */
    fun showReminder(context: Context, item: WarrantyItem): Boolean {
        if (!areNotificationsEnabled(context)) return false
        val today = LocalDate.now()
        if (item.endDate.isBefore(today)) return false
        ensureChannel(context)

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_ITEM_ID, item.id)
        }
        val notificationId = item.id.hashCode()
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val body = ReminderPlan.notificationBody(item.name, item.endDate)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(ReminderPlan.notificationTitle(item.endDate, today))
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .build()
        return try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
            true
        } catch (error: SecurityException) {
            false
        }
    }
}
