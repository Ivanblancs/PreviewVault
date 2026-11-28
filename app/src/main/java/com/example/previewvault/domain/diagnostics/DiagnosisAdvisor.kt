package com.example.previewvault.domain.diagnostics

import com.example.previewvault.domain.model.CaptureState

/** Plain-language conclusions drawn from the counters. Mapped to strings by the UI. */
enum class Finding {
    /** At least one preview has been saved: the pipeline works end to end. */
    WORKING,

    /** Android says Notification Access is not granted. */
    ACCESS_OFF,

    /** Access is granted but Android has not connected the listener service. */
    LISTENER_NOT_CONNECTED,

    /** Consent missing, or the in-app switch is off/paused, or storage is failing. */
    SAVING_NOT_ACTIVE,

    /** The listener is connected but has not been handed a single notification from any app. */
    NOTHING_RECEIVED_YET,

    /** Other apps' notifications arrive, but none from Messenger since counting began. */
    NO_MESSENGER_NOTIFICATION,

    /** Notifications arrived from a different Facebook-family app (Facebook, Messenger Lite, ...). */
    OTHER_FACEBOOK_APP,

    /** Messenger notifications arrived but a consent/switch/access rule blocked them. */
    MESSENGER_BLOCKED_BY_SETTINGS,

    /** Messenger notifications arrived but contained no readable message text. */
    MESSENGER_NO_TEXT,

    /** Messenger notifications arrived but were summaries, ongoing or non-message alerts. */
    MESSENGER_NOT_A_MESSAGE,

    /** Messenger notifications arrived and were recognised as already-saved copies. */
    ONLY_DUPLICATES,

    STORAGE_ERROR,
    INTERNAL_ERRORS,
}

object DiagnosisAdvisor {

    fun diagnose(
        snapshot: DiagnosticsSnapshot,
        accessGranted: Boolean,
        listenerConnected: Boolean,
        captureState: CaptureState,
    ): List<Finding> {
        val out = mutableListOf<Finding>()

        if (!accessGranted) {
            out += Finding.ACCESS_OFF
        } else if (!listenerConnected) {
            out += Finding.LISTENER_NOT_CONNECTED
        }
        if (accessGranted && captureState != CaptureState.ACTIVE) out += Finding.SAVING_NOT_ACTIVE

        when {
            snapshot.saved > 0 -> out += Finding.WORKING
            snapshot.messengerSeen == 0 -> when {
                snapshot.anySeen == 0 -> out += Finding.NOTHING_RECEIVED_YET
                snapshot.otherFacebookSeen > 0 -> out += Finding.OTHER_FACEBOOK_APP
                else -> out += Finding.NO_MESSENGER_NOTIFICATION
            }
            else -> {
                if (snapshot.gateSkips > 0) out += Finding.MESSENGER_BLOCKED_BY_SETTINGS
                if (snapshot.skippedCount(SkipReason.NO_USABLE_TEXT) > 0) out += Finding.MESSENGER_NO_TEXT
                if (snapshot.skippedCount(SkipReason.GROUP_SUMMARY) +
                    snapshot.skippedCount(SkipReason.ONGOING) +
                    snapshot.skippedCount(SkipReason.NON_MESSAGE_CATEGORY) > 0
                ) {
                    out += Finding.MESSENGER_NOT_A_MESSAGE
                }
                if (snapshot.duplicates > 0) out += Finding.ONLY_DUPLICATES
            }
        }
        // A different Facebook app can be the real source even when Messenger notifications also exist.
        if (snapshot.saved == 0 && snapshot.messengerSeen > 0 && snapshot.otherFacebookSeen > 0) {
            out += Finding.OTHER_FACEBOOK_APP
        }
        if (snapshot.storageFailures > 0) out += Finding.STORAGE_ERROR
        if (snapshot.internalErrors > 0) out += Finding.INTERNAL_ERRORS
        return out
    }
}
