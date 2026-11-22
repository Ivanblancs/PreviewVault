package com.example.previewvault.domain

import com.example.previewvault.domain.model.CaptureState
import com.example.previewvault.domain.model.ContentKind
import com.example.previewvault.domain.model.SavedPreview
import com.example.previewvault.domain.model.UserSettings
import com.example.previewvault.domain.search.DatePreset
import com.example.previewvault.domain.search.PreviewFilter
import com.example.previewvault.domain.search.TimelineFilter
import com.example.previewvault.domain.usecase.CaptureStatusResolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class PreviewFilterTest {
    private fun p(id: Long, at: Long, sender: String?, conv: String?, body: String) =
        SavedPreview(id, at, null, "com.facebook.orca", sender, conv, body, ContentKind.TEXT)

    private val items = listOf(
        p(1, 1_000, "Alex", null, "Can we talk tomorrow?"),
        p(2, 2_000, "Morgan", "Planning Group", "Lunch at NOON"),
        p(3, 3_000, "Alex", null, "Salamat po! 😊"),
        p(4, 4_000, null, null, "Straße café ÉCOLE"),
    )

    @Test
    fun `UT-20 search is case insensitive over sender conversation and body`() {
        assertEquals(listOf(3L, 1L), PreviewFilter.apply(items, TimelineFilter(query = "ALEX")).map { it.id })
        assertEquals(listOf(2L), PreviewFilter.apply(items, TimelineFilter(query = "planning")).map { it.id })
        assertEquals(listOf(2L), PreviewFilter.apply(items, TimelineFilter(query = "noon")).map { it.id })
        assertEquals(listOf(3L), PreviewFilter.apply(items, TimelineFilter(query = "😊")).map { it.id })
        assertEquals(listOf(4L), PreviewFilter.apply(items, TimelineFilter(query = "école")).map { it.id })
    }

    @Test
    fun `UT-20 matches only expected rows and blank query shows everything newest first`() {
        assertTrue(PreviewFilter.apply(items, TimelineFilter(query = "zzz")).isEmpty())
        assertEquals(listOf(4L, 3L, 2L, 1L), PreviewFilter.apply(items, TimelineFilter(query = "   ")).map { it.id })
    }

    @Test
    fun `sort order can be reversed`() {
        assertEquals(listOf(1L, 2L, 3L, 4L), PreviewFilter.apply(items, TimelineFilter(newestFirst = false)).map { it.id })
    }

    @Test
    fun `label filter uses conversation when known else sender`() {
        assertEquals(listOf(3L, 1L), PreviewFilter.apply(items, TimelineFilter(label = "Alex")).map { it.id })
        assertEquals(listOf(2L), PreviewFilter.apply(items, TimelineFilter(label = "Planning Group")).map { it.id })
        assertEquals(listOf("Alex", "Planning Group"), PreviewFilter.availableLabels(items))
    }

    @Test
    fun `date range is inclusive on capture time`() {
        val f = TimelineFilter(fromEpochMs = 2_000, toEpochMs = 3_000)
        assertEquals(listOf(3L, 2L), PreviewFilter.apply(items, f).map { it.id })
    }

    @Test
    fun `date presets compute local day boundaries`() {
        val zone = ZoneId.of("Asia/Manila")
        val now = ZonedDateTime.of(2026, 11, 18, 15, 30, 0, 0, zone).toInstant().toEpochMilli()
        val startToday = ZonedDateTime.of(2026, 11, 18, 0, 0, 0, 0, zone).toInstant().toEpochMilli()
        assertNull(DatePreset.ANY.fromEpochMs(now, zone))
        assertEquals(startToday, DatePreset.TODAY.fromEpochMs(now, zone))
        assertEquals(ZonedDateTime.of(2026, 11, 12, 0, 0, 0, 0, zone).toInstant().toEpochMilli(), DatePreset.LAST_7_DAYS.fromEpochMs(now, zone))
        assertEquals(ZonedDateTime.of(2026, 10, 20, 0, 0, 0, 0, zone).toInstant().toEpochMilli(), DatePreset.LAST_30_DAYS.fromEpochMs(now, zone))
    }

    @Test
    fun `isNarrowing ignores sort order`() {
        assertFalse(TimelineFilter(newestFirst = false).isNarrowing)
        assertTrue(TimelineFilter(query = "a").isNarrowing)
    }

    // ---- Permission-state logic ----

    private val consented = UserSettings(consentAtEpochMs = 1, consentVersion = UserSettings.CURRENT_DISCLOSURE_VERSION, captureEnabled = true)

    @Test
    fun `status resolver covers every state in priority order`() {
        assertEquals(CaptureState.NOT_CONSENTED, CaptureStatusResolver.resolve(UserSettings(captureEnabled = true), true, false))
        assertEquals(CaptureState.PERMISSION_OFF, CaptureStatusResolver.resolve(consented, false, false))
        assertEquals(CaptureState.ERROR, CaptureStatusResolver.resolve(consented, true, true))
        assertEquals(CaptureState.PAUSED, CaptureStatusResolver.resolve(consented.copy(captureEnabled = false), true, false))
        assertEquals(CaptureState.ACTIVE, CaptureStatusResolver.resolve(consented, true, false))
    }

    @Test
    fun `os grant alone is not consent and an old disclosure version does not count`() {
        assertFalse(CaptureStatusResolver.mayCapture(UserSettings(captureEnabled = true), accessGranted = true))
        assertFalse(CaptureStatusResolver.mayCapture(consented.copy(consentVersion = 0), accessGranted = true))
        assertFalse(CaptureStatusResolver.mayCapture(consented, accessGranted = false))
        assertFalse(CaptureStatusResolver.mayCapture(consented.copy(captureEnabled = false), accessGranted = true))
        assertTrue(CaptureStatusResolver.mayCapture(consented, accessGranted = true))
    }
}
