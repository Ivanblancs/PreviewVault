package com.example.previewvault.ui.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.previewvault.data.repo.MessageRepository
import com.example.previewvault.domain.model.SavedPreview
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface DetailUiState {
    data object Loading : DetailUiState
    data class Found(val preview: SavedPreview) : DetailUiState
    data object NotFound : DetailUiState
}

class DetailViewModel(
    private val id: Long,
    private val repository: MessageRepository,
) : ViewModel() {

    val state: StateFlow<DetailUiState> = repository.observeTimeline()
        .map { timeline ->
            timeline.items.firstOrNull { it.id == id }?.let { DetailUiState.Found(it) } ?: DetailUiState.NotFound
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DetailUiState.Loading)

    /** Deletes this single saved preview, then invokes [onDeleted] on the main dispatcher. */
    fun delete(onDeleted: () -> Unit) {
        viewModelScope.launch {
            repository.delete(id)
            onDeleted()
        }
    }
}
