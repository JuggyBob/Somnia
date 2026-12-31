package com.example.ui.settings

import android.app.Activity
import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.AppLocaleManager
import com.example.data.AppReleaseInfo
import com.example.data.AppUpdateRepository
import com.example.data.SettingsRepository
import com.example.data.UpdateCheckResult
import com.example.model.AccentOption
import com.example.model.AppFont
import com.example.model.AppLanguage
import com.example.model.AppSettings
import com.example.model.NightClockTint
import com.example.model.ThemeMode
import com.example.model.UiText
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class UpdateStatus {
    IDLE,
    CHECKING,
    UP_TO_DATE,
    UPDATE_AVAILABLE,
    FAILED
}

data class UpdateUiState(
    val status: UpdateStatus = UpdateStatus.IDLE,
    val availableRelease: AppReleaseInfo? = null
)

class SettingsViewModel(
    private val repository: SettingsRepository,
    private val updateRepository: AppUpdateRepository = AppUpdateRepository()
) : ViewModel() {

    val settings: StateFlow<AppSettings> = repository.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = AppSettings()
    )

    val hasCompletedOnboarding: StateFlow<Boolean?> = repository.hasCompletedOnboardingFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = null
    )

    private val _updateState = MutableStateFlow(UpdateUiState())
    val updateState: StateFlow<UpdateUiState> = _updateState.asStateFlow()

    private val _updateMessages = MutableSharedFlow<UiText>(extraBufferCapacity = 4)
    val updateMessages: SharedFlow<UiText> = _updateMessages.asSharedFlow()

    private var didRunStartupUpdateCheck = false

    fun checkForUpdatesOnStartupIfEnabled() {
        if (didRunStartupUpdateCheck) return
        didRunStartupUpdateCheck = true
        viewModelScope.launch {
            val enabled = repository.settingsFlow.first().autoCheckUpdates
            if (enabled) {
                performUpdateCheck(manual = false)
            }
        }
    }

    fun checkForUpdatesManually() {
        if (_updateState.value.status == UpdateStatus.CHECKING) return
        viewModelScope.launch {
            performUpdateCheck(manual = true)
        }
    }

    private suspend fun performUpdateCheck(manual: Boolean) {
        _updateState.update { it.copy(status = UpdateStatus.CHECKING) }
        when (val result = updateRepository.checkForUpdate()) {
            is UpdateCheckResult.UpdateAvailable -> {
                _updateState.value = UpdateUiState(
                    status = UpdateStatus.UPDATE_AVAILABLE,
                    availableRelease = result.release
                )
            }

            UpdateCheckResult.UpToDate -> {
                _updateState.update {
                    it.copy(
                        status = if (manual) UpdateStatus.UP_TO_DATE else UpdateStatus.IDLE,
                        availableRelease = null
                    )
                }
                if (manual) {
                    _updateMessages.tryEmit(UiText.Resource(R.string.updates_up_to_date_toast))
                }
            }

            UpdateCheckResult.Failed -> {
                _updateState.update {
                    it.copy(
                        status = if (manual) UpdateStatus.FAILED else UpdateStatus.IDLE
                    )
                }
                if (manual) {
                    _updateMessages.tryEmit(UiText.Resource(R.string.updates_check_failed))
                }
            }
        }
    }

    fun dismissAvailableRelease() {
        _updateState.update { it.copy(availableRelease = null) }
    }

    fun setAppLanguage(context: Context, language: AppLanguage, activity: Activity?) {
        viewModelScope.launch {
            repository.setAppLanguage(language)
            AppLocaleManager.applyLanguage(context, language, activity)
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { repository.setThemeMode(mode) }
    }

    fun setAccentOption(option: AccentOption) {
        viewModelScope.launch { repository.setAccentOption(option) }
    }

    fun setCustomAccentArgb(argb: Long) {
        viewModelScope.launch { repository.setCustomAccentArgb(argb) }
    }

    fun setAppFont(font: AppFont) {
        viewModelScope.launch { repository.setAppFont(font) }
    }

    fun setExpressiveAnimations(enabled: Boolean) {
        viewModelScope.launch { repository.setExpressiveAnimations(enabled) }
    }

    fun setDefaultTimerMinutes(minutes: Int) {
        viewModelScope.launch { repository.setDefaultTimerMinutes(minutes) }
    }

    fun setFadeDurationSeconds(seconds: Int) {
        viewModelScope.launch { repository.setFadeDurationSeconds(seconds) }
    }

    fun setPauseOnHeadphonesDisconnected(enabled: Boolean) {
        viewModelScope.launch { repository.setPauseOnHeadphonesDisconnected(enabled) }
    }

    fun setResumeAfterInterruption(enabled: Boolean) {
        viewModelScope.launch { repository.setResumeAfterInterruption(enabled) }
    }

    fun setAutoCheckUpdates(enabled: Boolean) {
        viewModelScope.launch { repository.setAutoCheckUpdates(enabled) }
    }

    fun setMasterWarmth(warmth: Float) {
        viewModelScope.launch { repository.setMasterWarmth(warmth) }
    }

    fun setOrganicDrift(enabled: Boolean) {
        viewModelScope.launch { repository.setOrganicDrift(enabled) }
    }

    fun setBedtimeReminderEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setBedtimeReminderEnabled(enabled) }
    }

    fun setBedtimeTime(hour: Int, minute: Int) {
        viewModelScope.launch { repository.setBedtimeTime(hour, minute) }
    }

    fun setBedtimeFadeInSeconds(seconds: Int) {
        viewModelScope.launch { repository.setBedtimeFadeInSeconds(seconds) }
    }

    fun setBedtimePresetId(presetId: String?) {
        viewModelScope.launch { repository.setBedtimePresetId(presetId) }
    }

    fun setSmoothCrossfadeEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setSmoothCrossfadeEnabled(enabled) }
    }

    fun setCrossfadeSeconds(seconds: Int) {
        viewModelScope.launch { repository.setCrossfadeSeconds(seconds) }
    }

    fun setSunriseAlarmEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setSunriseAlarmEnabled(enabled) }
    }

    fun setSunriseTime(hour: Int, minute: Int) {
        viewModelScope.launch { repository.setSunriseTime(hour, minute) }
    }

    fun setSunriseFadeInSeconds(seconds: Int) {
        viewModelScope.launch { repository.setSunriseFadeInSeconds(seconds) }
    }

    fun setSunrisePresetId(presetId: String?) {
        viewModelScope.launch { repository.setSunrisePresetId(presetId) }
    }

    fun setNightClockTint(tint: NightClockTint) {
        viewModelScope.launch { repository.setNightClockTint(tint) }
    }

    fun completeOnboarding() {
        viewModelScope.launch { repository.setHasCompletedOnboarding(true) }
    }

    class Factory(
        private val repository: SettingsRepository,
        private val updateRepository: AppUpdateRepository = AppUpdateRepository()
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SettingsViewModel(repository, updateRepository) as T
        }
    }
}
