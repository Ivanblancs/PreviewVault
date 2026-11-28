package com.example.previewvault.ui.navigation

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.previewvault.AppContainer
import com.example.previewvault.BuildConfig
import com.example.previewvault.R
import com.example.previewvault.ui.DETAIL_ID_ARG
import com.example.previewvault.ui.ViewModelFactories
import com.example.previewvault.ui.about.AboutScreen
import com.example.previewvault.ui.detail.DetailScreen
import com.example.previewvault.ui.detail.DetailViewModel
import com.example.previewvault.ui.diagnostics.DiagnosticsScreen
import com.example.previewvault.ui.diagnostics.DiagnosticsViewModel
import com.example.previewvault.ui.lock.AuthRunner
import com.example.previewvault.ui.onboarding.OnboardingViewModel
import com.example.previewvault.ui.onboarding.WelcomeScreen
import com.example.previewvault.ui.settings.SettingsScreen
import com.example.previewvault.ui.settings.SettingsViewModel
import com.example.previewvault.ui.setup.SetupScreen
import com.example.previewvault.ui.setup.SetupViewModel
import com.example.previewvault.ui.timeline.TimelineScreen
import com.example.previewvault.ui.timeline.TimelineViewModel

object Routes {
    const val WELCOME = "welcome"
    const val SETUP = "setup"
    const val TIMELINE = "timeline"
    const val DETAIL = "detail/{$DETAIL_ID_ARG}"
    const val SETTINGS = "settings"
    const val ABOUT = "about"
    const val DIAGNOSTICS = "diagnostics"
    fun detail(id: Long) = "detail/$id"
}

/**
 * Opens Android's Notification Access screen. Only ever called from an explicit user tap.
 * Falls back to the generic settings page on devices that lack the dedicated screen.
 */
fun openNotificationAccessSettings(context: Context, container: AppContainer) {
    try {
        context.startActivity(container.accessMonitor.settingsIntent())
    } catch (e: ActivityNotFoundException) {
        try {
            context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e2: ActivityNotFoundException) {
            // Nothing else to open; the in-app status keeps explaining what to do.
        }
    }
}

@Composable
fun AppNavHost(
    container: AppContainer,
    factories: ViewModelFactories,
    startDestination: String,
    appLockAvailable: Boolean,
    runAuth: AuthRunner,
    onAppLockChanged: (Boolean) -> Unit,
) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val openAccess = { openNotificationAccessSettings(context, container) }
    val promptTitle = stringResource(R.string.settings_app_lock_prompt_title)

    NavHost(navController = navController, startDestination = startDestination) {

        composable(Routes.WELCOME) {
            val vm: OnboardingViewModel = viewModel(factory = factories.onboarding)
            WelcomeScreen(
                viewModel = vm,
                onConsented = {
                    // The user just pressed "Continue to notification access": open the system screen.
                    navController.navigate(Routes.SETUP) { popUpTo(Routes.WELCOME) { inclusive = true } }
                    openAccess()
                },
                onNotNow = {
                    navController.navigate(Routes.TIMELINE) { popUpTo(Routes.WELCOME) { inclusive = true } }
                },
            )
        }

        composable(Routes.SETUP) {
            val vm: SetupViewModel = viewModel(factory = factories.setup)
            SetupScreen(
                viewModel = vm,
                onOpenAccessSettings = openAccess,
                onReviewDisclosure = { navController.navigate(Routes.WELCOME) },
                onGoToPreviews = {
                    navController.navigate(Routes.TIMELINE) { popUpTo(Routes.SETUP) { inclusive = true } }
                },
                onBack = {
                    if (!navController.popBackStack()) {
                        navController.navigate(Routes.TIMELINE) { popUpTo(Routes.SETUP) { inclusive = true } }
                    }
                },
            )
        }

        composable(Routes.TIMELINE) {
            val vm: TimelineViewModel = viewModel(factory = factories.timeline)
            TimelineScreen(
                viewModel = vm,
                onOpenDetail = { navController.navigate(Routes.detail(it)) },
                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                onManageAccess = openAccess,
                onSetUp = { navController.navigate(Routes.SETUP) },
            )
        }

        composable(
            route = Routes.DETAIL,
            arguments = listOf(navArgument(DETAIL_ID_ARG) { type = NavType.LongType }),
        ) {
            val vm: DetailViewModel = viewModel(factory = factories.detail)
            DetailScreen(viewModel = vm, onBack = { navController.popBackStack() })
        }

        composable(Routes.SETTINGS) {
            val vm: SettingsViewModel = viewModel(factory = factories.settings)
            SettingsScreen(
                viewModel = vm,
                versionName = BuildConfig.VERSION_NAME,
                appLockAvailable = appLockAvailable,
                onRequestAppLockChange = { enable ->
                    // Require a successful unlock both to turn the lock on and to turn it off.
                    runAuth(promptTitle) { ok ->
                        if (ok) {
                            vm.setAppLockEnabled(enable)
                            onAppLockChanged(enable)
                        }
                    }
                },
                onManageAccess = openAccess,
                onReviewDisclosure = { navController.navigate(Routes.WELCOME) },
                onOpenPrivacy = { navController.navigate(Routes.ABOUT) },
                onOpenDiagnostics = { navController.navigate(Routes.DIAGNOSTICS) },
                onBack = { navController.popBackStack() },
            )
        }

        composable(Routes.DIAGNOSTICS) {
            val vm: DiagnosticsViewModel = viewModel(factory = factories.diagnostics)
            DiagnosticsScreen(viewModel = vm, onManageAccess = openAccess, onBack = { navController.popBackStack() })
        }

        composable(Routes.ABOUT) {
            AboutScreen(onBack = { navController.popBackStack() })
        }
    }
}
