package com.example.previewvault.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.previewvault.data.preferences.SettingsStore
import com.example.previewvault.domain.model.UserSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn

/** Activity-level state: the loaded settings (null while loading) and the optional app-lock state. */
class MainViewModel(settingsStore: SettingsStore) : ViewModel() {

    val settings: StateFlow<UserSettings?> = settingsStore.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _unlocked = MutableStateFlow(false)
    val unlocked: StateFlow<Boolean> = _unlocked.asStateFlow()

    fun onUnlocked() { _unlocked.value = true }

    /** Called when the app leaves the foreground, so the next open asks again. */
    fun lock() { _unlocked.value = false }
}
