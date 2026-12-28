package com.mangotini.warranty.ui.settings

import android.content.ContentResolver
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mangotini.warranty.data.AppSettings
import com.mangotini.warranty.data.BackupException
import com.mangotini.warranty.data.BackupService
import com.mangotini.warranty.data.ImportSession
import com.mangotini.warranty.data.SettingsRepository
import com.mangotini.warranty.notifications.ReminderScheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ImportPreview(val itemCount: Int, val photoCount: Int)

data class SettingsUiState(
    val busy: Boolean = false,
    val importPrompt: ImportPreview? = null,
    val message: String? = null
)

class SettingsViewModel(
    private val settingsRepository: SettingsRepository,
    private val backupService: BackupService,
    private val scheduler: ReminderScheduler
) : ViewModel() {
    val settings: StateFlow<AppSettings> = settingsRepository.settings.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        AppSettings()
    )

    private val _ui = MutableStateFlow(SettingsUiState())
    val ui: StateFlow<SettingsUiState> = _ui.asStateFlow()

    private var pendingImport: ImportSession? = null

    fun setRemindersEnabled(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.setRemindersEnabled(enabled)
            scheduler.reconcileAll()
        }
    }

    fun setLeadDays(days: Int) {
        viewModelScope.launch {
            settingsRepository.setReminderLeadDays(days)
            scheduler.reconcileAll()
        }
    }

    fun reconcileReminders() {
        viewModelScope.launch { scheduler.reconcileAll() }
    }

    fun export(uri: Uri, resolver: ContentResolver) {
        if (_ui.value.busy) return
        _ui.update { it.copy(busy = true, message = null) }
        viewModelScope.launch {
            try {
                val output = resolver.openOutputStream(uri, "w")
                    ?: error("The file could not be opened.")
                output.use { backupService.exportTo(it) }
                _ui.update { it.copy(busy = false, message = "Backup saved.") }
            } catch (error: Exception) {
                _ui.update { it.copy(busy = false, message = "Could not save the backup. Try again.") }
            }
        }
    }

    fun prepareImport(uri: Uri, resolver: ContentResolver) {
        if (_ui.value.busy) return
        _ui.update { it.copy(busy = true, message = null) }
        viewModelScope.launch {
            try {
                val input = resolver.openInputStream(uri) ?: error("The file could not be opened.")
                val session = input.use { backupService.prepareImport(it) }
                pendingImport?.let(backupService::discardImport)
                pendingImport = session
                _ui.update {
                    it.copy(
                        busy = false,
                        importPrompt = ImportPreview(session.itemCount, session.photoCount)
                    )
                }
            } catch (error: BackupException) {
                _ui.update {
                    it.copy(
                        busy = false,
                        message = error.message ?: "This backup could not be imported."
                    )
                }
            } catch (error: Exception) {
                _ui.update {
                    it.copy(busy = false, message = "Could not open this backup. Try again.")
                }
            }
        }
    }

    fun confirmImport() {
        val session = pendingImport ?: return
        pendingImport = null
        _ui.update { it.copy(busy = true, importPrompt = null) }
        viewModelScope.launch {
            try {
                val count = backupService.commitImport(session)
                scheduler.cancelAll()
                scheduler.reconcileAll()
                _ui.update { it.copy(busy = false, message = "Backup imported: $count items.") }
            } catch (error: BackupException) {
                _ui.update {
                    it.copy(busy = false, message = error.message ?: "Could not import this backup.")
                }
            }
        }
    }

    fun cancelImport() {
        pendingImport?.let(backupService::discardImport)
        pendingImport = null
        _ui.update { it.copy(importPrompt = null) }
    }

    fun clearMessage() = _ui.update { it.copy(message = null) }

    override fun onCleared() {
        pendingImport?.let(backupService::discardImport)
        super.onCleared()
    }
}
