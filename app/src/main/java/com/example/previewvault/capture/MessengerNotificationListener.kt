package com.example.previewvault.capture

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.example.previewvault.PreviewVaultApplication
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Receives notifications only after the user manually enables Notification Access in Android Settings.
 *
 * Privacy contract:
 *  - Anything not posted by the exact Messenger package is dropped before its extras are read.
 *  - Work is handed to the application scope on Dispatchers.IO; the callback stays lightweight.
 *  - Failures are swallowed without logging, because exception text could contain message content.
 *  - Removal callbacks are intentionally ignored: a notification disappearing is NOT evidence that a
 *    message was unsent, so nothing is ever marked, edited or deleted because of it.
 */
class MessengerNotificationListener : NotificationListenerService() {

    private val container get() = (application as PreviewVaultApplication).container

    override fun onListenerConnected() {
        container.accessMonitor.onListenerConnected()
    }

    override fun onListenerDisconnected() {
        val monitor = container.accessMonitor
        monitor.onListenerDisconnected()
        // If access is still granted the system merely dropped the binding: ask it to reconnect.
        monitor.requestRebindIfNeeded()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        // Exact-package gate FIRST, before anything else about the notification is touched.
        if (!CapturePolicy.isAllowedPackage(sbn.packageName)) return

        val app = container
        app.appScope.launch(Dispatchers.IO) {
            try {
                if (!app.captureProcessor.shouldInspect(sbn.packageName)) return@launch
                val snapshot = AndroidNotificationMapper.map(sbn)
                app.captureProcessor.process(snapshot)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Intentionally silent: no content-bearing logging.
            } catch (e: LinkageError) {
                // An OEM/OS API mismatch must never crash-loop the listener.
            }
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        // Intentionally empty. See class documentation.
    }
}
