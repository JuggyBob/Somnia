package com.example.ui.soundbrowser

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.BinauralPresetRepository
import com.example.model.BinauralPreset
import com.example.model.BinauralSettings
import com.example.model.BuiltInBinauralPresets
import com.example.model.UiText
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class BinauralPresetsViewModel(
    private val repository: BinauralPresetRepository
) : ViewModel() {

    val presets: StateFlow<List<BinauralPreset>> = repository.allPresetsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = BuiltInBinauralPresets
    )

    private val _lastSavedPresetId = MutableStateFlow<String?>(null)
    val lastSavedPresetId: StateFlow<String?> = _lastSavedPresetId.asStateFlow()

    private val _messages = MutableSharedFlow<UiText>(extraBufferCapacity = 8)
    val messages: SharedFlow<UiText> = _messages.asSharedFlow()

    fun savePreset(
        name: String,
        settings: BinauralSettings,
        fallbackName: String = "Custom Beat",
        onSaved: (BinauralPreset) -> Unit = {}
    ) {
        viewModelScope.launch {
            val saved = repository.savePreset(name, settings, fallbackName)
            _lastSavedPresetId.value = saved.id
            _messages.tryEmit(UiText.Resource(R.string.binaural_preset_saved_toast, saved.name))
            onSaved(saved)
        }
    }

    fun deletePreset(preset: BinauralPreset) {
        if (preset.isBuiltIn) return
        viewModelScope.launch {
            repository.deletePreset(preset.id)
            if (_lastSavedPresetId.value == preset.id) {
                _lastSavedPresetId.value = null
            }
            _messages.tryEmit(UiText.Resource(R.string.binaural_preset_deleted_toast, preset.name))
        }
    }

    class Factory(
        private val repository: BinauralPresetRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return BinauralPresetsViewModel(repository) as T
        }
    }
}
