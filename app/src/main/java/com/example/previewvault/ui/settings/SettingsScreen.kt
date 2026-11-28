package com.example.previewvault.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.previewvault.R
import com.example.previewvault.domain.model.RetentionPolicy
import com.example.previewvault.ui.components.InfoNote
import com.example.previewvault.ui.components.MinTouchTarget
import com.example.previewvault.ui.components.SectionHeader

@Composable
fun SettingsScreen(
    viewModel: SettingsViewModel,
    versionName: String,
    appLockAvailable: Boolean,
    onRequestAppLockChange: (Boolean) -> Unit,
    onManageAccess: () -> Unit,
    onReviewDisclosure: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onBack: () -> Unit,
    onOpenDiagnostics: () -> Unit = {},
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    SettingsContent(
        state = state,
        versionName = versionName,
        appLockAvailable = appLockAvailable,
        onCaptureChange = viewModel::setCaptureEnabled,
        onRetentionChange = viewModel::setRetention,
        onRequestAppLockChange = onRequestAppLockChange,
        onManageAccess = onManageAccess,
        onReviewDisclosure = onReviewDisclosure,
        onWithdrawConsent = viewModel::withdrawConsent,
        onClearAll = viewModel::clearAll,
        onOpenPrivacy = onOpenPrivacy,
        onBack = onBack,
        onOpenDiagnostics = onOpenDiagnostics,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsContent(
    state: SettingsUiState,
    versionName: String,
    appLockAvailable: Boolean,
    onCaptureChange: (Boolean) -> Unit,
    onRetentionChange: (RetentionPolicy) -> Unit,
    onRequestAppLockChange: (Boolean) -> Unit,
    onManageAccess: () -> Unit,
    onReviewDisclosure: () -> Unit,
    onWithdrawConsent: () -> Unit,
    onClearAll: () -> Unit,
    onOpenPrivacy: () -> Unit,
    onBack: () -> Unit,
    onOpenDiagnostics: () -> Unit = {},
) {
    var confirmClear by remember { mutableStateOf(false) }
    var confirmWithdraw by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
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
                .verticalScroll(rememberScrollState()),
        ) {
            // ---- Capture ----
            SectionHeader(stringResource(R.string.settings_section_capture))
            val switchOn = state.settings.captureEnabled && state.canEnableCapture
            ToggleRow(
                label = stringResource(R.string.settings_save_switch),
                supporting = when {
                    !state.settings.hasConsent -> stringResource(R.string.settings_save_switch_needs_consent)
                    !state.accessGranted -> stringResource(R.string.settings_save_switch_needs_access)
                    else -> null
                },
                checked = switchOn,
                enabled = state.canEnableCapture,
                onCheckedChange = onCaptureChange,
            )
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.settings_access_row), style = MaterialTheme.typography.bodyLarge)
                    Text(
                        stringResource(
                            if (state.accessGranted) R.string.settings_access_granted else R.string.settings_access_not_granted,
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                OutlinedButton(onClick = onManageAccess, modifier = Modifier.heightIn(min = MinTouchTarget)) {
                    Text(stringResource(R.string.settings_manage_access))
                }
            }
            InfoNote(stringResource(R.string.settings_access_note))
            TextButton(
                onClick = onOpenDiagnostics,
                modifier = Modifier.padding(horizontal = 8.dp).heightIn(min = MinTouchTarget),
            ) {
                Text(stringResource(R.string.settings_open_diagnostics))
            }
            Row(
                modifier = Modifier.padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                TextButton(onClick = onReviewDisclosure, modifier = Modifier.heightIn(min = MinTouchTarget)) {
                    Text(stringResource(R.string.settings_review_disclosure))
                }
                if (state.settings.hasConsent) {
                    TextButton(onClick = { confirmWithdraw = true }, modifier = Modifier.heightIn(min = MinTouchTarget)) {
                        Text(stringResource(R.string.settings_withdraw_consent))
                    }
                }
            }
            HorizontalDivider(Modifier.padding(vertical = 8.dp))

            // ---- History ----
            SectionHeader(stringResource(R.string.settings_section_history))
            RetentionRow(selected = state.settings.retention, onSelect = onRetentionChange)
            InfoNote(stringResource(R.string.settings_cap_note))
            TextButton(
                onClick = { confirmClear = true },
                modifier = Modifier.padding(horizontal = 8.dp).heightIn(min = MinTouchTarget),
            ) {
                Text(stringResource(R.string.settings_clear_all), color = MaterialTheme.colorScheme.error)
            }
            HorizontalDivider(Modifier.padding(vertical = 8.dp))

            // ---- App lock ----
            SectionHeader(stringResource(R.string.settings_section_security))
            ToggleRow(
                label = stringResource(R.string.settings_app_lock),
                supporting = if (appLockAvailable) null else stringResource(R.string.settings_app_lock_unavailable),
                checked = state.settings.appLockEnabled,
                enabled = appLockAvailable,
                onCheckedChange = onRequestAppLockChange,
            )
            InfoNote(stringResource(R.string.settings_app_lock_note))
            HorizontalDivider(Modifier.padding(vertical = 8.dp))

            // ---- Privacy & about ----
            SectionHeader(stringResource(R.string.settings_section_privacy))
            Text(
                stringResource(R.string.settings_privacy_summary),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
            TextButton(onClick = onOpenPrivacy, modifier = Modifier.padding(horizontal = 8.dp).heightIn(min = MinTouchTarget)) {
                Text(stringResource(R.string.settings_view_privacy))
            }
            Text(
                stringResource(R.string.settings_independent),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
            Text(
                stringResource(R.string.settings_version, versionName),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )
            Spacer(Modifier.size(24.dp))
        }
    }

    if (confirmClear) {
        ConfirmDialog(
            message = stringResource(R.string.settings_clear_all_confirm),
            confirmLabel = stringResource(R.string.action_delete),
            onConfirm = { confirmClear = false; onClearAll() },
            onDismiss = { confirmClear = false },
        )
    }
    if (confirmWithdraw) {
        ConfirmDialog(
            message = stringResource(R.string.settings_withdraw_consent_confirm),
            confirmLabel = stringResource(R.string.settings_withdraw_consent),
            onConfirm = { confirmWithdraw = false; onWithdrawConsent() },
            onDismiss = { confirmWithdraw = false },
        )
    }
}

@Composable
private fun ToggleRow(
    label: String,
    supporting: String?,
    checked: Boolean,
    enabled: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(horizontal = 16.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyLarge)
            if (supporting != null) {
                Text(supporting, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Spacer(Modifier.size(12.dp))
        Switch(checked = checked, onCheckedChange = null, enabled = enabled)
    }
}

@Composable
private fun RetentionRow(selected: RetentionPolicy, onSelect: (RetentionPolicy) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Column(Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
        Text(stringResource(R.string.settings_retention_label), style = MaterialTheme.typography.bodyLarge)
        Box {
            OutlinedButton(onClick = { expanded = true }, modifier = Modifier.heightIn(min = MinTouchTarget)) {
                Text(retentionLabel(selected))
                Icon(Icons.Filled.ArrowDropDown, contentDescription = null)
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                RetentionPolicy.entries.forEach { policy ->
                    DropdownMenuItem(
                        text = { Text(retentionLabel(policy)) },
                        onClick = { expanded = false; onSelect(policy) },
                    )
                }
            }
        }
    }
}

@Composable
private fun retentionLabel(policy: RetentionPolicy): String = stringResource(
    when (policy) {
        RetentionPolicy.DAYS_7 -> R.string.retention_7
        RetentionPolicy.DAYS_30 -> R.string.retention_30
        RetentionPolicy.DAYS_90 -> R.string.retention_90
        RetentionPolicy.FOREVER -> R.string.retention_forever
    },
)

@Composable
private fun ConfirmDialog(message: String, confirmLabel: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        text = { Text(message) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(confirmLabel) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}
