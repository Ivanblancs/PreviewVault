package com.example.previewvault.domain.usecase

import com.example.previewvault.domain.diagnostics.SkipReason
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

    /** Why a notification would be refused right now, or null when capture is allowed. Same rules as [mayCapture]. */
    fun blockReason(settings: UserSettings, accessGranted: Boolean): SkipReason? = when {
        !settings.hasConsent -> SkipReason.NO_CONSENT
        !accessGranted -> SkipReason.ACCESS_OFF
        !settings.captureEnabled -> SkipReason.SAVING_OFF
        else -> null
    }

    /** The only combination in which new previews may be written. */
    fun mayCapture(settings: UserSettings, accessGranted: Boolean): Boolean =
        settings.hasConsent && settings.captureEnabled && accessGranted
}
