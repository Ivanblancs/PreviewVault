package com.example.previewvault.data.repo

import com.example.previewvault.capture.CandidateSignature
import com.example.previewvault.capture.CapturePolicy
import com.example.previewvault.core.crypto.CryptoException
import com.example.previewvault.core.crypto.PayloadCipher
import com.example.previewvault.core.crypto.SignatureHasher
import com.example.previewvault.core.time.Clock
import com.example.previewvault.data.local.CapturedMessageEntity
import com.example.previewvault.data.local.CapturedMessageStore
import com.example.previewvault.data.local.PayloadJson
import com.example.previewvault.data.local.PreviewPayload
import com.example.previewvault.domain.model.ContentKind
import com.example.previewvault.domain.model.MessageCandidate
import com.example.previewvault.domain.model.RetentionPolicy
import com.example.previewvault.domain.model.SavedPreview
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.ConcurrentHashMap

sealed interface SaveResult {
    data class Saved(val id: Long) : SaveResult
    data object Duplicate : SaveResult

    /** The consent / capture / access gate was closed at write time. Nothing was stored. */
    data object NotAllowed : SaveResult
    data class Failed(val failure: StorageFailure) : SaveResult
}

enum class StorageFailure { CRYPTO, DATABASE }

/** Decrypted timeline plus how many stored rows could not be opened (key loss / corruption). */
data class Timeline(val items: List<SavedPreview>, val unreadableCount: Int)

/**
 * Single entry point for saved previews: encrypts on the way in, decrypts on the way out, applies
 * the dedupe policy, retention, the entry cap, and deletion.
 *
 * Writes are serialized by a [Mutex] so lookup + insert is atomic with respect to concurrent
 * listener callbacks. Decryption never runs on the caller's thread.
 */
class MessageRepository(
    private val store: CapturedMessageStore,
    private val cipher: PayloadCipher,
    private val hasher: SignatureHasher,
    private val clock: Clock,
    private val resetKeys: () -> Unit = {},
    private val decryptDispatcher: CoroutineDispatcher = Dispatchers.Default,
) {
    private val writeLock = Mutex()

    // In-memory only. Keystore round-trips are slow, so decrypted rows are kept for the process
    // lifetime and pruned whenever the row disappears. Nothing plaintext is ever written to disk.
    private val decrypted = ConcurrentHashMap<Long, SavedPreview>()
    private val failedIds = ConcurrentHashMap.newKeySet<Long>()

    /**
     * Stores [candidate] unless it is a duplicate. [isAllowed] is evaluated inside the write lock
     * immediately before the insert, so a pause or revocation that lands mid-processing wins.
     */
    suspend fun save(candidate: MessageCandidate, isAllowed: suspend () -> Boolean): SaveResult =
        writeLock.withLock {
            try {
                val hasTime = CandidateSignature.hasReliableTimestamp(candidate)
                val signature = hasher.sign(CandidateSignature.parts(candidate))
                if (isDuplicate(signature, hasTime, candidate.capturedAtEpochMs)) return@withLock SaveResult.Duplicate

                val payload = PayloadJson.encode(
                    PreviewPayload(candidate.sender, candidate.conversation, candidate.previewText),
                )
                val blob = cipher.encrypt(payload)
                payload.fill(0)

                if (!isAllowed()) return@withLock SaveResult.NotAllowed

                val id = store.insert(
                    CapturedMessageEntity(
                        sourcePackage = candidate.sourcePackage,
                        capturedAtMs = candidate.capturedAtEpochMs,
                        messageAtMs = candidate.messageTimestampEpochMs,
                        contentKind = candidate.contentKind.name,
                        dedupeSignature = signature,
                        signatureHasMessageTime = hasTime,
                        encryptedPayload = blob,
                    ),
                )
                SaveResult.Saved(id)
            } catch (e: CancellationException) {
                throw e
            } catch (e: CryptoException) {
                SaveResult.Failed(StorageFailure.CRYPTO)
            } catch (e: Exception) {
                // Deliberately not logged or wrapped: exception text could contain private content.
                SaveResult.Failed(StorageFailure.DATABASE)
            }
        }

    private suspend fun isDuplicate(signature: String, hasMessageTime: Boolean, capturedAt: Long): Boolean =
        if (hasMessageTime) {
            // The signature embeds the message time: the same one is never stored twice.
            store.countBySignature(signature) > 0
        } else {
            // No reliable time: only a repeat within the window counts as the same notification update.
            val latest = store.latestCapturedAt(signature)
            latest != null && (capturedAt - latest) <= CapturePolicy.UNTIMESTAMPED_DEDUPE_WINDOW_MS
        }

    /** Newest-first decrypted timeline. Decryption happens off the caller's thread. */
    fun observeTimeline(): Flow<Timeline> =
        store.observeNewest(MAX_ENTRIES)
            .map { rows -> decryptRows(rows) }
            .flowOn(decryptDispatcher)

    private fun decryptRows(rows: List<CapturedMessageEntity>): Timeline {
        val items = ArrayList<SavedPreview>(rows.size)
        val seen = HashSet<Long>(rows.size * 2)
        for (row in rows) {
            seen += row.id
            decrypted[row.id]?.let { items += it; continue }
            if (row.id in failedIds) continue
            try {
                val payload = PayloadJson.decode(cipher.decrypt(row.encryptedPayload))
                val preview = SavedPreview(
                    id = row.id,
                    capturedAtEpochMs = row.capturedAtMs,
                    messageAtEpochMs = row.messageAtMs,
                    sourcePackage = row.sourcePackage,
                    sender = payload.sender,
                    conversation = payload.conversation,
                    body = payload.body,
                    contentKind = ContentKind.entries.firstOrNull { it.name == row.contentKind } ?: ContentKind.TEXT,
                )
                decrypted[row.id] = preview
                items += preview
            } catch (e: CryptoException) {
                failedIds += row.id
            }
        }
        decrypted.keys.retainAll(seen)
        failedIds.retainAll(seen)
        return Timeline(items, unreadableCount = failedIds.size)
    }

    suspend fun delete(id: Long) {
        store.deleteById(id)
        decrypted.remove(id)
        failedIds.remove(id)
    }

    /**
     * Deletes every saved row. With [replaceKeys] true the Keystore keys are also replaced, which is the
     * recovery path when existing rows can no longer be decrypted. Only call after explicit confirmation.
     */
    suspend fun clearAll(replaceKeys: Boolean = false) {
        writeLock.withLock {
            store.deleteAll()
            decrypted.clear()
            failedIds.clear()
            if (replaceKeys) resetKeys()
        }
    }

    /** Applies the retention window and the hard entry cap. Returns how many rows were removed. */
    suspend fun enforceLimits(retention: RetentionPolicy): Int {
        var removed = 0
        retention.days?.let { days ->
            removed += store.deleteCapturedBefore(clock.nowMs() - days * DAY_MS)
        }
        removed += store.trimToNewest(MAX_ENTRIES)
        return removed
    }

    suspend fun count(): Int = store.count()

    companion object {
        const val MAX_ENTRIES = 3_000
        const val DAY_MS = 24L * 60 * 60 * 1000
    }
}
