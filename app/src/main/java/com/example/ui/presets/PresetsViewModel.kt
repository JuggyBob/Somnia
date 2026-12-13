package com.example.ui.presets

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.audio.SomniaAudioEngine
import com.example.data.BinauralPresetRepository
import com.example.data.PresetRepository
import com.example.data.PresetShareCodec
import com.example.data.SettingsRepository
import com.example.model.BinauralSettings
import com.example.model.MixPreset
import com.example.model.PresetTag
import com.example.model.UiText
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class PresetsUiState(
    val builtInPresets: List<MixPreset> = emptyList(),
    val userPresets: List<MixPreset> = emptyList(),
    val activePresetId: String? = null,
    val canSaveCurrentMix: Boolean = false,
    val selectedTagFilter: PresetTag? = null
)

class PresetsViewModel(
    private val presetRepository: PresetRepository,
    private val binauralPresetRepository: BinauralPresetRepository,
    private val settingsRepository: SettingsRepository,
    private val audioEngine: SomniaAudioEngine
) : ViewModel() {

    private val _messages = MutableSharedFlow<UiText>(extraBufferCapacity = 8)
    val messages: SharedFlow<UiText> = _messages.asSharedFlow()

    private val selectedTagFilter = MutableStateFlow<PresetTag?>(null)

    val uiState: StateFlow<PresetsUiState> = combine(
        presetRepository.userPresetsFlow,
        audioEngine.activePresetId,
        audioEngine.layers,
        settingsRepository.settingsFlow,
        selectedTagFilter
    ) { userPresets, activeId, currentLayers, settings, filter ->
        val pinnedBuiltIns = settings.pinnedBuiltInPresetIds
        val resolvedBuiltIns = presetRepository.builtInPresets
            .map { it.copy(isPinned = it.id in pinnedBuiltIns) }
            .sortedByDescending { it.isPinned }
            .let { list -> if (filter == null) list else list.filter { it.tag == filter } }

        val resolvedUser = userPresets
            .sortedWith(compareByDescending<MixPreset> { it.isPinned }.thenByDescending { it.createdAt })
            .let { list -> if (filter == null) list else list.filter { it.tag == filter } }

        PresetsUiState(
            builtInPresets = resolvedBuiltIns,
            userPresets = resolvedUser,
            activePresetId = activeId,
            canSaveCurrentMix = currentLayers.isNotEmpty(),
            selectedTagFilter = filter
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = PresetsUiState(builtInPresets = presetRepository.builtInPresets)
    )

    fun setTagFilter(tag: PresetTag?) {
        selectedTagFilter.value = tag
    }

    fun loadPreset(preset: MixPreset, onLoaded: () -> Unit) {
        val allLocalFilesValid = audioEngine.loadPreset(preset, autoPlay = true)
        if (!allLocalFilesValid) {
            _messages.tryEmit(UiText.Resource(R.string.presets_missing_local_file))
        }
        onLoaded()
    }

    fun saveCurrentMix(
        name: String,
        fallbackName: String = "Custom Mix",
        tag: PresetTag = PresetTag.GENERAL
    ) {
        val layers = audioEngine.layers.value
        if (layers.isEmpty()) return
        viewModelScope.launch {
            val saved = presetRepository.savePreset(name, layers, fallbackName, tag = tag)
            audioEngine.markSavedAsPreset(saved)
            _messages.tryEmit(UiText.Resource(R.string.presets_toast_saved, saved.name))
        }
    }

    fun renamePreset(preset: MixPreset, newName: String) {
        if (preset.isBuiltIn) return
        viewModelScope.launch {
            presetRepository.renamePreset(preset.id, newName)
            audioEngine.notifyExternalControlsChanged()
            _messages.tryEmit(UiText.Resource(R.string.presets_toast_renamed))
        }
    }

    fun updatePresetTag(preset: MixPreset, tag: PresetTag) {
        if (preset.isBuiltIn) return
        viewModelScope.launch {
            presetRepository.updatePresetTag(preset.id, tag)
            audioEngine.notifyExternalControlsChanged()
        }
    }

    fun togglePinned(preset: MixPreset) {
        viewModelScope.launch {
            if (preset.isBuiltIn) {
                settingsRepository.toggleBuiltInPresetPinned(preset.id)
            } else {
                presetRepository.setUserPresetPinned(preset.id, !preset.isPinned)
            }
            audioEngine.notifyExternalControlsChanged()
        }
    }

    fun deletePreset(preset: MixPreset) {
        if (preset.isBuiltIn) return
        audioEngine.onPresetDeleted(preset.id)
        viewModelScope.launch {
            presetRepository.deletePreset(preset.id)
            audioEngine.notifyExternalControlsChanged()
            _messages.tryEmit(UiText.Resource(R.string.presets_toast_deleted, preset.name))
        }
    }

    suspend fun buildBackupJson(singlePreset: MixPreset? = null): String {
        return if (singlePreset != null) {
            PresetShareCodec.encodeBackup(mixPresets = listOf(singlePreset), binauralPresets = emptyList())
        } else {
            val mixes = presetRepository.userPresetsFlow.first()
            val binaurals = binauralPresetRepository.userPresetsFlow.first()
            PresetShareCodec.encodeBackup(mixPresets = mixes, binauralPresets = binaurals)
        }
    }

    fun importBackupJson(rawJson: String, fallbackName: String = "Custom Mix") {
        val decoded = PresetShareCodec.decodeBackup(rawJson)
        decoded.onFailure {
            _messages.tryEmit(UiText.Resource(R.string.presets_import_invalid))
        }.onSuccess { parsed ->
            viewModelScope.launch {
                var importedCount = 0
                for (mix in parsed.mixPresets) {
                    val layers = PresetShareCodec.toSoundLayers(mix)
                    if (layers.isNotEmpty()) {
                        presetRepository.savePreset(
                            name = mix.name,
                            layers = layers,
                            fallbackName = fallbackName,
                            tag = PresetShareCodec.resolveTag(mix.tag),
                            isPinned = mix.isPinned
                        )
                        importedCount++
                    }
                }
                for (beat in parsed.binauralPresets) {
                    binauralPresetRepository.savePreset(
                        name = beat.name,
                        settings = BinauralSettings(leftHz = beat.leftHz, rightHz = beat.rightHz)
                    )
                    importedCount++
                }
                audioEngine.notifyExternalControlsChanged()
                _messages.tryEmit(UiText.Resource(R.string.presets_import_success, importedCount))
            }
        }
    }

    fun emitMessage(text: UiText) {
        _messages.tryEmit(text)
    }

    class Factory(
        private val presetRepository: PresetRepository,
        private val binauralPresetRepository: BinauralPresetRepository,
        private val settingsRepository: SettingsRepository,
        private val audioEngine: SomniaAudioEngine
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return PresetsViewModel(
                presetRepository = presetRepository,
                binauralPresetRepository = binauralPresetRepository,
                settingsRepository = settingsRepository,
                audioEngine = audioEngine
            ) as T
        }
    }
}
