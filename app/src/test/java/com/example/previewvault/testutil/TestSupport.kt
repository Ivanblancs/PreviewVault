package com.example.previewvault.testutil

import com.example.previewvault.core.crypto.AesGcmPayloadCipher
import com.example.previewvault.core.crypto.HmacSignatureHasher
import com.example.previewvault.core.permissions.AccessChecker
import com.example.previewvault.core.time.Clock
import com.example.previewvault.data.local.CapturedMessageEntity
import com.example.previewvault.data.local.CapturedMessageStore
import com.example.previewvault.data.preferences.SettingsStore
import com.example.previewvault.data.repo.MessageRepository
import com.example.previewvault.domain.model.ContentKind
import com.example.previewvault.domain.model.MessageCandidate
import com.example.previewvault.domain.model.NotificationSnapshot
import com.example.previewvault.domain.model.RetentionPolicy
import com.example.previewvault.domain.model.SnapshotMessage
import com.example.previewvault.domain.model.UserSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec

class FixedClock(var now: Long = 1_795_000_000_000L) : Clock {
    override fun nowMs(): Long = now
}

class FakeAccess(var granted: Boolean = true) : AccessChecker {
    override fun isGranted(): Boolean = granted
}

/** Software keys: the real classes are exercised, only the key source differs from production. */
object TestKeys {
    val aes: SecretKey = SecretKeySpec(ByteArray(32) { it.toByte() }, "AES")
    val otherAes: SecretKey = SecretKeySpec(ByteArray(32) { (it + 100).toByte() }, "AES")
    val hmac: SecretKey = SecretKeySpec(ByteArray(32) { (it + 1).toByte() }, "HmacSHA256")

    fun cipher(key: SecretKey = aes) = AesGcmPayloadCipher { key }
    fun hasher() = HmacSignatureHasher { hmac }
}

class InMemoryStore : CapturedMessageStore {
    val rows = MutableStateFlow<List<CapturedMessageEntity>>(emptyList())
    private var nextId = 1L

    override suspend fun insert(entity: CapturedMessageEntity): Long {
        val id = nextId++
        rows.value = rows.value + entity.copy(id = id)
        return id
    }

    override suspend fun countBySignature(signature: String): Int = rows.value.count { it.dedupeSignature == signature }

    override suspend fun latestCapturedAt(signature: String): Long? =
        rows.value.filter { it.dedupeSignature == signature }.maxOfOrNull { it.capturedAtMs }

    override fun observeNewest(limit: Int): Flow<List<CapturedMessageEntity>> = rows.map { list ->
        list.sortedWith(compareByDescending<CapturedMessageEntity> { it.capturedAtMs }.thenByDescending { it.id }).take(limit)
    }

    override suspend fun count(): Int = rows.value.size

    override suspend fun deleteById(id: Long): Int {
        val before = rows.value.size
        rows.value = rows.value.filterNot { it.id == id }
        return before - rows.value.size
    }

    override suspend fun deleteAll(): Int = rows.value.size.also { rows.value = emptyList() }

    override suspend fun deleteCapturedBefore(cutoffMs: Long): Int {
        val before = rows.value.size
        rows.value = rows.value.filter { it.capturedAtMs >= cutoffMs }
        return before - rows.value.size
    }

    override suspend fun trimToNewest(keep: Int): Int {
        val sorted = rows.value.sortedWith(compareByDescending<CapturedMessageEntity> { it.capturedAtMs }.thenByDescending { it.id })
        val kept = sorted.take(keep).map { it.id }.toSet()
        val before = rows.value.size
        rows.value = rows.value.filter { it.id in kept }
        return before - rows.value.size
    }
}

class InMemorySettingsStore(initial: UserSettings = UserSettings()) : SettingsStore {
    private val state = MutableStateFlow(initial)
    override val settings: Flow<UserSettings> = state
    override suspend fun current(): UserSettings = state.value

    override suspend fun recordConsent(nowMs: Long) {
        state.value = state.value.copy(
            consentAtEpochMs = nowMs,
            consentVersion = UserSettings.CURRENT_DISCLOSURE_VERSION,
            onboardingCompleted = true,
        )
    }

    override suspend fun revokeConsent() {
        state.value = state.value.copy(consentAtEpochMs = null, consentVersion = 0, captureEnabled = false)
    }

    override suspend fun setCaptureEnabled(enabled: Boolean): Boolean {
        val result = enabled && state.value.hasConsent
        state.value = state.value.copy(captureEnabled = result)
        return result
    }

    override suspend fun setRetention(policy: RetentionPolicy) { state.value = state.value.copy(retention = policy) }
    override suspend fun setAppLockEnabled(enabled: Boolean) { state.value = state.value.copy(appLockEnabled = enabled) }
    override suspend fun completeOnboarding() { state.value = state.value.copy(onboardingCompleted = true) }
}

