package com.example.previewvault.ui.diagnostics

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.previewvault.R
import com.example.previewvault.domain.diagnostics.Finding
import com.example.previewvault.domain.diagnostics.NotificationShape
import com.example.previewvault.domain.diagnostics.SkipReason
import com.example.previewvault.domain.model.CaptureState
import com.example.previewvault.ui.components.InfoNote
import com.example.previewvault.ui.components.MinTouchTarget
import com.example.previewvault.ui.components.SectionHeader
import com.example.previewvault.ui.components.StatusBanner
import com.example.previewvault.ui.components.Tone
import com.example.previewvault.ui.format.TimeFormat
import java.time.ZoneId
import java.util.Locale

@Composable
fun DiagnosticsScreen(
    viewModel: DiagnosticsViewModel,
    onManageAccess: () -> Unit,
    onBack: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    // Re-read on resume: the user may have just changed it in Android settings.
    var batteryUnrestricted by remember { mutableStateOf(isBatteryUnrestricted(context)) }
    LifecycleResumeEffect(Unit) {
        batteryUnrestricted = isBatteryUnrestricted(context)
        onPauseOrDispose { }
    }
    DiagnosticsContent(
        state = state,
        batteryUnrestricted = batteryUnrestricted,
        onBatterySettings = { openBatterySettings(context) },
        onReconnect = viewModel::reconnectListener,
        onReset = viewModel::resetCounters,
        onManageAccess = onManageAccess,
        onBack = onBack,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DiagnosticsContent(
    state: DiagnosticsUiState,
    batteryUnrestricted: Boolean,
    onBatterySettings: () -> Unit,
    onReconnect: () -> Unit,
    onReset: () -> Unit,
    onManageAccess: () -> Unit,
    onBack: () -> Unit,
) {
    val s = state.snapshot
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.diag_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.action_back))
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(bottom = 24.dp),
        ) {
            InfoNote(stringResource(R.string.diag_privacy_note))

            // ---- Right now ----
            SectionHeader(stringResource(R.string.diag_section_now))
            StatRow(
                stringResource(R.string.diag_row_access),
                stringResource(if (state.accessGranted) R.string.diag_on else R.string.diag_off),
            )
            StatRow(
                stringResource(R.string.diag_row_connection),
                stringResource(if (state.listenerConnected) R.string.diag_connected else R.string.diag_not_connected),
            )
            StatRow(stringResource(R.string.diag_row_saving), stringResource(captureStateLabel(state.captureState)))
            StatRow(
                stringResource(R.string.diag_row_battery),
                stringResource(if (batteryUnrestricted) R.string.diag_battery_unrestricted else R.string.diag_battery_restricted),
            )
            if (!batteryUnrestricted) {
                StatusBanner(
                    tone = Tone.Warning,
                    text = stringResource(R.string.diag_battery_warning),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }
            Row(
                modifier = Modifier.padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                OutlinedButton(onClick = onReconnect, modifier = Modifier.heightIn(min = MinTouchTarget)) {
                    Text(stringResource(R.string.diag_reconnect))
                }
                OutlinedButton(onClick = onManageAccess, modifier = Modifier.heightIn(min = MinTouchTarget)) {
                    Text(stringResource(R.string.settings_manage_access))
                }
            }
            OutlinedButton(
                onClick = onBatterySettings,
                modifier = Modifier.padding(horizontal = 8.dp).heightIn(min = MinTouchTarget),
            ) {
                Text(stringResource(R.string.diag_battery_settings))
            }
            HorizontalDivider(Modifier.padding(vertical = 12.dp))

            // ---- What this means ----
            SectionHeader(stringResource(R.string.diag_section_findings))
            if (state.findings.isEmpty()) {
                Text(
                    stringResource(R.string.diag_finding_none),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
            state.findings.forEach { finding ->
                StatusBanner(
                    tone = if (finding == Finding.WORKING) Tone.Positive else Tone.Warning,
                    text = stringResource(findingText(finding)),
                    supporting = if (finding == Finding.OTHER_FACEBOOK_APP) s.lastOtherFacebookPackage else null,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                )
            }
            HorizontalDivider(Modifier.padding(vertical = 12.dp))

            // ---- Counters ----
            SectionHeader(stringResource(R.string.diag_section_counters))
            s.countingSince?.let {
                StatRow(stringResource(R.string.diag_row_since), formatTime(it))
            }
            StatRow(stringResource(R.string.diag_row_connects), s.listenerConnects.toString())
            StatRow(stringResource(R.string.diag_row_last_connect), s.lastConnectedAt?.let(::formatTime) ?: stringResource(R.string.diag_never))
            StatRow(stringResource(R.string.diag_row_any_seen), s.anySeen.toString())
            StatRow(stringResource(R.string.diag_row_other_fb), s.otherFacebookSeen.toString())
            StatRow(stringResource(R.string.diag_row_messenger_seen), s.messengerSeen.toString())
            StatRow(stringResource(R.string.diag_row_last_messenger), s.lastMessengerAt?.let(::formatTime) ?: stringResource(R.string.diag_never))
            StatRow(stringResource(R.string.diag_row_saved), s.saved.toString())
            StatRow(stringResource(R.string.diag_row_duplicates), s.duplicates.toString())
            SkipReason.entries.forEach { reason ->
                val n = s.skippedCount(reason)
                if (n > 0) StatRow(stringResource(skipLabel(reason)), n.toString())
            }
            if (s.storageFailures > 0) StatRow(stringResource(R.string.diag_row_storage_failures), s.storageFailures.toString())
            if (s.internalErrors > 0) StatRow(stringResource(R.string.diag_row_internal_errors), s.internalErrors.toString())
            HorizontalDivider(Modifier.padding(vertical = 12.dp))

            // ---- Last Messenger notification (structure only) ----
            SectionHeader(stringResource(R.string.diag_section_shape))
            val shape = s.lastShape
            if (shape == null) {
                Text(
                    stringResource(R.string.diag_shape_none),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            } else {
                ShapeRows(shape)
            }

            TextButton(
                onClick = onReset,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 16.dp).heightIn(min = MinTouchTarget),
            ) {
                Text(stringResource(R.string.diag_reset))
            }
        }
    }
}

@Composable
private fun ShapeRows(shape: NotificationShape) {
    StatRow(stringResource(R.string.diag_shape_style), yesNo(shape.hasMessagingStyle))
    StatRow(stringResource(R.string.diag_shape_messages), shape.messageCount.toString())
    StatRow(stringResource(R.string.diag_shape_title), yesNo(shape.hasTitle))
    StatRow(stringResource(R.string.diag_shape_conv_title), yesNo(shape.hasConversationTitle))
    StatRow(stringResource(R.string.diag_shape_text), yesNo(shape.hasText))
    StatRow(stringResource(R.string.diag_shape_big_text), yesNo(shape.hasBigText))
    StatRow(stringResource(R.string.diag_shape_lines), shape.textLineCount.toString())
    StatRow(stringResource(R.string.diag_shape_category), shape.category ?: stringResource(R.string.diag_none))
    StatRow(stringResource(R.string.diag_shape_summary), yesNo(shape.isGroupSummary))
    StatRow(stringResource(R.string.diag_shape_ongoing), yesNo(shape.isOngoing))
}

@Composable
private fun yesNo(value: Boolean): String = stringResource(if (value) R.string.diag_yes else R.string.diag_no)

@Composable
private fun StatRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 40.dp)
            .padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** True when Android exempts this app from battery optimization (Doze/app standby won't hold back the listener). */
private fun isBatteryUnrestricted(context: Context): Boolean =
    context.getSystemService(PowerManager::class.java)?.isIgnoringBatteryOptimizations(context.packageName) == true

/**
 * Opens the system battery-optimization list (no extra permission needed). Some OEM builds lack it,
 * so fall back to this app's App info page, where battery can be set to Unrestricted.
 */
private fun openBatterySettings(context: Context) {
    try {
        context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (e: ActivityNotFoundException) {
        context.startActivity(
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    }
}

private fun formatTime(epochMs: Long): String =
    TimeFormat.fullTimestamp(epochMs, ZoneId.systemDefault(), Locale.getDefault())

private fun captureStateLabel(state: CaptureState): Int = when (state) {
    CaptureState.ACTIVE -> R.string.diag_state_active
    CaptureState.PAUSED -> R.string.diag_state_paused
    CaptureState.NOT_CONSENTED -> R.string.diag_state_not_consented
    CaptureState.PERMISSION_OFF -> R.string.diag_state_permission_off
    CaptureState.ERROR -> R.string.diag_state_error
}

private fun skipLabel(reason: SkipReason): Int = when (reason) {
    SkipReason.NO_CONSENT -> R.string.diag_skip_no_consent
    SkipReason.SAVING_OFF -> R.string.diag_skip_saving_off
    SkipReason.ACCESS_OFF -> R.string.diag_skip_access_off
    SkipReason.GROUP_SUMMARY -> R.string.diag_skip_group_summary
    SkipReason.ONGOING -> R.string.diag_skip_ongoing
    SkipReason.NON_MESSAGE_CATEGORY -> R.string.diag_skip_non_message
    SkipReason.NO_USABLE_TEXT -> R.string.diag_skip_no_text
}

private fun findingText(finding: Finding): Int = when (finding) {
    Finding.WORKING -> R.string.diag_finding_working
    Finding.ACCESS_OFF -> R.string.diag_finding_access_off
    Finding.LISTENER_NOT_CONNECTED -> R.string.diag_finding_not_connected
    Finding.SAVING_NOT_ACTIVE -> R.string.diag_finding_saving_not_active
    Finding.NOTHING_RECEIVED_YET -> R.string.diag_finding_nothing_received
    Finding.NO_MESSENGER_NOTIFICATION -> R.string.diag_finding_no_messenger
    Finding.OTHER_FACEBOOK_APP -> R.string.diag_finding_other_fb
    Finding.MESSENGER_BLOCKED_BY_SETTINGS -> R.string.diag_finding_blocked
    Finding.MESSENGER_NO_TEXT -> R.string.diag_finding_no_text
    Finding.MESSENGER_NOT_A_MESSAGE -> R.string.diag_finding_not_message
    Finding.ONLY_DUPLICATES -> R.string.diag_finding_duplicates
    Finding.STORAGE_ERROR -> R.string.diag_finding_storage
    Finding.INTERNAL_ERRORS -> R.string.diag_finding_internal
}
