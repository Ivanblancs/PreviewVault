package com.example.previewvault.ui.diagnostics

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.previewvault.data.diagnostics.DiagnosticsStore
import com.example.previewvault.domain.diagnostics.DiagnosisAdvisor
import com.example.previewvault.domain.diagnostics.DiagnosticsSnapshot
import com.example.previewvault.domain.diagnostics.Finding
import com.example.previewvault.domain.model.CaptureState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

data class DiagnosticsUiState(
    val snapshot: DiagnosticsSnapshot = DiagnosticsSnapshot(),
    val accessGranted: Boolean = false,
    val listenerConnected: Boolean = false,
    val captureState: CaptureState = CaptureState.NOT_CONSENTED,
    val findings: List<Finding> = emptyList(),
)

class DiagnosticsViewModel(
    private val store: DiagnosticsStore,
    accessGranted: Flow<Boolean>,
    listenerConnected: Flow<Boolean>,
    captureState: Flow<CaptureState>,
    private val reconnect: () -> Unit,
) : ViewModel() {

    val state: StateFlow<DiagnosticsUiState> = combine(
        store.state,
        accessGranted,
        listenerConnected,
        captureState,
    ) { snapshot, granted, connected, capture ->
        DiagnosticsUiState(
            snapshot = snapshot,
            accessGranted = granted,
            listenerConnected = connected,
            captureState = capture,
            findings = DiagnosisAdvisor.diagnose(snapshot, granted, connected, capture),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DiagnosticsUiState())

    fun reconnectListener() = reconnect()

    fun resetCounters() = store.reset()
}