fun consentedSettings(captureEnabled: Boolean = true, retention: RetentionPolicy = RetentionPolicy.DAYS_30) =
    UserSettings(
        consentAtEpochMs = 1L,
        consentVersion = UserSettings.CURRENT_DISCLOSURE_VERSION,
        captureEnabled = captureEnabled,
        retention = retention,
        onboardingCompleted = true,
    )

fun newRepository(
    store: InMemoryStore = InMemoryStore(),
    clock: FixedClock = FixedClock(),
    cipher: AesGcmPayloadCipher = TestKeys.cipher(),
    resetKeys: () -> Unit = {},
) = MessageRepository(store, cipher, TestKeys.hasher(), clock, resetKeys, Dispatchers.Unconfined)

fun candidate(
    text: String = "Hello",
    sender: String? = "Alex",
    conversation: String? = null,
    key: String = "test|1",
    messageTime: Long? = null,
    capturedAt: Long = 1_795_000_000_000L,
    kind: ContentKind = ContentKind.TEXT,
) = MessageCandidate(
    sourcePackage = "com.facebook.orca",
    notificationKey = key,
    sender = sender,
    conversation = conversation,
    previewText = text,
    messageTimestampEpochMs = messageTime,
    capturedAtEpochMs = capturedAt,
    contentKind = kind,
)

fun snapshot(
    text: String? = "Hello",
    title: String? = "Alex",
    pkg: String = "com.facebook.orca",
    messages: List<SnapshotMessage> = emptyList(),
    bigText: String? = null,
    textLines: List<String> = emptyList(),
    conversationTitle: String? = null,
    category: String? = "msg",
    group: Boolean = false,
    key: String = "test|1",
) = NotificationSnapshot(
    packageName = pkg,
    notificationKey = key,
    postedAtEpochMs = 1_795_000_000_000L,
    notificationId = 1,
    isGroupSummary = group,
    title = title,
    conversationTitle = conversationTitle,
    text = text,
    bigText = bigText,
    textLines = textLines,
    messages = messages,
    category = category,
)

/** Loads testdata/notification_cases.json (synthetic fixtures shipped with the specification). */
object Fixtures {
    private fun file(): File =
        listOf("../testdata/notification_cases.json", "testdata/notification_cases.json")
            .map(::File).first { it.exists() }

    private val root: JSONObject by lazy { JSONObject(file().readText(Charsets.UTF_8)) }

    data class ParserCase(val id: String, val snapshot: NotificationSnapshot, val bodies: List<String>, val kinds: List<String>)
    data class DedupeInput(val parts: List<String>, val hasTime: Boolean, val capturedAt: Long)
    data class DedupeCase(val id: String, val inputs: List<DedupeInput>, val expectedCount: Int)

    fun parserCases(): List<ParserCase> {
        val cases = root.getJSONArray("cases")
        return (0 until cases.length()).map { i ->
            val c = cases.getJSONObject(i)
            ParserCase(
                id = c.getString("id"),
                snapshot = parseSnapshot(c.getJSONObject("snapshot")),
                bodies = c.getJSONArray("expectedBodies").strings(),
                kinds = c.getJSONArray("expectedKinds").strings(),
            )
        }
    }

    fun dedupeCases(): List<DedupeCase> {
        val arr = root.getJSONArray("repositoryDedupeScenarios")
        return (0 until arr.length()).map { i ->
            val c = arr.getJSONObject(i)
            val inputs = c.getJSONArray("input")
            DedupeCase(
                id = c.getString("id"),
                inputs = (0 until inputs.length()).map { j ->
                    val o = inputs.getJSONObject(j)
                    DedupeInput(
                        parts = o.getJSONArray("signatureParts").strings(),
                        hasTime = o.getBoolean("hasReliableMessageTimestamp"),
                        capturedAt = o.getLong("capturedAtEpochMs"),
                    )
                },
                expectedCount = c.getInt("expectedPersistedCount"),
            )
        }
    }

    private fun parseSnapshot(o: JSONObject) = NotificationSnapshot(
        packageName = o.getString("packageName"),
        notificationKey = o.getString("notificationKey"),
        postedAtEpochMs = o.getLong("postedAtEpochMs"),
        notificationId = o.getInt("notificationId"),
        isGroupSummary = o.getBoolean("isGroupSummary"),
        title = o.optStringOrNull("title"),
        conversationTitle = o.optStringOrNull("conversationTitle"),
        text = o.optStringOrNull("text"),
        bigText = o.optStringOrNull("bigText"),
        textLines = o.getJSONArray("textLines").strings(),
        messages = o.getJSONArray("messages").let { arr ->
            (0 until arr.length()).map { k ->
                val m = arr.getJSONObject(k)
                SnapshotMessage(
                    sender = m.optStringOrNull("sender"),
                    text = m.optStringOrNull("text"),
                    timestampEpochMs = if (m.isNull("timestampEpochMs")) null else m.getLong("timestampEpochMs"),
                )
            }
        },
        category = o.optStringOrNull("category"),
    )

    private fun JSONObject.optStringOrNull(name: String): String? = if (isNull(name)) null else getString(name)
    private fun JSONArray.strings(): List<String> = (0 until length()).map { getString(it) }
}
