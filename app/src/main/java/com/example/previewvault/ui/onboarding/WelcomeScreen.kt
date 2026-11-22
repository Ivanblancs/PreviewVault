package com.example.previewvault.ui.onboarding

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.example.previewvault.R
import com.example.previewvault.ui.components.MinTouchTarget

/** Stateful wrapper: owns the acknowledgement checkbox, which is never pre-ticked. */
@Composable
fun WelcomeScreen(
    viewModel: OnboardingViewModel,
    onConsented: () -> Unit,
    onNotNow: () -> Unit,
) {
    var acknowledged by rememberSaveable { mutableStateOf(false) }
    WelcomeContent(
        acknowledged = acknowledged,
        onAcknowledgedChange = { acknowledged = it },
        onContinue = { if (acknowledged) viewModel.acceptConsent(onConsented) },
        onNotNow = { viewModel.skip(onNotNow) },
    )
}

@Composable
fun WelcomeContent(
    acknowledged: Boolean,
    onAcknowledgedChange: (Boolean) -> Unit,
    onContinue: () -> Unit,
    onNotNow: () -> Unit,
) {
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .safeDrawingPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp),
        ) {
            Text(
                text = stringResource(R.string.welcome_title),
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.semantics { heading() },
            )
            Spacer(Modifier.size(12.dp))
            Text(
                text = stringResource(R.string.welcome_description),
                style = MaterialTheme.typography.bodyLarge,
            )
            Spacer(Modifier.size(20.dp))

            // Prominent disclosure: shown in full BEFORE any system settings are opened.
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        text = stringResource(R.string.welcome_disclosure_title),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.semantics { heading() },
                    )
                    Spacer(Modifier.size(8.dp))
                    Text(
                        text = stringResource(R.string.welcome_disclosure),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
            }
            Spacer(Modifier.size(16.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = MinTouchTarget)
                    .toggleable(value = acknowledged, role = Role.Checkbox, onValueChange = onAcknowledgedChange),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Checkbox(checked = acknowledged, onCheckedChange = null)
                Spacer(Modifier.size(8.dp))
                Text(stringResource(R.string.welcome_consent), style = MaterialTheme.typography.bodyMedium)
            }
            Spacer(Modifier.size(16.dp))

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onContinue,
                    enabled = acknowledged,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                ) { Text(stringResource(R.string.welcome_continue)) }
                OutlinedButton(
                    onClick = onNotNow,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                ) { Text(stringResource(R.string.welcome_not_now)) }
            }
            Spacer(Modifier.size(12.dp))
            Text(
                text = stringResource(R.string.welcome_not_now_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.size(8.dp))
            Text(
                text = stringResource(R.string.welcome_independent),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
