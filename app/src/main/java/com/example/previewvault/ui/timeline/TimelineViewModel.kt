package com.example.previewvault.ui.timeline

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.previewvault.core.time.Clock
import com.example.previewvault.data.repo.MessageRepository
import com.example.previewvault.domain.model.CaptureState
import com.example.previewvault.domain.model.SavedPreview
import com.example.previewvault.domain.search.DatePreset
import com.example.previewvault.domain.search.PreviewFilter
import com.example.previewvault.domain.search.TimelineFilter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.ZoneId

data class TimelineUiState(
    val loading: Boolean = true,
    val items: List<SavedPreview> = emptyList(),
    /** Total readable saved previews before any filter. */
    val totalCount: Int = 0,
    val unreadableCount: Int = 0,
    val captureState: CaptureState = CaptureState.NOT_CONSENTED,
    val filter: TimelineFilter = TimelineFilter(),
    val datePreset: DatePreset = DatePreset.ANY,
    val labels: List<String> = emptyList(),
    val loadFailed: Boolean = false,
) {
    val isFiltering: Boolean get() = filter.isNarrowing
}

class TimelineViewModel(
    private val repository: MessageRepository,
    captureState: Flow<CaptureState>,
    private val clock: Clock,
    private val zone: ZoneId = ZoneId.systemDefault(),
    computeDispatcher: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {

    private data class Controls(val query: String, val label: String?, val preset: DatePreset, val newestFirst: Boolean)

    private val controls = MutableStateFlow(Controls("", null, DatePreset.ANY, true))

    val state: StateFlow<TimelineUiState> = combine(
        repository.observeTimeline(),
        controls,
        captureState,
    ) { timeline, c, capture ->
        val filter = TimelineFilter(
            query = c.query,
            label = c.label,
            fromEpochMs = c.preset.fromEpochMs(clock.nowMs(), zone),
            newestFirst = c.newestFirst,
        )
        TimelineUiState(
            loading = false,
            items = PreviewFilter.apply(timeline.items, filter),
            totalCount = timeline.items.size,
            unreadableCount = timeline.unreadableCount,
            captureState = capture,
            filter = filter,
            datePreset = c.preset,
            labels = PreviewFilter.availableLabels(timeline.items),
        )
    }
        .flowOn(computeDispatcher)
        .catch { e ->
            if (e is CancellationException) throw e
            emit(TimelineUiState(loading = false, loadFailed = true))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), TimelineUiState())

    fun setQuery(query: String) = controls.update { it.copy(query = query.take(MAX_QUERY_CHARS)) }
    fun setLabel(label: String?) = controls.update { it.copy(label = label) }
    fun setDatePreset(preset: DatePreset) = controls.update { it.copy(preset = preset) }
    fun toggleSortOrder() = controls.update { it.copy(newestFirst = !it.newestFirst) }
    fun resetFilters() = controls.update { Controls("", null, DatePreset.ANY, it.newestFirst) }

    /** Recovery path for unreadable history: delete everything and create fresh keys. */
    fun clearUnreadableHistory() {
        viewModelScope.launch { repository.clearAll(replaceKeys = true) }
    }

    private companion object {
        const val MAX_QUERY_CHARS = 200
    }
}
