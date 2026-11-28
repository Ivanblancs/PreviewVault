package com.example.previewvault.ui

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.previewvault.AppContainer
import com.example.previewvault.core.time.SystemClock
import com.example.previewvault.ui.detail.DetailViewModel
import com.example.previewvault.ui.diagnostics.DiagnosticsViewModel
import com.example.previewvault.ui.onboarding.OnboardingViewModel
import com.example.previewvault.ui.settings.SettingsViewModel
import com.example.previewvault.ui.setup.SetupViewModel
import com.example.previewvault.ui.timeline.TimelineViewModel

const val DETAIL_ID_ARG = "id"

/** One factory per ViewModel type, all built from the Application-owned [AppContainer]. */
class ViewModelFactories(private val container: AppContainer) {

    val main: ViewModelProvider.Factory = viewModelFactory {
        initializer { MainViewModel(container.settingsStore) }
    }

    val onboarding: ViewModelProvider.Factory = viewModelFactory {
        initializer { OnboardingViewModel(container.settingsStore, SystemClock) }
    }

    val setup: ViewModelProvider.Factory = viewModelFactory {
        initializer { SetupViewModel(container.settingsStore, container.accessMonitor.granted, container.captureState) }
    }

    val timeline: ViewModelProvider.Factory = viewModelFactory {
        initializer { TimelineViewModel(container.repository, container.captureState, SystemClock) }
    }

    val detail: ViewModelProvider.Factory = viewModelFactory {
        initializer {
            val handle: SavedStateHandle = createSavedStateHandle()
            DetailViewModel(handle.get<Long>(DETAIL_ID_ARG) ?: -1L, container.repository)
        }
    }

    val diagnostics: ViewModelProvider.Factory = viewModelFactory {
        initializer {
            DiagnosticsViewModel(
                container.diagnostics,
                container.accessMonitor.granted,
                container.accessMonitor.connected,
                container.captureState,
                container.accessMonitor::requestRebindIfNeeded,
            )
        }
    }

    val settings: ViewModelProvider.Factory = viewModelFactory {
        initializer {
            SettingsViewModel(
                container.settingsStore,
                container.repository,
                container.accessMonitor.granted,
                container.captureState,
            )
        }
    }
}
