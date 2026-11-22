package com.example.previewvault.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.previewvault.data.preferences.SettingsStore
import com.example.previewvault.data.repo.MessageRepository
import com.example.previewvault.domain.model.CaptureState
import com.example.previewvault.domain.model.RetentionPolicy
import com.example.previewvault.domain.model.UserSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SettingsUiState(
    val settings: UserSettings = UserSettings(),
    val accessGranted: Boolean = false,
    val captureState: CaptureState = CaptureState.NOT_CONSENTED,
) {
    /** The save switch can only be on when consent and OS access both exist. */
    val canEnableCapture: Boolean get() = settings.hasConsent && accessGranted
}

class SettingsViewModel(
    private val settingsStore: SettingsStore,
    private val repository: MessageRepository,
    accessGranted: Flow<Boolean>,
    captureState: Flow<CaptureState>,
) : ViewModel() {

    val state: StateFlow<SettingsUiState> = combine(
        settingsStore.settings,
        accessGranted,
        captureState,
    ) { settings, granted, capture -> SettingsUiState(settings, granted, capture) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SettingsUiState())

    fun setCaptureEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setCaptureEnabled(enabled) }
    }

    /** Changing retention immediately removes anything now outside the window. */
    fun setRetention(policy: RetentionPolicy) {
        viewModelScope.launch {
            settingsStore.setRetention(policy)
            repository.enforceLimits(policy)
        }
    }

    fun clearAll() {
        viewModelScope.launch { repository.clearAll() }
    }

    /** Stops capture and withdraws consent. Existing saved history stays until the user deletes it. */
    fun withdrawConsent() {
        viewModelScope.launch { settingsStore.revokeConsent() }
    }

    fun setAppLockEnabled(enabled: Boolean) {
        viewModelScope.launch { settingsStore.setAppLockEnabled(enabled) }
    }
}
