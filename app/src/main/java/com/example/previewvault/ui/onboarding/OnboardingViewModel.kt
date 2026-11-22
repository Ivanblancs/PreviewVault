package com.example.previewvault.ui.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.previewvault.core.time.Clock
import com.example.previewvault.data.preferences.SettingsStore
import kotlinx.coroutines.launch

class OnboardingViewModel(
    private val settingsStore: SettingsStore,
    private val clock: Clock,
) : ViewModel() {

    /**
     * Records the consent timestamp and disclosure version. Called only from the explicit
     * "Continue" click after the user ticked the acknowledgement. Capture stays OFF until the
     * user also grants Android access and presses "Start saving previews".
     */
    fun acceptConsent(onDone: () -> Unit) {
        viewModelScope.launch {
            settingsStore.recordConsent(clock.nowMs())
            onDone()
        }
    }

    /** "Not now": opens the app read-only. Nothing is captured. */
    fun skip(onDone: () -> Unit) {
        viewModelScope.launch {
            settingsStore.completeOnboarding()
            onDone()
        }
    }
}
