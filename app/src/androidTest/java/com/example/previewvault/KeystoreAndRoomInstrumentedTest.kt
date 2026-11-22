package com.example.previewvault

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.previewvault.core.crypto.AesGcmPayloadCipher
import com.example.previewvault.core.crypto.CryptoException
import com.example.previewvault.core.crypto.HmacSignatureHasher
import com.example.previewvault.core.crypto.KeystoreKeys
import com.example.previewvault.core.time.Clock
import com.example.previewvault.data.local.PreviewVaultDatabase
import com.example.previewvault.data.local.RoomCapturedMessageStore
import com.example.previewvault.data.repo.MessageRepository
import com.example.previewvault.data.repo.SaveResult
import com.example.previewvault.domain.model.ContentKind
import com.example.previewvault.domain.model.MessageCandidate
import com.example.previewvault.domain.model.RetentionPolicy
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * IT-02: real Room + real Android Keystore. Requires an emulator or device
 * (`gradlew connectedDebugAndroidTest`). Uses test-only key aliases and an in-memory database.
 */
@RunWith(AndroidJUnit4::class)
class KeystoreAndRoomInstrumentedTest {
    private lateinit var db: PreviewVaultDatabase
    private lateinit var keys: KeystoreKeys
    private lateinit var repo: MessageRepository
    private var now = 1_795_000_000_000L

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        db = Room.inMemoryDatabaseBuilder(context, PreviewVaultDatabase::class.java).build()
        keys = KeystoreKeys(aesAlias = "pv_test_aes", hmacAlias = "pv_test_hmac")
        repo = MessageRepository(
            RoomCapturedMessageStore(db.capturedMessageDao()),
            AesGcmPayloadCipher { keys.aesKey() },
            HmacSignatureHasher { keys.hmacKey() },
            Clock { now },
            resetKeys = keys::reset,
        )
    }

    @After
    fun tearDown() {
        db.close()
        keys.reset()
    }

    private fun candidate(text: String, key: String = "k", time: Long? = null) = MessageCandidate(
        "com.facebook.orca", key, "Alex", null, text, time, now, ContentKind.TEXT,
    )

    @Test
    fun roundTripThroughRealKeystoreAndRoom() = runBlocking<Unit> {
        assertTrue(repo.save(candidate("Hello 😊 Salamat", time = 5L)) { true } is SaveResult.Saved)
        val timeline = repo.observeTimeline().first()
        assertEquals("Hello 😊 Salamat", timeline.items.single().body)
    }

    @Test
    fun keystoreKeyIsReusedAcrossInstances() = runBlocking<Unit> {
        repo.save(candidate("persist me", time = 9L)) { true }
        val second = KeystoreKeys(aesAlias = "pv_test_aes", hmacAlias = "pv_test_hmac")
        val cipher = AesGcmPayloadCipher { second.aesKey() }
        // The same alias yields the same non-exportable key: ciphertext from instance 1 opens in instance 2.
        val row = db.capturedMessageDao().observeNewest(1).first().single()
        cipher.decrypt(row.encryptedPayload)
    }

    @Test
    fun dedupeAndRetentionWorkAgainstRoom() = runBlocking<Unit> {
        repo.save(candidate("dup", time = 7L)) { true }
        assertEquals(SaveResult.Duplicate, repo.save(candidate("dup", time = 7L)) { true })
        now += 40L * MessageRepository.DAY_MS
        assertEquals(1, repo.enforceLimits(RetentionPolicy.DAYS_30))
        assertEquals(0, repo.count())
    }

    @Test
    fun resettingKeysMakesOldRowsUnreadableUntilCleared() = runBlocking<Unit> {
        repo.save(candidate("old", time = 3L)) { true }
        keys.reset()
        assertEquals(1, repo.observeTimeline().first().unreadableCount)
        repo.clearAll(replaceKeys = true)
        assertEquals(0, repo.count())
        assertTrue(repo.save(candidate("fresh", key = "k2", time = 4L)) { true } is SaveResult.Saved)
        assertEquals("fresh", repo.observeTimeline().first().items.single().body)
    }

    @Test
    fun keystoreCipherRejectsTampering() {
        val cipher = AesGcmPayloadCipher { keys.aesKey() }
        val blob = cipher.encrypt("secret".toByteArray())
        blob[blob.size - 1] = (blob[blob.size - 1].toInt() xor 1).toByte()
        try {
            cipher.decrypt(blob)
            fail("expected failure")
        } catch (e: CryptoException) {
            assertEquals(CryptoException.Reason.AUTH_FAILED, e.reason)
        }
    }
}
