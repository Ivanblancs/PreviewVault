package com.example.previewvault

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.previewvault.core.security.DeviceAuthenticator
import com.example.previewvault.ui.MainViewModel
import com.example.previewvault.ui.ViewModelFactories
import com.example.previewvault.ui.components.LoadingState
import com.example.previewvault.ui.lock.LockScreen
import com.example.previewvault.ui.lock.rememberAuthRunner
import com.example.previewvault.ui.navigation.AppNavHost
import com.example.previewvault.ui.navigation.Routes
import com.example.previewvault.ui.theme.PreviewVaultTheme
import androidx.compose.ui.res.stringResource

class MainActivity : ComponentActivity() {

    private val container: AppContainer get() = (application as PreviewVaultApplication).container
    private val factories by lazy { ViewModelFactories(container) }
    private val mainViewModel: MainViewModel by viewModels { factories.main }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Keep saved previews out of screenshots and the recent-apps thumbnail.
        window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        enableEdgeToEdge()
        setContent {
            PreviewVaultTheme {
                AppRoot()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // The user may have changed Notification Access in system settings: always re-read the real grant.
        container.accessMonitor.refresh()
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) mainViewModel.lock()
    }

    @Composable
    private fun AppRoot() {
        val settings by mainViewModel.settings.collectAsStateWithLifecycle()
        val unlocked by mainViewModel.unlocked.collectAsStateWithLifecycle()
        val authenticator = remember { DeviceAuthenticator(this) }
        val runAuth = rememberAuthRunner(authenticator)

        val current = settings
        if (current == null) {
            LoadingState(stringResource(R.string.loading))
            return
        }
        val start = remember { if (current.onboardingCompleted) Routes.TIMELINE else Routes.WELCOME }

        if (current.appLockEnabled && !unlocked && authenticator.isAvailable()) {
            LockScreen(runAuth = runAuth, onUnlocked = mainViewModel::onUnlocked)
        } else {
            AppNavHost(
                container = container,
                factories = factories,
                startDestination = start,
                appLockAvailable = authenticator.isAvailable(),
                runAuth = runAuth,
                onAppLockChanged = { enabled -> if (enabled) mainViewModel.onUnlocked() },
            )
        }
    }
}
