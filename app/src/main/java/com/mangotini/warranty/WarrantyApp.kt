package com.mangotini.warranty

import android.app.Application
import android.content.Context
import androidx.activity.ComponentActivity
import com.mangotini.warranty.data.BackupService
import com.mangotini.warranty.data.SettingsRepository
import com.mangotini.warranty.data.WarrantyDatabase
import com.mangotini.warranty.data.WarrantyRepository
import com.mangotini.warranty.notifications.AlarmReminderScheduler
import com.mangotini.warranty.notifications.NotificationHelper
import com.mangotini.warranty.notifications.ReminderScheduler
import com.mangotini.warranty.photo.PhotoHandler
import com.mangotini.warranty.photo.PhotoStore
import com.mangotini.warranty.photo.SystemPhotoHandler
import com.mangotini.warranty.updates.UpdateManager

class AppContainer(
    context: Context,
    val database: WarrantyDatabase = WarrantyDatabase.getInstance(context),
    val photoStore: PhotoStore = PhotoStore(context),
    schedulerOverride: ReminderScheduler? = null,
    photoHandlerOverride: ((ComponentActivity) -> PhotoHandler)? = null
) {
    private val appContext = context.applicationContext
    val repository = WarrantyRepository(database)
    val settingsRepository = SettingsRepository(appContext)
    val reminderScheduler: ReminderScheduler =
        schedulerOverride ?: AlarmReminderScheduler(appContext, repository, settingsRepository)
    val backupService = BackupService(appContext, repository, settingsRepository, photoStore)
    val updateManager = UpdateManager(appContext)
    val photoHandlerFactory: (ComponentActivity) -> PhotoHandler =
        photoHandlerOverride ?: { activity -> SystemPhotoHandler(activity, photoStore) }
}

/** Set once by the Application. The emulator test replaces it before launching the screen. */
object AppGraph {
    lateinit var container: AppContainer
}

class WarrantyApp : Application() {
    override fun onCreate() {
        super.onCreate()
        AppGraph.container = AppContainer(this)
        NotificationHelper.ensureChannel(this)
    }
}
