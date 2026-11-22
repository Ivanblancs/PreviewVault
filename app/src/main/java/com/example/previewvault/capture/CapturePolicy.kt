package com.example.previewvault.capture

import com.example.previewvault.domain.model.ContentKind

/** Pure rules deciding which notifications and strings may become saved previews. */
object CapturePolicy {
    /** The single exact package this MVP processes. Everything else is dropped before extras are read. */
    const val MESSENGER_PACKAGE = "com.facebook.orca"

    const val MAX_BODY_CHARS = 2_000
    const val MAX_NAME_CHARS = 150
    const val MAX_MESSAGES_PER_NOTIFICATION = 20
    const val MAX_TEXT_LINES = 20

    /** Window inside which an identical timestamp-less preview is treated as the same notification update. */
    const val UNTIMESTAMPED_DEDUPE_WINDOW_MS = 90_000L

    // Notification categories that are clearly not chat messages.
    private val nonMessageCategories = setOf(
        "call", "progress", "service", "sys", "status", "transport", "alarm", "err",
        "reminder", "navigation", "stopwatch",
    )

    // Count-only summaries like "4 new messages". Deliberately narrow so real text is never dropped.
    private val genericCountSummary = Regex(
        pattern = """^\s*(\d+\s+)?new\s+messages?\s*\.?\s*$|^\s*\d+\s+messages?\s+from\s+\d+\s+chats?\s*\.?\s*$""",
        option = RegexOption.IGNORE_CASE,
    )

    // Short attachment descriptions that Messenger actually shows. Heuristic and English-only by design;
    // anything it misses is simply stored as ordinary TEXT, which is accurate.
    private val limitedPreview = Regex(
        pattern = """(^|\s)sent (an? |\d+ )(photos?|videos?|attachments?|stickers?|voice messages?|audio( clips?)?|gifs?|files?|images?|links?)\.?$""",
        option = RegexOption.IGNORE_CASE,
    )

    fun isAllowedPackage(packageName: String?): Boolean = packageName == MESSENGER_PACKAGE

    fun isMessageCategory(category: String?): Boolean =
        category == null || category.lowercase() !in nonMessageCategories

    fun isGenericCountSummary(text: String): Boolean = genericCountSummary.matches(text)

    fun classify(text: String): ContentKind =
        if (text.length <= 80 && limitedPreview.containsMatchIn(text)) ContentKind.LIMITED_PREVIEW else ContentKind.TEXT
}
