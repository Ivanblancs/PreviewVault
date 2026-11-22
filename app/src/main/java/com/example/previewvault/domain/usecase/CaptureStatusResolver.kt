package com.example.previewvault.domain.usecase

import com.example.previewvault.domain.model.CaptureState
import com.example.previewvault.domain.model.UserSettings

/** Derives the single user-visible capture state from persisted consent, the OS grant, and health. */
object CaptureStatusResolver {
    fun resolve(settings: UserSettings, accessGranted: Boolean, storageError: Boolean): CaptureState = when {
        !settings.hasConsent -> CaptureState.NOT_CONSENTED
        !accessGranted -> CaptureState.PERMISSION_OFF
        storageError -> CaptureState.ERROR
        !settings.captureEnabled -> CaptureState.PAUSED
        else -> CaptureState.ACTIVE
    }

    /** The only combination in which new previews may be written. */
    fun mayCapture(settings: UserSettings, accessGranted: Boolean): Boolean =
        settings.hasConsent && settings.captureEnabled && accessGranted
}
