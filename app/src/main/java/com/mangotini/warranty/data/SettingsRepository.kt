package com.mangotini.warranty.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.mangotini.warranty.domain.ReminderPlan
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.warrantyDataStore by preferencesDataStore(name = "warranty_settings")

data class AppSettings(
    val remindersEnabled: Boolean = true,
    val reminderLeadDays: Int = ReminderPlan.DEFAULT_LEAD_DAYS,
    val notificationPromptShown: Boolean = false,
    val lastUpdateCheckEpochMs: Long = 0L
)

class SettingsRepository(context: Context) {
    private val dataStore = context.applicationContext.warrantyDataStore

    val settings: Flow<AppSettings> = dataStore.data
        .catch { error ->
            if (error is IOException) emit(emptyPreferences()) else throw error
        }
        .map { prefs ->
            AppSettings(
                remindersEnabled = prefs[REMINDERS_ENABLED] ?: true,
                reminderLeadDays = ReminderPlan.normaliseLeadDays(
                    prefs[REMINDER_LEAD_DAYS] ?: ReminderPlan.DEFAULT_LEAD_DAYS
                ),
                notificationPromptShown = prefs[NOTIFICATION_PROMPT_SHOWN] ?: false,
                lastUpdateCheckEpochMs = prefs[LAST_UPDATE_CHECK] ?: 0L
            )
        }

    suspend fun setRemindersEnabled(enabled: Boolean) {
        dataStore.edit { it[REMINDERS_ENABLED] = enabled }
    }

    suspend fun setReminderLeadDays(days: Int) {
        dataStore.edit { it[REMINDER_LEAD_DAYS] = ReminderPlan.normaliseLeadDays(days) }
    }

    suspend fun setNotificationPromptShown() {
        dataStore.edit { it[NOTIFICATION_PROMPT_SHOWN] = true }
    }

    suspend fun setLastUpdateCheck(epochMs: Long) {
        dataStore.edit { it[LAST_UPDATE_CHECK] = epochMs }
    }

    private companion object {
        val REMINDERS_ENABLED = booleanPreferencesKey("reminders_enabled")
        val REMINDER_LEAD_DAYS = intPreferencesKey("reminder_lead_days")
        val NOTIFICATION_PROMPT_SHOWN = booleanPreferencesKey("notification_prompt_shown")
        val LAST_UPDATE_CHECK = longPreferencesKey("last_update_check_epoch_ms")
    }
}
