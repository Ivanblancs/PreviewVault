package com.example.previewvault.capture

import com.example.previewvault.data.repo.StorageFailure
import com.example.previewvault.domain.model.RetentionPolicy
import com.example.previewvault.domain.model.SnapshotMessage
import com.example.previewvault.testutil.FakeAccess
import com.example.previewvault.testutil.FixedClock
import com.example.previewvault.testutil.InMemorySettingsStore
import com.example.previewvault.testutil.InMemoryStore
import com.example.previewvault.testutil.consentedSettings
import com.example.previewvault.testutil.newRepository
import com.example.previewvault.testutil.snapshot
import com.example.previewvault.core.crypto.AesGcmPayloadCipher
import com.example.previewvault.domain.model.UserSettings
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CaptureProcessorTest {
    private val clock = FixedClock()
    private val store = InMemoryStore()
    private val access = FakeAccess(true)
    private val settings = InMemorySettingsStore(consentedSettings())
    private var lastHealth: StorageFailure? = StorageFailure.DATABASE
    private val processor = CaptureProcessor(
        extractor = CandidateExtractor(),
        repository = newRepository(store, clock),
        settings = settings,
        access = access,
        clock = clock,
        health = CaptureHealthSink { lastHealth = it },
    )

    @Test
    fun `an enabled, consented, granted pipeline saves a messenger notification`() = runTest {
        val outcome = processor.process(snapshot(text = "Are you free tomorrow?"))
        assertEquals(1, outcome.saved)
        assertEquals(1, store.rows.value.size)
        assertNull("health clears after a successful save", lastHealth)
    }

    @Test
    fun `UT-12 not consented writes nothing`() = runTest {
        settings.revokeConsent()
        val outcome = processor.process(snapshot())
        assertTrue(outcome.blocked)
        assertTrue(store.rows.value.isEmpty())
    }

    @Test
    fun `UT-12 paused writes nothing`() = runTest {
        settings.setCaptureEnabled(false)
        assertTrue(processor.process(snapshot()).blocked)
        assertTrue(store.rows.value.isEmpty())
    }

    @Test
    fun `revoked system access writes nothing and prior records are untouched`() = runTest {
        processor.process(snapshot(text = "kept", key = "k1"))
        access.granted = false
        assertTrue(processor.process(snapshot(text = "dropped", key = "k2")).blocked)
        assertEquals(1, store.rows.value.size)
        access.granted = true
        assertEquals(1, processor.process(snapshot(text = "after regrant", key = "k3")).saved)
        assertEquals(2, store.rows.value.size)
    }

    @Test
    fun `capture never starts by itself for default settings`() = runTest {
        val fresh = CaptureProcessor(CandidateExtractor(), newRepository(store, clock), InMemorySettingsStore(UserSettings()), access, clock)
        assertTrue(fresh.process(snapshot()).blocked)
        assertTrue(store.rows.value.isEmpty())
    }

    @Test
    fun `other packages are ignored before anything else`() = runTest {
        val outcome = processor.process(snapshot(pkg = "com.whatsapp"))
        assertTrue(outcome.ignored)
        assertFalse(processor.shouldInspect("com.whatsapp"))
        assertTrue(store.rows.value.isEmpty())
    }

    @Test
    fun `notification updates do not create duplicates but new messages do`() = runTest {
        val first = snapshot(messages = listOf(SnapshotMessage("Alex", "one", 1_000L)), key = "n|1")
        val update = snapshot(
            messages = listOf(SnapshotMessage("Alex", "one", 1_000L), SnapshotMessage("Alex", "two", 2_000L)),
            key = "n|1",
        )
        assertEquals(1, processor.process(first).saved)
        val second = processor.process(update)
        assertEquals(1, second.saved)
        assertEquals(1, second.duplicates)
        assertEquals(2, store.rows.value.size)
    }

    @Test
    fun `repeated identical messages minutes apart are both kept`() = runTest {
        assertEquals(1, processor.process(snapshot(text = "ok")).saved)
        clock.now += 5 * 60_000
        assertEquals(1, processor.process(snapshot(text = "ok")).saved)
        assertEquals(2, store.rows.value.size)
    }

    @Test
    fun `retention is applied after a successful write`() = runTest {
        settings.setRetention(RetentionPolicy.DAYS_7)
        val old = clock.now - 10L * 24 * 60 * 60 * 1000
        store.insert(
            com.example.previewvault.data.local.CapturedMessageEntity(
                sourcePackage = "com.facebook.orca", capturedAtMs = old, messageAtMs = null, contentKind = "TEXT",
                dedupeSignature = "x", signatureHasMessageTime = false, encryptedPayload = ByteArray(40),
            ),
        )
        processor.process(snapshot(text = "new"))
        assertEquals(1, store.rows.value.size)
    }

    @Test
    fun `storage failure is reported as a code and never crashes`() = runTest {
        val failing = CaptureProcessor(
            CandidateExtractor(),
            newRepository(store, clock, cipher = AesGcmPayloadCipher { error("keystore gone") }),
            settings, access, clock, CaptureHealthSink { lastHealth = it },
        )
        val outcome = failing.process(snapshot())
        assertEquals(1, outcome.failures)
        assertEquals(StorageFailure.CRYPTO, lastHealth)
        assertTrue(store.rows.value.isEmpty())
    }
}
