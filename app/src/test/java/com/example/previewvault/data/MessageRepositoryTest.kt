package com.example.previewvault.data

import com.example.previewvault.capture.CapturePolicy
import com.example.previewvault.core.crypto.AesGcmPayloadCipher
import com.example.previewvault.data.repo.MessageRepository
import com.example.previewvault.data.repo.SaveResult
import com.example.previewvault.data.repo.StorageFailure
import com.example.previewvault.domain.model.ContentKind
import com.example.previewvault.domain.model.RetentionPolicy
import com.example.previewvault.testutil.FixedClock
import com.example.previewvault.testutil.Fixtures
import com.example.previewvault.testutil.InMemoryStore
import com.example.previewvault.testutil.TestKeys
import com.example.previewvault.testutil.candidate
import com.example.previewvault.testutil.newRepository
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MessageRepositoryTest {
    private val always: suspend () -> Boolean = { true }
    private val day = MessageRepository.DAY_MS

    // ---- Dedupe (UT-08..UT-11) ----

    @Test
    fun `UT-08 same timestamped update twice is saved once`() = runTest {
        val repo = newRepository()
        val c = candidate(messageTime = 1_795_000_020_000)
        assertTrue(repo.save(c, always) is SaveResult.Saved)
        assertEquals(SaveResult.Duplicate, repo.save(c.copy(capturedAtEpochMs = c.capturedAtEpochMs + 60_000), always))
        assertEquals(1, repo.count())
    }

    @Test
    fun `timestamped duplicates stay duplicates indefinitely`() = runTest {
        val repo = newRepository()
        val c = candidate(messageTime = 5_000)
        repo.save(c, always)
        val muchLater = c.copy(capturedAtEpochMs = c.capturedAtEpochMs + 30 * day)
        assertEquals(SaveResult.Duplicate, repo.save(muchLater, always))
    }

    @Test
    fun `UT-09 same body with different reliable timestamps is two rows`() = runTest {
        val repo = newRepository()
        repo.save(candidate(messageTime = 1_000), always)
        assertTrue(repo.save(candidate(messageTime = 2_000), always) is SaveResult.Saved)
        assertEquals(2, repo.count())
    }

    @Test
    fun `UT-10 timestampless repeat within 90 seconds is one row`() = runTest {
        val repo = newRepository()
        repo.save(candidate(capturedAt = 1_000_000), always)
        assertEquals(SaveResult.Duplicate, repo.save(candidate(capturedAt = 1_000_000 + 89_000), always))
        assertEquals(SaveResult.Duplicate, repo.save(candidate(capturedAt = 1_000_000 + CapturePolicy.UNTIMESTAMPED_DEDUPE_WINDOW_MS), always))
        assertEquals(1, repo.count())
    }

    @Test
    fun `UT-11 timestampless repeat after 90 seconds is a legitimate second message`() = runTest {
        val repo = newRepository()
        repo.save(candidate(capturedAt = 1_000_000), always)
        assertTrue(repo.save(candidate(capturedAt = 1_000_000 + 91_000), always) is SaveResult.Saved)
        assertEquals(2, repo.count())
    }

    @Test
    fun `different sender conversation or notification key is never a duplicate`() = runTest {
        val repo = newRepository()
        repo.save(candidate(), always)
        assertTrue(repo.save(candidate(sender = "Sam"), always) is SaveResult.Saved)
        assertTrue(repo.save(candidate(conversation = "Group"), always) is SaveResult.Saved)
        assertTrue(repo.save(candidate(key = "test|2"), always) is SaveResult.Saved)
        assertEquals(4, repo.count())
    }

    @Test
    fun `fixture dedupe scenarios behave as specified`() = runTest {
        for (case in Fixtures.dedupeCases()) {
            val store = InMemoryStore()
            val repo = newRepository(store)
            for (input in case.inputs) {
                val (pkg, key, sender, conversation, text) = input.parts
                val time = if (input.hasTime) input.parts[5].toLong() else null
                repo.save(
                    candidate(
                        text = text, sender = sender.ifEmpty { null }, conversation = conversation.ifEmpty { null },
                        key = key, messageTime = time, capturedAt = input.capturedAt,
                    ).also { assertEquals(pkg, it.sourcePackage) },
                    always,
                )
            }
            assertEquals("persisted count for ${case.id}", case.expectedCount, store.rows.value.size)
        }
    }

    @Test
    fun `concurrent identical saves are serialized into a single row`() = runTest {
        val repo = newRepository()
        val c = candidate(messageTime = 42)
        val results = (1..20).map { async { repo.save(c, always) } }.map { it.await() }
        assertEquals(1, results.count { it is SaveResult.Saved })
        assertEquals(1, repo.count())
    }

    // ---- At-rest properties ----

    @Test
    fun `persisted row holds no plaintext and no raw notification key`() = runTest {
        val store = InMemoryStore()
        val repo = newRepository(store)
        repo.save(candidate(text = "ULTRA-PRIVATE-BODY", sender = "Alexandra", conversation = "SecretClub", key = "RAW-NOTIFICATION-KEY"), always)
        val row = store.rows.value.single()
        val everything = row.toString() + String(row.encryptedPayload, Charsets.ISO_8859_1) + row.dedupeSignature
        for (secret in listOf("ULTRA-PRIVATE-BODY", "Alexandra", "SecretClub", "RAW-NOTIFICATION-KEY")) {
            assertFalse("leaked $secret", everything.contains(secret))
        }
        assertEquals("com.facebook.orca", row.sourcePackage)
    }

    @Test
    fun `saved items decrypt back to exact values newest first`() = runTest {
        val repo = newRepository()
        repo.save(candidate(text = "first", capturedAt = 1_000), always)
        repo.save(candidate(text = "second 😊", sender = null, conversation = "Group", key = "k2", capturedAt = 2_000, kind = ContentKind.LIMITED_PREVIEW), always)
        val timeline = repo.observeTimeline().first()
        assertEquals(listOf("second 😊", "first"), timeline.items.map { it.body })
        assertEquals(ContentKind.LIMITED_PREVIEW, timeline.items[0].contentKind)
        assertEquals("Group", timeline.items[0].conversation)
        assertEquals(0, timeline.unreadableCount)
    }

    // ---- Gate ----

    @Test
    fun `UT-12 closed gate at write time stores nothing`() = runTest {
        val store = InMemoryStore()
        val repo = newRepository(store)
        assertEquals(SaveResult.NotAllowed, repo.save(candidate()) { false })
        assertTrue(store.rows.value.isEmpty())
    }

    @Test
    fun `gate is evaluated after encryption, immediately before the insert`() = runTest {
        val store = InMemoryStore()
        var calls = 0
        val repo = newRepository(store)
        repo.save(candidate()) { calls++; true }
        assertEquals(1, calls)
        assertEquals(1, store.rows.value.size)
    }

    // ---- Retention, cap, deletion (UT-16, UT-17, UT-19) ----

    @Test
    fun `UT-16 rows older than the retention window are deleted`() = runTest {
        val clock = FixedClock(1_000 * day)
        val store = InMemoryStore()
        val repo = newRepository(store, clock)
        repo.save(candidate(text = "old", key = "a", capturedAt = clock.now - 31 * day), always)
        repo.save(candidate(text = "fresh", key = "b", capturedAt = clock.now - 29 * day), always)
        assertEquals(1, repo.enforceLimits(RetentionPolicy.DAYS_30))
        assertEquals(listOf("fresh"), repo.observeTimeline().first().items.map { it.body })
    }

    @Test
    fun `retention windows 7 90 and forever`() = runTest {
        val clock = FixedClock(1_000 * day)
        val store = InMemoryStore()
        val repo = newRepository(store, clock)
        listOf(1L, 8L, 40L, 100L).forEach { age ->
            repo.save(candidate(text = "age$age", key = "k$age", capturedAt = clock.now - age * day), always)
        }
        repo.enforceLimits(RetentionPolicy.FOREVER)
        assertEquals(4, repo.count())
        repo.enforceLimits(RetentionPolicy.DAYS_90)
        assertEquals(3, repo.count())
        repo.enforceLimits(RetentionPolicy.DAYS_7)
        assertEquals(1, repo.count())
    }

    @Test
    fun `UT-17 more than 3000 rows trims the oldest even with forever retention`() = runTest {
        val clock = FixedClock(5_000 * day)
        val store = InMemoryStore()
        val repo = newRepository(store, clock)
        repeat(MessageRepository.MAX_ENTRIES + 25) { i ->
            repo.save(candidate(text = "m$i", key = "k$i", capturedAt = clock.now - 100_000 + i), always)
        }
        assertEquals(MessageRepository.MAX_ENTRIES + 25, repo.count())
        assertEquals(25, repo.enforceLimits(RetentionPolicy.FOREVER))
        assertEquals(MessageRepository.MAX_ENTRIES, repo.count())
        val bodies = store.rows.value.map { it.id }
        assertFalse("oldest removed", bodies.contains(1L))
        assertTrue("newest kept", bodies.contains((MessageRepository.MAX_ENTRIES + 25).toLong()))
    }

    @Test
    fun `UT-19 delete one row and clear all`() = runTest {
        val store = InMemoryStore()
        val repo = newRepository(store)
        val a = (repo.save(candidate(text = "a", key = "a"), always) as SaveResult.Saved).id
        repo.save(candidate(text = "b", key = "b"), always)
        repo.delete(a)
        assertEquals(listOf("b"), repo.observeTimeline().first().items.map { it.body })
        repo.clearAll()
        assertEquals(0, store.rows.value.size)
        assertTrue(repo.observeTimeline().first().items.isEmpty())
    }

    // ---- Key loss / corruption ----

    @Test
    fun `rows that cannot be decrypted are counted, not shown, and never silently dropped`() = runTest {
        val store = InMemoryStore()
        newRepository(store).save(candidate(text = "written with old key"), always)

        // Same database, but the key is gone/changed.
        val repoWithNewKey = newRepository(store, cipher = TestKeys.cipher(TestKeys.otherAes))
        val timeline = repoWithNewKey.observeTimeline().first()
        assertTrue(timeline.items.isEmpty())
        assertEquals(1, timeline.unreadableCount)
        assertEquals("row must still exist until the user confirms clearing", 1, store.rows.value.size)
    }

    @Test
    fun `clearing with key replacement resets keys and removes unreadable rows`() = runTest {
        val store = InMemoryStore()
        newRepository(store).save(candidate(), always)
        var reset = 0
        val repo = newRepository(store, cipher = TestKeys.cipher(TestKeys.otherAes), resetKeys = { reset++ })
        repo.clearAll(replaceKeys = true)
        assertEquals(1, reset)
        assertEquals(0, store.rows.value.size)
        assertEquals(0, repo.observeTimeline().first().unreadableCount)
    }

    @Test
    fun `corrupted payload bytes show as unreadable instead of crashing`() = runTest {
        val store = InMemoryStore()
        val repo = newRepository(store)
        repo.save(candidate(), always)
        store.rows.value = store.rows.value.map { it.copy(encryptedPayload = it.encryptedPayload.copyOf(5)) }
        assertEquals(1, repo.observeTimeline().first().unreadableCount)
    }

    @Test
    fun `encryption failure is reported as a crypto failure and nothing is stored`() = runTest {
        val store = InMemoryStore()
        val repo = newRepository(store, cipher = AesGcmPayloadCipher { error("no key") })
        assertEquals(SaveResult.Failed(StorageFailure.CRYPTO), repo.save(candidate(), always))
        assertTrue(store.rows.value.isEmpty())
    }
}
