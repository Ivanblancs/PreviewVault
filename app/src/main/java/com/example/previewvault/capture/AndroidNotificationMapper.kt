package com.example.previewvault.capture

import android.app.Notification
import android.os.Bundle
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat
import com.example.previewvault.domain.model.NotificationSnapshot
import com.example.previewvault.domain.model.SnapshotMessage

/**
 * The OS boundary: converts a platform [StatusBarNotification] into a pure [NotificationSnapshot].
 * Only called for the Messenger package. Reads text fields only (no icons, bitmaps, URIs or
 * attachments), bounds every string and list, and never logs.
 *
 * Structured messages are read through AndroidX's `MessagingStyle` reader, which works on every
 * supported API level (the platform equivalents only exist on newer releases).
 */
object AndroidNotificationMapper {
    private const val MAX_RAW_CHARS = 20_000
    private const val MAX_RAW_ITEMS = 50

    fun map(sbn: StatusBarNotification): NotificationSnapshot =
        mapNotification(sbn.packageName, sbn.key.orEmpty(), sbn.postTime, sbn.id, sbn.notification)

    /** Same mapping from raw parts; also what the instrumented tests call with real Notification objects. */
    fun mapNotification(
        packageName: String,
        key: String,
        postTime: Long,
        id: Int,
        notification: Notification,
    ): NotificationSnapshot {
        val extras: Bundle = notification.extras ?: Bundle.EMPTY
        val style = messagingStyleOrNull(notification)
        return NotificationSnapshot(
            packageName = packageName,
            notificationKey = key,
            postedAtEpochMs = postTime,
            notificationId = id,
            isGroupSummary = (notification.flags and Notification.FLAG_GROUP_SUMMARY) != 0,
            title = extras.text(Notification.EXTRA_TITLE),
            conversationTitle = extras.text(Notification.EXTRA_CONVERSATION_TITLE),
            text = extras.text(Notification.EXTRA_TEXT),
            bigText = extras.text(Notification.EXTRA_BIG_TEXT),
            textLines = extras.textLines(),
            messages = style?.let(::messagesOf).orEmpty(),
            category = notification.category,
            isOngoing = (notification.flags and Notification.FLAG_ONGOING_EVENT) != 0,
        )
    }

    private fun Bundle.text(key: String): String? = try {
        getCharSequence(key)?.bound()
    } catch (e: RuntimeException) {
        null
    }

    private fun CharSequence.bound(): String =
        if (length > MAX_RAW_CHARS) subSequence(0, MAX_RAW_CHARS).toString() else toString()

    private fun Bundle.textLines(): List<String> = try {
        getCharSequenceArray(Notification.EXTRA_TEXT_LINES)
            ?.take(MAX_RAW_ITEMS)
            ?.mapNotNull { it?.bound() }
            .orEmpty()
    } catch (e: RuntimeException) {
        emptyList()
    }

    private fun messagingStyleOrNull(notification: Notification): NotificationCompat.MessagingStyle? = try {
        NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(notification)
    } catch (e: RuntimeException) {
        // Malformed bundle: treat as "no structured messages" rather than crash the listener.
        null
    }

    private fun messagesOf(style: NotificationCompat.MessagingStyle): List<SnapshotMessage> = try {
        val ownerKey = style.user.key
        style.messages.takeLast(MAX_RAW_ITEMS).map { message ->
            val person = message.person
            SnapshotMessage(
                sender = person?.name?.bound(),
                text = message.text?.bound(),
                timestampEpochMs = message.timestamp.takeIf { it > 0 },
                isFromSelf = isSelf(person?.key, ownerKey),
            )
        }
    } catch (e: RuntimeException) {
        emptyList()
    }

    /**
     * Only a positive key match with the device owner's Person counts as "from self". A missing sender
     * is NOT treated as self, because direction is uncertain then (docs/03: when uncertain do not
     * assert direction).
     */
    private fun isSelf(senderKey: String?, ownerKey: String?): Boolean =
        senderKey != null && ownerKey != null && senderKey == ownerKey
}
