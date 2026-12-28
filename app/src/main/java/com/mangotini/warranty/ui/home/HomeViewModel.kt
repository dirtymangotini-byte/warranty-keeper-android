package com.mangotini.warranty.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mangotini.warranty.data.AppSettings
import com.mangotini.warranty.data.SettingsRepository
import com.mangotini.warranty.data.WarrantyItem
import com.mangotini.warranty.data.WarrantyRepository
import com.mangotini.warranty.notifications.ReminderScheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class HomeTab { IN_WARRANTY, EXPIRED }

class HomeViewModel(
    repository: WarrantyRepository,
    private val settingsRepository: SettingsRepository,
    private val scheduler: ReminderScheduler
) : ViewModel() {
    val items: StateFlow<List<WarrantyItem>> = repository.items.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val settings: StateFlow<AppSettings> = settingsRepository.settings.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        // Start with the one-time permission prompt hidden until DataStore has loaded.
        AppSettings(notificationPromptShown = true)
    )

    private val _tab = MutableStateFlow(HomeTab.IN_WARRANTY)
    val tab: StateFlow<HomeTab> = _tab.asStateFlow()

    init {
        viewModelScope.launch { scheduler.reconcileAll() }
    }

    fun selectTab(value: HomeTab) {
        _tab.value = value
    }

    fun markNotificationPromptShown() {
        viewModelScope.launch { settingsRepository.setNotificationPromptShown() }
    }

    fun reconcileReminders() {
        viewModelScope.launch { scheduler.reconcileAll() }
    }
}
