package com.example.previewvault.ui.setup

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.example.previewvault.R
import com.example.previewvault.domain.model.CaptureState
import com.example.previewvault.ui.components.InfoNote

@Composable
fun SetupScreen(
    viewModel: SetupViewModel,
    onOpenAccessSettings: () -> Unit,
    onReviewDisclosure: () -> Unit,
    onGoToPreviews: () -> Unit,
    onBack: () -> Unit,
) {
    val state by viewModel.state.collectAsState()
    SetupContent(
        state = state,
        onOpenAccessSettings = onOpenAccessSettings,
        onStartSaving = viewModel::startSaving,
        onReviewDisclosure = onReviewDisclosure,
        onGoToPreviews = onGoToPreviews,
        onBack = onBack,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SetupContent(
    state: SetupUiState,
    onOpenAccessSettings: () -> Unit,
    onStartSaving: () -> Unit,
    onReviewDisclosure: () -> Unit,
    onGoToPreviews: () -> Unit,
    onBack: () -> Unit,
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.setup_title)) },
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
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val saving = state.captureState == CaptureState.ACTIVE
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatusRow(
                        label = stringResource(R.string.setup_access_label),
                        value = stringResource(if (state.accessGranted) R.string.setup_state_on else R.string.setup_state_off),
                    )
                    StatusRow(
                        label = stringResource(R.string.setup_saving_label),
                        value = stringResource(if (saving) R.string.setup_state_active else R.string.setup_state_paused),
                    )
                    // Guidance, not a detection: PreviewVault cannot observe Messenger's own settings.
                    StatusRow(
                        label = stringResource(R.string.setup_messenger_label),
                        value = stringResource(R.string.setup_messenger_value),
                    )
                }
            }

            when {
                !state.settings.hasConsent -> {
                    Text(stringResource(R.string.setup_consent_needed), style = MaterialTheme.typography.bodyMedium)
                    Button(
                        onClick = onReviewDisclosure,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    ) { Text(stringResource(R.string.setup_review_disclosure)) }
                }
                !state.accessGranted -> {
                    Text(stringResource(R.string.setup_open_settings_note), style = MaterialTheme.typography.bodyMedium)
                    Button(
                        onClick = onOpenAccessSettings,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    ) { Text(stringResource(R.string.setup_open_settings)) }
                }
                !saving -> {
                    Button(
                        onClick = onStartSaving,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    ) { Text(stringResource(R.string.setup_start_saving)) }
                }
                else -> {
                    Button(
                        onClick = onGoToPreviews,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                    ) { Text(stringResource(R.string.setup_go_to_previews)) }
                }
            }

            if (state.settings.hasConsent && state.accessGranted && !saving) {
                OutlinedButton(
                    onClick = onGoToPreviews,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                ) { Text(stringResource(R.string.setup_go_to_previews)) }
            }

            InfoNote(stringResource(R.string.setup_help_hidden))
        }
    }
}

@Composable
private fun StatusRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) { stateDescription = value },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Spacer(Modifier.size(12.dp))
        Text(value, style = MaterialTheme.typography.titleSmall)
    }
}

