package com.example.previewvault.ui.setup

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.previewvault.data.preferences.SettingsStore
import com.example.previewvault.domain.model.CaptureState
import com.example.previewvault.domain.model.UserSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SetupUiState(
    val settings: UserSettings = UserSettings(),
    val accessGranted: Boolean = false,
    val captureState: CaptureState = CaptureState.NOT_CONSENTED,
)

class SetupViewModel(
    private val settingsStore: SettingsStore,
    accessGranted: Flow<Boolean>,
    captureState: Flow<CaptureState>,
) : ViewModel() {

    val state: StateFlow<SetupUiState> = combine(
        settingsStore.settings,
        accessGranted,
        captureState,
    ) { settings, granted, capture -> SetupUiState(settings, granted, capture) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SetupUiState())

    /** The explicit "Start saving previews" action. Ignored by the store unless consent exists. */
    fun startSaving() {
        viewModelScope.launch { settingsStore.setCaptureEnabled(true) }
    }
}
