package com.example.ui.presets

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.audio.SomniaAudioEngine
import com.example.data.PresetRepository
import com.example.model.MixPreset
import com.example.model.UiText
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class PresetsUiState(
    val builtInPresets: List<MixPreset> = emptyList(),
    val userPresets: List<MixPreset> = emptyList(),
    val activePresetId: String? = null,
    val canSaveCurrentMix: Boolean = false
)

class PresetsViewModel(
    private val presetRepository: PresetRepository,
    private val audioEngine: SomniaAudioEngine
) : ViewModel() {

    private val _messages = MutableSharedFlow<UiText>(extraBufferCapacity = 8)
    val messages: SharedFlow<UiText> = _messages.asSharedFlow()

    val uiState: StateFlow<PresetsUiState> = combine(
        presetRepository.userPresetsFlow,
        audioEngine.activePresetId,
        audioEngine.layers
    ) { userPresets, activeId, currentLayers ->
        PresetsUiState(
            builtInPresets = presetRepository.builtInPresets,
            userPresets = userPresets,
            activePresetId = activeId,
            canSaveCurrentMix = currentLayers.isNotEmpty()
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = PresetsUiState(builtInPresets = presetRepository.builtInPresets)
    )

    fun loadPreset(preset: MixPreset, onLoaded: () -> Unit) {
        val allLocalFilesValid = audioEngine.loadPreset(preset, autoPlay = true)
        if (!allLocalFilesValid) {
            _messages.tryEmit(UiText.Resource(R.string.presets_missing_local_file))
        }
        onLoaded()
    }

    fun saveCurrentMix(name: String, fallbackName: String = "Custom Mix") {
        val layers = audioEngine.layers.value
        if (layers.isEmpty()) return
        viewModelScope.launch {
            val saved = presetRepository.savePreset(name, layers, fallbackName)
            audioEngine.markSavedAsPreset(saved)
            _messages.tryEmit(UiText.Resource(R.string.presets_toast_saved, saved.name))
        }
    }

    fun renamePreset(preset: MixPreset, newName: String) {
        if (preset.isBuiltIn) return
        viewModelScope.launch {
            presetRepository.renamePreset(preset.id, newName)
            _messages.tryEmit(UiText.Resource(R.string.presets_toast_renamed))
        }
    }

    fun deletePreset(preset: MixPreset) {
        if (preset.isBuiltIn) return
        audioEngine.onPresetDeleted(preset.id)
        viewModelScope.launch {
            presetRepository.deletePreset(preset.id)
            _messages.tryEmit(UiText.Resource(R.string.presets_toast_deleted, preset.name))
        }
    }

    class Factory(
        private val presetRepository: PresetRepository,
        private val audioEngine: SomniaAudioEngine
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return PresetsViewModel(presetRepository, audioEngine) as T
        }
    }
}
