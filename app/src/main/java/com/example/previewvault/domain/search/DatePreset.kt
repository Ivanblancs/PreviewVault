package com.example.previewvault.domain.search

import java.time.Instant
import java.time.ZoneId

/** Quick date filters over the capture time. */
enum class DatePreset(private val daysBack: Long?) {
    ANY(null),
    TODAY(0),
    LAST_7_DAYS(6),
    LAST_30_DAYS(29),
    ;

    /** Inclusive start of the range in epoch ms for [zone], or null for no lower bound. */
    fun fromEpochMs(nowMs: Long, zone: ZoneId): Long? {
        val back = daysBack ?: return null
        return Instant.ofEpochMilli(nowMs)
            .atZone(zone)
            .toLocalDate()
            .minusDays(back)
            .atStartOfDay(zone)
            .toInstant()
            .toEpochMilli()
    }
}
