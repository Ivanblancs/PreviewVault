package com.example.previewvault.domain.model

/** One message inside a MessagingStyle notification. Pure data, no Android types. */
data class SnapshotMessage(
    val sender: String?,
    val text: String?,
    val timestampEpochMs: Long?,
    /** True only when the notification positively identifies the sender as the device owner. */
    val isFromSelf: Boolean = false,
)

/**
 * Immutable, Android-free copy of the notification fields the capture pipeline needs.
 * Built at the OS boundary by [com.example.previewvault.capture.AndroidNotificationMapper].
 */
data class NotificationSnapshot(
    val packageName: String,
    val notificationKey: String,
    val postedAtEpochMs: Long,
    val notificationId: Int,
    val isGroupSummary: Boolean,
    val title: String?,
    val conversationTitle: String?,
    val text: String?,
    val bigText: String?,
    val textLines: List<String>,
    val messages: List<SnapshotMessage>,
    val category: String?,
    val isOngoing: Boolean = false,
)

enum class ContentKind {
    /** Ordinary message text that appeared in the notification. */
    TEXT,

    /** A generic description such as "sent a photo". Never the attachment itself. */
    LIMITED_PREVIEW,
}

/** Ephemeral extraction result. Its text is only ever persisted inside the encrypted payload. */
data class MessageCandidate(
    val sourcePackage: String,
    val notificationKey: String,
    val sender: String?,
    val conversation: String?,
    val previewText: String,
    val messageTimestampEpochMs: Long?,
    val capturedAtEpochMs: Long,
    val contentKind: ContentKind,
)

/** A decrypted, user-visible saved record. Held in memory only. */
data class SavedPreview(
    val id: Long,
    val capturedAtEpochMs: Long,
    val messageAtEpochMs: Long?,
    val sourcePackage: String,
    val sender: String?,
    val conversation: String?,
    val body: String,
    val contentKind: ContentKind,
) {
    /** Label used for grouping and filtering: the conversation when known, otherwise the sender. */
    val label: String? get() = conversation ?: sender
}

/** Where the capture pipeline currently stands, derived from consent + OS grant + in-app switch. */
enum class CaptureState { NOT_CONSENTED, PERMISSION_OFF, PAUSED, ACTIVE, ERROR }

enum class RetentionPolicy(val days: Int?) {
    DAYS_7(7),
    DAYS_30(30),
    DAYS_90(90),
    FOREVER(null),
}

data class UserSettings(
    val consentAtEpochMs: Long? = null,
    val consentVersion: Int = 0,
    val captureEnabled: Boolean = false,
    val retention: RetentionPolicy = RetentionPolicy.DAYS_30,
    val appLockEnabled: Boolean = false,
    val onboardingCompleted: Boolean = false,
) {
    /** Consent counts only when recorded against the current disclosure text. */
    val hasConsent: Boolean get() = consentAtEpochMs != null && consentVersion >= CURRENT_DISCLOSURE_VERSION

    companion object {
        const val CURRENT_DISCLOSURE_VERSION = 1
    }
}
