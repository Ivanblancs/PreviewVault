package com.example.previewvault

import android.app.Application
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class PreviewVaultApplication : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.accessMonitor.refresh()
        // Startup cleanup: retention window + entry cap, off the main thread.
        container.appScope.launch(Dispatchers.IO) {
            try {
                container.repository.enforceLimits(container.settingsStore.current().retention)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Cleanup is best effort; it is retried on the next start or write.
            }
        }
    }
}
