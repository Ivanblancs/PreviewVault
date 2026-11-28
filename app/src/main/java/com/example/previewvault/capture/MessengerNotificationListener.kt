package com.example.previewvault.capture

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.example.previewvault.PreviewVaultApplication
import com.example.previewvault.domain.diagnostics.DiagnosticEvent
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
        container.diagnostics.record(DiagnosticEvent.ListenerConnected)
        container.accessMonitor.onListenerConnected()
    }

    override fun onListenerDisconnected() {
        container.diagnostics.record(DiagnosticEvent.ListenerDisconnected)
        val monitor = container.accessMonitor
        monitor.onListenerDisconnected()
        // If access is still granted the system merely dropped the binding: ask it to reconnect.
        monitor.requestRebindIfNeeded()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        val app = container
        val pkg = sbn.packageName
        // Diagnostics read the package name only: a counter, plus the app id of other Facebook apps.
        app.diagnostics.record(DiagnosticEvent.NotificationSeen)
        // Exact-package gate FIRST, before anything else about the notification is touched.
        if (!CapturePolicy.isAllowedPackage(pkg)) {
            if (pkg != null && pkg.startsWith(FACEBOOK_FAMILY_PREFIX)) {
                app.diagnostics.record(DiagnosticEvent.OtherFacebookApp(pkg))
            }
            return
        }
        app.diagnostics.record(DiagnosticEvent.MessengerSeen)

        app.appScope.launch(Dispatchers.IO) {
            try {
                if (!app.captureProcessor.shouldInspect(pkg)) return@launch
                val snapshot = AndroidNotificationMapper.map(sbn)
                app.captureProcessor.process(snapshot)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Intentionally silent: no content-bearing logging. Only a counter is kept.
                app.diagnostics.record(DiagnosticEvent.InternalError)
            } catch (e: LinkageError) {
                // An OEM/OS API mismatch must never crash-loop the listener.
                app.diagnostics.record(DiagnosticEvent.InternalError)
            }
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        // Intentionally empty. See class documentation.
    }

    private companion object {
        /** Used only to tell the user that a different Facebook app (not Messenger) is posting notifications. */
        const val FACEBOOK_FAMILY_PREFIX = "com.facebook."
    }
}
