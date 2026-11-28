package com.example.previewvault.domain.diagnostics

import org.json.JSONException
import org.json.JSONObject

/** Stable on-disk form of [DiagnosticsSnapshot]. Counts and flags only. Tolerant of damage: bad input yields an empty snapshot. */
object DiagnosticsJson {

    fun encode(s: DiagnosticsSnapshot): String {
        val o = JSONObject()
        o.put("connects", s.listenerConnects)
        o.put("disconnects", s.listenerDisconnects)
        o.putOpt("lastConnectedAt", s.lastConnectedAt)
        o.putOpt("lastDisconnectedAt", s.lastDisconnectedAt)
        o.put("anySeen", s.anySeen)
        o.putOpt("lastAnySeenAt", s.lastAnySeenAt)
        o.put("otherFb", s.otherFacebookSeen)
        o.putOpt("otherFbPkg", s.lastOtherFacebookPackage)
        o.put("messengerSeen", s.messengerSeen)
        o.putOpt("lastMessengerAt", s.lastMessengerAt)
        o.put("saved", s.saved)
        o.put("dups", s.duplicates)
        o.put("storageFailures", s.storageFailures)
        o.put("internalErrors", s.internalErrors)
        o.putOpt("since", s.countingSince)
        val skipped = JSONObject()
        s.skipped.forEach { (reason, n) -> skipped.put(reason.name, n) }
        o.put("skipped", skipped)
        s.lastShape?.let { o.put("shape", encodeShape(it)) }
        return o.toString()
    }

    fun decode(json: String?): DiagnosticsSnapshot {
        if (json.isNullOrBlank()) return DiagnosticsSnapshot()
        return try {
            val o = JSONObject(json)
            val skipped = mutableMapOf<SkipReason, Int>()
            o.optJSONObject("skipped")?.let { obj ->
                obj.keys().forEach { key ->
                    val reason = SkipReason.entries.firstOrNull { it.name == key } ?: return@forEach
                    skipped[reason] = obj.optInt(key, 0).coerceAtLeast(0)
                }
            }
            DiagnosticsSnapshot(
                listenerConnects = o.optInt("connects"),
                listenerDisconnects = o.optInt("disconnects"),
                lastConnectedAt = o.optLongOrNull("lastConnectedAt"),
                lastDisconnectedAt = o.optLongOrNull("lastDisconnectedAt"),
                anySeen = o.optInt("anySeen"),
                lastAnySeenAt = o.optLongOrNull("lastAnySeenAt"),
                otherFacebookSeen = o.optInt("otherFb"),
                lastOtherFacebookPackage = if (o.has("otherFbPkg")) o.optString("otherFbPkg").takeIf { it.isNotBlank() } else null,
                messengerSeen = o.optInt("messengerSeen"),
                lastMessengerAt = o.optLongOrNull("lastMessengerAt"),
                saved = o.optInt("saved"),
                duplicates = o.optInt("dups"),
                storageFailures = o.optInt("storageFailures"),
                internalErrors = o.optInt("internalErrors"),
                skipped = skipped,
                lastShape = o.optJSONObject("shape")?.let(::decodeShape),
                countingSince = o.optLongOrNull("since"),
            )
        } catch (e: JSONException) {
            DiagnosticsSnapshot()
        }
    }

    private fun encodeShape(s: NotificationShape): JSONObject = JSONObject().apply {
        put("style", s.hasMessagingStyle)
        put("messages", s.messageCount)
        put("title", s.hasTitle)
        put("convTitle", s.hasConversationTitle)
        put("text", s.hasText)
        put("bigText", s.hasBigText)
        put("lines", s.textLineCount)
        putOpt("category", s.category)
        put("summary", s.isGroupSummary)
        put("ongoing", s.isOngoing)
    }

    private fun decodeShape(o: JSONObject): NotificationShape = NotificationShape(
        hasMessagingStyle = o.optBoolean("style"),
        messageCount = o.optInt("messages"),
        hasTitle = o.optBoolean("title"),
        hasConversationTitle = o.optBoolean("convTitle"),
        hasText = o.optBoolean("text"),
        hasBigText = o.optBoolean("bigText"),
        textLineCount = o.optInt("lines"),
        category = if (o.has("category")) o.optString("category").takeIf { it.isNotBlank() } else null,
        isGroupSummary = o.optBoolean("summary"),
        isOngoing = o.optBoolean("ongoing"),
    )

    private fun JSONObject.optLongOrNull(key: String): Long? = if (has(key) && !isNull(key)) optLong(key) else null
}
