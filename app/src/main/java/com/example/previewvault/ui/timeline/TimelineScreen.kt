package com.example.previewvault.ui.timeline

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.previewvault.R
import com.example.previewvault.domain.model.CaptureState
import com.example.previewvault.domain.model.ContentKind
import com.example.previewvault.domain.model.SavedPreview
import com.example.previewvault.domain.search.DatePreset
import com.example.previewvault.ui.components.LoadingState
import com.example.previewvault.ui.components.MinTouchTarget
import com.example.previewvault.ui.components.StateMessage
import com.example.previewvault.ui.components.StatusBanner
import com.example.previewvault.ui.components.Tone
import com.example.previewvault.ui.format.TimeFormat
import java.time.ZoneId
import java.util.Locale

@Composable
fun TimelineScreen(
    viewModel: TimelineViewModel,
    onOpenDetail: (Long) -> Unit,
    onOpenSettings: () -> Unit,
    onManageAccess: () -> Unit,
    onSetUp: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    TimelineContent(
        state = state,
        nowMs = System.currentTimeMillis(),
        onQueryChange = viewModel::setQuery,
        onLabelChange = viewModel::setLabel,
        onDatePresetChange = viewModel::setDatePreset,
        onToggleSort = viewModel::toggleSortOrder,
        onResetFilters = viewModel::resetFilters,
        onOpenDetail = onOpenDetail,
        onOpenSettings = onOpenSettings,
        onManageAccess = onManageAccess,
        onSetUp = onSetUp,
        onClearUnreadable = viewModel::clearUnreadableHistory,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimelineContent(
    state: TimelineUiState,
    nowMs: Long,
    onQueryChange: (String) -> Unit,
    onLabelChange: (String?) -> Unit,
    onDatePresetChange: (DatePreset) -> Unit,
    onToggleSort: () -> Unit,
    onResetFilters: () -> Unit,
    onOpenDetail: (Long) -> Unit,
    onOpenSettings: () -> Unit,
    onManageAccess: () -> Unit,
    onSetUp: () -> Unit,
    onClearUnreadable: () -> Unit,
) {
    var confirmClear by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.timeline_title)) },
                actions = {
                    IconButton(onClick = onOpenSettings, modifier = Modifier.size(MinTouchTarget)) {
                        Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.action_settings))
                    }
                },
            )
        },
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            CaptureBanner(state, onManageAccess, onSetUp, onOpenSettings)

            if (state.unreadableCount > 0) {
                StatusBanner(
                    tone = Tone.Warning,
                    text = stringResource(R.string.error_unreadable_title),
                    supporting = stringResource(R.string.error_unreadable_body),
                    actionLabel = stringResource(R.string.error_unreadable_action),
                    onAction = { confirmClear = true },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }

            if (state.totalCount > 0 || state.isFiltering) {
                SearchAndFilters(state, onQueryChange, onLabelChange, onDatePresetChange, onToggleSort, onResetFilters)
            }

            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                when {
                    state.loading -> LoadingState(stringResource(R.string.loading))
                    state.loadFailed -> StateMessage(
                        icon = Icons.Filled.Warning,
                        title = stringResource(R.string.error_unreadable_title),
                        body = stringResource(R.string.error_unreadable_body),
                        actionLabel = stringResource(R.string.error_unreadable_action),
                        onAction = { confirmClear = true },
                    )
                    state.items.isNotEmpty() -> PreviewList(state.items, nowMs, onOpenDetail)
                    state.totalCount > 0 -> StateMessage(
                        icon = Icons.Filled.Search,
                        title = stringResource(R.string.empty_search_title),
                        body = stringResource(R.string.empty_search_body),
                        actionLabel = stringResource(R.string.filter_reset),
                        onAction = onResetFilters,
                    )
                    state.unreadableCount > 0 -> Unit // the warning banner above already explains it
                    else -> EmptyForCapture(state.captureState)
                }
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            text = { Text(stringResource(R.string.error_unreadable_confirm)) },
            confirmButton = {
                TextButton(onClick = { confirmClear = false; onClearUnreadable() }) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
}

@Composable
private fun CaptureBanner(
    state: TimelineUiState,
    onManageAccess: () -> Unit,
    onSetUp: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
    val count = pluralStringResource(R.plurals.saved_count, state.totalCount, state.totalCount)
    when (state.captureState) {
        CaptureState.ACTIVE -> StatusBanner(Tone.Positive, stringResource(R.string.status_active), modifier, supporting = count)
        CaptureState.PAUSED -> StatusBanner(
            Tone.Neutral, stringResource(R.string.status_paused), modifier,
            supporting = count,
            actionLabel = stringResource(R.string.status_resume), onAction = onOpenSettings,
        )
        CaptureState.PERMISSION_OFF -> StatusBanner(
            Tone.Warning, stringResource(R.string.status_access_off), modifier,
            supporting = count,
            actionLabel = stringResource(R.string.status_manage_access), onAction = onManageAccess,
        )
        CaptureState.NOT_CONSENTED -> StatusBanner(
            Tone.Neutral, stringResource(R.string.status_not_consented), modifier,
            supporting = count,
            actionLabel = stringResource(R.string.status_set_up), onAction = onSetUp,
        )
        CaptureState.ERROR -> StatusBanner(
            Tone.Warning, stringResource(R.string.status_error), modifier,
            supporting = stringResource(R.string.error_storage_body),
            actionLabel = stringResource(R.string.status_details), onAction = onOpenSettings,
        )
    }
}

@Composable
private fun SearchAndFilters(
    state: TimelineUiState,
    onQueryChange: (String) -> Unit,
    onLabelChange: (String?) -> Unit,
    onDatePresetChange: (DatePreset) -> Unit,
    onToggleSort: () -> Unit,
    onResetFilters: () -> Unit,
) {
    OutlinedTextField(
        value = state.filter.query,
        onValueChange = onQueryChange,
        singleLine = true,
        placeholder = { Text(stringResource(R.string.search_hint)) },
        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
        trailingIcon = {
            if (state.filter.query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }, modifier = Modifier.size(MinTouchTarget)) {
                    Icon(Icons.Filled.Clear, contentDescription = stringResource(R.string.action_clear_search))
                }
            }
        },
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
    )

    LazyRow(
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items(DatePreset.entries.toList(), key = { it.name }) { preset ->
            FilterChip(
                selected = state.datePreset == preset,
                onClick = { onDatePresetChange(preset) },
                label = {
                    Text(
                        stringResource(
                            when (preset) {
                                DatePreset.ANY -> R.string.filter_any_time
                                DatePreset.TODAY -> R.string.filter_today
                                DatePreset.LAST_7_DAYS -> R.string.filter_7_days
                                DatePreset.LAST_30_DAYS -> R.string.filter_30_days
                            },
                        ),
                    )
                },
                modifier = Modifier.heightIn(min = MinTouchTarget),
            )
        }
        item(key = "sender") { SenderFilter(state, onLabelChange) }
        item(key = "sort") {
            FilterChip(
                selected = !state.filter.newestFirst,
                onClick = onToggleSort,
                label = {
                    Text(
                        stringResource(
                            if (state.filter.newestFirst) R.string.filter_newest_first else R.string.filter_oldest_first,
                        ),
                    )
                },
                modifier = Modifier.heightIn(min = MinTouchTarget),
            )
        }
        if (state.isFiltering) {
            item(key = "reset") {
                TextButton(onClick = onResetFilters, modifier = Modifier.heightIn(min = MinTouchTarget)) {
                    Text(stringResource(R.string.filter_reset))
                }
            }
        }
    }
}

