package com.example.previewvault.ui

import com.example.previewvault.ui.format.TimeFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime
import java.util.Locale

class TimeFormatTest {
    private val zone = ZoneId.of("Asia/Manila")
    private fun at(y: Int, m: Int, d: Int, h: Int, min: Int) =
        ZonedDateTime.of(y, m, d, h, min, 0, 0, zone).toInstant().toEpochMilli()

    private val now = at(2026, 11, 18, 16, 0)

    @Test
    fun `same day is labeled Today`() {
        val s = TimeFormat.listTimestamp(at(2026, 11, 18, 14, 15), now, zone, Locale.US, "Today", "Yesterday")
        assertTrue(s, s.startsWith("Today "))
        assertTrue(s, s.contains("2:15"))
    }

    @Test
    fun `previous day is labeled Yesterday`() {
        val s = TimeFormat.listTimestamp(at(2026, 11, 17, 23, 59), now, zone, Locale.US, "Today", "Yesterday")
        assertTrue(s, s.startsWith("Yesterday "))
    }

    @Test
    fun `older items use a localized date`() {
        val s = TimeFormat.listTimestamp(at(2026, 10, 1, 9, 5), now, zone, Locale.US, "Today", "Yesterday")
        assertTrue(s, s.contains("Oct"))
        assertTrue(s, s.contains("2026"))
    }

    @Test
    fun `timezone is respected around midnight`() {
        // 2026-11-17 17:30 UTC is already 2026-11-18 01:30 in Manila: that is Today there.
        val utcMoment = ZonedDateTime.of(2026, 11, 17, 17, 30, 0, 0, ZoneId.of("UTC")).toInstant().toEpochMilli()
        val s = TimeFormat.listTimestamp(utcMoment, now, zone, Locale.US, "Today", "Yesterday")
        assertTrue(s, s.startsWith("Today "))
    }

    @Test
    fun `full timestamp includes date and time`() {
        val s = TimeFormat.fullTimestamp(at(2026, 11, 18, 14, 15), zone, Locale.US)
        assertTrue(s, s.contains("November"))
        assertEquals(true, s.contains("2:15"))
    }
}
