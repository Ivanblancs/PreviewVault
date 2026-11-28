package com.example.previewvault.domain.diagnostics

import com.example.previewvault.domain.model.NotificationSnapshot

/**
 * Diagnostics are COUNTS and yes/no facts only. They never contain message text, sender names,
 * conversation names or notification keys, so they are safe to show, and to read aloud when asking
 * for help. The only free-form value is the package name of another Facebook-family app, which is
 * an app identifier, not user content.
 */
enum class SkipReason {
    /** Capture gate: the disclosure was never accepted. */
    NO_CONSENT,

    /** Capture gate: the in-app "save previews" switch is off or paused. */
    SAVING_OFF,

    /** Capture gate: Android reports Notification Access as not granted. */
    ACCESS_OFF,

    GROUP_SUMMARY,
    ONGOING,
    NON_MESSAGE_CATEGORY,

    /** A Messenger notification arrived but held no usable message text. */
    NO_USABLE_TEXT,
    ;

    val isGate: Boolean get() = this == NO_CONSENT || this == SAVING_OFF || this == ACCESS_OFF
}

/** The structure (not content) of the most recent Messenger notification that was inspected. */
data class NotificationShape(
    val hasMessagingStyle: Boolean,
    val messageCount: Int,
    val hasTitle: Boolean,
    val hasConversationTitle: Boolean,
    val hasText: Boolean,
    val hasBigText: Boolean,
    val textLineCount: Int,
    val category: String?,
    val isGroupSummary: Boolean,
    val isOngoing: Boolean,
) {
    companion object {
        fun of(snapshot: NotificationSnapshot): NotificationShape = NotificationShape(
            hasMessagingStyle = snapshot.messages.isNotEmpty(),
            messageCount = snapshot.messages.size,
            hasTitle = !snapshot.title.isNullOrBlank(),
            hasConversationTitle = !snapshot.conversationTitle.isNullOrBlank(),
            hasText = !snapshot.text.isNullOrBlank(),
            hasBigText = !snapshot.bigText.isNullOrBlank(),
            textLineCount = snapshot.textLines.size,
            // The category is a short system constant such as "msg"; keep it bounded anyway.
            category = snapshot.category?.takeIf { it.length <= 32 && it.all { c -> c.isLetterOrDigit() || c == '_' } },
            isGroupSummary = snapshot.isGroupSummary,
            isOngoing = snapshot.isOngoing,
        )
    }
}

data class DiagnosticsSnapshot(
    val listenerConnects: Int = 0,
    val listenerDisconnects: Int = 0,
    val lastConnectedAt: Long? = null,
    val lastDisconnectedAt: Long? = null,
    /** Every notification Android handed to this app, from any app. A count only. */
    val anySeen: Int = 0,
    val lastAnySeenAt: Long? = null,
    val otherFacebookSeen: Int = 0,
    val lastOtherFacebookPackage: String? = null,
    val messengerSeen: Int = 0,
    val lastMessengerAt: Long? = null,
    val saved: Int = 0,
    val duplicates: Int = 0,
    val storageFailures: Int = 0,
    val internalErrors: Int = 0,
    val skipped: Map<SkipReason, Int> = emptyMap(),
    val lastShape: NotificationShape? = null,
    val countingSince: Long? = null,
) {
    fun skippedCount(reason: SkipReason): Int = skipped[reason] ?: 0
    val gateSkips: Int get() = skipped.filterKeys { it.isGate }.values.sum()
}

sealed interface DiagnosticEvent {
    object ListenerConnected : DiagnosticEvent
    object ListenerDisconnected : DiagnosticEvent

    /** Any notification from any app reached the listener. */
    object NotificationSeen : DiagnosticEvent
    data class OtherFacebookApp(val packageName: String) : DiagnosticEvent
    object MessengerSeen : DiagnosticEvent
    data class Shape(val shape: NotificationShape) : DiagnosticEvent
    data class Skipped(val reason: SkipReason) : DiagnosticEvent
    data class Saved(val count: Int) : DiagnosticEvent
    data class Duplicate(val count: Int) : DiagnosticEvent
    data class StorageFailed(val count: Int) : DiagnosticEvent
    object InternalError : DiagnosticEvent
}

/** Where the capture pipeline reports what happened. Implementations must never throw. */
fun interface DiagnosticsSink {
    fun record(event: DiagnosticEvent)
}

object NoDiagnostics : DiagnosticsSink {
    override fun record(event: DiagnosticEvent) = Unit
}

/** Pure state transition, so the counting rules are unit-testable. */
fun DiagnosticsSnapshot.apply(event: DiagnosticEvent, nowMs: Long): DiagnosticsSnapshot {
    val base = if (countingSince == null) copy(countingSince = nowMs) else this
    return when (event) {
        DiagnosticEvent.ListenerConnected ->
            base.copy(listenerConnects = base.listenerConnects + 1, lastConnectedAt = nowMs)
        DiagnosticEvent.ListenerDisconnected ->
            base.copy(listenerDisconnects = base.listenerDisconnects + 1, lastDisconnectedAt = nowMs)
        DiagnosticEvent.NotificationSeen ->
            base.copy(anySeen = base.anySeen + 1, lastAnySeenAt = nowMs)
        is DiagnosticEvent.OtherFacebookApp ->
            base.copy(
                otherFacebookSeen = base.otherFacebookSeen + 1,
                lastOtherFacebookPackage = event.packageName.take(MAX_PACKAGE_CHARS),
            )
        DiagnosticEvent.MessengerSeen ->
            base.copy(messengerSeen = base.messengerSeen + 1, lastMessengerAt = nowMs)
        is DiagnosticEvent.Shape -> base.copy(lastShape = event.shape)
        is DiagnosticEvent.Skipped ->
            base.copy(skipped = base.skipped + (event.reason to base.skippedCount(event.reason) + 1))
        is DiagnosticEvent.Saved -> base.copy(saved = base.saved + event.count)
        is DiagnosticEvent.Duplicate -> base.copy(duplicates = base.duplicates + event.count)
        is DiagnosticEvent.StorageFailed -> base.copy(storageFailures = base.storageFailures + event.count)
        DiagnosticEvent.InternalError -> base.copy(internalErrors = base.internalErrors + 1)
    }
}

private const val MAX_PACKAGE_CHARS = 80
