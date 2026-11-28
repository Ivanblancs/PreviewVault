package com.example.previewvault.capture

import com.example.previewvault.domain.diagnostics.SkipReason
import com.example.previewvault.domain.model.MessageCandidate
import com.example.previewvault.domain.model.NotificationSnapshot

/**
 * Turns a [NotificationSnapshot] into zero or more [MessageCandidate]s.
 *
 * Pure Kotlin: no Android types, no I/O. Rules (docs/03_NOTIFICATION_PIPELINE.md):
 *  - exact Messenger package only; group summaries, ongoing and non-message categories rejected;
 *  - individual MessagingStyle messages win over aggregate text, and are never duplicated by it;
 *  - otherwise exactly one body: BIG_TEXT, else TEXT, else the newest text line;
 *  - nothing is invented: blank, redacted or count-only text yields no candidate.
 */
class CandidateExtractor {

    /**
     * Why [extract] refuses this notification before looking at any text, or null when it passes those
     * checks. Used only for the diagnostics screen; same rules, same order as [extract].
     */
    fun skipReason(snapshot: NotificationSnapshot): SkipReason? = when {
        snapshot.isGroupSummary -> SkipReason.GROUP_SUMMARY
        snapshot.isOngoing -> SkipReason.ONGOING
        !CapturePolicy.isMessageCategory(snapshot.category) -> SkipReason.NON_MESSAGE_CATEGORY
        else -> null
    }

    fun extract(snapshot: NotificationSnapshot, capturedAtEpochMs: Long): List<MessageCandidate> {
        if (!CapturePolicy.isAllowedPackage(snapshot.packageName)) return emptyList()
        if (skipReason(snapshot) != null) return emptyList()

        val title = TextSanitizer.clean(snapshot.title, CapturePolicy.MAX_NAME_CHARS, keepNewlines = false)
        val conversationTitle =
            TextSanitizer.clean(snapshot.conversationTitle, CapturePolicy.MAX_NAME_CHARS, keepNewlines = false)

        return if (snapshot.messages.isNotEmpty()) {
            fromStructuredMessages(snapshot, title, conversationTitle, capturedAtEpochMs)
        } else {
            listOfNotNull(fromAggregateText(snapshot, title, conversationTitle, capturedAtEpochMs))
        }
    }

    private fun fromStructuredMessages(
        snapshot: NotificationSnapshot,
        title: String?,
        conversationTitle: String?,
        capturedAt: Long,
    ): List<MessageCandidate> =
        snapshot.messages
            .takeLast(CapturePolicy.MAX_MESSAGES_PER_NOTIFICATION)
            .mapNotNull { message ->
                if (message.isFromSelf) return@mapNotNull null
                val body = TextSanitizer.clean(message.text, CapturePolicy.MAX_BODY_CHARS) ?: return@mapNotNull null
                val sender = TextSanitizer.clean(message.sender, CapturePolicy.MAX_NAME_CHARS, keepNewlines = false)
                    // In a one-to-one chat the notification title is the other person.
                    ?: if (conversationTitle == null) title else null
                MessageCandidate(
                    sourcePackage = snapshot.packageName,
                    notificationKey = snapshot.notificationKey,
                    sender = sender,
                    conversation = conversationTitle,
                    previewText = body,
                    messageTimestampEpochMs = message.timestampEpochMs?.takeIf { it > 0 },
                    capturedAtEpochMs = capturedAt,
                    contentKind = CapturePolicy.classify(body),
                )
            }

    private fun fromAggregateText(
        snapshot: NotificationSnapshot,
        title: String?,
        conversationTitle: String?,
        capturedAt: Long,
    ): MessageCandidate? {
        val newestLine = snapshot.textLines.takeLast(CapturePolicy.MAX_TEXT_LINES).lastOrNull { it.isNotBlank() }
        val body = sequenceOf(snapshot.bigText, snapshot.text, newestLine)
            .mapNotNull { TextSanitizer.clean(it, CapturePolicy.MAX_BODY_CHARS) }
            .firstOrNull { !CapturePolicy.isGenericCountSummary(it) }
            ?: return null

        val sender = if (title != null && title != conversationTitle) title else null
        return MessageCandidate(
            sourcePackage = snapshot.packageName,
            notificationKey = snapshot.notificationKey,
            sender = sender,
            conversation = conversationTitle,
            previewText = body,
            // postTime changes when a notification is updated, so it is not a reliable message time.
            messageTimestampEpochMs = null,
            capturedAtEpochMs = capturedAt,
            contentKind = CapturePolicy.classify(body),
        )
    }
}
