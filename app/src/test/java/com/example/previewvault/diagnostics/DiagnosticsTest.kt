package com.example.previewvault.diagnostics

import com.example.previewvault.capture.CandidateExtractor
import com.example.previewvault.capture.CaptureHealthSink
import com.example.previewvault.capture.CaptureProcessor
import com.example.previewvault.domain.diagnostics.DiagnosisAdvisor
import com.example.previewvault.domain.diagnostics.DiagnosticEvent
import com.example.previewvault.domain.diagnostics.DiagnosticsJson
import com.example.previewvault.domain.diagnostics.DiagnosticsSink
import com.example.previewvault.domain.diagnostics.DiagnosticsSnapshot
import com.example.previewvault.domain.diagnostics.Finding
import com.example.previewvault.domain.diagnostics.NotificationShape
import com.example.previewvault.domain.diagnostics.SkipReason
import com.example.previewvault.domain.diagnostics.apply
import com.example.previewvault.domain.model.CaptureState
import com.example.previewvault.testutil.FakeAccess
import com.example.previewvault.testutil.FixedClock
import com.example.previewvault.testutil.InMemorySettingsStore
import com.example.previewvault.testutil.InMemoryStore
import com.example.previewvault.testutil.consentedSettings
import com.example.previewvault.testutil.newRepository
import com.example.previewvault.testutil.snapshot
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DiagnosticsTest {

    // ---- reducer ----

    @Test
    fun `events are counted and timestamped`() {
        var s = DiagnosticsSnapshot()
        s = s.apply(DiagnosticEvent.ListenerConnected, 10L)
        s = s.apply(DiagnosticEvent.NotificationSeen, 20L)
        s = s.apply(DiagnosticEvent.NotificationSeen, 30L)
        s = s.apply(DiagnosticEvent.MessengerSeen, 40L)
        s = s.apply(DiagnosticEvent.Skipped(SkipReason.NO_USABLE_TEXT), 41L)
        s = s.apply(DiagnosticEvent.Skipped(SkipReason.NO_USABLE_TEXT), 42L)
        s = s.apply(DiagnosticEvent.Saved(2), 43L)
        assertEquals(1, s.listenerConnects)
        assertEquals(2, s.anySeen)
        assertEquals(30L, s.lastAnySeenAt)
        assertEquals(1, s.messengerSeen)
        assertEquals(40L, s.lastMessengerAt)
        assertEquals(2, s.skippedCount(SkipReason.NO_USABLE_TEXT))
        assertEquals(0, s.skippedCount(SkipReason.ONGOING))
        assertEquals(2, s.saved)
        assertEquals("counting starts at the first event", 10L, s.countingSince)
    }

    @Test
    fun `gate skips are summed separately from content skips`() {
        var s = DiagnosticsSnapshot()
        s = s.apply(DiagnosticEvent.Skipped(SkipReason.SAVING_OFF), 1L)
        s = s.apply(DiagnosticEvent.Skipped(SkipReason.ACCESS_OFF), 2L)
        s = s.apply(DiagnosticEvent.Skipped(SkipReason.GROUP_SUMMARY), 3L)
        assertEquals(2, s.gateSkips)
    }

    @Test
    fun `other facebook package is kept but bounded`() {
        val s = DiagnosticsSnapshot().apply(DiagnosticEvent.OtherFacebookApp("com.facebook." + "x".repeat(500)), 1L)
        assertEquals(1, s.otherFacebookSeen)
        assertTrue(s.lastOtherFacebookPackage!!.length <= 80)
    }

    // ---- persistence format ----

    @Test
    fun `json round trip keeps every field`() {
        var s = DiagnosticsSnapshot()
        s = s.apply(DiagnosticEvent.ListenerConnected, 100L)
        s = s.apply(DiagnosticEvent.ListenerDisconnected, 110L)
        s = s.apply(DiagnosticEvent.NotificationSeen, 120L)
        s = s.apply(DiagnosticEvent.OtherFacebookApp("com.facebook.katana"), 130L)
        s = s.apply(DiagnosticEvent.MessengerSeen, 140L)
        s = s.apply(DiagnosticEvent.Skipped(SkipReason.ONGOING), 150L)
        s = s.apply(DiagnosticEvent.Saved(3), 160L)
        s = s.apply(DiagnosticEvent.Duplicate(1), 170L)
        s = s.apply(DiagnosticEvent.StorageFailed(1), 180L)
        s = s.apply(DiagnosticEvent.InternalError, 190L)
        s = s.apply(
            DiagnosticEvent.Shape(NotificationShape.of(snapshot(text = "secret words", conversationTitle = "Secret group"))),
            200L,
        )
        assertEquals(s, DiagnosticsJson.decode(DiagnosticsJson.encode(s)))
    }

    @Test
    fun `damaged or empty stored data decodes to an empty snapshot`() {
        assertEquals(DiagnosticsSnapshot(), DiagnosticsJson.decode(null))
        assertEquals(DiagnosticsSnapshot(), DiagnosticsJson.decode(""))
        assertEquals(DiagnosticsSnapshot(), DiagnosticsJson.decode("{not json"))
    }

    @Test
    fun `unknown skip reasons in stored data are ignored`() {
        val decoded = DiagnosticsJson.decode("""{"skipped":{"FUTURE_REASON":4,"ONGOING":2}}""")
        assertEquals(mapOf(SkipReason.ONGOING to 2), decoded.skipped)
    }

    @Test
    fun `shape and persisted json never contain notification content`() {
        val snap = snapshot(
            text = "TOP-SECRET-BODY",
            title = "SECRET-SENDER",
            conversationTitle = "SECRET-CHAT",
            bigText = "SECRET-BIG",
            textLines = listOf("SECRET-LINE"),
        )
        val json = DiagnosticsJson.encode(
            DiagnosticsSnapshot().apply(DiagnosticEvent.Shape(NotificationShape.of(snap)), 1L),
        )
        listOf("TOP-SECRET-BODY", "SECRET-SENDER", "SECRET-CHAT", "SECRET-BIG", "SECRET-LINE", "test|1").forEach {
            assertFalse("json leaked $it", json.contains(it))
        }
    }

    @Test
    fun `shape records structure only and drops odd category strings`() {
        val shape = NotificationShape.of(snapshot(text = "hi", textLines = listOf("a", "b"), category = "msg"))
        assertTrue(shape.hasText)
        assertEquals(2, shape.textLineCount)
        assertEquals("msg", shape.category)
        assertNull(NotificationShape.of(snapshot(category = "has spaces and Secret text")).category)
    }

    // ---- advisor ----

    private fun diagnose(
        s: DiagnosticsSnapshot,
        access: Boolean = true,
        connected: Boolean = true,
        state: CaptureState = CaptureState.ACTIVE,
    ) = DiagnosisAdvisor.diagnose(s, access, connected, state)

    @Test
    fun `access off is reported first`() {
        assertEquals(Finding.ACCESS_OFF, diagnose(DiagnosticsSnapshot(), access = false, state = CaptureState.PERMISSION_OFF).first())
    }

    @Test
    fun `access on but not connected is reported`() {
        assertTrue(Finding.LISTENER_NOT_CONNECTED in diagnose(DiagnosticsSnapshot(), connected = false))
    }

    @Test
    fun `paused saving is reported`() {
        assertTrue(Finding.SAVING_NOT_ACTIVE in diagnose(DiagnosticsSnapshot(), state = CaptureState.PAUSED))
    }

    @Test
    fun `connected but nothing received from any app`() {
        assertTrue(Finding.NOTHING_RECEIVED_YET in diagnose(DiagnosticsSnapshot()))
    }

    @Test
    fun `other apps arrive but not messenger`() {
        val s = DiagnosticsSnapshot(anySeen = 5)
        assertTrue(Finding.NO_MESSENGER_NOTIFICATION in diagnose(s))
        assertFalse(Finding.OTHER_FACEBOOK_APP in diagnose(s))
    }

    @Test
    fun `a different facebook app is spotted`() {
        val s = DiagnosticsSnapshot(anySeen = 5, otherFacebookSeen = 2, lastOtherFacebookPackage = "com.facebook.mlite")
        assertTrue(Finding.OTHER_FACEBOOK_APP in diagnose(s))
    }

    @Test
    fun `messenger seen but only no-text skips`() {
        val s = DiagnosticsSnapshot(anySeen = 3, messengerSeen = 3, skipped = mapOf(SkipReason.NO_USABLE_TEXT to 3))
        val findings = diagnose(s)
        assertTrue(Finding.MESSENGER_NO_TEXT in findings)
        assertFalse(Finding.WORKING in findings)
    }

    @Test
    fun `messenger seen but blocked by the in-app switch`() {
        val s = DiagnosticsSnapshot(anySeen = 2, messengerSeen = 2, skipped = mapOf(SkipReason.SAVING_OFF to 2))
        assertTrue(Finding.MESSENGER_BLOCKED_BY_SETTINGS in diagnose(s, state = CaptureState.PAUSED))
    }

    @Test
    fun `summaries and ongoing alerts are explained`() {
        val s = DiagnosticsSnapshot(
            anySeen = 2,
            messengerSeen = 2,
            skipped = mapOf(SkipReason.GROUP_SUMMARY to 1, SkipReason.ONGOING to 1),
        )
        assertTrue(Finding.MESSENGER_NOT_A_MESSAGE in diagnose(s))
    }

    @Test
    fun `saved previews mean working`() {
        val s = DiagnosticsSnapshot(anySeen = 4, messengerSeen = 4, saved = 2)
        val findings = diagnose(s)
        assertTrue(Finding.WORKING in findings)
        assertFalse(Finding.NOTHING_RECEIVED_YET in findings)
    }

    @Test
    fun `storage and internal errors are surfaced`() {
        val findings = diagnose(DiagnosticsSnapshot(anySeen = 1, messengerSeen = 1, storageFailures = 1, internalErrors = 1))
        assertTrue(Finding.STORAGE_ERROR in findings)
        assertTrue(Finding.INTERNAL_ERRORS in findings)
    }

    // ---- processor reports the right reasons ----

    private class RecordingSink : DiagnosticsSink {
        val events = mutableListOf<DiagnosticEvent>()
        override fun record(event: DiagnosticEvent) { events += event }
        fun skips() = events.filterIsInstance<DiagnosticEvent.Skipped>().map { it.reason }
    }

    private fun processor(
        sink: DiagnosticsSink,
        settings: InMemorySettingsStore = InMemorySettingsStore(consentedSettings()),
        access: FakeAccess = FakeAccess(true),
        store: InMemoryStore = InMemoryStore(),
    ): CaptureProcessor {
        val clock = FixedClock()
        return CaptureProcessor(
            extractor = CandidateExtractor(),
            repository = newRepository(store, clock),
            settings = settings,
            access = access,
            clock = clock,
            health = CaptureHealthSink { },
            diagnostics = sink,
        )
    }

    @Test
    fun `a saved notification reports its shape and a save`() = runTest {
        val sink = RecordingSink()
        processor(sink).process(snapshot(text = "hello there"))
        assertTrue(sink.events.any { it is DiagnosticEvent.Shape })
        assertTrue(sink.events.any { it is DiagnosticEvent.Saved && it.count == 1 })
        assertTrue(sink.skips().isEmpty())
    }

    @Test
    fun `shouldInspect reports why capture is blocked without reading anything`() = runTest {
        val sink = RecordingSink()
        val settings = InMemorySettingsStore(consentedSettings())
        val p = processor(sink, settings)
        settings.setCaptureEnabled(false)
        assertFalse(p.shouldInspect("com.facebook.orca"))
        assertEquals(listOf(SkipReason.SAVING_OFF), sink.skips())
        assertTrue("no shape is recorded while blocked", sink.events.none { it is DiagnosticEvent.Shape })
    }

    @Test
    fun `access off and no consent have their own reasons`() = runTest {
        val sinkAccess = RecordingSink()
        processor(sinkAccess, access = FakeAccess(false)).shouldInspect("com.facebook.orca")
        assertEquals(listOf(SkipReason.ACCESS_OFF), sinkAccess.skips())

        val sinkConsent = RecordingSink()
        val settings = InMemorySettingsStore(consentedSettings())
        settings.revokeConsent()
        processor(sinkConsent, settings).shouldInspect("com.facebook.orca")
        assertEquals(listOf(SkipReason.NO_CONSENT), sinkConsent.skips())
    }

    @Test
    fun `other packages report nothing from the processor`() = runTest {
        val sink = RecordingSink()
        assertFalse(processor(sink).shouldInspect("com.whatsapp"))
        assertTrue(sink.events.isEmpty())
    }

    @Test
    fun `no readable text, summary and ongoing are told apart`() = runTest {
        val sinkText = RecordingSink()
        processor(sinkText).process(snapshot(text = null, title = "Alex"))
        assertEquals(listOf(SkipReason.NO_USABLE_TEXT), sinkText.skips())

        val sinkCount = RecordingSink()
        processor(sinkCount).process(snapshot(text = "3 new messages"))
        assertEquals(listOf(SkipReason.NO_USABLE_TEXT), sinkCount.skips())

        val sinkSummary = RecordingSink()
        processor(sinkSummary).process(snapshot(text = "hello", group = true))
        assertEquals(listOf(SkipReason.GROUP_SUMMARY), sinkSummary.skips())

        val sinkCategory = RecordingSink()
        processor(sinkCategory).process(snapshot(text = "hello", category = "call"))
        assertEquals(listOf(SkipReason.NON_MESSAGE_CATEGORY), sinkCategory.skips())
    }

    @Test
    fun `an identical second notification is counted as a duplicate`() = runTest {
        val sink = RecordingSink()
        val p = processor(sink)
        p.process(snapshot(text = "same", key = "k"))
        p.process(snapshot(text = "same", key = "k"))
        assertEquals(1, sink.events.filterIsInstance<DiagnosticEvent.Saved>().sumOf { it.count })
        assertEquals(1, sink.events.filterIsInstance<DiagnosticEvent.Duplicate>().sumOf { it.count })
        assertNotNull(sink.events.firstOrNull { it is DiagnosticEvent.Shape })
    }
}
