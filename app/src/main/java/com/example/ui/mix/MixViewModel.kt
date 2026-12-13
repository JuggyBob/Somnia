package com.example.ui.mix

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.audio.SomniaAudioEngine
import com.example.data.PresetRepository
import com.example.data.SettingsRepository
import com.example.model.AmbientParameters
import com.example.model.BinauralSettings
import com.example.model.FocusConfig
import com.example.model.FocusTimerState
import com.example.model.LocalAudioTrack
import com.example.model.PresetTag
import com.example.model.SleepTimerState
import com.example.model.SoundLayer
import com.example.model.SoundType
import com.example.model.UiText
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class MixUiState(
    val layers: List<SoundLayer> = emptyList(),
    val isPlaying: Boolean = false,
    val activePresetId: String? = null,
    val activePresetName: String? = null,
    val isPresetModified: Boolean = false,
    val timerState: SleepTimerState = SleepTimerState(),
    val focusState: FocusTimerState = FocusTimerState(),
    val masterWarmth: Float = 0f,
    val organicDrift: Boolean = false,
    val favoriteSounds: Set<SoundType> = emptySet()
)

class MixViewModel(
    private val audioEngine: SomniaAudioEngine,
    private val presetRepository: PresetRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    private val _messages = MutableSharedFlow<UiText>(extraBufferCapacity = 8)
    val messages: SharedFlow<UiText> = _messages.asSharedFlow()

    val uiState: StateFlow<MixUiState> = combine(
        audioEngine.layers,
        audioEngine.isPlaying,
        audioEngine.activePresetId,
        audioEngine.activePresetName,
        audioEngine.isPresetModified,
        audioEngine.timerState,
        audioEngine.focusState,
        settingsRepository.settingsFlow
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val settings = values[7] as com.example.model.AppSettings
        MixUiState(
            layers = values[0] as List<SoundLayer>,
            isPlaying = values[1] as Boolean,
            activePresetId = values[2] as String?,
            activePresetName = values[3] as String?,
            isPresetModified = values[4] as Boolean,
            timerState = values[5] as SleepTimerState,
            focusState = values[6] as FocusTimerState,
            masterWarmth = settings.masterWarmth,
            organicDrift = settings.organicDrift,
            favoriteSounds = settings.favoriteSoundTypes
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = MixUiState()
    )

    init {
        viewModelScope.launch {
            audioEngine.events.collect { msg ->
                _messages.tryEmit(msg)
            }
        }
    }

    fun togglePlayPause() = audioEngine.togglePlayPause()

    fun addSound(type: SoundType): SoundLayer = audioEngine.addGeneratedSound(type)

    fun addOrReplaceLocalAudio(track: LocalAudioTrack, replaceLayerId: String? = null): SoundLayer =
        audioEngine.addOrReplaceLocalAudio(track, replaceLayerId)

    fun setLayerVolume(layerId: String, volume: Float) = audioEngine.setLayerVolume(layerId, volume)

    fun toggleLayerMute(layerId: String) = audioEngine.toggleLayerMute(layerId)

    fun updateBinaural(layerId: String, settings: BinauralSettings) =
        audioEngine.updateBinauralSettings(layerId, settings)

    fun updateAmbient(layerId: String, params: AmbientParameters) =
        audioEngine.updateAmbientParameters(layerId, params)

    fun removeLayer(layerId: String) = audioEngine.removeLayer(layerId)

    fun clearAll() = audioEngine.clearAllLayers()

    fun startTimer(minutes: Int) = audioEngine.startSleepTimer(minutes)

    fun cancelTimer() = audioEngine.cancelSleepTimer()

    fun startFocusTimer(config: FocusConfig) = audioEngine.startFocusTimer(config)

    fun cancelFocusTimer() = audioEngine.cancelFocusTimer()

    fun playChimeCue(pitchHz: Double = 528.0) = audioEngine.playChimeCue(pitchHz)

    fun setMasterWarmth(warmth: Float) {
        viewModelScope.launch { settingsRepository.setMasterWarmth(warmth) }
    }

    fun setOrganicDrift(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setOrganicDrift(enabled) }
    }

    fun toggleFavoriteSound(type: SoundType) {
        viewModelScope.launch { settingsRepository.toggleFavoriteSound(type) }
    }

    fun generateSurpriseMix(): Boolean = audioEngine.generateSurpriseMix()

    fun undoSurpriseMix() = audioEngine.undoSurpriseMix()

    fun saveCurrentMixAsPreset(
        name: String,
        fallbackName: String = "Custom Mix",
        tag: PresetTag = PresetTag.GENERAL
    ) {
        val currentLayers = audioEngine.layers.value
        if (currentLayers.isEmpty()) return
        viewModelScope.launch {
            val saved = presetRepository.savePreset(name, currentLayers, fallbackName, tag = tag)
            audioEngine.markSavedAsPreset(saved)
            _messages.tryEmit(UiText.Resource(R.string.presets_toast_saved, saved.name))
        }
    }

    class Factory(
        private val audioEngine: SomniaAudioEngine,
        private val presetRepository: PresetRepository,
        private val settingsRepository: SettingsRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MixViewModel(audioEngine, presetRepository, settingsRepository) as T
        }
    }
}
