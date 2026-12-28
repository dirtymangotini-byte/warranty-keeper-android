package com.mangotini.warranty.ui.about

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mangotini.warranty.BuildConfig
import com.mangotini.warranty.data.SettingsRepository
import com.mangotini.warranty.domain.UpdateCheck
import com.mangotini.warranty.domain.UpdateInfo
import com.mangotini.warranty.updates.UpdateManager
import com.mangotini.warranty.updates.UpdateResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AboutUiState(
    val checking: Boolean = false,
    val update: UpdateInfo? = null,
    val dialogDismissed: Boolean = false,
    val downloading: Boolean = false,
    val pendingApk: java.io.File? = null,
    val canInstall: Boolean = false,
    val message: String? = null
)

class AboutViewModel(
    private val settingsRepository: SettingsRepository,
    private val updateManager: UpdateManager
) : ViewModel() {
    private val _ui = MutableStateFlow(AboutUiState())
    val ui: StateFlow<AboutUiState> = _ui.asStateFlow()

    init {
        _ui.update { it.copy(canInstall = updateManager.canInstall()) }
        viewModelScope.launch {
            val settings = settingsRepository.settings.first()
            if (System.currentTimeMillis() - settings.lastUpdateCheckEpochMs > ONE_DAY_MS) {
                checkForUpdates(manual = false)
            }
        }
    }

    fun checkForUpdates(manual: Boolean = true) {
        if (_ui.value.checking) return
        _ui.update { it.copy(checking = true, message = null) }
        viewModelScope.launch {
            runCatching { settingsRepository.setLastUpdateCheck(System.currentTimeMillis()) }
            when (val result = updateManager.fetchLatest()) {
                is UpdateResult.Ok -> {
                    val info = result.value
                    if (UpdateCheck.isNewer(info, BuildConfig.VERSION_NAME, BuildConfig.VERSION_CODE)) {
                        _ui.update { state ->
                            val keep = state.update?.key == info.key
                            val apk = if (keep) state.pendingApk else {
                                state.pendingApk?.delete()
                                null
                            }
                            state.copy(
                                checking = false,
                                update = info,
                                dialogDismissed = false,
                                pendingApk = apk,
                                message = null
                            )
                        }
                    } else {
                        _ui.update { state ->
                            state.copy(
                                checking = false,
                                update = null,
                                dialogDismissed = false,
                                pendingApk = null,
                                message = if (manual) "You have the newest version." else null
                            )
                        }
                    }
                }
                is UpdateResult.Error -> {
                    _ui.update { state ->
                        state.copy(
                            checking = false,
                            message = if (manual) result.message else null
                        )
                    }
                }
            }
        }
    }

    fun dismissDialog() = _ui.update { it.copy(dialogDismissed = true) }

    fun showDialog() = _ui.update { it.copy(dialogDismissed = false) }

    fun refreshInstallState() {
        _ui.update { it.copy(canInstall = updateManager.canInstall()) }
    }

    fun primaryAction() {
        val state = _ui.value
        val info = state.update ?: return
        if (state.downloading || state.checking) return
        val apk = state.pendingApk
        if (apk == null) {
            download(info)
            return
        }
        if (!updateManager.canInstall()) {
            openInstallSettings()
            return
        }
        when (val result = updateManager.install(apk)) {
            is UpdateResult.Error -> _ui.update { it.copy(message = result.message) }
            is UpdateResult.Ok -> _ui.update { it.copy(canInstall = updateManager.canInstall()) }
        }
    }

    private fun download(info: UpdateInfo) {
        _ui.update { it.copy(downloading = true, message = null) }
        viewModelScope.launch {
            when (val result = updateManager.downloadApk(info.apkUrl)) {
                is UpdateResult.Error -> _ui.update {
                    it.copy(downloading = false, message = result.message)
                }
                is UpdateResult.Ok -> {
                    val apk = result.value
                    when (val check = updateManager.installCheck(apk)) {
                        is UpdateResult.Error -> {
                            apk.delete()
                            _ui.update {
                                it.copy(downloading = false, pendingApk = null, message = check.message)
                            }
                        }
                        is UpdateResult.Ok -> {
                            val canInstall = updateManager.canInstall()
                            _ui.update {
                                it.copy(
                                    downloading = false,
                                    pendingApk = apk,
                                    canInstall = canInstall,
                                    message = if (canInstall) null else {
                                        "Allow installs from Warranty Keeper, then return and tap Install update."
                                    }
                                )
                            }
                            if (!canInstall) {
                                openInstallSettings()
                            } else {
                                when (val install = updateManager.install(apk)) {
                                    is UpdateResult.Error -> _ui.update { it.copy(message = install.message) }
                                    is UpdateResult.Ok -> Unit
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun openInstallSettings() {
        runCatching { updateManager.installSettingsIntent().let { updateManager.openSettings(it) } }
            .onFailure {
                _ui.update {
                    it.copy(message = "Open Android settings and allow installs from Warranty Keeper.")
                }
            }
    }

    private companion object {
        const val ONE_DAY_MS = 24L * 60L * 60L * 1000L
    }
}
