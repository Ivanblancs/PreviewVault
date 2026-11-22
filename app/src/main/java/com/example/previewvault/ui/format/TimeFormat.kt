package com.example.previewvault.ui.format

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/** Locale- and timezone-aware timestamp formatting. Pure, so it is unit-testable. */
object TimeFormat {

    /** "Today 2:15 PM", "Yesterday 9:02 AM", or a short date + time for older items. */
    fun listTimestamp(
        epochMs: Long,
        nowMs: Long,
        zone: ZoneId,
        locale: Locale,
        todayLabel: String,
        yesterdayLabel: String,
    ): String {
        val moment = Instant.ofEpochMilli(epochMs).atZone(zone)
        val today = Instant.ofEpochMilli(nowMs).atZone(zone).toLocalDate()
        val time = DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale).format(moment)
        return when (moment.toLocalDate()) {
            today -> "$todayLabel $time"
            today.minusDays(1) -> "$yesterdayLabel $time"
            else -> DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM, FormatStyle.SHORT)
                .withLocale(locale).format(moment)
        }
    }

    /** Full date and time for the detail screen. */
    fun fullTimestamp(epochMs: Long, zone: ZoneId, locale: Locale): String =
        DateTimeFormatter.ofLocalizedDateTime(FormatStyle.LONG, FormatStyle.SHORT)
            .withLocale(locale)
            .format(Instant.ofEpochMilli(epochMs).atZone(zone))
}