@Composable
private fun SenderFilter(state: TimelineUiState, onLabelChange: (String?) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        FilterChip(
            selected = state.filter.label != null,
            onClick = { expanded = true },
            label = {
                Text(
                    text = state.filter.label?.let { stringResource(R.string.filter_sender_prefix, it) }
                        ?: stringResource(R.string.filter_all_senders),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            modifier = Modifier.heightIn(min = MinTouchTarget),
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.filter_all_senders)) },
                onClick = { expanded = false; onLabelChange(null) },
            )
            state.labels.take(MAX_SENDER_MENU_ITEMS).forEach { label ->
                DropdownMenuItem(
                    text = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    onClick = { expanded = false; onLabelChange(label) },
                )
            }
        }
    }
}

private const val MAX_SENDER_MENU_ITEMS = 50

@Composable
private fun EmptyForCapture(captureState: CaptureState) {
    when (captureState) {
        CaptureState.PERMISSION_OFF -> StateMessage(
            Icons.Filled.Notifications,
            stringResource(R.string.empty_access_off_title),
            stringResource(R.string.empty_access_off_body),
        )
        CaptureState.PAUSED -> StateMessage(
            Icons.Filled.Lock,
            stringResource(R.string.empty_paused_title),
            stringResource(R.string.empty_paused_body),
        )
        CaptureState.NOT_CONSENTED -> StateMessage(
            Icons.Filled.Lock,
            stringResource(R.string.empty_not_consented_title),
            stringResource(R.string.empty_not_consented_body),
        )
        CaptureState.ACTIVE, CaptureState.ERROR -> StateMessage(
            Icons.Filled.Notifications,
            stringResource(R.string.empty_none_title),
            stringResource(R.string.empty_none_body),
        )
    }
}

@Composable
private fun PreviewList(items: List<SavedPreview>, nowMs: Long, onOpenDetail: (Long) -> Unit) {
    val zone = remember { ZoneId.systemDefault() }
    val locale = currentLocale()
    val today = stringResource(R.string.time_today)
    val yesterday = stringResource(R.string.time_yesterday)
    LazyColumn(modifier = Modifier.fillMaxSize()) {
        items(items, key = { it.id }) { preview ->
            PreviewRow(
                preview = preview,
                timeLabel = TimeFormat.listTimestamp(preview.capturedAtEpochMs, nowMs, zone, locale, today, yesterday),
                onClick = { onOpenDetail(preview.id) },
            )
            HorizontalDivider(modifier = Modifier.padding(start = 72.dp), color = MaterialTheme.colorScheme.outlineVariant)
        }
    }
}

@Composable
private fun currentLocale(): Locale {
    val configuration = LocalConfiguration.current
    return configuration.locales[0] ?: Locale.getDefault()
}

/** One saved preview. Always labeled "Saved preview"; never shows any deleted/unsent status. */
@Composable
fun PreviewRow(preview: SavedPreview, timeLabel: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .clickable(onClick = onClick)
            .semantics(mergeDescendants = true) { }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.size(40.dp).clip(CircleShape),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    Icons.Filled.Notifications,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        Spacer(Modifier.size(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.Top) {
                Text(
                    text = preview.sender ?: preview.conversation ?: stringResource(R.string.row_unknown_sender),
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.size(8.dp))
                Text(
                    text = timeLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            val sub = buildList {
                add(stringResource(R.string.row_label_saved_preview))
                if (preview.sender != null && preview.conversation != null) {
                    add(stringResource(R.string.row_in_conversation, preview.conversation))
                }
                if (preview.contentKind == ContentKind.LIMITED_PREVIEW) add(stringResource(R.string.detail_limited_preview))
            }.joinToString(" · ")
            Text(sub, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.size(2.dp))
            Text(
                text = preview.body,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
