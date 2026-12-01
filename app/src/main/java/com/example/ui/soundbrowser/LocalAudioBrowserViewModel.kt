package com.example.ui.soundbrowser

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.LocalAudioBrowserRepository
import com.example.model.LocalAudioSortOrder
import com.example.model.LocalAudioTrack
import com.example.model.UiText
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LocalAudioBrowserUiState(
    val hasPermission: Boolean = false,
    val isLoading: Boolean = false,
    val searchQuery: String = "",
    val sortOrder: LocalAudioSortOrder = LocalAudioSortOrder.RECENT_FIRST,
    val tracks: List<LocalAudioTrack> = emptyList(),
    val errorMessage: UiText? = null
)

class LocalAudioBrowserViewModel(
    private val repository: LocalAudioBrowserRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        LocalAudioBrowserUiState(hasPermission = repository.hasAudioReadPermission())
    )
    val uiState: StateFlow<LocalAudioBrowserUiState> = _uiState.asStateFlow()

    val requiredPermission: String
        get() = repository.requiredAudioPermission()

    fun refresh() {
        val hasPerm = repository.hasAudioReadPermission()
        _uiState.update { it.copy(hasPermission = hasPerm, errorMessage = null) }
        if (!hasPerm) {
            _uiState.update { it.copy(isLoading = false, tracks = emptyList()) }
            return
        }
        loadTracks()
    }

    fun onPermissionResult(granted: Boolean) {
        _uiState.update { it.copy(hasPermission = granted) }
        if (granted) {
            loadTracks()
        }
    }

    fun onSearchQueryChanged(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        if (_uiState.value.hasPermission) {
            loadTracks()
        }
    }

    fun onSortOrderChanged(order: LocalAudioSortOrder) {
        _uiState.update { it.copy(sortOrder = order) }
        if (_uiState.value.hasPermission) {
            loadTracks()
        }
    }

    fun inspectPickedUri(uri: Uri, onReady: (LocalAudioTrack) -> Unit) {
        viewModelScope.launch {
            val track = repository.inspectPickedUri(uri)
            if (track != null) {
                _uiState.update { it.copy(errorMessage = null) }
                onReady(track)
            } else {
                _uiState.update {
                    it.copy(errorMessage = UiText.Resource(R.string.local_audio_open_error))
                }
            }
        }
    }

    fun isTrackPlayable(track: LocalAudioTrack): Boolean {
        val ok = repository.isUriReadable(track.uriString)
        if (!ok) {
            _uiState.update {
                it.copy(errorMessage = UiText.Resource(R.string.local_audio_refresh_or_pick))
            }
        }
        return ok
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    private fun loadTracks() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true, errorMessage = null) }
            val current = _uiState.value
            val result = repository.loadDownloadedAudio(
                query = current.searchQuery,
                sortOrder = current.sortOrder
            )
            result.fold(
                onSuccess = { list ->
                    _uiState.update { it.copy(isLoading = false, tracks = list, errorMessage = null) }
                },
                onFailure = {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            tracks = emptyList(),
                            errorMessage = UiText.Resource(R.string.local_audio_scan_error)
                        )
                    }
                }
            )
        }
    }

    class Factory(
        private val repository: LocalAudioBrowserRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return LocalAudioBrowserViewModel(repository) as T
        }
    }
}
