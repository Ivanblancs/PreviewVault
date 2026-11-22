package com.example.previewvault.core.permissions

import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.service.notification.NotificationListenerService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Whether Android currently lets this app's listener receive notifications. The OS grant is authoritative. */
fun interface AccessChecker {
    fun isGranted(): Boolean
}

/**
 * Reads the real Notification Access grant (never assumes that opening Settings granted anything),
 * exposes it as a [StateFlow] for the UI, and asks Android to rebind the listener when access is on
 * but the service is not connected.
 */
class NotificationAccessMonitor(
    context: Context,
    listenerClass: Class<*>,
) : AccessChecker {
    private val appContext = context.applicationContext
    private val component = ComponentName(appContext, listenerClass)

    private val _granted = MutableStateFlow(computeGranted())
    val granted: StateFlow<Boolean> = _granted.asStateFlow()

    /** True between onListenerConnected and onListenerDisconnected. Set by the service. */
    private val _connected = MutableStateFlow(false)
    val connected: StateFlow<Boolean> = _connected.asStateFlow()

    override fun isGranted(): Boolean = computeGranted()

    /** Re-reads the grant. Call from onResume, because the user may have changed it in Settings. */
    fun refresh() {
        _granted.value = computeGranted()
        requestRebindIfNeeded()
    }

    fun onListenerConnected() { _connected.value = true }

    fun onListenerDisconnected() {
        _connected.value = false
        _granted.value = computeGranted()
    }

    /**
     * If the user granted access but the system has not (re)bound our service, ask it to. This is the
     * documented reconnection path (API 24+); no polling or foreground service is involved.
     */
    fun requestRebindIfNeeded() {
        if (computeGranted() && !_connected.value) {
            try {
                NotificationListenerService.requestRebind(component)
            } catch (e: SecurityException) {
                // Not allowed right now (e.g. access just revoked). The next refresh re-evaluates.
            }
        }
    }

    fun settingsIntent(): Intent =
        Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    private fun computeGranted(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            val nm = appContext.getSystemService(NotificationManager::class.java)
            nm?.isNotificationListenerAccessGranted(component) == true
        } else {
            // API 26 fallback: the enabled-listener list is the documented source of truth there.
            val flat = Settings.Secure.getString(appContext.contentResolver, "enabled_notification_listeners")
            flat?.split(':')?.any { ComponentName.unflattenFromString(it) == component } == true
        }
}
