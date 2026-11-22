package com.example.previewvault.ui.lock

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.previewvault.R
import com.example.previewvault.core.security.DeviceAuthenticator

/** Runs the system unlock prompt: (title, onResult). */
typealias AuthRunner = (String, (Boolean) -> Unit) -> Unit

/**
 * Returns a function that shows the system unlock prompt: the biometric/credential dialog on API 30+,
 * the device-credential screen on API 26-29. The result is delivered on the main thread.
 */
@Composable
fun rememberAuthRunner(authenticator: DeviceAuthenticator): AuthRunner {
    val pending = remember { arrayOfNulls<(Boolean) -> Unit>(1) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val callback = pending[0]
        pending[0] = null
        callback?.invoke(result.resultCode == Activity.RESULT_OK)
    }
    return remember(authenticator, launcher) {
        { title, onResult ->
            if (authenticator.usesBiometricPrompt()) {
                authenticator.authenticateWithPrompt(title, onResult)
            } else {
                val intent = authenticator.credentialIntent(title)
                if (intent == null) {
                    onResult(false)
                } else {
                    pending[0] = onResult
                    launcher.launch(intent)
                }
            }
        }
    }
}

@Composable
fun LockScreen(runAuth: AuthRunner, onUnlocked: () -> Unit) {
    var failed by remember { mutableStateOf(false) }
    val title = stringResource(R.string.settings_app_lock_prompt_title)
    val attempt = { runAuth(title) { ok -> if (ok) onUnlocked() else failed = true } }

    // Prompt once automatically on first show; the button allows retry. No content is visible meanwhile.
    LaunchedEffect(Unit) { attempt() }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier.safeDrawingPadding().padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(56.dp), tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.size(16.dp))
            Text(
                stringResource(R.string.lock_title),
                style = MaterialTheme.typography.headlineSmall,
                modifier = Modifier.semantics { heading() },
            )
            Spacer(Modifier.size(8.dp))
            Text(stringResource(R.string.lock_body), style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
            if (failed) {
                Spacer(Modifier.size(8.dp))
                Text(stringResource(R.string.lock_failed), color = MaterialTheme.colorScheme.error)
            }
            Spacer(Modifier.size(24.dp))
            Button(onClick = { attempt() }, modifier = Modifier.heightIn(min = 52.dp)) {
                Text(stringResource(R.string.lock_unlock))
            }
        }
    }
}
